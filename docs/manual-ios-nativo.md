# Manual de integração — Marketing Cloud Engagement (MobilePush) em **iOS nativo (Swift)**

Este manual explica como o app de referência [`ios-native/`](../ios-native/README.md) integra o **Marketing Cloud Engagement SDK v12** e como repetir a integração no seu app. Cada seção traz o link da documentação oficial da Salesforce, que é a referência principal.

> 📖 **Documentação oficial:** [Integrate the MobilePush iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios.html)

## Sumário

1. [Visão geral](#1-visão-geral)
2. [Limites do simulador e do APNs (leia primeiro)](#2-limites-do-simulador-e-do-apns-leia-primeiro)
3. [Apple e Marketing Cloud](#3-apple-e-marketing-cloud)
4. [Instalar o SDK (Swift Package Manager)](#4-instalar-o-sdk-swift-package-manager)
5. [Capabilities e Info.plist](#5-capabilities-e-infoplist)
6. [Inicializar o SDK](#6-inicializar-o-sdk)
7. [Push](#7-push)
8. [Cliente: contact key, atributos e tags](#8-cliente-contact-key-atributos-e-tags)
9. [Inbox](#9-inbox)
10. [In-app messages e links](#10-in-app-messages-e-links)
11. [Várias fontes de push](#11-várias-fontes-de-push)
12. [Ciclo de vida UIScene (iOS 27)](#12-ciclo-de-vida-uiscene-ios-27)
13. [Testes e diagnóstico](#13-testes-e-diagnóstico)
14. [Problemas comuns](#14-problemas-comuns)
15. [Segurança](#15-segurança)
16. [Usando o app de referência](#16-usando-o-app-de-referência)
17. [Referências oficiais (Salesforce)](#17-referências-oficiais-salesforce)

## 1. Visão geral

O SDK v12 é **modular**. O app de referência usa quatro pacotes:

| Módulo | Pacote SPM | Função |
|---|---|---|
| Engagement (`MarketingCloudSDK`/`SFMCSDK`) | `MarketingCloudSDK-iOS` ≥ 12.0.0 | Registro do device, contact key, atributos, tags, analytics |
| Push (`SFPushFeature`) | `push-feature-sdk-ios` ≥ 3.0.0 | Token APNs, abertura e recebimento de notificações |
| In-App (`SFInAppMessagingFeature`) | `iam-feature-sdk-ios` ≥ 2.0.0 | Mensagens in-app |
| Inbox (`SFInboxFeature`) | `inbox-feature-sdk-ios` ≥ 1.0.0 | Caixa de mensagens |

> ⚠️ As versões dos módulos precisam ser compatíveis entre si. Com `push-feature` 1.0.0 e `iam-feature` 1.0.0, o SDK 12 falhou com “module version incompatibility”. Se isso ocorrer, atualize os módulos.

> 📖 **Documentação oficial:** [Integrate the MobilePush iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios.html) · [Upgrade to iOS SDK v12 (Inbox)](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_upgrade_ios_v12_inbox_messaging.html)

## 2. Limites do simulador e do APNs (leia primeiro)

| Pergunta | Resposta honesta |
|---|---|
| O app roda no Simulador sem conta Apple paga? | Sim. Compila, inicializa o SDK, registra o device e mostra o token APNs. |
| Recebo push **real** do Marketing Cloud no simulador? | Não é garantido. O push real exige o **APNs configurado no app MobilePush** (chave `.p8` ou certificado `.p12` de uma conta Apple Developer) e, na prática, um **device físico** com build assinado. |
| Como testo a exibição da notificação sem conta paga? | Com um payload local: `./ios-native/run.sh --push` (usa `xcrun simctl push`). Isso valida a UI do app, não a entrega pelo Marketing Cloud. |
| Inbox, in-app e push real foram validados? | **Não.** Foram validados: build, inicialização do SDK, Device ID, token APNs e persistência das configurações. |

> 📖 **Documentação oficial:** [Enable Push Notifications on iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios_enable.html)

## 3. Apple e Marketing Cloud

1. Na conta Apple Developer, crie o **App ID** com a capability *Push Notifications* e uma **chave APNs (.p8)** (guarde Key ID e Team ID) ou um certificado `.p12`.
2. No Marketing Cloud, abra o app **MobilePush** (Administration → o seu app), aba iOS, e cadastre a chave APNs (Key ID, Team ID, Bundle ID).
3. Do mesmo app MobilePush, anote **App ID**, **Access Token**, **App Endpoint** (`https://<tenant>.device.marketingcloudapis.com/`) e o **MID** da Business Unit.

O `.p8`, o `.p12` e os valores acima **nunca** devem ir para o repositório (veja [Segurança](#15-segurança)).

> 📖 **Documentação oficial:** [Configure Marketing Cloud Engagement](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_mce_configure.html) · [Enable Push Notifications on iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios_enable.html)

## 4. Instalar o SDK (Swift Package Manager)

No Xcode: **File → Add Package Dependencies…** e adicione os quatro repositórios do Marketing Cloud (veja o [`project.yml`](../ios-native/project.yml) para as URLs e versões usadas). No app de referência o projeto Xcode é gerado pelo **XcodeGen** a partir desse arquivo, então o `run.sh` instala o `xcodegen` (Homebrew) se faltar.

> 📖 **Documentação oficial:** [Install the iOS SDK with Swift Package Manager](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_ios_spm.html) · [Repositório MarketingCloudSDK-iOS](https://github.com/salesforce-marketingcloud/MarketingCloudSDK-iOS)

## 5. Capabilities e Info.plist

- **Entitlements:** `aps-environment` = `development` (use `production` na App Store).
- **Info.plist:** `UIBackgroundModes` → `remote-notification`.
- No Xcode: *Signing & Capabilities* → **Push Notifications** e **Background Modes → Remote notifications**.

> 📖 **Documentação oficial:** [Enable Push Notifications on iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios_enable.html)

## 6. Inicializar o SDK

Arquivo de referência: [`AppDelegate.swift`](../ios-native/McPushTester/AppDelegate.swift). Esqueleto do SDK v12:

```swift
import SFMCSDK
import MarketingCloudSDK

let engagement = MarketingCloudSdkConfigBuilder(appId: appId)
    .setAccessToken(accessToken)
    .setMarketingCloudServerUrl(URL(string: serverUrl)!)
    .setMid(mid)
    .setAnalyticsEnabled(true)
    .setDelayRegistrationUntilContactKeyIsSet(true)
    .build()

let config = ConfigBuilder()
    .setEngagement(config: engagement)
    .setPushFeature(config: PushFeatureConfigBuilder().setApplicationControlsBadging(false).build())
    .setInboxFeature(config: InboxFeatureConfigBuilder().build())
    .setInAppMessagingFeature(config: InAppMessagingFeatureConfigBuilder().build())
    .build()

SFMCSdk.initializeSdk(config) { statuses in
    // verifique o status de cada módulo (ModuleInitStatus)
}
```

Chame isso em `application(_:didFinishLaunchingWithOptions:)`, **a cada abertura** do app.

> 📖 **Documentação oficial:** [Configure the iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios_configure.html)

## 7. Push

- Peça autorização com `UNUserNotificationCenter.current().requestAuthorization(options:)` e chame `UIApplication.shared.registerForRemoteNotifications()`.
- No `didRegisterForRemoteNotificationsWithDeviceToken`, repasse o token: `PushFeature.requestSdk { $0?.setDeviceToken(deviceToken) }`.
- Repasse ao SDK os eventos do `UNUserNotificationCenterDelegate` (`setNotificationUserInfo` ao receber e `setNotificationResponse` ao abrir) para que o Marketing Cloud registre as aberturas.

> 📖 **Documentação oficial:** [Push Notifications for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios.html) · [Track Message Opens](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_analytics_ios_opens_track.html)

## 8. Cliente: contact key, atributos e tags

```swift
SFMCSdk.identity.edit { model in
    model.profileId = "chave-do-contato"            // Contact Key
    model.addAttributes(["FirstName": "Maria", "EmailAddress": "maria@exemplo.com"])
}
MarketingCloudSdk.requestSdk { $0?.addTag("interesse-cartao") }
```

No app de referência estes campos vêm da aba **Cliente** ou do `.env` (`SUBSCRIBER_KEY`, `FIRST_NAME`, `LAST_NAME`, `EMAIL`).

> 📖 **Documentação oficial:** [Set Contact Attributes and Tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) · [Determine Your Contact Key Strategy](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_determine_key_strategy.html)

## 9. Inbox

A partir do SDK v12 o Inbox é um **módulo próprio** (`InboxFeatureConfigBuilder`); não use `setInboxEnabled` no builder do Engagement. Operações usadas no app: `InboxFeature.requestSdk` → `getAllMessages`, `refreshMessages`, `markMessageRead`, `markMessageDeleted(id:)`.

> 📖 **Documentação oficial:** [Inbox Messages for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_ios.html) · [Alert Messages](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_ios_alert_messages.html)

## 10. In-app messages e links

O módulo In-App é habilitado na configuração (seção 6). Links dentro de mensagens são entregues ao seu `URLHandlingDelegate` (`sfmc_handleURL(_:type:)`), registrado com `PushFeature.requestSdk { $0?.setURLHandlingDelegate(self) }`. O SDK não abre URLs sozinho.

> 📖 **Documentação oficial:** [Integrate the MobilePush iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios.html) · [Referência do SDK iOS v11](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/references/engagement-mobile-sdk-reference/ios-sdk-v11_index.html)

## 11. Várias fontes de push

Se o app já usa outro SDK de push (Firebase, OneSignal etc.), apenas **um** dono deve implementar `UNUserNotificationCenterDelegate` e receber o token APNs. Esse dono repassa ao Marketing Cloud o token (`setDeviceToken`) e as notificações (`setNotificationUserInfo`/`setNotificationResponse`) quando a mensagem for do Marketing Cloud, e ao outro SDK as demais. Evite *method swizzling* duplicado.

> 📖 **Documentação oficial:** [Troubleshoot Multiple Push SDKs on iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_ios_multiple_sdks.html)

## 12. Ciclo de vida UIScene (iOS 27)

O iOS avisa que o ciclo de vida **UIScene** será obrigatório. O app nativo de referência usa o ciclo SwiftUI (`@main App` + `@UIApplicationDelegateAdaptor`), que já é baseado em cenas, e declara `UIApplicationSceneManifest` no Info.plist. Apps UIKit antigos precisam migrar.

## 13. Testes e diagnóstico

| # | Verificação | Resultado esperado |
|---|---|---|
| 1 | `./ios-native/run.sh` | Simulador abre, app instala e inicia |
| 2 | Aba **Estado** | SDK “OK (inicializado)”, Device ID preenchido, token APNs presente |
| 3 | Aba **Estado** | App ID, MID e endpoint iguais aos do `.env`; Access Token mascarado |
| 4 | Fechar e reabrir | Configurações continuam salvas |
| 5 | `./ios-native/run.sh --push` | Notificação local aparece no simulador |
| 6 | Marketing Cloud → Contact Builder | Device listado para o contato (exige APNs válido na BU) |

Logs: `xcrun simctl spawn booted log stream --predicate 'process == "McPushTester"'`.

> 📖 **Documentação oficial:** [Configure the iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios_configure.html)

## 14. Problemas comuns

| Sintoma | Causa e solução |
|---|---|
| Simulador iOS "sobe" mas a janela não aparece | Xcode 27+ não inclui mais `Simulator.app`; a interface é o `DeviceHub.app`. O `run.sh` detecta e abre o app certo; manualmente: `open -a /Applications/Xcode.app/Contents/Applications/DeviceHub.app`. |
| SDK nunca termina de inicializar; log com erro de keychain `-34018` | Build de simulador **sem assinatura**. Compile com assinatura ad hoc: `CODE_SIGN_IDENTITY=- CODE_SIGNING_REQUIRED=NO` (o `run.sh` já faz isso). Não use `CODE_SIGNING_ALLOWED=NO`. |
| “Failed to initialize module … due to module version incompatibility” | Versões dos módulos incompatíveis. Use push-feature ≥ 3.0.0 e iam-feature ≥ 2.0.0 com o SDK 12. |
| Token APNs não aparece | Permissão negada, capability ausente ou entitlements sem `aps-environment`. |
| Push real não chega | APNs não configurado no app MobilePush, ambiente errado (sandbox × produção), ou uso do simulador. |
| Avisos “Class … implemented in both …” no console | Duplicidade de frameworks do SDK em tempo de execução; inofensivo nos testes feitos. |

## 15. Segurança

- `.env`, `google-services.json`, chaves `.p8`/`.p12` e tokens estão no `.gitignore`. Nunca os versione.
- O `run.sh` envia a configuração ao app por variável de ambiente do processo (`SIMCTL_CHILD_MC_CONFIG_B64`); nada é gravado em arquivo.
- O Access Token fica no UserDefaults do **simulador** (uso de teste). Em app de produção, avalie o risco de embarcar credenciais fixas no binário.

## 16. Usando o app de referência

```bash
cp .env.example .env     # preencha AppID, AccessToken, AppEndpoint, MID (+ perfil)
./ios-native/run.sh      # abre o simulador e o app
./ios-native/run.sh --list      # simuladores disponíveis
./ios-native/run.sh "iPhone 17" # escolhe o simulador
./ios-native/run.sh --push      # push local de teste
./ios-native/run.sh --wipe      # desinstala (apaga as configs salvas)
```

Se o simulador já estiver aberto, ele é mantido; o app é fechado e reaberto com a configuração nova. Requisitos: macOS, Xcode e Homebrew (para o `xcodegen`).

## 17. Referências oficiais (Salesforce)

| Tema | Link |
|---|---|
| Integração do SDK iOS | [Integrate the MobilePush iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios.html) |
| Configuração do SDK | [Configure the iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios_configure.html) |
| Swift Package Manager | [Install with SPM](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_ios_spm.html) |
| Push no iOS | [Push Notifications for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios.html) · [Enable Push](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios_enable.html) |
| Inbox | [Inbox Messages for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_ios.html) · [Alert Messages](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_ios_alert_messages.html) |
| Migração para o SDK v12 | [Upgrade to v12](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_upgrade_ios_v12_inbox_messaging.html) |
| Contact key, atributos e tags | [Set Contact Attributes and Tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) |
| Aberturas de push | [Track Message Opens](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_analytics_ios_opens_track.html) |
| Vários SDKs de push | [Troubleshoot Multiple Push SDKs on iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_ios_multiple_sdks.html) |
| Configuração do Marketing Cloud | [Configure Marketing Cloud Engagement](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_mce_configure.html) |
| Referência da API | [iOS SDK v11 (referência)](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/references/engagement-mobile-sdk-reference/ios-sdk-v11_index.html) · [GitHub](https://github.com/salesforce-marketingcloud/MarketingCloudSDK-iOS) · [API docs](https://salesforce-marketingcloud.github.io/MarketingCloudSDK-iOS/) |
