# Manual de integração — Marketing Cloud Engagement (MobilePush) em **React Native (iOS)**

Complemento do [manual React Native (Android)](manual-react-native.md). O projeto [`react-native/`](../react-native/README.md) é **um só** e roda em Android e iOS; a pasta [`react-native-ios/`](../react-native-ios/README.md) contém apenas o `run.sh` que abre o simulador iOS. O JavaScript (telas, bridge `McBridge`) é o mesmo; muda a parte nativa (`react-native/ios/`).

> 📖 **Documentação oficial:** [React Native Plugin for Engagement](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html) · [Unified React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html)

## Sumário

1. [Visão geral](#1-visão-geral)
2. [Limites do simulador e do APNs](#2-limites-do-simulador-e-do-apns)
3. [Apple e Marketing Cloud](#3-apple-e-marketing-cloud)
4. [Instalar o plugin e os pods](#4-instalar-o-plugin-e-os-pods)
5. [Configuração nativa iOS](#5-configuração-nativa-ios)
6. [Usar o SDK pelo JavaScript](#6-usar-o-sdk-pelo-javascript)
7. [Diferenças entre Android e iOS neste app](#7-diferenças-entre-android-e-ios-neste-app)
8. [Várias fontes de push](#8-várias-fontes-de-push)
9. [UIScene (iOS 27)](#9-uiscene-ios-27)
10. [Testes e diagnóstico](#10-testes-e-diagnóstico)
11. [Problemas comuns](#11-problemas-comuns)
12. [Segurança](#12-segurança)
13. [Usando o app de referência](#13-usando-o-app-de-referência)
14. [Referências oficiais (Salesforce)](#14-referências-oficiais-salesforce)

## 1. Visão geral

| Item | Valor no app de referência |
|---|---|
| React Native | 0.81 |
| Plugin | `react-native-marketingcloudsdk` 9.0.0 (pod `RNSFMCSdk` → `MarketingCloudSDK` 9.0.x) |
| Bundle ID | `net.bombonato.mcpushtester.rn` |
| Build do `run.sh` | **Release** (o JavaScript vai embutido; não precisa do Metro) |

> ⚠️ Este app usa o plugin “Engagement” clássico (SDK nativo 9.x). Para integrações novas a Salesforce recomenda o **plugin unificado** (`@sfmc/react-native-*`, RN 0.85+ com New Architecture, SDK nativo 12). Os conceitos (APNs, contact key, permissões) são os mesmos, mas as APIs e a configuração nativa diferem; siga a documentação do plugin escolhido.

> 📖 **Documentação oficial:** [React Native Plugin for Engagement](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html) · [Upgrade to React Native Unified Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/upgrade-to-react-native-unified-plugin.html)

## 2. Limites do simulador e do APNs

- O app compila e roda no Simulador **sem conta Apple paga**, inicializa o SDK e recebe o token APNs.
- **Push real** do Marketing Cloud exige APNs configurado no app MobilePush (chave `.p8`/`.p12` de uma conta Apple Developer) e, na prática, device físico com build assinado.
- Sem conta paga, teste a exibição com um payload local: `./react-native-ios/run.sh --push` (`xcrun simctl push`).
- **Validado neste app:** build, inicialização do SDK (“OK (inicializado)”), versão do SDK nativo, token APNs, persistência e injeção do `.env`. **Não validado:** push real, Inbox e In-App.

> 📖 **Documentação oficial:** [Enable Push Notifications on iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios_enable.html)

## 3. Apple e Marketing Cloud

Os passos são os mesmos do [manual iOS nativo, seção 3](manual-ios-nativo.md#3-apple-e-marketing-cloud): App ID com *Push Notifications*, chave APNs `.p8` (Key ID, Team ID) cadastrada no app MobilePush, e os quatro valores do app (App ID, Access Token, App Endpoint, MID).

> 📖 **Documentação oficial:** [Configure Marketing Cloud Engagement](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_mce_configure.html)

## 4. Instalar o plugin e os pods

```bash
cd react-native
npm install
cd ios && pod install     # requer CocoaPods (o run.sh instala via Homebrew se faltar)
```

Abra sempre o **`.xcworkspace`**, nunca o `.xcodeproj`.

> 📖 **Documentação oficial:** [React Native Plugin for Engagement](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html)

## 5. Configuração nativa iOS

Arquivos em [`react-native/ios/McPushTesterRN/`](../react-native/ios/McPushTesterRN):

| Arquivo | Papel |
|---|---|
| `AppDelegate.swift` | Importa a config do `run.sh`, inicializa o SDK (`PushConfigBuilder` + `SFMCSdk.initializeSdk`), pede permissão de notificação, repassa token e notificações ao SDK, implementa o `URLHandlingDelegate` |
| `McStore.swift` | Persistência em UserDefaults, estado, logs e importação do `MC_CONFIG_B64` |
| `McBridge.swift` / `McBridge.m` | Módulo nativo `McBridge` exposto ao JS (mesma API do Android) |
| `McPushTesterRN.entitlements` | `aps-environment` = `development` |
| `Info.plist` | `UIBackgroundModes` → `remote-notification` |

Esqueleto da inicialização (plugin 9.x / SDK 9.x):

```swift
let push = PushConfigBuilder(appId: appId)
    .setAccessToken(accessToken)
    .setMarketingCloudServerUrl(url)
    .setMid(mid)
    .setInboxEnabled(true)
    .setAnalyticsEnabled(true)
    .setDelayRegistrationUntilContactKeyIsSet(true)
    .build()

SFMCSdk.initializeSdk(ConfigBuilder().setPush(config: push, onCompletion: { result in
    // result == .success → SDK pronto
}).build())
```

Chame a cada abertura, no `didFinishLaunchingWithOptions`, **antes** de iniciar o React Native, para que o push funcione com o app fechado.

> 📖 **Documentação oficial:** [Configure the iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios_configure.html) · [Push Notifications for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios.html)

## 6. Usar o SDK pelo JavaScript

O uso do plugin pelo JS (push, contact key, atributos, tags, Inbox, In-App) é idêntico ao Android e está descrito no [manual React Native, seções 5 a 9](manual-react-native.md#5-usar-o-sdk-pelo-javascript). O app de referência usa a bridge `McBridge` (`src/bridge.ts`) para estado, persistência e diagnóstico.

> 📖 **Documentação oficial:** [Set Contact Attributes and Tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) · [Inbox Messages for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_ios.html)

## 7. Diferenças entre Android e iOS neste app

| Tema | Android | iOS |
|---|---|---|
| Serviço de push | Firebase (FCM), `google-services.json` | APNs (sem Firebase) |
| Seção “Firebase” nas telas | Exibida | Oculta (`Platform.OS`) |
| Token | Token FCM | Token APNs (aba Estado) |
| Aplicar nova configuração | Reinicia o app | Reinicia o app (`exit(0)`; reabra pelo ícone) |
| Dados do `.env` | `run.sh` Android grava `mc-config.json` no app via `adb run-as` | `run.sh` iOS passa por variável de ambiente (`SIMCTL_CHILD_MC_CONFIG_B64`) |

## 8. Várias fontes de push

No iOS apenas um componente deve ser o `UNUserNotificationCenterDelegate` e receber o token APNs; ele repassa ao Marketing Cloud só o que for do Marketing Cloud. O app de referência é o dono único (`AppDelegate.swift`).

> 📖 **Documentação oficial:** [Troubleshoot Multiple Push SDKs on iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_ios_multiple_sdks.html)

## 9. UIScene (iOS 27)

O template do React Native 0.81 usa um `AppDelegate` sem UIScene e `@main`. O iOS registra o aviso de que o ciclo **UIScene** será obrigatório no futuro. Esta é uma limitação conhecida deste app de teste; acompanhe a migração do template do React Native.

## 10. Testes e diagnóstico

| # | Verificação | Resultado esperado |
|---|---|---|
| 1 | `./react-native-ios/run.sh` | Simulador abre; app instala e inicia |
| 2 | Aba **Estado** | “OK (inicializado)”, versão do SDK nativo, App ID/MID/endpoint do `.env` |
| 3 | Permissão de notificação | Diálogo do iOS aparece na primeira abertura |
| 4 | Aba **SDK** → salvar e aplicar | App reinicia com a configuração nova |
| 5 | `./react-native-ios/run.sh --push` | Notificação local no simulador |

Logs: `xcrun simctl spawn booted log stream --predicate 'process == "McPushTesterRN"'` (procure `MCPushTesterRN`).

> 📖 **Documentação oficial:** [Configure the iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios_configure.html)

## 11. Problemas comuns

| Sintoma | Causa e solução |
|---|---|
| Simulador iOS "sobe" mas a janela não aparece | Xcode 27+ não inclui mais `Simulator.app`; a interface é o `DeviceHub.app`. O `run.sh` detecta e abre o app certo; manualmente: `open -a /Applications/Xcode.app/Contents/Applications/DeviceHub.app`. |
| Erros `consteval` ao compilar o pod `fmt` (Xcode recente) | O `Podfile` do projeto força C++17 para o target `fmt` no `post_install`. Rode `pod install` de novo. |
| Keychain `-34018` / SDK não inicializa | Build de simulador sem assinatura. Use assinatura ad hoc (`CODE_SIGN_IDENTITY=- CODE_SIGNING_REQUIRED=NO`; o `run.sh` já faz). |
| “Build input files cannot be found … McBridge.swift” | Referências de arquivo sem o grupo `McPushTesterRN/` no `.xcodeproj`. |
| App abre mas não atualiza após “Salvar e aplicar” | O app encerra; reabra pelo ícone ou rode o `run.sh` outra vez. |
| Aviso “Há configuração salva diferente da aplicada” | Normal depois de salvar; some após reiniciar. |
| Push real não chega | APNs não configurado no MobilePush, ambiente errado ou simulador. Veja a seção 2. |

## 12. Segurança

`.env`, `google-services.json`, chaves `.p8`/`.p12` e tokens estão no `.gitignore`. `Pods/` e `build/` também são ignorados. O `run.sh` não grava credenciais em arquivo: envia pela variável de ambiente do processo no `simctl launch`.

## 13. Usando o app de referência

```bash
cp .env.example .env
./react-native-ios/run.sh                # build Release + simulador + app
./react-native-ios/run.sh --list         # simuladores
./react-native-ios/run.sh "iPhone 17"    # escolhe o simulador
./react-native-ios/run.sh --push         # push local
./react-native-ios/run.sh --wipe         # desinstala (apaga configs)
```

Requisitos: macOS, Xcode, Node.js e Homebrew (instala o CocoaPods se faltar). A primeira execução baixa pods e demora mais.

## 14. Referências oficiais (Salesforce)

| Tema | Link |
|---|---|
| Plugin React Native | [React Native Plugin for Engagement](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html) |
| Plugin unificado | [Unified React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html) · [Configure React Native for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/configure-react-native-ios.html) |
| Migração | [Upgrade to React Native Unified Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/upgrade-to-react-native-unified-plugin.html) |
| SDK iOS | [Integrate the MobilePush iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios.html) · [Configure the iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios_configure.html) |
| Push no iOS | [Push Notifications for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios.html) · [Enable Push](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_push_notifications_ios_enable.html) |
| Inbox | [Inbox Messages for iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_inbox_messages_ios.html) |
| Contact key, atributos e tags | [Set Contact Attributes and Tags](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_register_contacts_devices_attributes_tags.html) |
| Vários SDKs de push | [Troubleshoot Multiple Push SDKs on iOS](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_troubleshooting_ios_multiple_sdks.html) |
| Configuração do Marketing Cloud | [Configure Marketing Cloud Engagement](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_mce_configure.html) |
