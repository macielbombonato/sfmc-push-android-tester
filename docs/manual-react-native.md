# Manual de integração — Marketing Cloud Engagement (MobilePush) em **React Native (Android)**

Guia para equipes de desenvolvimento de clientes. Baseado no app de referência `react-native/` deste repositório (React Native 0.81, plugin oficial **`react-native-marketingcloudsdk` 9.0.0**, que embute o SDK Android `marketingcloudsdk` 9.0.x). Valores abaixo são **placeholders**; nunca versione tokens, `google-services.json` ou chaves de serviço.

> Este manual cobre **Android**. O plugin também suporta iOS, que exige conta Apple Developer e não é tratado aqui.
> Parte da configuração (Firebase e Marketing Cloud) é idêntica à do app nativo: veja os passos 2 e 3 em [manual-android-nativo.md](manual-android-nativo.md); eles estão resumidos aqui.

## Sumário
1. [Visão geral](#1-visão-geral)
2. [Firebase e Marketing Cloud (resumo)](#2-firebase-e-marketing-cloud-resumo)
3. [Instalar o plugin](#3-instalar-o-plugin)
4. [Configuração nativa Android (obrigatória)](#4-configuração-nativa-android-obrigatória)
5. [Usar o SDK pelo JavaScript](#5-usar-o-sdk-pelo-javascript)
6. [Push](#6-push)
7. [Cliente: contact key, atributos e tags](#7-cliente-contact-key-atributos-e-tags)
8. [Inbox](#8-inbox)
9. [In-app messages](#9-in-app-messages)
10. [Múltiplas fontes de push (Firebase próprio + Marketing Cloud)](#10-múltiplas-fontes-de-push-firebase-próprio--marketing-cloud)
11. [Testes e diagnóstico](#11-testes-e-diagnóstico)
12. [Problemas comuns](#12-problemas-comuns)
13. [Segurança](#13-segurança)
14. [Usando o app de referência](#14-usando-o-app-de-referência)

---

## 1. Visão geral

> 📖 **Documentação oficial:** [React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html) · [Unified React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html)

```mermaid
flowchart LR
  MC[Marketing Cloud] -->|FCM v1| FCM[Firebase Cloud Messaging]
  FCM --> Svc[FirebaseMessagingService nativo]
  Svc -->|handleMessage| SDK[SDK MobilePush nativo]
  JS[Código React Native] -->|plugin: contactKey, tags, inbox, eventos| SDK
  SDK <--> MC
```

**Ponto central:** o plugin **não configura o SDK pelo JavaScript**. A inicialização (`SFMCSdk.configure`) e o recebimento do push (serviço FCM) acontecem no **código nativo Android** (`Application` e `FirebaseMessagingService`). O JavaScript só usa o SDK já inicializado (contact key, tags, inbox, eventos). No app de referência há uma pequena ponte nativa (`McBridge`) apenas para permitir mudar a configuração em runtime; em um app de cliente, os valores costumam ficar fixos (build config/variáveis).

Pré-requisitos: Node 20+, JDK 17+, Android Studio, emulador com **Google Play** (ou aparelho), conta MC com MobilePush e projeto Firebase.

## 2. Firebase e Marketing Cloud (resumo)
1. **Firebase:** crie o projeto, adicione app Android com o `applicationId`, baixe `google-services.json`, habilite **FCM API (V1)** e gere a **chave da conta de serviço** (JSON).
2. **Marketing Cloud:** *Setup → Apps → Mobile Push → New*, plataforma Android, envie a conta de serviço FCM. Anote **App ID** (UUID), **Access Token** (24 caracteres), **Server URL** (`https://<subdomínio>.device.marketingcloudapis.com/`) e **MID**. Habilite **Inbox** e **In-App** no app.
3. A conta de serviço fica **só** no Marketing Cloud. Ela nunca vai para o app nem para o git.

## 3. Instalar o plugin

> 📖 **Documentação oficial:** [React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html) · [Unified React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html)
```bash
npm install react-native-marketingcloudsdk@9.0.0
```
- > ⚠️ A documentação oficial recomenda o **React Native Unified Plugin** para integrações novas; o plugin `react-native-marketingcloudsdk` usado por este app é o plugin "existente" (ainda suportado). Avalie o Unified antes de iniciar um projeto novo.

Se o projeto usa Nova Arquitetura, valide a compatibilidade do plugin; o app de referência usa a arquitetura antiga (`newArchEnabled=false` em `android/gradle.properties`).
- Autolinking registra o módulo; não é preciso `react-native link`.

## 4. Configuração nativa Android (obrigatória)

> 📖 **Documentação oficial:** [Configure the React Native Plugin for Android Apps](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native_android.html)

### 4.1 Repositório Maven do SDK — `android/build.gradle`
```gradle
allprojects {
  repositories {
    maven { url "https://salesforce-marketingcloud.github.io/MarketingCloudSDK-Android/repository" }
  }
}
```

### 4.2 Dependências e Firebase — `android/app/build.gradle`
```gradle
dependencies {
  implementation platform("com.google.firebase:firebase-bom:33.7.0")
  implementation "com.google.firebase:firebase-messaging"
  implementation "androidx.core:core-ktx:1.15.0"
}
// Opção A (padrão): plugin google-services + google-services.json em android/app/
// apply plugin: "com.google.gms.google-services"
// Opção B (referência): Firebase em código com FirebaseOptions (abaixo)
```

### 4.3 Manifesto — `android/app/src/main/AndroidManifest.xml`
```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

<application ...>
  <service android:name=".AppFirebaseMessagingService" android:exported="false">
    <intent-filter><action android:name="com.google.firebase.MESSAGING_EVENT" /></intent-filter>
  </service>
</application>
```

### 4.4 Inicializar no `MainApplication` (Kotlin)
```kotlin
override fun onCreate() {
  super.onCreate()
  loadReactNative(this)

  // Opção B: Firebase em código (com a opção A, omita)
  if (FirebaseApp.getApps(this).isEmpty()) {
    FirebaseApp.initializeApp(this, FirebaseOptions.Builder()
      .setProjectId("<project_id>").setApplicationId("<mobilesdk_app_id>")
      .setApiKey("<api_key>").setGcmSenderId("<project_number>").build())
  }

  SFMCSdk.configure(this, SFMCSdkModuleConfig.build {
    pushModuleConfig = MarketingCloudConfig.builder().apply {
      setApplicationId("<APP_ID_UUID>")
      setAccessToken("<ACCESS_TOKEN_24_CHARS>")
      setMid("<MID>")
      setSenderId("<project_number>")                       // só se o MC for o ÚNICO SDK de push (veja a seção 10: com outras fontes, REMOVA)
      setMarketingCloudServerUrl("https://<subdominio>.device.marketingcloudapis.com/")
      setInboxEnabled(true)
      setAnalyticsEnabled(true)
      setUrlHandler(urlHandler)                              // toque na notificação / deep links
      setNotificationCustomizationOptions(
        NotificationCustomizationOptions.create(R.drawable.ic_notification, launchIntentProvider, null))
    }.build(this)
  }) { status ->
    if (status.status == InitializationStatus.SUCCESS) {
      FirebaseMessaging.getInstance().token.addOnSuccessListener { t ->
        MarketingCloudSdk.requestSdk { it.pushMessageManager.setPushToken(t) }
      }
    }
  }
}
```
Regras: **configure no `Application.onCreate`** (não no JS) para funcionar quando o push acorda o app; App ID tem de ser UUID e Access Token ter 24 caracteres, senão `build()` lança exceção — use `runCatching` se os valores vierem de fora. Os nomes exatos de builder variam entre versões do SDK: confira os do 9.0.x no app de referência (`McState.kt`).

### 4.5 Serviço FCM — `AppFirebaseMessagingService.kt`
```kotlin
class AppFirebaseMessagingService : FirebaseMessagingService() {
  override fun onMessageReceived(message: RemoteMessage) {
    if (PushMessageManager.isMarketingCloudPush(message)) {
      MarketingCloudSdk.requestSdk { it.pushMessageManager.handleMessage(message) }
    } // else: outra origem (seção 10)
  }
  override fun onNewToken(token: String) {
    MarketingCloudSdk.requestSdk { it.pushMessageManager.setPushToken(token) }
  }
}
```
O SDK traz um serviço padrão (`MCFirebaseMessagingService`, prioridade `-1`); o seu (prioridade `0`) tem preferência e passa a ser o responsável por repassar as mensagens do MC.

### 4.6 Ícone de notificação
Drawable monocromático (silhueta branca), ex.: `android/app/src/main/res/drawable/ic_notification.xml`.

## 5. Usar o SDK pelo JavaScript

> 📖 **Documentação oficial:** [React Native Plugin for Engagement API Reference](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/references/engagement-mobile-sdk-reference/react-plugin-api-reference.html)
```ts
import MCReactModule, {CustomEvent} from 'react-native-marketingcloudsdk';
```
A tipagem publicada é incompleta; se o TypeScript reclamar de métodos do inbox, use `const MC: any = MCReactModule`. Métodos principais: `isPushEnabled/enablePush/disablePush`, `getSystemToken`, `setContactKey/getContactKey`, `setAttribute/clearAttribute/getAttributes`, `addTag/removeTag/getTags`, `getDeviceId`, `track(event)`, `enableLogging/logSdkState`, `setAnalyticsEnabled`, e os de inbox (seção 8).

**Permissão de notificação (Android 13+):**
```ts
import {PermissionsAndroid, Platform} from 'react-native';
if (Platform.OS === 'android' && Platform.Version >= 33)
  await PermissionsAndroid.request('android.permission.POST_NOTIFICATIONS');
```
Sem ela o push chega mas não aparece.

## 6. Push

> 📖 **Documentação oficial:** [Push Notifications for Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_android.html)
Checklist: Firebase/FCM v1 → conta de serviço no MC → App ID/Token/URL/MID corretos → `SFMCSdk.configure` no `Application` → serviço FCM repassando ao SDK → permissão concedida → token entregue ao SDK → registro (há `deviceId`) → contato com a mesma contact key → envio ao contato correto.
```ts
await MC.enablePush();
console.log(await MC.getSystemToken(), await MC.getDeviceId());
```

## 7. Cliente: contact key, atributos e tags

> 📖 **Documentação oficial:** [Set Contact Attributes and Tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) · [Delay Registrations Until Contact Key is Set on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_contact_dissociation_delay_android.html)
```ts
await MC.setContactKey('<SUBSCRIBER_KEY>');            // após o login
await MC.setAttribute('FirstName', '<nome>');
await MC.setAttribute('LastName', '<sobrenome>');
await MC.setAttribute('EmailAddress', '<email>');
await MC.addTag('<tag>');                               // removeTag para remover
```
A contact key deve coincidir com a Subscriber Key no Contact Builder. Atributos devem existir como atributos de perfil no MC para serem usados em segmentação/personalização. Em logout, troque/limpe a contact key conforme a regra de negócio. Opcional: `setDelayRegistrationUntilContactKeyIsSet(true)` na config nativa evita registrar aparelhos anônimos.

## 8. Inbox

> 📖 **Documentação oficial:** [Inbox Messages](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages.html) · [Inbox (referência React)](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/references/engagement-mobile-sdk-reference/inbox.html)
1. Config nativa: `setInboxEnabled(true)` (seção 4.4). No MC: Inbox habilitado no app e mensagem criada com tipo **que inclui Inbox**, com validade.
2. JS:
```ts
const msgs = await MC.getMessages();               // getUnreadMessages/getReadMessages/getDeletedMessages
const total = await MC.getMessageCount();          // getReadMessageCount/getUnreadMessageCount
await MC.setMessageRead(msg.id);
await MC.deleteMessage(msg.id);
await MC.markAllMessagesRead();                    // markAllMessagesDeleted
MC.refreshInbox();                                 // sincroniza do servidor (limite ~1x/min)
MC.registerInboxResponseListener();
DeviceEventEmitter.addListener('onInboxMessagesChanged', (list) => setMsgs(list));
// ao sair da tela: MC.unregisterInboxResponseListener()
```
Campos da mensagem: `id, subject, title, alert, sound, read, deleted, media{altText,url}, startDateUtc, sendDateUtc, endDateUtc, custom, keys`.

## 9. In-app messages

> 📖 **Documentação oficial:** [Implement In-App Messaging on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_in-app_messages_android.html)
O SDK nativo exibe as in-app automaticamente com o app em primeiro plano (banner/modal/tela cheia), conforme regras de prioridade/frequência definidas na mensagem. Não há API JS para controlá-las: crie a mensagem no MC (Mobile Push → In-App Messages), garanta contact key e analytics habilitados, abra o app e aguarde a sincronização (pode levar minutos). Eventos customizados disparam in-app por regra de evento:
```ts
MC.track(new CustomEvent('<nome_do_evento>', {chave: 'valor'}));
```
Para controlar a exibição (suprimir/adiar), use o `InAppMessageManager.EventListener` no código nativo (como no manual Android nativo, seção 9).

## 10. Múltiplas fontes de push (Firebase próprio + Marketing Cloud)

> 📖 **Documentação oficial:** [Troubleshoot Multiple Push SDKs on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android_multiple_push_sdks.html)

Cenário: o app já recebe push do seu backend/Firebase (muitas vezes via **`@react-native-firebase/messaging`**) e agora precisa também do Marketing Cloud.

> A documentação oficial avisa: integrar vários SDKs de push no mesmo app é possível, mas a Salesforce **não garante resultados confiáveis**, e o outro provedor também precisa permitir múltiplos provedores.

### Por que há conflito
- O Android entrega cada mensagem FCM a **um único** `FirebaseMessagingService` do app (o de maior prioridade). O `@react-native-firebase/messaging` registra o dele (`ReactNativeFirebaseMessagingService`); o SDK do MC traz o `MCFirebaseMessagingService` (prioridade `-1`); o seu próprio serviço tem prioridade `0`. **Só um recebe**, e os outros ficam sem as mensagens.
- Existe **um token FCM por app/projeto Firebase**; ele deve ser entregue ao seu backend e ao SDK do MC.

### Solução: um serviço dono que roteia
Faça **um** serviço nativo ser o dono e roteie por origem. Com RN Firebase, herde do serviço dele para continuar alimentando o JS (`onMessage`, `setBackgroundMessageHandler`):

```kotlin
class AppFirebaseMessagingService : ReactNativeFirebaseMessagingService() { // io.invertase.firebase.messaging
  override fun onMessageReceived(message: RemoteMessage) {
    if (PushMessageManager.isMarketingCloudPush(message)) {
      MarketingCloudSdk.requestSdk { it.pushMessageManager.handleMessage(message) }
    } else {
      super.onMessageReceived(message)      // fluxo do RN Firebase / seu código
    }
  }
  override fun onNewToken(token: String) {
    super.onNewToken(token)                  // RN Firebase/seu backend
    MarketingCloudSdk.requestSdk { it.pushMessageManager.setPushToken(token) }  // MC
  }
}
```
Manifesto: declare **este** serviço com a `intent-filter` `MESSAGING_EVENT` e desative o da biblioteca para não haver dois donos:
```xml
<service android:name="io.invertase.firebase.messaging.ReactNativeFirebaseMessagingService"
         tools:node="remove" />
<service android:name=".AppFirebaseMessagingService" android:exported="false">
  <intent-filter><action android:name="com.google.firebase.MESSAGING_EVENT" /></intent-filter>
</service>
```
(adicione `xmlns:tools="http://schemas.android.com/tools"` ao `<manifest>`). Valide a assinatura/herança contra a versão do RN Firebase instalada; se preferir não herdar, no `else` encaminhe ao seu fluxo e mantenha o RN Firebase só para o token.

Sem RN Firebase (sua fonte é só um backend próprio via FCM): use o serviço da seção 4.5 e, no `else`, trate o payload (`message.data`) emitindo um evento ao JS (`DeviceEventManagerModule`) ou criando a notificação nativamente.

### Checklist de convivência
1. **Um só dono** de `MESSAGING_EVENT`; remova duplicatas com `tools:node="remove"`.
2. **Não defina o `SenderId`** na config do SDK quando houver outro SDK de push (orientação oficial): com `SenderId`, o SDK busca o token no Firebase por conta própria e pode registrar um token inconsistente. Entregue o token **você mesmo** com `setPushToken` (no `onNewToken` e na inicialização). Com **projetos Firebase diferentes**, obtenha o token do `FirebaseApp` que o MC usa e entregue-o ao SDK do mesmo modo; esse arranjo exige teste em aparelho real.
3. **Notificação vs data:** mensagens "notification" do seu backend, com o app em segundo plano, são exibidas pelo sistema e não passam por `onMessageReceived`. Use **data messages** se precisar roteá-las. Os pushes do MC são tratados pelo SDK.
4. **Canais** distintos por origem (importância/som por fonte); **IDs de notificação** que não colidam.
5. **Toque na notificação:** o MC usa o `urlHandler`/`PendingIntent` da config; direcione deep links das duas fontes ao mesmo roteador de navegação do app.
6. **Consentimento:** `MC.disablePush()` afeta só o MC; trate a sua fonte à parte.
7. **Ordem de init:** `SFMCSdk.configure` no `Application.onCreate`; RN Firebase inicializa pelo autolinking; ambos usam o `FirebaseApp` padrão.

### Testando
- Push do seu backend → confirmar chegada no JS (`onMessage`) e/ou notificação própria.
- Push do Marketing Cloud → notificação do SDK; log com `marketingCloud=true` se você logar a origem no serviço.
- Limpe os dados do app e repita (token novo registrado nas duas fontes).

## 11. Testes e diagnóstico

> 📖 **Documentação oficial:** [Troubleshoot Issues on Android Apps](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android.html)
- `adb logcat | grep -iE "SFMC|MarketingCloud|ReactNativeJS"`; `MC.enableLogging()`; `MC.logSdkState()`.
- Verifique SDK iniciado, token FCM, `deviceId`, permissão concedida. No MC, *Contact Builder → contato → Mobile Push* mostra o aparelho.
- Debug builds precisam do Metro, a menos que você embuta o bundle (`debuggableVariants = []` no bloco `react {}` de `android/app/build.gradle`, como no app de referência).

## 12. Problemas comuns
| Sintoma | Causa provável |
|---|---|
| App cai ao abrir | App ID/Token inválidos sem `runCatching`, ou plugin incompatível com a arquitetura RN |
| `SDK location not found` | falta `android/local.properties` (`sdk.dir=...`) |
| Push não chega | FCM v1/conta de serviço no MC, contact key diferente, aparelho sem Google Play |
| Chega e não aparece | `POST_NOTIFICATIONS` não concedida / canal desativado |
| MC parou após instalar RN Firebase | dois serviços FCM; seção 10 |
| Inbox vazio | Inbox desabilitado (SDK/MC), contact key ausente, mensagem expirada |
| Erro de assinatura ao instalar | mesmo pacote com outra chave de debug: desinstale ou use a mesma keystore |

## 13. Segurança
Nunca versione `.env`, `google-services.json`, conta de serviço FCM, keystores ou tokens. A conta de serviço fica apenas no Marketing Cloud/cofre. Não logue tokens completos em produção.

## 14. Usando o app de referência
```bash
cp .env.example .env                       # preencha SDK + dados do cliente
cp ~/Downloads/google-services.json .      # opcional
./react-native/run.sh                      # npm install (1ª vez), emulador, build com JS embutido, instala e preenche o app
```
`.env` (todos opcionais, ignorados pelo git): `AppID`, `AccessToken`, `AppEndpoint`, `MID` e `SUBSCRIBER_KEY`, `FIRST_NAME` (também aceita `FISRT_NAME`), `LAST_NAME`, `EMAIL` (preenchem as abas **SDK** e **Cliente**). Abas: **Estado**, **SDK**, **Cliente**, **Inbox**, **Recursos**.

## 15. Referências oficiais (Salesforce)

| Tema | Link |
|---|---|
| Plugin React Native (usado neste app) | [React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html) · [Configure the React Native Plugin for Android Apps](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native_android.html) |
| Plugin React Native **Unified** (recomendado para integrações novas) | [Unified React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html) |
| Referência da API do plugin | [React Native Plugin for Engagement API Reference](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/references/engagement-mobile-sdk-reference/react-plugin-api-reference.html) |
| Integração do SDK Android | [Integrate the MobilePush Android SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html) |
| Push no Android | [Push Notifications for Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_android.html) |
| Contact key, atributos e tags | [Set Contact Attributes and Tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) |
| Inbox | [Inbox Messages](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages.html) · [Inbox (referência React)](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/references/engagement-mobile-sdk-reference/inbox.html) |
| In-app | [Implement In-App Messaging on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_in-app_messages_android.html) |
| Vários SDKs de push | [Troubleshoot Multiple Push SDKs on Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android_multiple_push_sdks.html) |
| Solução de problemas | [Troubleshoot Issues on Android Apps](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android.html) |
