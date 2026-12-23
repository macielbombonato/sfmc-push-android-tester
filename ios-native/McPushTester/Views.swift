import SwiftUI

// Identidade visual Salesforce: azul da marca (#0176D3) e azul-marinho (#032D60), como no Lightning Design System.
extension Color {
    static let sfBlue = Color(red: 1/255, green: 118/255, blue: 211/255)
    static let sfNavy = Color(red: 3/255, green: 45/255, blue: 96/255)
}

struct BrandHeader: View {
    var body: some View {
        HStack(spacing: 10) {
            Image("BrandCloud").resizable().scaledToFit().frame(width: 40)
            VStack(alignment: .leading, spacing: 0) {
                Text("Marketing Cloud").font(.headline).foregroundColor(.white)
                Text("Push Tester · iOS nativo").font(.caption).foregroundColor(.white.opacity(0.8))
            }
            Spacer()
        }
        .padding(.horizontal, 16).padding(.vertical, 8)
        .background(Color.sfNavy.ignoresSafeArea(edges: .top))
    }
}

struct RootView: View {
    var body: some View {
        VStack(spacing: 0) {
            BrandHeader()
            tabs
        }
    }

    private var tabs: some View {
        TabView {
            StatusView().tabItem { Label("Estado", systemImage: "info.circle") }
            SdkConfigView().tabItem { Label("SDK", systemImage: "gearshape") }
            ProfileView().tabItem { Label("Cliente", systemImage: "person") }
            InboxView().tabItem { Label("Inbox", systemImage: "tray") }
            ToolsView().tabItem { Label("Recursos", systemImage: "wrench.and.screwdriver") }
        }.accentColor(.sfBlue)
    }
}

private func masked(_ s: String) -> String {
    s.isEmpty ? "—" : (s.count <= 6 ? "••••" : String(s.prefix(4)) + "••••" + String(s.suffix(2)))
}

private func row(_ title: String, _ value: String) -> some View {
    VStack(alignment: .leading, spacing: 2) {
        Text(title).font(.caption).foregroundColor(.secondary)
        Text(value.isEmpty ? "—" : value).font(.callout).textSelection(.enabled)
    }
}

// MARK: Estado
struct StatusView: View {
    @EnvironmentObject var m: SdkModel
    var body: some View {
        NavigationView {
            List {
                Section("SDK") {
                    row("Inicialização", m.initMessage)
                    ForEach(m.moduleStatus.sorted(by: { $0.key < $1.key }), id: \.key) { row("Módulo \($0.key)", $0.value) }
                }
                Section("Dispositivo") {
                    row("Device ID (MC)", m.deviceId)
                    row("Token APNs", m.pushToken)
                    if !m.pushError.isEmpty { row("Erro APNs", m.pushError) }
                    row("Permissão de notificação", m.authorization)
                    row("Último registro", m.lastRegistration)
                }
                Section("Configuração ativa") {
                    row("App ID", Settings.shared.appId)
                    row("Access Token", masked(Settings.shared.accessToken))
                    row("App Endpoint", Settings.shared.appEndpoint)
                    row("MID", Settings.shared.mid)
                    row("Contact Key ativo", m.contactKeyActive)
                    row("Tags", m.tags.joined(separator: ", "))
                }
                Section("Estado bruto do SDK") {
                    Text(m.sdkState.isEmpty ? "—" : m.sdkState).font(.system(size: 10, design: .monospaced)).textSelection(.enabled)
                }
            }
            .navigationTitle("Estado")
            .toolbar { Button("Atualizar") { m.refreshState() } }
            .onAppear { m.refreshState() }
        }.navigationViewStyle(.stack)
    }
}

// MARK: SDK
struct SdkConfigView: View {
    @State private var appId = Settings.shared.appId
    @State private var token = Settings.shared.accessToken
    @State private var endpoint = Settings.shared.appEndpoint
    @State private var mid = Settings.shared.mid
    @State private var inbox = Settings.shared.inboxEnabled
    @State private var analytics = Settings.shared.analyticsEnabled
    @State private var location = Settings.shared.locationEnabled
    @State private var delay = Settings.shared.delayRegistration
    @State private var saved = false

