import Foundation
import UIKit
import UserNotifications
import React
import SFMCSDK
import MarketingCloudSDK

/// Módulo nativo `McBridge` (mesma API JS do Android): configuração persistida, estado, logs,
/// permissão de notificação e token APNs. Contato, tags, inbox e eventos usam o plugin oficial.
@objc(McBridge)
class McBridge: NSObject {
  @objc static func requiresMainQueueSetup() -> Bool { false }

  private func json(_ o: Any) -> String {
    guard let d = try? JSONSerialization.data(withJSONObject: o, options: [.sortedKeys]), let s = String(data: d, encoding: .utf8) else { return "{}" }
    return s
  }

  private var sdkVersion: String {
    for b in Bundle.allFrameworks + Bundle.allBundles where b.bundleURL.lastPathComponent.hasPrefix("MarketingCloudSDK") {
      if let v = b.infoDictionary?["CFBundleShortVersionString"] as? String { return v }
    }
    return "9.x"
  }

  @objc func getState(_ resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    resolve(json([
      "sdk": McStore.sdkDict(), "firebase": [String: String](), "applied": McStore.applied,
      "appliedFirebase": [String: String](), "initMessage": McStore.initMessage,
      "sdkConfigured": McStore.sdkConfigured, "firebaseReady": false,
      "lastRegistration": McStore.lastRegistration, "importedAtBoot": McStore.importedAtBoot,
      "packageName": Bundle.main.bundleIdentifier ?? "", "androidApi": 0, "sdkVersion": sdkVersion,
    ] as [String: Any]))
  }

  @objc func saveSdk(_ j: String, resolver resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    McStore.saveSdk(j); resolve(true)
  }
  @objc func saveFirebase(_ j: String, resolver resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) { resolve(true) }
  @objc func getItem(_ key: String, resolver resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    resolve(McStore.getItem(key))
  }
  @objc func setItem(_ key: String, value: String, resolver resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    McStore.setItem(key, value); resolve(true)
  }
  @objc func getLogs(_ resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) { resolve(json(McStore.logs.reversed() as [String])) }
  @objc func parseGoogleServices(_ text: String, resolver resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) { resolve(nil) }

  @objc func restartApp(_ resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    resolve(true)
    // iOS não permite reiniciar o app programaticamente: encerra e o usuário reabre (ou roda ./run.sh).
    DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { exit(0) }
  }
  @objc func resetAll(_ resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    McStore.resetAll(); resolve(true)
    DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) { exit(0) }
  }

  @objc func getFcmToken(_ resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    resolve(McStore.apnsToken.map { $0.map { String(format: "%02x", $0) }.joined() } ?? "")
  }
  @objc func syncRegistration(_ resolve: RCTPromiseResolveBlock, rejecter reject: RCTPromiseRejectBlock) {
    if let t = McStore.apnsToken { SFMCSdk.requestPushSdk { $0.setDeviceToken(t) } }
    resolve(McStore.apnsToken == nil ? "sem token APNs ainda" : "token reenviado")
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
