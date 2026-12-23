# Manual — React Native com o Unified SDK (`@sfmc/react-native-*`) — Android e iOS

Este manual descreve (1) como rodar o app de teste **`react-native-unified/`** em Android e iOS e (2) o passo a passo completo para **criar uma aplicação do zero** usando a versão *unificada* do plugin React Native do Marketing Cloud Engagement.

> 📖 **Documentação oficial:** [Set up the React Native Unified plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html)

> **Segurança:** nenhum App ID, Access Token, MID, endpoint, `google-services.json` ou `.env` é versionado. Eles ficam apenas na sua máquina (arquivos ignorados pelo git) e são injetados no app em tempo de execução pelos `run-*.sh`.

## Sumário

1. [Diferenças para a versão antiga (`react-native/`)](#1-diferenças-para-a-versão-antiga-react-native)
2. [Requisitos](#2-requisitos)
3. [Rodando o app de referência](#3-rodando-o-app-de-referência)
4. [Criando uma aplicação do zero](#4-criando-uma-aplicação-do-zero)
5. [Configuração Android](#5-configuração-android)
6. [Configuração iOS](#6-configuração-ios)
7. [Uso no JavaScript](#7-uso-no-javascript)
8. [Push de múltiplas fontes](#8-push-de-múltiplas-fontes)
9. [Testando](#9-testando)
10. [Solução de problemas](#10-solução-de-problemas)
11. [Checklist de segurança e produção](#11-checklist-de-segurança-e-produção)
12. [Referências oficiais (Salesforce)](#12-referências-oficiais-salesforce)

---

## 1. Diferenças para a versão antiga (`react-native/`)

| Aspecto | `react-native/` (plugin 9.x) | `react-native-unified/` (Unified) |
|---|---|---|
| Pacotes | `react-native-marketingcloudsdk` | `@sfmc/react-native-marketingcloudsdk` 2.0.0, `-sfmc-core`, `-push`, `-iam`, `-inbox` |
| React Native | 0.7x | **≥ 0.85.1** (New Architecture / TurboModules) |
| SDK nativo Android | 9.x (`MarketingCloudSdk`) | `SFMCSdk.configure` multi-módulo (marketingcloudsdk 12, push 2.1, in-app 1.1, inbox 1.0) |
| SDK nativo iOS | `MarketingCloudSDK` 9 | `SFMCSdk.initializeSdk(ConfigBuilder…)` (MarketingCloudSDK 12 + módulos Push/IAM/Inbox) |
| Inicialização | JS (`initialize`) | **Sempre nativa** (`Application.onCreate` / `AppDelegate`); o JS só consome via `requestSdk()` |
| Firebase (Android) | Configurado em runtime pelo app | Plugin Google Services em *build* (`google-services.json`); o push module já traz seu `FirebaseMessagingService` |
| Inbox / In-App | Parte do SDK único | Módulos separados (`InboxModule`, `@sfmc/react-native-iam`) |

> 📖 **Documentação oficial:** [Upgrade to the React Native Unified plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/upgrade-to-react-native-unified-plugin.html)

## 2. Requisitos

| Item | Versão mínima |
|---|---|
| Node.js | 20 (testado com 26) |
| React Native | 0.85.1 (testado com 0.85.3), React ≥ 19 |
| Android | minSdk 26, compileSdk ≥ 36, JDK 17+ (testado com 21) |
| iOS | Deployment target ≥ 15.1, Xcode recente, CocoaPods |
| Ruby | **≥ 3.1** (exigido pelo CocoaPods/Bundler do template) |
| Marketing Cloud | App móvel (MobilePush) criado, com App ID, Access Token, MID e endpoint (`https://…`) |
| Android push | Projeto Firebase + `google-services.json` + credenciais FCM no Marketing Cloud |
| iOS push | Conta Apple Developer + certificado/chave APNs no Marketing Cloud (**somente aparelho físico recebe push real**) |

> 📖 **Documentação oficial:** [React Native Unified — requisitos e setup](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html)

## 3. Rodando o app de referência

Preencha o `.env` na **raiz do repositório** (copie de `.env.example`) e, para Android, coloque o `google-services.json` também na raiz. Ambos são ignorados pelo git.

```bash
cd react-native-unified

./run-android.sh            # abre o emulador (ou reutiliza o que está no ar), compila, instala e injeta o .env
./run-android.sh --list     # lista AVDs;  ./run-android.sh --wipe  apaga os dados do app

./run-ios.sh                # abre o simulador, instala pods se preciso, compila (Release) e injeta o .env
./run-ios.sh --list         # lista simuladores; --push envia um push local de teste; --wipe desinstala o app
./run-ios.sh "iPhone 17"    # escolhe o simulador pelo nome
```

- Se emulador/simulador já estiver no ar, ele é **mantido**; só o app é fechado e reaberto com a configuração nova.
- Configurações digitadas no app (aba **SDK**) persistem entre execuções (SharedPreferences / UserDefaults).
- O ID do pacote Android segue o `package_name` do seu `google-services.json`; no iOS o bundle id é `net.bombonato.mcpushtester.rnu`.
- Abas do app: **Estado** (init, token, deviceId, config aplicada), **SDK**, **Cliente** (contact key, atributos, tags), **Inbox**, **Recursos** (push/analytics/logs, eventos).

> **Limitação:** o simulador iOS **não** recebe push real do Marketing Cloud (não há APNs real nele). O iOS valida inicialização, registro e UI; push real exige aparelho físico. O Android no emulador (com Google Play) recebe push real via FCM.

## 4. Criando uma aplicação do zero

```bash
npx @react-native-community/cli init MeuApp --version 0.85.3 --package-name com.empresa.meuapp --install-pods false
cd MeuApp

npm install \
  @sfmc/react-native-marketingcloudsdk \
  @sfmc/react-native-sfmc-core \
  @sfmc/react-native-push \
  @sfmc/react-native-iam \
  @sfmc/react-native-inbox
```

Instale somente os módulos de que precisa (`marketingcloudsdk` + `sfmc-core` são a base; `push`, `iam` e `inbox` são opcionais), mas **todo módulo JS instalado precisa ter o módulo nativo correspondente configurado** (seções 5 e 6).

> 📖 **Documentação oficial:** [Set up the React Native Unified plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html)

## 5. Configuração Android

> 📖 **Documentação oficial:** [Configure React Native for Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/configure-react-native-android.html)

### 5.1 Repositório Maven e minSdk — `android/build.gradle`

```groovy
buildscript {
  ext { minSdkVersion = 26 /* demais valores do template */ }
  dependencies { classpath("com.google.gms:google-services:4.4.2") }
}
allprojects {
  repositories {
    maven { url "https://salesforce-marketingcloud.github.io/MarketingCloudSDK-Android/repository" }
  }
}
```

### 5.2 Firebase (FCM) — `android/app/build.gradle`

```groovy
if (file("google-services.json").exists()) { apply plugin: "com.google.gms.google-services" }
dependencies {
  implementation platform("com.google.firebase:firebase-bom:33.7.0")
  implementation "com.google.firebase:firebase-messaging"
}
```

Copie o `google-services.json` do seu projeto Firebase para `android/app/` (**ignorado pelo git**). O *Sender ID* é lido em runtime do recurso gerado `gcm_defaultSenderId`.

> O push module do Unified SDK já declara seu próprio `PushMessagingService` no manifest — **não** crie um `FirebaseMessagingService` próprio (veja a seção 8 se você já usa outro push SDK).

### 5.3 Manifest e ícone

- `AndroidManifest.xml`: `INTERNET` e `POST_NOTIFICATIONS` (Android 13+; solicite a permissão em runtime).
- Crie um ícone monocromático `res/drawable/ic_notification.xml` (usado como ícone da notificação).

### 5.4 Inicialização nativa — `MainApplication.kt`

A inicialização **tem que ocorrer em `Application.onCreate`**, antes do React Native, com todos os módulos usados:

```kotlin
SFMCSdk.configure(applicationContext as Application, SFMCSdkModuleConfig.build {
  engagementModuleConfig = MarketingCloudConfig.builder()
    .setApplicationId(appId).setAccessToken(accessToken)
    .setMarketingCloudServerUrl(serverUrl).setMid(mid)
    .setAnalyticsEnabled(true).setPiAnalyticsEnabled(true)
    .build(applicationContext)
  pushFeatureModuleConfig = PushFeatureConfig.builder()
    .setSenderId(senderId)
    .setNotificationCustomizationOptions(NotificationCustomizationOptions.create(R.drawable.ic_notification))
    .build()
  inAppMessagingFeatureModuleConfig = InAppMessagingFeatureConfig.builder().build()
  inboxFeatureModuleConfig = InboxFeatureConfig.builder()
    .setInboxEnabled(true).setMarkMessageReadOnInboxNotificationOpen(true).build()
}) { status -> /* ok se status.status == InitializationStatus.SUCCESS */ }
```

No app de referência isso está em `McState.kt`, que lê App ID/token/MID/URL de `SharedPreferences` (alimentadas pela aba SDK ou pelo `run-android.sh`) — nada fica em `BuildConfig`.

> 📖 **Documentação oficial:** [Integrar o SDK no Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html) · [Push no Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_android.html)

### 5.5 Proguard/R8 (release)

Se habilitar minificação, aplique as regras `-keep` recomendadas pela documentação do SDK Android. O app de teste usa build *debug* com JS embutido e não minifica.

## 6. Configuração iOS

> 📖 **Documentação oficial:** [Configure React Native for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/configure-react-native-ios.html)

### 6.1 Podfile

No topo do `ios/Podfile`:

```ruby
source 'https://github.com/salesforce-marketingcloud/cocoapods-specs.git'
source 'https://cdn.cocoapods.org/'
```

Depois: `cd ios && pod install --repo-update`.

Com Xcode muito recente (ex.: 27), o pod `fmt` falha por `consteval`; no `post_install` force C++17 para esse target:

```ruby
installer.pods_project.targets.each do |t|
  next unless t.name == 'fmt'
  t.build_configurations.each { |c| c.build_settings['CLANG_CXX_LANGUAGE_STANDARD'] = 'c++17' }
end
```

### 6.2 Capabilities

No Xcode → target → *Signing & Capabilities*: **Push Notifications** e **Background Modes → Remote notifications**. Em arquivo: `aps-environment` no `.entitlements` e `UIBackgroundModes = remote-notification` no `Info.plist`.

### 6.3 `AppDelegate.swift`

```swift
import SFMCSDK; import MarketingCloudSDK; import InboxFeatureSDK; import PushFeatureSDK; import InAppMessagingFeatureSDK

let engagement = MarketingCloudSdkConfigBuilder(appId: appId)
  .setAccessToken(token).setMarketingCloudServerUrl(serverUrl).setMid(mid).build()
let inbox = InboxFeatureConfigBuilder()
  .setMarkMessageReadOnInboxNotificationOpen(true).setUnreadMessageBadgeEnabled(true).build()
let push = PushFeatureConfigBuilder().setApplicationControlsBadging(false).build() // obrigatório se o badge do Inbox está ligado
let iam = InAppMessagingFeatureConfigBuilder().build()

let config = ConfigBuilder()
  .setEngagement(config: engagement).setInboxFeature(config: inbox)
  .setPushFeature(config: push).setInAppMessagingFeature(config: iam).build()
SFMCSdk.initializeSdk(config) { status in /* verifique cada módulo */ }
```

Faça isso em `application(_:didFinishLaunchingWithOptions:)` **antes** de `startReactNative`. Encaminhe também os eventos do sistema ao módulo de push:

```swift
func application(_ a: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken t: Data) {
  PushFeature.requestSdk { $0?.setDeviceToken(t) }
}
func userNotificationCenter(_ c: UNUserNotificationCenter, didReceive r: UNNotificationResponse, withCompletionHandler h: @escaping () -> Void) {
  PushFeature.requestSdk { $0?.setNotificationResponse(r) }; h()
}
// didReceiveRemoteNotification → setNotificationUserInfo(userInfo)
```

Peça a permissão (`UNUserNotificationCenter.requestAuthorization`) e chame `registerForRemoteNotifications()` (o app de referência faz isso pelo módulo nativo `McBridge`).

> 📖 **Documentação oficial:** [Configurar o SDK no iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios_configure.html) · [Habilitar push no iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios_enable.html)

## 7. Uso no JavaScript

Todo módulo expõe `requestSdk()`, que **só resolve depois que o SDK nativo foi configurado** — se a configuração nativa faltar, a promise nunca resolve (use timeout; o app de referência usa 8 s).

```ts
import { SFMCSdkModule } from '@sfmc/react-native-sfmc-core';
import { MarketingCloudSdkModule } from '@sfmc/react-native-marketingcloudsdk';
import { PushModule } from '@sfmc/react-native-push';
import { InboxModule } from '@sfmc/react-native-inbox';

// Contato e atributos
await SFMCSdkModule.setProfileId('chave-do-contato');
await SFMCSdkModule.setAttribute('FirstName', 'Maria');
await SFMCSdkModule.clearAttribute('FirstName');
await SFMCSdkModule.track({ objType: 'CustomEvent', name: 'meu_evento', attributes: { k: 'v' } });

// Tags, analytics, logs, deviceId
await MarketingCloudSdkModule.addTags(['vip']);
await MarketingCloudSdkModule.getDeviceId();
await MarketingCloudSdkModule.enableLogging();

// Push
await PushModule.getPushToken();  await PushModule.enablePush();

// Inbox
await InboxModule.refreshInbox();  const msgs = await InboxModule.getAllMessages();
await InboxModule.markMessageRead(msgs[0].id);
```

Eventos (via `getEmitter().addListener`): `sfmc_mc_registration`, `sfmc_push_token_refreshed`, `sfmc_inbox_response`, `sfmc_inbox_refresh`, `sfmc_iam_will_show` / `did_show` / `did_close` / `decision_request`. O evento de registro exige `MarketingCloudSdkModule.requestSdk()` seguido de `setRegistrationCallback()`.

> 📖 **Documentação oficial:** [Referência da API do plugin React](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/references/engagement-mobile-sdk-reference/react-plugin-api-reference.html) · [Contatos, atributos e tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) · [Estratégia de chave de contato](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_determine_key_strategy.html)

## 8. Push de múltiplas fontes

Se o app também usa outro provedor de push (Firebase Messaging próprio, OneSignal, etc.), no Android só **um** `FirebaseMessagingService` recebe o token/mensagem. Estratégia: criar um serviço próprio, repassar ao SDK as mensagens do Marketing Cloud e tratar o resto. No iOS, o `AppDelegate`/`UNUserNotificationCenterDelegate` único deve repassar ao `PushFeature.requestSdk` apenas o que for do Marketing Cloud.

> 📖 **Documentação oficial:** [Múltiplos SDKs de push — Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android_multiple_push_sdks.html) · [Múltiplos SDKs — iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_ios_multiple_sdks.html)

## 9. Testando

1. Rode `./run-android.sh` (ou `./run-ios.sh`) e abra a aba **Estado**: deve exibir *OK (inicializado)*, a configuração aplicada e, após o registro, o `deviceId`.
2. Aba **Cliente**: defina a chave do contato, atributos e tags; confirme no Contact Builder / Mobile Connect do Marketing Cloud.
3. No Marketing Cloud, envie um push (Journey Builder ou MobilePush) para o contato/tag. No Android o emulador deve exibir a notificação; no iOS use aparelho físico.
4. Para iOS simulador, `./run-ios.sh --push` envia um push **local** (não passa pelo Marketing Cloud).

> 📖 **Documentação oficial:** [Mensagens In-App (Android)](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_in-app_messages_android.html) · [Inbox](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages.html)

## 10. Solução de problemas

| Sintoma | Causa provável | Solução |
|---|---|---|
| Simulador iOS "sobe" mas a janela não aparece | Xcode 27+ não inclui mais `Simulator.app`; a interface é o `DeviceHub.app` | O `run-ios.sh` detecta e abre o app certo automaticamente; manualmente: `open -a /Applications/Xcode.app/Contents/Applications/DeviceHub.app` |
| Promise de `requestSdk()` nunca resolve | SDK nativo não configurado (dados vazios/ inválidos) | Preencha a aba SDK / `.env`; verifique logs nativos (`MCTesterRNU` no logcat; `MCPushTesterRNU` no console do simulador) |
| Android sem token FCM | `google-services.json` ausente ou `package_name` diferente do `applicationId` | Copie o arquivo correto; o `run-android.sh` usa o `package_name` do arquivo |
| `pod install` não acha pods Salesforce | Faltam os `source` no Podfile | Adicione as duas linhas `source` e use `--repo-update` |
| Erro `consteval` no pod `fmt` | Xcode muito recente | Patch C++17 (seção 6.1) |
| iOS simulador: keychain `-34018` | Build sem assinatura | `CODE_SIGN_IDENTITY=- CODE_SIGNING_REQUIRED=NO` (já no `run-ios.sh`) |
| iOS: sem push real no simulador | Simulador não tem APNs real | Use aparelho físico |
| Config salva ≠ aplicada | SDK só lê a config na inicialização | Reinicie o app (botão "Salvar e reiniciar") |

> 📖 **Documentação oficial:** [Troubleshooting Android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android.html)

## 11. Checklist de segurança e produção

- Nunca versionar `.env`, `google-services.json`, `mc-config.json`, keystores, `.p8/.p12`.
- **Não embutir** Access Token/App ID em `BuildConfig`/`Info.plist` de apps de produção sem avaliar o risco (ficam extraíveis do binário); prefira o App ID/token dedicados ao app móvel e rotacione-os se vazarem.
- Android release: assinar com keystore próprio, revisar regras R8, solicitar `POST_NOTIFICATIONS` em runtime.
- iOS release: perfil de provisionamento com Push, `aps-environment = production`, chave/certificado APNs configurados na app MobilePush.
- Teste Inbox, In-App e push real em aparelho físico antes de publicar.

## 12. Referências oficiais (Salesforce)

| Tema | Link |
|---|---|
| Setup do plugin React Native Unified | [unified-react-native-setup](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html) |
| Upgrade para o plugin Unified | [upgrade-to-react-native-unified-plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/upgrade-to-react-native-unified-plugin.html) |
| Configurar React Native — Android | [configure-react-native-android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/configure-react-native-android.html) |
| Configurar React Native — iOS | [configure-react-native-ios](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/configure-react-native-ios.html) |
| Referência da API do plugin React | [react-plugin-api-reference](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/references/engagement-mobile-sdk-reference/react-plugin-api-reference.html) |
| Integrar SDK Android | [engagement_sdk_guide_integrate_android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html) |
| Configurar SDK iOS | [mc_engagement_integrate_ios_configure](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios_configure.html) |
| Push Android | [mc_engagement_push_notifications_android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_android.html) |
| Habilitar push iOS | [mc_engagement_push_notifications_ios_enable](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios_enable.html) |
| Contatos, atributos e tags | [mc_engagement_register_contacts_devices_attributes_tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) |
| Estratégia de chave de contato | [mc_engagement_register_contacts_devices_determine_key_strategy](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_determine_key_strategy.html) |
| Inbox | [mc_engagement_inbox_messages](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages.html) |
| In-App (Android) | [mc_engagement_in-app_messages_android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_in-app_messages_android.html) |
| Múltiplos SDKs de push — Android | [mc_engagement_troubleshooting_android_multiple_push_sdks](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android_multiple_push_sdks.html) |
| Múltiplos SDKs — iOS | [mc_engagement_troubleshooting_ios_multiple_sdks](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_ios_multiple_sdks.html) |
| Troubleshooting Android | [mc_engagement_troubleshooting_android](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_android.html) |
