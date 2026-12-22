# Manual de integração — Marketing Cloud Engagement (MobilePush) em **Android nativo**

Guia para equipes de desenvolvimento de clientes. Baseado no app de referência deste repositório (`android-native/`, Kotlin + Jetpack Compose, MobilePush SDK **11.1.0**). Todos os valores abaixo são **placeholders**: nunca versione tokens, `google-services.json` ou chaves de serviço.

> Documentação oficial: <https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html> (conferir sempre a versão mais recente do SDK).

## Sumário
1. [Visão geral e pré-requisitos](#1-visão-geral-e-pré-requisitos)
2. [Configurar o Firebase (FCM)](#2-configurar-o-firebase-fcm)
3. [Configurar o app no Marketing Cloud](#3-configurar-o-app-no-marketing-cloud)
4. [Adicionar o SDK ao projeto](#4-adicionar-o-sdk-ao-projeto)
5. [Inicializar o SDK](#5-inicializar-o-sdk)
6. [Receber push (FCM → SDK)](#6-receber-push-fcm--sdk)
7. [Identificar o cliente (contact key, atributos, tags)](#7-identificar-o-cliente-contact-key-atributos-tags)
8. [Inbox](#8-inbox)
9. [In-app messages](#9-in-app-messages)
10. [Personalizar notificações e tratar o toque](#10-personalizar-notificações-e-tratar-o-toque)
11. [Múltiplas fontes de push (Firebase próprio + Marketing Cloud)](#11-múltiplas-fontes-de-push-firebase-próprio--marketing-cloud)
12. [Testes e diagnóstico](#12-testes-e-diagnóstico)
13. [Problemas comuns](#13-problemas-comuns)
14. [Segurança](#14-segurança)
15. [Usando o app de referência](#15-usando-o-app-de-referência)

---

## 1. Visão geral e pré-requisitos

> 📖 **Documentação oficial:** [Integrate the MobilePush Android SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html)

```mermaid
flowchart LR
  MC[Marketing Cloud<br/>Journey/MobilePush] -->|FCM v1| FCM[Firebase Cloud Messaging]
  FCM --> App[Seu app Android]
  App -->|SDK: registro, token, contactKey,<br/>analytics, inbox| MC
```

- O Marketing Cloud **não fala direto com o aparelho**: ele envia ao FCM, e o FCM entrega ao app. O SDK registra o aparelho (token FCM + contact key + atributos/tags) no Marketing Cloud.
- Pré-requisitos: conta Marketing Cloud Engagement com **MobilePush** provisionado; projeto Firebase (gratuito); Android Studio; `minSdk` conforme a versão do SDK (o app de referência usa API 24+; confirme na doc da versão); dispositivo/emulador **com Google Play Services** (para receber push real use um AVD com "Google Play").

## 2. Configurar o Firebase (FCM)

1. Console Firebase → **Adicionar projeto** (ou use um existente).
2. **Adicionar app → Android** com o `applicationId` do app. Baixe o `google-services.json`.
3. **Project settings → Cloud Messaging**: confirme que a **Firebase Cloud Messaging API (V1)** está habilitada (a API legada com *Server Key* foi descontinuada).
4. **Project settings → Service accounts → Generate new private key**: baixa um JSON de conta de serviço. **Ele será entregue ao Marketing Cloud (passo 3) e jamais ao app nem ao git.**
5. Anote o **Sender ID** (Project number) e o **Project ID**.

## 3. Configurar o app no Marketing Cloud

1. **Setup → Apps → Mobile Push → New** (ou *Mobile Push → Administration/Apps* conforme a interface).
2. Escolha **Android**, informe nome e **cole/envie o JSON da conta de serviço do FCM** (FCM v1) e o Project ID/Sender ID quando solicitado.
3. Salve e abra o app criado; anote:

| Dado | Onde achar | Uso no app |
|---|---|---|
| **App ID** (UUID) | detalhe do app MobilePush | `setApplicationId` |
| **Access Token** (24 caracteres) | detalhe do app | `setAccessToken` |
| **Server URL** (`https://<subdomínio>.device.marketingcloudapis.com/`) | detalhe do app | `setMarketingCloudServerUrl` |
| **MID** (ID da unidade de negócio) | Setup → Business Units / Account ID | `setMid` |

4. Em **Setup → Apps → Mobile Push → (seu app) → Features/Configuration**, habilite o que for usar: **Inbox**, **In-App Messages**, Location/Proximity (opcional).
5. Para enviar para o aparelho, é preciso um **contato** (Contact Builder) cuja **contact key** (Subscriber Key) seja a mesma enviada pelo app (seção 7).

> Erros clássicos: App ID que não é UUID ou Access Token com ≠ 24 caracteres fazem `MarketingCloudConfig.build()` lançar exceção; use o App ID/Token do **mesmo** app MobilePush e o MID correto.

## 4. Adicionar o SDK ao projeto

> 📖 **Documentação oficial:** [Integrate the MobilePush Android SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html)

`settings.gradle.kts`:
```kotlin
dependencyResolutionManagement {
    repositories {
        google(); mavenCentral()
        maven("https://salesforce-marketingcloud.github.io/MarketingCloudSDK-Android/repository")
    }
}
```
`app/build.gradle.kts`:
```kotlin
dependencies {
    implementation("com.salesforce.marketingcloud:marketingcloudsdk:11.1.0") // versão atual: confira na doc
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
}
plugins { id("com.google.gms.google-services") } // opção A (recomendada): usa o google-services.json
```
- **Opção A (padrão do mercado):** plugin `com.google.gms.google-services` + `google-services.json` em `app/`. O Firebase inicializa sozinho.
- **Opção B (usada no app de referência, para testes):** sem plugin; o Firebase é iniciado em código com `FirebaseOptions` (veja a seção 5). Útil quando os dados mudam em runtime.

`AndroidManifest.xml`:
```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />   <!-- Android 13+ -->
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
<!-- Somente se usar geofence/proximity: ACCESS_FINE_LOCATION, ACCESS_BACKGROUND_LOCATION, BLUETOOTH_SCAN/CONNECT -->
```
A permissão `POST_NOTIFICATIONS` precisa ser **pedida em runtime** no Android 13+ (`ActivityResultContracts.RequestPermission`). Sem ela, o push chega mas **não aparece**.

## 5. Inicializar o SDK

> 📖 **Documentação oficial:** [Integrate the MobilePush Android SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html) · [Javadoc do SDK Android](https://salesforce-marketingcloud.github.io/MarketingCloudSDK-Android/)

Regra de ouro: configure em **`Application.onCreate`** (não em Activity). O SDK precisa estar pronto quando o app é acordado em segundo plano por um push.

```kotlin
class MyApplication : Application() {
  override fun onCreate() {
    super.onCreate()

    // Opção B: Firebase em código (com a opção A, remova este bloco)
    if (FirebaseApp.getApps(this).isEmpty()) {
      FirebaseApp.initializeApp(this, FirebaseOptions.Builder()
        .setProjectId("<project_id>").setApplicationId("<mobilesdk_app_id>")
        .setApiKey("<api_key>").setGcmSenderId("<project_number>").build())
    }

    SFMCSdk.setLogging(LogLevel.DEBUG, LogListener.AndroidLogger())   // só em debug
    MarketingCloudSdk.setLogLevel(MCLogListener.VERBOSE)

    SFMCSdk.configure(this, SFMCSdkModuleConfig.build {
      engagementModuleConfig = MarketingCloudConfig.builder().apply {
        setApplicationId("<APP_ID_UUID>")
        setAccessToken("<ACCESS_TOKEN_24_CHARS>")
        setMid("<MID>")
        setMarketingCloudServerUrl("https://<subdominio>.device.marketingcloudapis.com/")
        setInboxEnabled(true)                  // Inbox (seção 8)
        setAnalyticsEnabled(true)
        setPiAnalyticsEnabled(false)
        // setDelayRegistrationUntilContactKeyIsSet(true) // só registra depois de definir a contact key
        // setMarkMessageReadOnInboxNotificationOpen(true)
      }.build(this@MyApplication)

      pushFeatureModuleConfig = PushFeatureConfig.builder().apply {
        setNotificationCustomizationOptions(
          NotificationCustomizationOptions.create(R.drawable.ic_notification, urlHandler, null))
      }.build()
    }) { status ->
      if (status.status == InitializationStatus.SUCCESS) onSdkReady() else Log.e("SFMC", "Falha na init")
    }
  }
}
```
Envolva a construção da config em `runCatching` se os valores vierem de fora do código: valores inválidos lançam exceção e derrubariam o app.

`onSdkReady()` — repasse o token FCM já existente (o `onNewToken` **não** dispara em reinícios):
```kotlin
FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
  PushFeature.requestSdk { it.getPushMessageManager().setPushToken(token) }
}
```
Ícone de notificação: um drawable monocromático (silhueta branca) em `res/drawable`.

## 6. Receber push (FCM → SDK)

> 📖 **Documentação oficial:** [Push Notifications for Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_android.html)

Crie um serviço que recebe do FCM e entrega ao SDK **somente** as mensagens do Marketing Cloud:

```kotlin
class AppFirebaseMessagingService : FirebaseMessagingService() {
  override fun onMessageReceived(message: RemoteMessage) {
    if (PushMessageManager.isMarketingCloudPush(message)) {
      PushFeature.requestSdk { it.getPushMessageManager().handleMessage(message) }
    }
    // else: mensagem de outra origem (seção 11)
  }
  override fun onNewToken(token: String) {
    PushFeature.requestSdk { it.getPushMessageManager().setPushToken(token) }
  }
}
```
```xml
<service android:name=".AppFirebaseMessagingService" android:exported="false">
  <intent-filter><action android:name="com.google.firebase.MESSAGING_EVENT" /></intent-filter>
</service>
```
Checklist para o push funcionar: Firebase configurado e FCM v1 habilitado → conta de serviço entregue ao MC → app MC com App ID/Token/URL/MID corretos → SDK inicializado → **permissão de notificação concedida** → token FCM entregue ao SDK → **registro** confirmado (aparece o `deviceId`) → contato com a mesma contact key → mensagem enviada ao contato/lista certo.

## 7. Identificar o cliente (contact key, atributos, tags)

> 📖 **Documentação oficial:** [Set Contact Attributes and Tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) · [Delay Registrations Until Contact Key is Set on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_contact_dissociation_delay_android.html)

Sem contact key o aparelho fica "anônimo" e a segmentação/jornada não encontra o contato. Defina após o login do usuário:

```kotlin
SFMCSdk.requestSdk { sdk ->
  sdk.identity.edit {
    profileId = "<SUBSCRIBER_KEY>"                       // contact key
    attributes["FirstName"] = "<nome>"
    attributes["LastName"] = "<sobrenome>"
    attributes["EmailAddress"] = "<email>"               // attributes.clear("chave") remove
  }
  // Tags (MobilePush):
  MarketingCloudSdk.getInstance()?.registrationManager?.edit()?.apply { addTag("<tag>") /* removeTag */ }?.commit()
}
```
- A **contact key deve existir/coincidir** no Contact Builder (Subscriber Key). Atributos devem existir como atributos de perfil do contato no MC para serem usados na personalização.
- Use `setDelayRegistrationUntilContactKeyIsSet(true)` se não quiser registrar aparelhos anônimos.
- Ao fazer logout, defina outro profile ID/limpe o perfil conforme a regra de negócio, para não misturar usuários no mesmo aparelho.
- O registro é enviado automaticamente pelo SDK em mudanças; no app de referência o botão **Enviar registro** força isso e mostra o `deviceId`.

## 8. Inbox

> 📖 **Documentação oficial:** [Inbox Messages](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages.html) · [Implement Inbox Messaging on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_android.html) · [Alert + Inbox Messages (Android)](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_android_alert_messages.html)

O Inbox é uma lista persistente de mensagens dentro do app.

1. **No app:** `setInboxEnabled(true)` na config (seção 5).
2. **No Marketing Cloud:** habilite Inbox no app MobilePush e, ao criar a mensagem (MobilePush message ou atividade de jornada), selecione o tipo que **inclui Inbox** ("Push + Inbox" / "Inbox message") e defina o texto e o período de validade da mensagem.
3. **Ler mensagens:**
```kotlin
MarketingCloudSdk.requestSdk { sdk ->
  val inbox = sdk.inboxMessageManager
  inbox.messages            // todas; também readMessages, unreadMessages, deletedMessages
  inbox.setMessageRead(msg) // marcar como lida
  inbox.deleteMessage(msg)  // excluir
  inbox.refreshInbox { success -> }          // busca no servidor (limite ~1x/min)
  inbox.registerInboxResponseListener(listener) // atualização em tempo real
}
```
4. Com `setMarkMessageReadOnInboxNotificationOpen(true)` a mensagem vira lida ao tocar na notificação.

Se a lista vier vazia: confira se o Inbox está habilitado no app MC e no SDK, se a mensagem foi enviada como tipo Inbox, se a contact key está definida e se não expirou.

## 9. In-app messages

> 📖 **Documentação oficial:** [Implement In-App Messaging on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_in-app_messages_android.html)

Mensagens que aparecem dentro do app (banner, modal, tela cheia).

- Criar em **Mobile Push → In-App Messages** (ou jornada) e associar ao app/contato; o SDK baixa as mensagens com o registro/sincronização e as exibe quando o app está **em primeiro plano**.
- Controle opcional de exibição:
```kotlin
InAppMessagingFeature.requestSdk { it.getInAppMessageManager().setInAppMessageListener(object : InAppMessageManager.EventListener {
  override fun shouldShowMessage(m: InAppMessage) = true   // false para suprimir/adiar
  override fun didShowMessage(m: InAppMessage) {}
  override fun didCloseMessage(m: InAppMessage, a: InAppMessageCloseAction) {}
}) }
```
- A exibição respeita prioridade, regras de frequência e janelas definidas na mensagem. A primeira sincronização pode levar alguns minutos; abra o app depois do envio.

## 10. Personalizar notificações e tratar o toque

> 📖 **Documentação oficial:** [Push Notifications for Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_android.html)

`NotificationCustomizationOptions.create(iconRes, launchIntentProvider, channelIdProvider)`: o segundo parâmetro devolve o `PendingIntent` aberto ao tocar (use `message.url` para deep link; sem URL, abra a launcher activity). Passe `null` no terceiro para usar o canal padrão do SDK (ou informe seu `channelId` para controlar importância/som). Use `PendingIntent.FLAG_IMMUTABLE` no Android 12+.

## 11. Múltiplas fontes de push (Firebase próprio + Marketing Cloud)

> 📖 **Documentação oficial:** [Troubleshoot Multiple Push SDKs on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android_multiple_push_sdks.html)

Cenário: o app já recebe push de um backend próprio/Firebase (FCM direto, Firebase Console, Cloud Functions) e agora precisa **também** receber do Marketing Cloud.

> A documentação oficial avisa: integrar vários SDKs de push no mesmo app é possível, mas a Salesforce **não garante resultados confiáveis**, e o outro provedor também precisa permitir múltiplos provedores.

### Por que há conflito
- O Android entrega as mensagens do FCM a **um único** `FirebaseMessagingService` por app (o de maior prioridade no manifesto). Dois serviços com a mesma `intent-filter` **não** recebem cópias: só um é chamado.
- O SDK do Marketing Cloud inclui um serviço padrão (`MCFirebaseMessagingService`, prioridade `-1`). Seu serviço, com prioridade padrão `0`, **vence** e passa a receber tudo — então ele **tem de repassar** as mensagens do MC ao SDK, ou o MC para de funcionar.
- Existe **um token FCM por app/projeto Firebase**. Em geral as duas fontes compartilham o mesmo token (mesmo projeto); o token é entregue ao SDK e ao seu backend.

### Solução: um serviço único que roteia
```kotlin
class AppFirebaseMessagingService : FirebaseMessagingService() {

  override fun onMessageReceived(message: RemoteMessage) {
    when {
      PushMessageManager.isMarketingCloudPush(message) ->
        PushFeature.requestSdk { it.getPushMessageManager().handleMessage(message) }
      else -> handleOwnPush(message)          // seu fluxo atual (data/notification do seu backend)
    }
  }

  override fun onNewToken(token: String) {
    PushFeature.requestSdk { it.getPushMessageManager().setPushToken(token) } // Marketing Cloud
    MyBackend.registerToken(token)                                            // seu backend
  }
}
```
`isMarketingCloudPush` identifica o payload do MC (chaves `_sid`, `_c`…). Não dependa de nomes de campos próprios para decidir; o payload do seu backend continua intacto.

### Checklist de convivência
1. **Um só serviço** `MESSAGING_EVENT` no seu manifesto (remova duplicatas de libs de terceiros, ou faça-o herdar delas: veja o item 6).
2. **Não defina o `SenderId`** na config do SDK (`setSenderId`) quando houver outro SDK de push — orientação oficial: com `SenderId`, o SDK busca o token no Firebase sozinho e pode registrar um token inconsistente com o Engagement. Entregue o token com `setPushToken` na inicialização e no `onNewToken` (sem isso o MC não consegue enviar). **Projetos Firebase diferentes** (push próprio no projeto A, MC no B): obtenha o token do `FirebaseApp` que o MC usa e entregue-o ao SDK; arranjo menos comum, exige teste em aparelho real.
3. **Notificações exibidas por quem?** Mensagens do MC são exibidas pelo SDK (`handleMessage`). Mensagens "notification" do seu backend, quando o app está em segundo plano, são exibidas pelo próprio sistema sem passar por `onMessageReceived`; use **data messages** se precisa interceptá-las.
4. **Canais de notificação:** use canais distintos (ex.: `app_proprio` e o canal do SDK ou o seu via `channelIdProvider`) para o usuário controlar cada fonte.
5. **IDs de notificação:** o SDK gera ids próprios; use faixa/ids diferentes nas suas para uma não substituir a outra.
6. **Se usar outra lib que traga seu `FirebaseMessagingService`** (OneSignal, Airship, RN Firebase etc.): escolha um serviço dono, faça-o herdar da lib (ou chame a lib dentro dele) e roteie o MC como acima; marque os demais com `tools:node="remove"` no manifesto.
7. **Toque na notificação:** distinga a origem no `Intent` extras (o MC usa o `urlHandler`/`PendingIntent` que você configura); roteie deep links de cada fonte para a mesma tela de roteamento.
8. **Analytics/opt-out:** `disablePush()/enablePush()` do SDK afeta apenas o MC; trate o consentimento da sua fonte separadamente.

### Testando as duas fontes
- Envie um push pelo Firebase Console (ou seu backend) e confirme o fluxo próprio no log.
- Envie um push do Marketing Cloud e confirme `marketingCloud=true` no log e a notificação do SDK.
- Reinstale/limpe dados e repita para garantir que ambos registram o token novo.

## 12. Testes e diagnóstico

> 📖 **Documentação oficial:** [Troubleshoot Issues on Android Apps](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android.html)
- `adb logcat | grep -iE "SFMC|MCTester|MarketingCloud"` (nível `VERBOSE` em debug).
- Confirmar: SDK `SUCCESS`, token FCM obtido, evento de registro com `deviceId`, permissão de notificação concedida.
- No MC: **Contact Builder → contato → Mobile Push** mostra o aparelho registrado; teste enviando por **Mobile Push → Send** ou jornada para o contato de teste.
- Emulador: use imagem com **Google Play**; AVDs "Google APIs" podem não receber FCM.

## 13. Problemas comuns
| Sintoma | Causa provável |
|---|---|
| App fecha ao iniciar | App ID/Token inválidos (UUID / 24 caracteres) sem `runCatching` |
| Registro não aparece | Sem rede, MID/URL errados, token FCM não entregue ao SDK |
| Push não chega | Conta de serviço FCM v1 não configurada no MC; contact key diferente; aparelho sem Google Play |
| Chega mas não aparece | Falta `POST_NOTIFICATIONS` (Android 13+) ou canal desativado |
| MC deixou de funcionar após adicionar outra lib de push | Serviço FCM da lib assumiu e não repassa ao SDK (seção 11) |
| Inbox/in-app vazios | Recurso não habilitado no app MC/SDK, contact key ausente, mensagem expirada |

## 14. Segurança
- **Nunca** coloque Access Token, conta de serviço, `google-services.json` real ou `.env` no git. Use `.gitignore` e secrets de CI.
- O Access Token do SDK não é um segredo forte (vai no app), mas **a conta de serviço FCM é**: guarde-a somente no Marketing Cloud/cofre.
- Não registre tokens completos em logs de produção.

## 15. Usando o app de referência
```bash
cp .env.example .env              # preencha AppID, AccessToken, AppEndpoint, MID e os dados do cliente
cp ~/Downloads/google-services.json .   # opcional
./android-native/run.sh           # abre o emulador, instala e preenche o app
```
Campos do `.env` (todos opcionais, ignorados pelo git): `AppID`, `AccessToken`, `AppEndpoint`, `MID` (SDK) e `SUBSCRIBER_KEY`, `FIRST_NAME` (aceita também `FISRT_NAME`), `LAST_NAME`, `EMAIL` (perfil do cliente, preenchem a aba **Cliente**). Abas do app: **Estado**, **SDK**, **Cliente**, **Inbox**, **In-app/Recursos**.

## 16. Referências oficiais (Salesforce)

Todas as páginas abaixo são da documentação oficial; confira sempre a versão vigente do SDK.

| Tema | Link |
|---|---|
| Integração do SDK Android | [Integrate the MobilePush Android SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html) |
| Push no Android | [Push Notifications for Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_android.html) |
| Contact key, atributos e tags | [Set Contact Attributes and Tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) |
| Atrasar o registro até haver contact key | [Delay Registrations Until Contact Key is Set on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_contact_dissociation_delay_android.html) |
| Inbox | [Inbox Messages](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages.html) · [Implement Inbox Messaging on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_android.html) · [Alert + Inbox Messages (Android)](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_android_alert_messages.html) |
| In-app | [Implement In-App Messaging on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_in-app_messages_android.html) |
| Vários SDKs de push | [Troubleshoot Multiple Push SDKs on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android_multiple_push_sdks.html) |
| Solução de problemas | [Troubleshoot Issues on Android Apps](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android.html) |
| Referência de classes | [Javadoc do SDK Android](https://salesforce-marketingcloud.github.io/MarketingCloudSDK-Android/) |
