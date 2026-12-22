import Foundation

/// Persistência (UserDefaults) e estado compartilhado entre o AppDelegate e o módulo nativo `McBridge`.
/// Equivalente iOS de McSettings.kt / McState.kt do Android.
enum McStore {
  static let d = UserDefaults.standard

  // Estado em memória
  static var initMessage = "Aguardando inicialização…"
  static var sdkConfigured = false
  /// true entre SFMCSdk.initializeSdk() e o retorno do callback (a UI aguarda isso em getState)
  static var initPending = false
  static var lastRegistration = ""
  static var importedAtBoot = false
  static var applied: [String: Any] = [:]
  static var apnsToken: Data?
  static var logs: [String] = []

  static func log(_ text: String) {
    let f = DateFormatter(); f.dateFormat = "HH:mm:ss"
    logs.append("\(f.string(from: Date()))  \(text)")
    if logs.count > 200 { logs.removeFirst() }
    NSLog("[MCPushTesterRNU] %@", text)
  }

  static func getItem(_ key: String) -> String? { d.string(forKey: "kv.\(key)") }
  static func setItem(_ key: String, _ value: String) { d.set(value, forKey: "kv.\(key)") }

  static func sdkDict() -> [String: Any] {
    guard let s = getItem("sdk"), let o = try? JSONSerialization.jsonObject(with: Data(s.utf8)) as? [String: Any] else { return [:] }
    return o
  }
  static func saveSdk(_ json: String) { setItem("sdk", json) }

  /// Importa (mescla) a configuração enviada pelo run.sh (variável MC_CONFIG_B64). Campos vazios são ignorados.
  static func importFromLaunchEnvironment() {
    guard let b64 = ProcessInfo.processInfo.environment["MC_CONFIG_B64"],
          let data = Data(base64Encoded: b64),
          let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return }
    func s(_ dict: [String: Any], _ k: String) -> String? {
      guard let v = dict[k] as? String, !v.isEmpty else { return nil }
      return v
    }
    var sdk = sdkDict()
    for (src, dst) in [("appId", "appId"), ("accessToken", "accessToken"), ("mid", "mid"), ("serverUrl", "serverUrl")] {
      if let v = s(json, src) { sdk[dst] = v }
    }
    if let d = try? JSONSerialization.data(withJSONObject: sdk), let str = String(data: d, encoding: .utf8) { saveSdk(str) }

    if let p = json["profile"] as? [String: Any] {
      var profile: [String: Any] = [:]
      if let raw = getItem("profile"), let o = try? JSONSerialization.jsonObject(with: Data(raw.utf8)) as? [String: Any] { profile = o }
      if let v = s(p, "contactKey") { profile["contactKey"] = v }
      var standard = (profile["standard"] as? [[String: String]]) ?? []
      for (src, name) in [("FirstName", "FirstName"), ("LastName", "LastName"), ("EmailAddress", "EmailAddress")] {
        guard let v = s(p, src) else { continue }
        if let i = standard.firstIndex(where: { $0["key"] == name }) { standard[i]["value"] = v }
        else { standard.append(["key": name, "value": v]) }
      }
      profile["standard"] = standard
      if let d = try? JSONSerialization.data(withJSONObject: profile), let str = String(data: d, encoding: .utf8) { setItem("profile", str) }
    }
    importedAtBoot = true
  }

  static func resetAll() {
    for k in d.dictionaryRepresentation().keys where k.hasPrefix("kv.") { d.removeObject(forKey: k) }
  }
}
