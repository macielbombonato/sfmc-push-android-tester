import Foundation
import SwiftUI
import SFMCSDK
import MarketingCloudSDK
import PushFeatureSDK
import InAppMessagingFeatureSDK
import InboxFeatureSDK

/// Estado observável usado pela interface: status dos módulos, token, deviceId, logs e Inbox.
final class SdkModel: ObservableObject {
    static let shared = SdkModel()

    @Published var moduleStatus: [String: String] = [:]
    @Published var initMessage = "Aguardando inicialização…"
    @Published var pushToken = ""
    @Published var pushError = ""
    @Published var authorization = "desconhecida"
    @Published var deviceId = ""
    @Published var contactKeyActive = ""
    @Published var tags: [String] = []
    @Published var lastRegistration = ""
    @Published var logs: [String] = []
    @Published var inbox: [InboxItem] = []
    @Published var sdkState = ""

    struct InboxItem: Identifiable {
        let id: String
        let subject: String
        let body: String
        let date: Date?
        let read: Bool
    }

    func log(_ text: String) {
        let f = DateFormatter(); f.dateFormat = "HH:mm:ss"
        let line = "\(f.string(from: Date()))  \(text)"
        print("[MCPushTester] \(text)")
        DispatchQueue.main.async { self.logs.insert(line, at: 0); if self.logs.count > 200 { self.logs.removeLast() } }
    }

    // MARK: - Leitura de estado

    func refreshState() {
        sdkState = SFMCSdk.state()
        MarketingCloudSdk.requestSdk { mp in
            let id = mp?.deviceIdentifier() ?? ""
            let key = mp?.contactKey() ?? ""
            let tags = (mp?.tags() ?? []).compactMap { $0 as? String }.sorted()
            DispatchQueue.main.async { self.deviceId = id; self.contactKeyActive = key; self.tags = tags }
        }
        UNUserNotificationCenter.current().getNotificationSettings { s in
            let text: String
            switch s.authorizationStatus {
            case .authorized: text = "autorizada"
            case .denied: text = "negada"
            case .notDetermined: text = "não solicitada"
            case .provisional: text = "provisória"
            case .ephemeral: text = "efêmera"
            @unknown default: text = "desconhecida"
            }
            DispatchQueue.main.async { self.authorization = text }
        }
    }

    // MARK: - Cliente (contact key, atributos, tags)

    func saveProfile() {
        let s = Settings.shared
        var attrs: [String: String] = s.customAttributes
        if !s.firstName.isEmpty { attrs["FirstName"] = s.firstName }
        if !s.lastName.isEmpty { attrs["LastName"] = s.lastName }
        if !s.email.isEmpty { attrs["EmailAddress"] = s.email }
        let key = s.contactKey
        SFMCSdk.identity.edit { model in
            if !key.isEmpty { model.profileId = key }
            if !attrs.isEmpty { model.addAttributes(attributes: attrs) }
            return model
        }
        SFMCSdk.flush()
        log("Perfil enviado: contactKey=\(key.isEmpty ? "(vazio)" : "definido"), \(attrs.count) atributo(s)")
        DispatchQueue.main.asyncAfter(deadline: .now() + 1) { self.refreshState() }
    }

    func addTag(_ tag: String) {
        MarketingCloudSdk.requestSdk { mp in
            let ok = mp?.addTag(tag) ?? false
            self.log("addTag(\(tag)) -> \(ok)")
            self.refreshState()
        }
    }

    func removeTag(_ tag: String) {
        MarketingCloudSdk.requestSdk { mp in
            let ok = mp?.removeTag(tag) ?? false
            self.log("removeTag(\(tag)) -> \(ok)")
            self.refreshState()
        }
    }

    // MARK: - Inbox

    func loadInbox(refresh: Bool) {
        InboxFeature.requestSdk { inboxSdk in
            guard let inboxSdk else { self.log("Inbox indisponível (módulo não inicializado)"); return }
            let read = {
                let items = inboxSdk.getAllMessages().map { m in
                    InboxItem(id: m.messageId, subject: m.subject?.text ?? "(sem título)",
                              body: m.message?.text ?? "", date: m.sendDate, read: m.read)
                }.sorted { ($0.date ?? .distantPast) > ($1.date ?? .distantPast) }
                DispatchQueue.main.async { self.inbox = items }
            }
            if refresh {
                inboxSdk.refreshMessages { ok, _ in self.log("Inbox atualizado: \(ok)"); read() }
            } else { read() }
        }
    }

    func markRead(_ id: String) {
        InboxFeature.requestSdk { inboxSdk in
            if let m = inboxSdk?.getAllMessages().first(where: { $0.messageId == id }) {
                _ = inboxSdk?.markMessageRead(message: m)
                self.loadInbox(refresh: false)
            }
        }
    }

    func delete(_ id: String) {
        InboxFeature.requestSdk { inboxSdk in
            _ = inboxSdk?.markMessageDeleted(id: id)
            self.loadInbox(refresh: false)
        }
    }

    // MARK: - Eventos

    func trackEvent(name: String, immediate: Bool) {
        guard let event = CustomEvent(name: name, attributes: [:]) else { log("Nome de evento inválido"); return }
        if immediate { SFMCSdk.sendImmediate(event: event) } else { SFMCSdk.track(event: event) }
        log("Evento '\(name)' \(immediate ? "enviado (imediato)" : "registrado")")
    }
}
