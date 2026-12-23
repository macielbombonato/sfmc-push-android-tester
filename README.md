# SFMC Push Tester

Apps de teste do **Salesforce Marketing Cloud Engagement (MobilePush)** em Android e iOS. Escolha qual testar:

| Pasta | Tecnologia | Executar |
|---|---|---|
| [`android-native/`](android-native/README.md) | Android nativo (Kotlin + Compose), SDK 11.1.0 | `./android-native/run.sh` |
| [`react-native/`](react-native/README.md) | React Native 0.81 + plugin oficial (SDK 9.0.x), Android | `./react-native/run.sh` |
| [`ios-native/`](ios-native/README.md) | iOS nativo (SwiftUI), SDK v12 | `./ios-native/run.sh` |
| [`react-native-ios/`](react-native-ios/README.md) | React Native 0.81 no iOS (usa o código de `react-native/`) | `./react-native-ios/run.sh` |
| [`react-native-unified/`](react-native-unified/README.md) | React Native 0.85 + **plugin Unified** (`@sfmc/*`), Android e iOS | `./react-native-unified/run-android.sh` · `./react-native-unified/run-ios.sh` |

Cada `run.sh` abre o emulador Android ou o simulador iOS (ou reaproveita o que já está aberto), instala o app e o inicia. iOS exige macOS + Xcode. As configurações digitadas no app ficam salvas no emulador.

## Manuais para equipes de desenvolvimento

Passo a passo completo (Firebase, Marketing Cloud, SDK, push, inbox, in-app, **convivência com outras fontes de push**):

- [Android nativo](docs/manual-android-nativo.md)
- [React Native (Android)](docs/manual-react-native.md)
- [iOS nativo](docs/manual-ios-nativo.md)
- [React Native (iOS)](docs/manual-react-native-ios.md)
- [React Native Unified (Android + iOS) e como criar um app do zero](docs/manual-react-native-unified.md)

## Configuração compartilhada (raiz do repositório)

Ambos os scripts leem, a cada execução, estes arquivos **opcionais** da raiz (todos ignorados pelo git):

- `google-services.json` — **somente Android**; baixado do Firebase; preenche os campos do Firebase e define o pacote do app.
- `.env` — copie de `.env.example` e preencha `AppID`, `AccessToken`, `AppEndpoint`, `MID` (SDK) e `SUBSCRIBER_KEY`, `FIRST_NAME` (aceita também `FISRT_NAME`), `LAST_NAME`, `EMAIL` (aba Cliente do app).

## Estrutura

```
.env.example            modelo do .env (sem segredos)
.gitignore              ignora .env, google-services.json, chaves, builds
android-native/         app Android nativo + run.sh
react-native/           app React Native (Android + iOS) + run.sh (Android)
ios-native/             app iOS nativo (SwiftUI) + run.sh
react-native-ios/       run.sh que abre o app React Native no simulador iOS
react-native-unified/   app React Native com o plugin Unified + run-android.sh / run-ios.sh
branding/               identidade visual (logo nuvem, ícones, paleta SLDS) + gerador
```

## Segurança

Nunca versione `.env`, `google-services.json`, chaves de serviço (`*firebase-adminsdk*.json`), keystores ou tokens. O `.gitignore` já cobre esses casos; confira com `git status` antes de commitar.

## Observação

Os apps Android podem usar o mesmo pacote (o do `google-services.json`); instalar um substitui o outro no emulador.

## Documentação oficial

Os manuais citam a documentação oficial da Salesforce em cada seção (“📖 Documentação oficial”) e numa tabela final de referências. Ponto de partida: [Integrate the MobilePush Android SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html) · [React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html).
