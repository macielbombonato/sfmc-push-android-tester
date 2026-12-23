# Identidade visual (Salesforce)

Todos os apps usam a mesma identidade, baseada no Lightning Design System:

| Uso | Cor |
|---|---|
| Azul da marca (botões, ícone, abas ativas) | `#0176D3` |
| Azul-marinho (cabeçalho) | `#032D60` |
| Laranja Marketing Cloud (destaque) | `#FE9339` |
| Fundo / cartões | `#F3F3F3` / `#FFFFFF` |
| Sucesso / erro | `#2E844A` / `#BA0517` |

> 📖 **Documentação oficial:** [Salesforce Lightning Design System — Design Tokens](https://www.lightningdesignsystem.com/design-tokens/)

## Logo

`assets/brand-cloud.png` (branco, fundo transparente), `assets/brand-cloud-blue.png` e `assets/icon-1024.png` são uma **nuvem estilizada gerada por `tools/gen-brand.swift`** — não são o arquivo oficial da marca Salesforce (marca registrada). Para usar a arte oficial:

1. Obtenha o logo no portal de marca da sua organização.
2. Substitua os PNGs (mantendo nomes e proporção ~1,6:1 para a nuvem; 1024×1024 sem transparência para o ícone) em:
   `android-native/app/src/main/res/drawable-nodpi/brand_cloud.png`, `ios-native/McPushTester/Assets.xcassets/`, `react-native*/src/assets/brand-cloud.png`, `react-native*/ios/*/Images.xcassets/AppIcon.appiconset/icon-1024.png` e os `mipmap-*` dos três projetos Android.

Para regenerar os ícones: `swift branding/tools/gen-brand.swift /tmp/brand-out` e copie os arquivos.
