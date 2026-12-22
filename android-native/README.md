# MC Push Tester (Android)

App Android de teste para o **Salesforce Marketing Cloud Engagement** (MobilePush SDK `11.1.0`, o antigo ExactTarget).
Recebe push real, in-app message e inbox, e permite mudar toda a configuração do SDK dentro do próprio app.

> **Atenção ao link de documentação:** `developer.salesforce.com/docs/platform/mobile-sdk/...` é o *Salesforce Mobile SDK* (Connected App / Notification Builder), **não** o SDK do Marketing Cloud.
> O correto para Engagement é o **MobilePush SDK** (`com.salesforce.marketingcloud:marketingcloudsdk`), usado aqui.

## O que o app tem

| Aba | Função |
|---|---|
| **Estado** | Tudo o que está ativo: versão do SDK, status da inicialização, App ID/MID/URL, **Device ID**, contact key, token FCM, push habilitado, tags, atributos, permissões, JSON bruto de `getSdkState()`. Toque num valor para copiar. |
| **SDK** | App ID, Access Token, MID, Server URL, dados do Firebase e switches (inbox, analytics, PI, geofence, proximity...). **Importar JSON** (`google-services.json` ou config MC). "Salvar e aplicar" reinicia o app. |
| **Cliente** | SubscriberKey, campos padrão (FirstName, LastName, EmailAddress), **campos customizados** (campo + valor), tags e o botão **Enviar ao Marketing Cloud (registrar dispositivo)**. |
| **Inbox** | Lista, atualiza, marca como lida, exclui e abre a URL das mensagens. |
| **Recursos** | Liga/desliga push, permissões, analytics, geofence, exibir/suprimir in-app por ID, evento customizado e log. |

## 1. Pré-requisitos no Mac

- Android Studio (traz JDK e emulador). Docker **não serve** aqui: emulador Android não roda em container no macOS.
- Um emulador **com Google Play Services**. O push usa FCM, que depende deles.
  - Recomendado: Android Studio → **Device Manager** → *Create Device* → Pixel → imagem de sistema **"Google Play"** (API 34+).
  - Imagens "Google APIs" também funcionam (o app foi testado em API 29 Google APIs), mas sem Play Store.
- Se o token FCM não vier, abra *Settings → Google* no emulador e entre com uma conta Google.

## 2. Firebase (FCM), grátis

1. <https://console.firebase.google.com> → **Adicionar projeto**.
2. No projeto: *Adicionar app* → **Android** → pacote **`net.bombonato.mcpushtester`** → Registrar. Baixe o `google-services.json` (guarde; **não** versionar).
3. *Configurações do projeto → Contas de serviço* → **Gerar nova chave privada**. Esse JSON da conta de serviço é o que o Marketing Cloud usa para enviar (a API *Firebase Cloud Messaging API (V1)* deve estar ativada).

## 3. Marketing Cloud Engagement

1. Em **Mobile Studio → MobilePush → Administration** (ou *Setup → Apps → MobilePush*), crie/abra um app **Android**.
2. Informe as credenciais do FCM (o JSON da conta de serviço do passo 2.3). *O caminho exato dos menus varia entre versões da interface; não pude validá-lo neste ambiente. Se diferir, siga a ajuda da sua conta.*
3. Anote, na página do app:
   - **Application ID** (UUID)
   - **Access Token** (24 caracteres)
   - **App endpoint / Server URL** (`https://<subdominio>.device.marketingcloudapis.com/`)
   - **MID**: número que aparece sob o nome da conta no topo (da Business Unit usada).
4. Garanta que a BU tenha **MobilePush** habilitado.

## 4. Rodar o app

**Atalho (recomendado):** um comando abre o emulador, compila, instala e abre o app:

```bash
./run.sh              # AVD padrão (Pixel_4_XL, ou o primeiro que existir)
./run.sh NOME_DO_AVD  # escolhe o AVD  |  ./run.sh --list  lista os AVDs
./run.sh --wipe       # zera o emulador (apaga também as configs salvas no app)
```

As configurações digitadas no app (SDK, Firebase, cliente, campos customizados, tags) são **salvas automaticamente** e mantidas entre execuções: o script instala por cima, sem desinstalar nem apagar dados.

**google-services.json automático:** coloque o arquivo (baixado do Firebase) na **raiz do repositório** (ou nesta pasta). Ele é ignorado pelo git. A cada `./run.sh` o script copia o arquivo para dentro do app, que atualiza os campos do Firebase (projectId, applicationId, apiKey, senderId), mesmo que já existam valores salvos. Sem o arquivo, a config salva é mantida. Com o emulador já aberto, ele é mantido e só o app fecha e reabre com a configuração nova.

