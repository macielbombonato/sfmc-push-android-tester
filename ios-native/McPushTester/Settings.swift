import Foundation

/// Persistência das configurações em UserDefaults (sobrevivem a reinícios do app e a novos `run.sh`).
/// O `run.sh` injeta os valores do `.env` na raiz via variável de ambiente MC_CONFIG_B64
/// (JSON em base64) a cada execução — nada é gravado no repositório.
final class Settings {
    static let shared = Settings()
    private let d = UserDefaults.standard

    private func str(_ k: String) -> String { d.string(forKey: k) ?? "" }

    var appId: String { get { str("appId") } set { d.set(newValue, forKey: "appId") } }
    var accessToken: String { get { str("accessToken") } set { d.set(newValue, forKey: "accessToken") } }
    var appEndpoint: String { get { str("appEndpoint") } set { d.set(newValue, forKey: "appEndpoint") } }
    var mid: String { get { str("mid") } set { d.set(newValue, forKey: "mid") } }

    var inboxEnabled: Bool { get { d.object(forKey: "inbox") as? Bool ?? true } set { d.set(newValue, forKey: "inbox") } }
    var analyticsEnabled: Bool { get { d.object(forKey: "analytics") as? Bool ?? true } set { d.set(newValue, forKey: "analytics") } }
    var locationEnabled: Bool { get { d.object(forKey: "location") as? Bool ?? false } set { d.set(newValue, forKey: "location") } }
    var delayRegistration: Bool { get { d.bool(forKey: "delayReg") } set { d.set(newValue, forKey: "delayReg") } }

    var contactKey: String { get { str("contactKey") } set { d.set(newValue, forKey: "contactKey") } }
    var firstName: String { get { str("firstName") } set { d.set(newValue, forKey: "firstName") } }
    var lastName: String { get { str("lastName") } set { d.set(newValue, forKey: "lastName") } }
    var email: String { get { str("email") } set { d.set(newValue, forKey: "email") } }
    var customAttributes: [String: String] {
        get { d.dictionary(forKey: "customAttrs") as? [String: String] ?? [:] }
        set { d.set(newValue, forKey: "customAttrs") }
    }

    var isConfigured: Bool {
        !appId.isEmpty && !accessToken.isEmpty && !appEndpoint.isEmpty && !mid.isEmpty
    }

    /// Importa (e mescla) a configuração enviada pelo run.sh. Campos ausentes/vazios são ignorados.
    @discardableResult
    func importFromLaunchEnvironment() -> Bool {
        guard let b64 = ProcessInfo.processInfo.environment["MC_CONFIG_B64"],
              let data = Data(base64Encoded: b64),
              let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return false }
        func s(_ dict: [String: Any], _ key: String) -> String? {
            guard let v = dict[key] as? String, !v.isEmpty else { return nil }
            return v
        }
        if let v = s(json, "appId") { appId = v }
        if let v = s(json, "accessToken") { accessToken = v }
        if let v = s(json, "serverUrl") { appEndpoint = v }
        if let v = s(json, "mid") { mid = v }
        if let p = json["profile"] as? [String: Any] {
            if let v = s(p, "contactKey") { contactKey = v }
            if let v = s(p, "FirstName") { firstName = v }
            if let v = s(p, "LastName") { lastName = v }
            if let v = s(p, "EmailAddress") { email = v }
        }
        return true
    }
}
