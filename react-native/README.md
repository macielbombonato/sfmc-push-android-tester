# MC Push Tester (React Native)

Versão **React Native** do app de teste do Salesforce Marketing Cloud Engagement (MobilePush), para testar em **Android** e **iOS** (no iOS use [`../react-native-ios/run.sh`](../react-native-ios/README.md); manual: [docs/manual-react-native-ios.md](../docs/manual-react-native-ios.md)). Mesmas telas da versão nativa: **Estado** (config ativa, deviceId, token FCM), **SDK**, **Cliente** (contact key, atributos, tags, registro), **Inbox** e **Recursos** (permissão, push, analytics, eventos, log).

- React Native 0.81 (arquitetura antiga, não exige NDK) + plugin oficial `react-native-marketingcloudsdk@9.0.0` (SDK nativo 9.0.x).
- A configuração do SDK é feita no código nativo (`McState.kt`), pois o plugin não configura pelo JS; o JS conversa com ele pela ponte `McBridge`.

## Executar

```bash
./run.sh              # abre o emulador (ou reaproveita), compila com JS embutido, instala e abre
./run.sh NOME_DO_AVD  # escolhe o AVD  |  ./run.sh --list  |  ./run.sh --wipe
```

Requisitos: Android Studio (SDK + AVD), JDK 17+, Node 20+. Na primeira vez o script roda `npm install`. Não precisa do Metro: o bundle JS vai dentro do APK de debug.

`.env` e `google-services.json` na **raiz do repositório** (ignorados pelo git) são lidos a cada `./run.sh`, exatamente como na versão nativa (veja o [README global](../README.md)).

## Observações

- O pacote segue o `package_name` do `google-services.json`; sem ele, usa `net.bombonato.mcpushtester.rn`. Se for o mesmo pacote da versão nativa, uma instalação substitui a outra (as duas usam a mesma chave de debug `~/.android/debug.keystore`); os dados salvos do app são compartilhados pelo pacote.
- Alterações de SDK exigem reiniciar o processo ("Salvar e aplicar" faz isso).
- Log: `adb logcat | grep -i mctester`.
