import UIKit
import UserNotifications
import SFMCSDK
import MarketingCloudSDK
import PushFeatureSDK
import InAppMessagingFeatureSDK
import InboxFeatureSDK

class AppDelegate: NSObject, UIApplicationDelegate {
    private let model = SdkModel.shared

    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
        Settings.shared.importFromLaunchEnvironment()
        UNUserNotificationCenter.current().delegate = self
        configureSFMCSdk()
        return true
    }

    // Se o app abriu com o aparelho bloqueado, reconfigura quando os dados protegidos ficarem disponíveis.
    func applicationProtectedDataDidBecomeAvailable(_ application: UIApplication) { configureSFMCSdk() }

    // MARK: - Configuração do SDK (v12)

    private var configured = false

    func configureSFMCSdk() {
        guard !configured else { return }
        let s = Settings.shared
        guard s.isConfigured, let endpoint = URL(string: s.appEndpoint) else {
            model.initMessage = "Configuração incompleta — preencha na aba SDK (ou no .env + run.sh)."
            model.log("SDK não inicializado: configuração incompleta")
            return
        }
        configured = true
        #if DEBUG
        SFMCSdk.setLogger(logLevel: .debug)
        #endif

        let engagement = MarketingCloudSdkConfigBuilder(appId: s.appId)
            .setAccessToken(s.accessToken)
            .setMarketingCloudServerUrl(endpoint)
            .setMid(s.mid)
            .setLocationEnabled(s.locationEnabled)
            .setAnalyticsEnabled(s.analyticsEnabled)
            .setDelayRegistrationUntilContactKeyIsSet(s.delayRegistration)
            .build()
        let inbox = InboxFeatureConfigBuilder()
            .setMarkMessageReadOnInboxNotificationOpen(true)
            .build()
        let push = PushFeatureConfigBuilder()
            .setApplicationControlsBadging(true)
            .build()
        let iam = InAppMessagingFeatureConfigBuilder().build()

        let config = ConfigBuilder()
            .setEngagement(config: engagement)
            .setInboxFeature(config: inbox)
            .setPushFeature(config: push)
            .setInAppMessagingFeature(config: iam)
            .build()

        model.log("Inicializando SDK…")
        SFMCSdk.initializeSdk(config, completion: { [weak self] status in
            DispatchQueue.main.async { self?.handleInit(status) }
        })
    }

    private func handleInit(_ status: [ModuleInitStatus]) {
        var ok = true
        for m in status {
            let name = m.moduleName.rawValue
            model.moduleStatus[name] = Self.describe(m.initStatus)
            model.log("Módulo \(name): \(Self.describe(m.initStatus))")
            if m.initStatus == .success {
                switch m.moduleName {
                case .engagement: setupEngagement()
                case .pushFeature: setupPush()
                case .inappMessagingFeature: setupInApp()
                case .inboxFeature: model.loadInbox(refresh: true)
                default: break
                }
            } else { ok = false }
        }
        model.initMessage = ok ? "OK (inicializado)" : "Inicializado com erros — veja os logs"
        model.refreshState()
    }

    private static func describe(_ r: OperationResult) -> String {
        switch r {
        case .success: return "sucesso"
        case .error: return "erro"
        case .cancelled: return "cancelado"
        case .timeout: return "timeout"
        default: return "desconhecido (\(r.rawValue))"
        }
    }

    private func setupEngagement() {
        MarketingCloudSdk.requestSdk { mp in
            mp?.setRegistrationCallback { reg in
                self.model.log("Registro enviado ao Marketing Cloud (\(reg.count) campos)")
                DispatchQueue.main.async { self.model.lastRegistration = "\(Date())"; self.model.refreshState() }
            }
        }
    }

    private func setupPush() {
        PushFeature.requestSdk { push in
            DispatchQueue.main.async { push?.setURLHandlingDelegate(self) }
        }
        DispatchQueue.main.async { self.requestPushAuthorization() }
    }

    func requestPushAuthorization() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, error in
            self.model.log("Permissão de notificações: \(granted)\(error.map { " (\($0.localizedDescription))" } ?? "")")
            self.model.refreshState()
        }
        // Registrar a cada abertura garante que o token (usado inclusive em push silencioso) esteja atualizado.
        UIApplication.shared.registerForRemoteNotifications()
    }

    private func setupInApp() {
        InAppMessagingFeature.requestSdk { iam in
            iam?.setURLHandlingDelegate(self)
        }
    }

    // MARK: - Token APNs

    func application(_ application: UIApplication,
                     didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        let hex = deviceToken.map { String(format: "%02x", $0) }.joined()
        DispatchQueue.main.async { self.model.pushToken = hex; self.model.pushError = "" }
        model.log("Token APNs recebido (\(hex.prefix(8))…)")
        PushFeature.requestSdk { $0?.setDeviceToken(deviceToken) }
    }

    func application(_ application: UIApplication,
                     didFailToRegisterForRemoteNotificationsWithError error: Error) {
        DispatchQueue.main.async { self.model.pushError = error.localizedDescription }
        model.log("Falha ao registrar no APNs: \(error.localizedDescription)")
    }

    func application(_ application: UIApplication,
                     didReceiveRemoteNotification userInfo: [AnyHashable: Any],
                     fetchCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void) {
        PushFeature.requestSdk { $0?.setNotificationUserInfo(userInfo) }
        model.log("Push remoto recebido (background/silencioso)")
        completionHandler(.newData)
    }
}

extension AppDelegate: UNUserNotificationCenterDelegate {
    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        PushFeature.requestSdk { $0?.setNotificationResponse(response) }
        model.log("Notificação aberta pelo usuário")
        completionHandler()
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        model.log("Push recebido com o app em primeiro plano")
        completionHandler([.banner, .list, .sound, .badge])
    }
}

extension AppDelegate: URLHandlingDelegate {
    func sfmc_handleURL(_ url: URL, type: String) {
        model.log("Abrindo URL (\(type)): \(url.absoluteString)")
        UIApplication.shared.open(url)
    }
}
