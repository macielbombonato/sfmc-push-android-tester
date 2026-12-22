import UIKit
import React
import React_RCTAppDelegate
import ReactAppDependencyProvider
import UserNotifications
import SFMCSDK
import MarketingCloudSDK

@main
class AppDelegate: UIResponder, UIApplicationDelegate, UNUserNotificationCenterDelegate, URLHandlingDelegate {
  var window: UIWindow?

  var reactNativeDelegate: ReactNativeDelegate?
  var reactNativeFactory: RCTReactNativeFactory?

  func application(
    _ application: UIApplication,
    didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
  ) -> Bool {
    McStore.importFromLaunchEnvironment()
    UNUserNotificationCenter.current().delegate = self
    configureSFMC()

    let delegate = ReactNativeDelegate()
    let factory = RCTReactNativeFactory(delegate: delegate)
    delegate.dependencyProvider = RCTAppDependencyProvider()

    reactNativeDelegate = delegate
    reactNativeFactory = factory

    window = UIWindow(frame: UIScreen.main.bounds)

    factory.startReactNative(
      withModuleName: "McPushTesterRN",
      in: window,
      launchOptions: launchOptions
    )

    return true
  }

  // MARK: - SFMC SDK (v9 do plugin react-native-marketingcloudsdk 9.0.0)

  private func configureSFMC() {
    let s = McStore.sdkDict()
    func str(_ k: String) -> String { (s[k] as? String) ?? "" }
    func bool(_ k: String, _ def: Bool) -> Bool { (s[k] as? Bool) ?? def }
    guard !str("appId").isEmpty, !str("accessToken").isEmpty, !str("mid").isEmpty,
          let url = URL(string: str("serverUrl")), !str("serverUrl").isEmpty else {
      McStore.initMessage = "Configuração incompleta — preencha na aba SDK (ou no .env + run.sh)."
      McStore.log("SDK não inicializado: configuração incompleta")
      return
    }
    McStore.applied = s
    let push = PushConfigBuilder(appId: str("appId"))
      .setAccessToken(str("accessToken"))
      .setMarketingCloudServerUrl(url)
      .setMid(str("mid"))
      .setInboxEnabled(bool("inboxEnabled", true))
      .setAnalyticsEnabled(bool("analyticsEnabled", true))
      .setPIAnalyticsEnabled(bool("piAnalyticsEnabled", false))
      .setDelayRegistrationUntilContactKeyIsSet(bool("delayRegistrationUntilContactKeyIsSet", true))
      .build()
    McStore.log("Inicializando SDK…")
    SFMCSdk.initializeSdk(ConfigBuilder().setPush(config: push, onCompletion: { [weak self] result in
      if result == .success {
        McStore.sdkConfigured = true
        McStore.initMessage = "OK (inicializado)"
        McStore.log("SDK inicializado")
        self?.pushSetup()
      } else {
        McStore.initMessage = "Falha na inicialização do SDK (código \(result.rawValue)) — veja os logs"
        McStore.log("Falha na inicialização do SDK: \(result.rawValue)")
      }
    }).build())
  }

  private func pushSetup() {
    SFMCSdk.requestPushSdk { mp in
      mp.setURLHandlingDelegate(self)
      mp.setRegistrationCallback { _ in
        McStore.lastRegistration = "\(Date())"
        McStore.log("Registro enviado ao Marketing Cloud")
      }
    }
    DispatchQueue.main.async {
      UNUserNotificationCenter.current().delegate = self
      UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
        McStore.log("Permissão de notificações: \(granted)")
      }
      UIApplication.shared.registerForRemoteNotifications()
    }
  }

  func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
    McStore.apnsToken = deviceToken
    McStore.log("Token APNs recebido")
    SFMCSdk.requestPushSdk { $0.setDeviceToken(deviceToken) }
  }

  func application(_ application: UIApplication, didFailToRegisterForRemoteNotificationsWithError error: Error) {
    McStore.log("Falha ao registrar no APNs: \(error.localizedDescription)")
  }

  func application(_ application: UIApplication, didReceiveRemoteNotification userInfo: [AnyHashable: Any],
                   fetchCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void) {
    SFMCSdk.requestPushSdk { $0.setNotificationUserInfo(userInfo) }
    completionHandler(.newData)
  }

  func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                              withCompletionHandler completionHandler: @escaping () -> Void) {
    SFMCSdk.requestPushSdk { $0.setNotificationResponse(response) }
    completionHandler()
  }

  func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                              withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
    completionHandler([.banner, .list, .sound, .badge])
  }

  func sfmc_handleURL(_ url: URL, type: String) {
    UIApplication.shared.open(url)
  }
}

class ReactNativeDelegate: RCTDefaultReactNativeFactoryDelegate {
  override func sourceURL(for bridge: RCTBridge) -> URL? {
    self.bundleURL()
  }

  override func bundleURL() -> URL? {
#if DEBUG
    RCTBundleURLProvider.sharedSettings().jsBundleURL(forBundleRoot: "index")
#else
    Bundle.main.url(forResource: "main", withExtension: "jsbundle")
#endif
  }
}
