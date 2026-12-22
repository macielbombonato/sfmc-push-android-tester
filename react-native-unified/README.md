# React Native — Unified SDK (Android + iOS)

App de teste do Marketing Cloud Engagement usando o **plugin React Native unificado** (`@sfmc/react-native-*`, RN 0.85 / New Architecture).

📖 Guia oficial: [Set up the React Native Unified plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html)

## Executar

Preencha `.env` (e, para Android, `google-services.json`) na **raiz do repositório** — ambos são ignorados pelo git.

```bash
./run-android.sh     # emulador Android + app   (--list, --wipe, nome do AVD)
./run-ios.sh         # simulador iOS + app      (--list, --push, --wipe, nome do simulador)
```

Manual completo (inclui como criar um app do zero com esta versão): [`docs/manual-react-native-unified.md`](../docs/manual-react-native-unified.md)

## Estrutura

| Caminho | Conteúdo |
|---|---|
| `App.tsx`, `src/` | UI (abas Estado, SDK, Cliente, Inbox, Recursos) usando os módulos `@sfmc/*` |
| `android/app/src/main/java/.../rnu/` | Inicialização nativa (`McState.kt`), persistência (`McSettings.kt`), módulo `McBridge` |
| `ios/McPushTesterRNU/` | `AppDelegate.swift` (init multi-módulo + APNs), `McStore.swift`, `McBridge.swift/.m` |
| `run-android.sh`, `run-ios.sh` | Scripts que abrem o emulador/simulador, compilam, instalam e injetam o `.env` |

## Observações

- A inicialização do SDK é **nativa**; o JS só usa `requestSdk()`.
- Simulador iOS não recebe push real do Marketing Cloud (use aparelho físico).
- Nada sensível é versionado; veja a seção de segurança do manual.
