#!/usr/bin/env bash
# Abre o celular simulado (emulador Android), compila/instala o app e o inicia.
#
# Uso:
#   ./run.sh                 # usa o AVD padrão (ver abaixo)
#   ./run.sh NOME_DO_AVD     # escolhe o AVD
#   AVD=NOME ./run.sh        # idem, via variável
#   ./run.sh --list          # lista os AVDs disponíveis
#   ./run.sh --wipe          # APAGA os dados do emulador (inclui as configs salvas no app!)
#
# As configurações digitadas no app ficam no armazenamento do emulador e são MANTIDAS entre
# execuções: este script instala por cima (nunca desinstala) e nunca apaga dados do emulador,
# salvo com --wipe.
set -euo pipefail

cd "$(dirname "$0")"

PKG="net.bombonato.mcpushtester"
ACTIVITY="$PKG/.MainActivity"
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
ADB="$ANDROID_HOME/platform-tools/adb"
EMULATOR="$ANDROID_HOME/emulator/emulator"

log() { printf '\033[1;34m▶ %s\033[0m\n' "$*"; }
die() { printf '\033[1;31m✖ %s\033[0m\n' "$*" >&2; exit 1; }

[ -x "$ADB" ] || die "adb não encontrado em $ADB. Instale o Android Studio (ou defina ANDROID_HOME)."
[ -x "$EMULATOR" ] || die "emulator não encontrado em $EMULATOR."
command -v java >/dev/null || die "Java (JDK 17+) não encontrado no PATH."

# local.properties é necessário para o Gradle achar o SDK.
if [ ! -f local.properties ]; then
  echo "sdk.dir=$ANDROID_HOME" > local.properties
fi

WIPE=""
ARG_AVD=""
for a in "$@"; do
  case "$a" in
    --list) "$EMULATOR" -list-avds; exit 0 ;;
    --wipe) WIPE="-wipe-data" ;;
    *) ARG_AVD="$a" ;;
  esac
done

# Escolha do AVD: argumento > $AVD > Pixel_4_XL (se existir) > primeiro da lista.
AVDS="$("$EMULATOR" -list-avds | grep -v '^INFO' || true)"
[ -n "$AVDS" ] || die "Nenhum AVD. Crie um no Android Studio: Device Manager → Create Device (imagem 'Google Play')."
AVD_NAME="${ARG_AVD:-${AVD:-}}"
if [ -z "$AVD_NAME" ]; then
  if echo "$AVDS" | grep -qx "Pixel_4_XL"; then AVD_NAME="Pixel_4_XL"; else AVD_NAME="$(echo "$AVDS" | head -1)"; fi
fi
echo "$AVDS" | grep -qx "$AVD_NAME" || die "AVD '$AVD_NAME' não existe. Disponíveis:"$'\n'"$AVDS"

# 1) Emulador: reaproveita se já estiver rodando.
"$ADB" start-server >/dev/null 2>&1 || true
if "$ADB" devices | grep -q "^emulator-.*device$"; then
  log "Emulador já está rodando — reaproveitando."
else
  log "Abrindo o celular simulado ($AVD_NAME)..."
  nohup "$EMULATOR" -avd "$AVD_NAME" -no-snapshot-save $WIPE >/tmp/mc-push-emulator.log 2>&1 &
  "$ADB" wait-for-device
fi

log "Aguardando o Android terminar de iniciar..."
for _ in $(seq 1 120); do
  [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break
  sleep 3
done
[ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] \
  || die "O emulador não terminou de iniciar. Veja /tmp/mc-push-emulator.log"
"$ADB" shell input keyevent 82 >/dev/null 2>&1 || true   # destrava a tela

# 2) Compila e instala por cima (preserva as configurações salvas no app).
log "Compilando e instalando o app..."
./gradlew :app:installDebug --console=plain -q

# 3) Abre o app.
log "Abrindo o app..."
"$ADB" shell am start -n "$ACTIVITY" >/dev/null

cat <<EOF

✔ Pronto! O app está aberto no emulador ($AVD_NAME).
  • Config salva no app é mantida entre execuções (use --wipe só se quiser zerar).
  • Log do app:  $ADB logcat | grep MCTester
  • Primeira vez? Aba SDK → preencha → "Salvar e aplicar".
EOF