**.env automático (Marketing Cloud):** copie `.env.example` para `.env` (ignorado pelo git) e preencha `AppID`, `AccessToken`, `AppEndpoint` (URL do servidor) e `MID`. A cada `./run.sh` esses valores atualizam a aba SDK do app, no mesmo modelo do `google-services.json`. Chaves vazias ou ainda com o valor de exemplo são ignoradas.

O `package_name` do `google-services.json` passa a ser o pacote do app (o App ID do Firebase é atrelado ao pacote). Os campos do Marketing Cloud não vêm desse arquivo: use o `.env` (acima) ou a aba SDK.

Passo a passo manual (equivalente):

```bash
cd sfmc-push-android-tester/android-native
# 1) Abra o emulador (Device Manager → ▶) OU pela linha de comando:
~/Library/Android/sdk/emulator/emulator -avd NOME_DO_AVD &
# 2) Instale e abra:
./gradlew :app:installDebug
~/Library/Android/sdk/platform-tools/adb shell am start -n net.bombonato.mcpushtester/.MainActivity
```

Ou abra a pasta no Android Studio e clique em **Run ▶**. Precisa de JDK 17+ e, na primeira vez, internet (baixa Gradle, SDK 36 e dependências). Crie o `local.properties` com `sdk.dir=/Users/SEU_USUARIO/Library/Android/sdk` se o Android Studio não o criar.

Na aba **SDK**:

1. Toque em **Importar JSON** e escolha o `google-services.json` (preenche o Firebase). Para o resto, use um `mc-config.json` baseado em `mc-config.example.json` (**não versionar**) ou digite os campos. Para levar arquivos ao emulador, arraste-os para a janela dele (vão para *Downloads*).
2. Preencha App ID, Access Token, MID e Server URL → **Salvar e aplicar**. O app reinicia sozinho (o SDK só inicializa uma vez por processo).
3. Aba **Estado**: *Inicialização* deve mostrar `OK` e o **Device ID** deve aparecer.
4. Aba **Recursos** → **Pedir permissão de notificações** (Android 13+).
5. Aba **Cliente**: informe a SubscriberKey, nome/e-mail e campos customizados → **Enviar ao Marketing Cloud**. O SDK envia o registro em até ~1 min; a confirmação aparece em *Estado → Último registro confirmado*.

## 5. Enviar push real

- **Push de alerta:** MobilePush → *Messages* → criar mensagem (Alert, ou *Alert + Inbox*), escolher o app/lista/contato (SubscriberKey ou tag) e enviar. Com o app em segundo plano a notificação aparece na bandeja.
- **Inbox:** use *Alert + Inbox*; depois, na aba Inbox, toque em **Atualizar do servidor** (limitado a 1 por minuto).
- **In-app message:** crie uma in-app no MobilePush e dispare com o app aberto. Para testar a exibição por ID use a aba Recursos.
- **Push silencioso e eventos:** passam pelo mesmo serviço FCM; veja o log na aba Recursos ou `adb logcat | grep MCTester`.

## 6. Problemas comuns

| Sintoma | Causa provável |
|---|---|
| *CONFIG INVÁLIDA: applicationId is not a valid UUID* / *accessToken must be 24 characters* | Valor copiado errado. O app não quebra; corrija na aba SDK. |
| *Inicialização: FALHA* | App ID/Token/MID/URL não pertencem à mesma conta/BU. |
| Sem Device ID | SDK não iniciou (veja *Inicialização*). |
| Sem token FCM (`System token` vazio) | Emulador sem Google Play Services, sem login Google, ou Firebase mal preenchido (a API key é a `current_key`). |
| Registro não confirma | Aguarde 1–2 min; confira rede do emulador e o Server URL. |
| Push enviado e nada chega | Credenciais FCM (v1) no MobilePush, permissão de notificação negada, ou contato/tag fora do público. |
| Geofence/Proximity | Exigem localização/Bluetooth; não funcionam de forma realista no emulador. |

## Estrutura

```
app/src/main/java/net/bombonato/mcpushtester/
  McApplication.kt            inicializa Firebase (em runtime) e o SDK
  McFirebaseMessagingService  entrega pushes e tokens ao SDK
  SdkBridge.kt                leitura de estado + registro do dispositivo
  SettingsStore.kt            configuração local (SharedPreferences)
  RestartActivity.kt          reinicia o processo para reaplicar a config
  ui/                         telas Compose
```

## Limitações

- O Firebase é inicializado em runtime pelos valores digitados; não há plugin `google-services`.
- Credenciais ficam em SharedPreferences privado: **apenas para testes**.
- Compilado e executado em emulador (API 29): inicialização do SDK, telas e tratamento de erros verificados. **O recebimento de push real não foi testado**, pois exige suas credenciais Firebase/Marketing Cloud.
