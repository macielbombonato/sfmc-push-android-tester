# MC Push Tester (iOS nativo)

App **iOS nativo (SwiftUI)** de teste do Salesforce Marketing Cloud Engagement (MobilePush), com o **SDK v12** (Swift Package Manager). Mesmas abas das outras versões: **Estado**, **SDK**, **Cliente**, **Inbox** e **Recursos**.

## Executar

```bash
./run.sh                 # abre o iPhone simulado (ou reaproveita), compila, instala e abre o app
./run.sh "iPhone 17"     # escolhe o simulador  |  ./run.sh --list
./run.sh --push          # push LOCAL de teste (xcrun simctl push)
./run.sh --wipe          # desinstala (apaga as configs salvas)
```

Requisitos: macOS + Xcode (com runtime de iOS) e Homebrew (instala o `xcodegen` se faltar). O `.env` da raiz é lido a cada execução (veja o [README global](../README.md)); as configurações digitadas no app ficam salvas no simulador.

O projeto Xcode (`McPushTester.xcodeproj`) é **gerado** pelo `xcodegen` a partir de [`project.yml`](project.yml) e não é versionado.

## Limites

O simulador valida build, inicialização do SDK, Device ID e token APNs. **Push real** do Marketing Cloud exige APNs configurado no app MobilePush (conta Apple Developer) e, na prática, device físico. Inbox, in-app e push real não foram validados.

📖 Manual completo: [docs/manual-ios-nativo.md](../docs/manual-ios-nativo.md) · [Documentação oficial: Integrate the MobilePush iOS SDK](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_integrate_ios.html)
