import UIKit
import UserNotifications
import React
import React_RCTAppDelegate
import ReactAppDependencyProvider
import SFMCSDK
import MarketingCloudSDK
import InboxFeatureSDK
import PushFeatureSDK
import InAppMessagingFeatureSDK

@main
class AppDelegate: UIResponder, UIApplicationDelegate, UNUserNotificationCenterDelegate {
  var window: UIWindow?

  var reactNativeDelegate: ReactNativeDelegate?
  var reactNativeFactory: RCTReactNativeFactory?

  func application(
    _ application: UIApplication,
    didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
  ) -> Bool {
    // 1) Configuração persistida (e a enviada pelo run-ios.sh via MC_CONFIG_B64)
    McStore.importFromLaunchEnvironment()
    // 2) SDK unificado: SEMPRE nativo, antes do React Native (o JS só consome via requestSdk())
    configureSfmcSdk()
    UNUserNotificationCenter.current().delegate = self

    let delegate = ReactNativeDelegate()
    let factory = RCTReactNativeFactory(delegate: delegate)
    delegate.dependencyProvider = RCTAppDependencyProvider()

    reactNativeDelegate = delegate
    reactNativeFactory = factory

    window = UIWindow(frame: UIScreen.main.bounds)

    factory.startReactNative(
      withModuleName: "McPushTesterRNU",
      in: window,
      launchOptions: launchOptions
    )

    return true
  }

  // MARK: - SFMC unified SDK

  private func configureSfmcSdk() {
    let s = McStore.sdkDict()
    let appId = s["appId"] as? String ?? ""
    let token = s["accessToken"] as? String ?? ""
    let mid = s["mid"] as? String ?? ""
    let url = s["serverUrl"] as? String ?? ""
    guard !appId.isEmpty, !token.isEmpty, !mid.isEmpty, let serverUrl = URL(string: url), url.hasPrefix("https://") else {
      McStore.initMessage = "SDK não configurado: preencha App ID, Access Token, MID e Server URL na aba SDK."
      McStore.log(McStore.initMessage)
      return
    }

    let engagement = MarketingCloudSdkConfigBuilder(appId: appId)
      .setAccessToken(token)
      .setMarketingCloudServerUrl(serverUrl)
      .setMid(mid)
      .build()
    let inbox = InboxFeatureConfigBuilder()
      .setMarkMessageReadOnInboxNotificationOpen(true)
      .setUnreadMessageBadgeEnabled(true)
      .build()
    // Com setUnreadMessageBadgeEnabled(true) o app não deve controlar o badge
    let push = PushFeatureConfigBuilder().setApplicationControlsBadging(false).build()
    let iam = InAppMessagingFeatureConfigBuilder().build()

    let config = ConfigBuilder()
      .setEngagement(config: engagement)
      .setInboxFeature(config: inbox)
      .setPushFeature(config: push)
      .setInAppMessagingFeature(config: iam)
      .build()

    McStore.applied = ["appId": appId, "accessToken": token, "mid": mid, "serverUrl": url]
    SFMCSdk.setLogger(logLevel: .debug)
    McStore.initPending = true
    SFMCSdk.initializeSdk(config) { status in
      defer { McStore.initPending = false }
      let ok = status.allSatisfy { $0.initStatus == .success }
      McStore.sdkConfigured = ok
      McStore.initMessage = ok ? "OK (inicializado)" : "Falha: " + status.map { "\($0.moduleName.rawValue)=\($0.initStatus.rawValue)" }.joined(separator: ", ")
      McStore.log("[SDK] \(McStore.initMessage)")
    }
  }

  // MARK: - APNs / notificações (o SDK precisa receber token e interações)

  func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
    McStore.apnsToken = deviceToken
    McStore.log("[APNs] token recebido (\(deviceToken.count) bytes)")
    PushFeature.requestSdk { $0?.setDeviceToken(deviceToken) }
  }

  func application(_ application: UIApplication, didFailToRegisterForRemoteNotificationsWithError error: Error) {
    McStore.log("[APNs] falha no registro: \(error.localizedDescription)")
  }

  func application(
    _ application: UIApplication,
    didReceiveRemoteNotification userInfo: [AnyHashable: Any],
    fetchCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void
  ) {
    PushFeature.requestSdk { $0?.setNotificationUserInfo(userInfo) }
    completionHandler(.newData)
  }

  func userNotificationCenter(
    _ center: UNUserNotificationCenter,
    didReceive response: UNNotificationResponse,
    withCompletionHandler completionHandler: @escaping () -> Void
  ) {
    PushFeature.requestSdk { $0?.setNotificationResponse(response) }
    completionHandler()
  }

  func userNotificationCenter(
    _ center: UNUserNotificationCenter,
    willPresent notification: UNNotification,
    withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
  ) {
    completionHandler([.banner, .list, .sound, .badge])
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
