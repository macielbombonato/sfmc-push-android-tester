import SwiftUI

// Ciclo de vida SwiftUI (baseado em UIScene, exigido a partir do iOS 27).
// A inicialização do SDK permanece no AppDelegate, como recomenda a documentação oficial.
@main
struct McPushTesterApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    @StateObject private var model = SdkModel.shared

    var body: some Scene {
        WindowGroup {
            RootView().environmentObject(model)
        }
    }
}
