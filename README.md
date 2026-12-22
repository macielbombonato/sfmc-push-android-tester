# SFMC Push Tester

Apps de teste do **Salesforce Marketing Cloud Engagement (MobilePush)** em Android. Escolha qual testar:

| Pasta | Tecnologia | Executar |
|---|---|---|
| [`android-native/`](android-native/README.md) | Android nativo (Kotlin + Compose), SDK 11.1.0 | `./android-native/run.sh` |
| [`react-native/`](react-native/README.md) | React Native 0.81 + plugin oficial (SDK 9.0.x) | `./react-native/run.sh` |

Os dois abrem o emulador Android (ou reaproveitam o que já está aberto), instalam o app e o iniciam. As configurações digitadas no app ficam salvas no emulador.

## Manuais para equipes de desenvolvimento

Passo a passo completo (Firebase, Marketing Cloud, SDK, push, inbox, in-app, **convivência com outras fontes de push**):

- [Android nativo](docs/manual-android-nativo.md)
- [React Native (Android)](docs/manual-react-native.md)

## Configuração compartilhada (raiz do repositório)

Ambos os scripts leem, a cada execução, estes arquivos **opcionais** da raiz (todos ignorados pelo git):

- `google-services.json` — baixado do Firebase; preenche os campos do Firebase e define o pacote do app.
- `.env` — copie de `.env.example` e preencha `AppID`, `AccessToken`, `AppEndpoint`, `MID` (SDK) e `SUBSCRIBER_KEY`, `FIRST_NAME` (aceita também `FISRT_NAME`), `LAST_NAME`, `EMAIL` (aba Cliente do app).

## Estrutura

```
.env.example            modelo do .env (sem segredos)
.gitignore              ignora .env, google-services.json, chaves, builds
android-native/         app Android nativo + run.sh
react-native/           app React Native + run.sh
```

## Segurança

Nunca versione `.env`, `google-services.json`, chaves de serviço (`*firebase-adminsdk*.json`), keystores ou tokens. O `.gitignore` já cobre esses casos; confira com `git status` antes de commitar.

## Observação

Os dois apps podem usar o mesmo pacote (o do `google-services.json`); instalar um substitui o outro no emulador.

## Documentação oficial

Os manuais citam a documentação oficial da Salesforce em cada seção (“📖 Documentação oficial”) e numa tabela final de referências. Ponto de partida: [Integrate the MobilePush Android SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/engagement_sdk_guide_integrate_android.html) · [React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html).