    var body: some View {
        NavigationView {
            Form {
                Section("Credenciais (Marketing Cloud Engagement)") {
                    TextField("App ID (UUID)", text: $appId).autocapitalization(.none).disableAutocorrection(true)
                    SecureField("Access Token (24 caracteres)", text: $token)
                    TextField("App Endpoint (https://…)", text: $endpoint).autocapitalization(.none).disableAutocorrection(true).keyboardType(.URL)
                    TextField("MID", text: $mid).keyboardType(.numbersAndPunctuation)
                }
                Section("Recursos") {
                    Toggle("Inbox", isOn: $inbox)
                    Toggle("Analytics", isOn: $analytics)
                    Toggle("Localização", isOn: $location)
                    Toggle("Atrasar registro até definir Contact Key", isOn: $delay)
                }
                Section {
                    Button("Salvar") {
                        let s = Settings.shared
                        s.appId = appId.trimmingCharacters(in: .whitespaces)
                        s.accessToken = token.trimmingCharacters(in: .whitespaces)
                        s.appEndpoint = endpoint.trimmingCharacters(in: .whitespaces)
                        s.mid = mid.trimmingCharacters(in: .whitespaces)
                        s.inboxEnabled = inbox; s.analyticsEnabled = analytics
                        s.locationEnabled = location; s.delayRegistration = delay
                        saved = true
                    }
                    if saved { Text("Salvo. Feche e abra o app (ou rode ./run.sh) para o SDK usar os novos valores.").font(.footnote).foregroundColor(.secondary) }
                }
            }.navigationTitle("Configuração do SDK")
        }.navigationViewStyle(.stack)
    }
}

// MARK: Cliente
struct ProfileView: View {
    @EnvironmentObject var m: SdkModel
    @State private var key = Settings.shared.contactKey
    @State private var first = Settings.shared.firstName
    @State private var last = Settings.shared.lastName
    @State private var email = Settings.shared.email
    @State private var attrKey = ""
    @State private var attrValue = ""
    @State private var attrs = Settings.shared.customAttributes
    @State private var tag = ""

    var body: some View {
        NavigationView {
            Form {
                Section("Identidade") {
                    TextField("Contact Key (SUBSCRIBER_KEY)", text: $key).autocapitalization(.none).disableAutocorrection(true)
                    TextField("FirstName", text: $first)
                    TextField("LastName", text: $last)
                    TextField("EmailAddress", text: $email).autocapitalization(.none).keyboardType(.emailAddress)
                }
                Section("Atributos customizados") {
                    ForEach(attrs.sorted(by: { $0.key < $1.key }), id: \.key) { Text("\($0.key) = \($0.value)") }
                        .onDelete { idx in let ks = attrs.keys.sorted(); idx.forEach { attrs.removeValue(forKey: ks[$0]) } }
                    HStack {
                        TextField("chave", text: $attrKey).autocapitalization(.none)
                        TextField("valor", text: $attrValue).autocapitalization(.none)
                        Button("+") { if !attrKey.isEmpty { attrs[attrKey] = attrValue; attrKey = ""; attrValue = "" } }
                    }
                }
                Section("Tags") {
                    ForEach(m.tags, id: \.self) { t in
                        HStack { Text(t); Spacer(); Button("remover") { m.removeTag(t) }.font(.footnote) }
                    }
                    HStack {
                        TextField("nova tag", text: $tag).autocapitalization(.none)
                        Button("Adicionar") { if !tag.isEmpty { m.addTag(tag); tag = "" } }
                    }
                }
                Section {
                    Button("Enviar registro ao Marketing Cloud") {
                        let s = Settings.shared
                        s.contactKey = key; s.firstName = first; s.lastName = last; s.email = email
                        s.customAttributes = attrs
                        m.saveProfile()
                    }
                }
            }.navigationTitle("Cliente")
        }.navigationViewStyle(.stack)
    }
}

// MARK: Inbox
struct InboxView: View {
    @EnvironmentObject var m: SdkModel
    var body: some View {
        NavigationView {
            List {
                if m.inbox.isEmpty { Text("Nenhuma mensagem. Puxe para atualizar.").foregroundColor(.secondary) }
                ForEach(m.inbox) { i in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(i.subject).font(.headline).foregroundColor(i.read ? .secondary : .primary)
                        Text(i.body).font(.subheadline)
                        if let d = i.date { Text(d.formatted()).font(.caption).foregroundColor(.secondary) }
                    }
                    .swipeActions { Button("Apagar", role: .destructive) { m.delete(i.id) } }
                    .onTapGesture { m.markRead(i.id) }
                }
            }
            .refreshable { m.loadInbox(refresh: true) }
            .navigationTitle("Inbox (\(m.inbox.count))")
            .onAppear { m.loadInbox(refresh: true) }
        }.navigationViewStyle(.stack)
    }
}

// MARK: Recursos
struct ToolsView: View {
    @EnvironmentObject var m: SdkModel
    @State private var eventName = "teste"
    var body: some View {
        NavigationView {
            List {
                Section("Notificações") {
                    Button("Solicitar permissão e registrar no APNs") {
                        (UIApplication.shared.delegate as? AppDelegate)?.requestPushAuthorization()
                    }
                }
                Section("Eventos") {
                    TextField("Nome do evento", text: $eventName).autocapitalization(.none)
                    Button("Registrar evento") { m.trackEvent(name: eventName, immediate: false) }
                    Button("Enviar evento imediatamente") { m.trackEvent(name: eventName, immediate: true) }
                }
                Section("Logs") {
                    ForEach(Array(m.logs.enumerated()), id: \.offset) { Text($0.element).font(.system(size: 11, design: .monospaced)) }
                }
            }.navigationTitle("Recursos")
        }.navigationViewStyle(.stack)
    }
}
