import Foundation
import UIKit
import UserNotifications
import React
import SFMCSDK

/// Módulo nativo `McBridge` (mesma API JS do Android): configuração persistida, estado, logs,
/// permissão de notificação. Contato, tags, inbox, push e in-app usam os plugins @sfmc/*.
@objc(McBridge)
class McBridge: NSObject {
  @objc static func requiresMainQueueSetup() -> Bool { false }

  private func json(_ o: Any) -> String {
    guard let d = try? JSONSerialization.data(withJSONObject: o, options: [.sortedKeys]), let s = String(data: d, encoding: .utf8) else { return "{}" }
    return s
  }

  @objc func getState(_ resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
    // A inicialização do SDK é assíncrona: aguarda (até ~8 s) o callback antes de devolver o estado.
    DispatchQueue.global().async {
      var waited = 0.0
      while McStore.initPending && waited < 8 { Thread.sleep(forTimeInterval: 0.1); waited += 0.1 }
      resolve(self.stateJson())
    }
  }

  private func stateJson() -> String {
    return json([
      "sdk": McStore.sdkDict(), "applied": McStore.applied,
      "initMessage": McStore.initMessage, "sdkConfigured": McStore.sdkConfigured,
      "importedAtBoot": McStore.importedAtBoot,
      "packageName": Bundle.main.bundleIdentifier ?? "",
      "platformVersion": "iOS " + UIDevice.current.systemVersion,
    ] as [String: Any])
  }

  @objc func saveSdk(_ j: String, resolver resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    McStore.saveSdk(j); resolve(true)
  }
  @objc func getItem(_ key: String, resolver resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    resolve(McStore.getItem(key))
  }
  @objc func setItem(_ key: String, value: String, resolver resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    McStore.setItem(key, value); resolve(true)
  }
  @objc func getLogs(_ resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) { resolve(json(McStore.logs.reversed() as [String])) }

  @objc func restartApp(_ resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    resolve(true)
    // iOS não permite reiniciar o app programaticamente: encerra e o usuário reabre (ou roda ./run.sh).
    DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { exit(0) }
  }
  @objc func resetAll(_ resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    McStore.resetAll(); resolve(true)
    DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { exit(0) }
  }

  @objc func requestNotificationPermission(_ resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
    UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
      DispatchQueue.main.async { UIApplication.shared.registerForRemoteNotifications() }
      resolve(granted ? "granted" : "denied")
    }
  }
  @objc func hasNotificationPermission(_ resolve: @escaping RCTPromiseResolveBlock, rejecter reject: @escaping RCTPromiseRejectBlock) {
    UNUserNotificationCenter.current().getNotificationSettings { resolve($0.authorizationStatus == .authorized) }
  }
}
