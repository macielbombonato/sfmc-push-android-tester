# MC Push Tester (React Native — iOS)

Esta pasta contém só o `run.sh` que abre o **simulador iOS** com o app React Native. O código fica em [`../react-native`](../react-native/README.md) (projeto único para Android e iOS; a parte iOS está em `react-native/ios/`).

```bash
./run.sh                 # simulador + build Release (JS embutido) + app
./run.sh "iPhone 17"     # escolhe o simulador  |  ./run.sh --list
./run.sh --push          # push LOCAL de teste  |  ./run.sh --wipe
```

Requisitos: macOS, Xcode, Node 20+, Homebrew (instala o CocoaPods se faltar). A primeira execução baixa pods e demora mais. O `.env` da raiz é lido a cada execução ([README global](../README.md)).

Limites: o simulador valida inicialização do SDK e token APNs; push real exige APNs configurado no Marketing Cloud e device físico.

📖 Manual completo: [docs/manual-react-native-ios.md](../docs/manual-react-native-ios.md) · [Documentação oficial: React Native Plugin](https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/mc_engagement_development_frameworks_react_native.html)
