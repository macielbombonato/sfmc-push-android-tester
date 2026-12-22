#!/usr/bin/env bash
# Abre o celular simulado (emulador Android), compila/instala o app React Native (plugin UNIFICADO
# @sfmc/react-native-*, SDK Marketing Cloud v12) e o inicia.
#
# Uso:
#   ./run-android.sh                 # usa o AVD padrão (ver abaixo)
#   ./run-android.sh NOME_DO_AVD     # escolhe o AVD
#   AVD=NOME ./run-android.sh        # idem, via variável
#   ./run-android.sh --list          # lista os AVDs disponíveis
#   ./run-android.sh --wipe          # APAGA os dados do emulador (inclui as configs salvas no app!)
#
# google-services.json (raiz do repositório): é copiado para android/app/ e lido NO BUILD pelo plugin
# Google Services (é assim que o push/FCM funciona no plugin unificado; não há mais Firebase em runtime).
# O .env (AppID, AccessToken, AppEndpoint, MID, perfil) é enviado ao app a cada execução. O emulador,
# se já estiver no ar, é mantido; o app é fechado e reaberto com a configuração nova.
#
# As configurações digitadas no app ficam no armazenamento do emulador e são MANTIDAS entre
# execuções: este script instala por cima (nunca desinstala) e nunca apaga dados do emulador,
# salvo com --wipe.
set -euo pipefail

cd "$(dirname "$0")"

# google-services.json e .env (opcionais, ignorados pelo git): procurados nesta pasta e, se não
# houver, na raiz do repositório (compartilhados com os outros apps do repositório).
find_shared() { for d in . ..; do [ -f "$d/$1" ] && { echo "$d/$1"; return; }; done; echo ""; }
GS_FILE="$(find_shared google-services.json)"
ENV_FILE="$(find_shared .env)"
PKG="net.bombonato.mcpushtester.rnu"
# Se houver google-services.json, o app usa o mesmo package_name dele (o App ID do Firebase é
# atrelado ao pacote).
if [ -n "$GS_FILE" ]; then
  GS_PKG="$(grep -m1 '"package_name"' "$GS_FILE" | sed -E 's/.*"package_name"[[:space:]]*:[[:space:]]*"([^"]+)".*/\1/')"
  [ -n "$GS_PKG" ] && PKG="$GS_PKG"
fi
ACTIVITY="$PKG/net.bombonato.mcpushtester.rnu.MainActivity"
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
ADB="$ANDROID_HOME/platform-tools/adb"
EMULATOR="$ANDROID_HOME/emulator/emulator"

log() { printf '\033[1;34m▶ %s\033[0m\n' "$*"; }
die() { printf '\033[1;31m✖ %s\033[0m\n' "$*" >&2; exit 1; }

[ -x "$ADB" ] || die "adb não encontrado em $ADB. Instale o Android Studio (ou defina ANDROID_HOME)."
[ -x "$EMULATOR" ] || die "emulator não encontrado em $EMULATOR."
command -v java >/dev/null || die "Java (JDK 17+) não encontrado no PATH."

# local.properties é necessário para o Gradle achar o SDK.
mkdir -p android
if [ ! -f android/local.properties ]; then
  echo "sdk.dir=$ANDROID_HOME" > android/local.properties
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

# 2a) Dependências JS (só na primeira vez).
command -v node >/dev/null || die "Node.js não encontrado no PATH."
[ -d node_modules ] || { log "Instalando dependências JS (npm install)..."; npm install --no-audit --no-fund; }

# 2.0) google-services.json: copiado para android/app/ (ignorado pelo git) — o plugin Google Services o lê no build.
if [ -n "$GS_FILE" ]; then
  cp "$GS_FILE" android/app/google-services.json
  log "google-services.json da raiz será usado no build (pacote $PKG)."
else
  log "AVISO: sem google-services.json — o app compila, mas o push (FCM) não funcionará."
  rm -f android/app/google-services.json
fi

# 2) Compila e instala por cima (preserva as configurações salvas no app).
log "Compilando (JS embutido) e instalando o app React Native..."
(cd android && ./gradlew :app:installDebug -PappPackage="$PKG" --console=plain -q)

# 3) .env (opcional, na raiz, ignorado pelo git): AccessToken, AppID, AppEndpoint, MID.
#     Mesmo modelo do google-services.json: a cada execução os valores atualizam o app.
#     Chaves ausentes/vazias ou ainda com o valor de exemplo (TOKEN, APPID...) são ignoradas.
env_get() {  # lê CHAVE do .env sem executar o arquivo
  grep -E "^[[:space:]]*$1[[:space:]]*=" "$ENV_FILE" | tail -1 | sed -E "s/^[^=]*=[[:space:]]*//; s/[[:space:]]+\$//; s/\r\$//; s/^\"(.*)\"\$/\\1/; s/^'(.*)'\$/\\1/"
}
if [ -n "$ENV_FILE" ]; then
  MC_JSON=""
  add_field() {  # $1=chave do .env  $2=exemplo  $3=campo do JSON
    local v; v="$(env_get "$1" || true)"
    [ -z "$v" ] || [ "$v" = "$2" ] && return 0
    v="${v//\\/\\\\}"; v="${v//\"/\\\"}"
    MC_JSON="${MC_JSON:+$MC_JSON,}\"$3\":\"$v\""
  }
  add_field AppID APPID appId
  add_field AccessToken TOKEN accessToken
  add_field MID MID mid
  add_field AppEndpoint APPENDPOINT serverUrl
  # Cliente/contato (perfil): SUBSCRIBER_KEY, FIRST_NAME (aceita também a grafia FISRT_NAME), LAST_NAME, EMAIL.
  PROFILE_JSON=""
  add_profile() {  # $1=chave do .env  $2=exemplo  $3=campo do JSON
    local v; v="$(env_get "$1" || true)"
    [ -z "$v" ] || [ "$v" = "$2" ] && return 0
    v="${v//\\/\\\\}"; v="${v//\"/\\\"}"
    PROFILE_JSON="${PROFILE_JSON:+$PROFILE_JSON,}\"$3\":\"$v\""
  }
  add_profile SUBSCRIBER_KEY SUBSCRIBER_KEY contactKey
  add_profile FIRST_NAME FIRST_NAME FirstName
  add_profile FISRT_NAME FIRST_NAME FirstName
  add_profile LAST_NAME LAST_NAME LastName
  add_profile EMAIL EMAIL EmailAddress
  [ -z "$PROFILE_JSON" ] || MC_JSON="${MC_JSON:+$MC_JSON,}\"profile\":{$PROFILE_JSON}"
  if [ -n "$MC_JSON" ]; then
    log "Enviando dados do .env para o app..."
    "$ADB" shell am force-stop "$PKG" >/dev/null 2>&1 || true
    "$ADB" shell "run-as $PKG mkdir -p files" >/dev/null 2>&1 || true
    printf '{%s}' "$MC_JSON" | "$ADB" shell "run-as $PKG sh -c 'cat > files/mc-config.json'" \
      || die "Não consegui copiar o .env para o app."
  else
    log ".env encontrado, mas sem valores preenchidos (ainda com os de exemplo) — ignorado."
  fi
fi

# 4) Fecha o app (se estiver aberto) e abre de novo com a configuração atual.
log "Reiniciando o app..."
"$ADB" shell am force-stop "$PKG" >/dev/null 2>&1 || true
"$ADB" shell am start -n "$ACTIVITY" >/dev/null

cat <<EOF

✔ Pronto! O app está aberto no emulador ($AVD_NAME).
  • Config salva no app é mantida entre execuções (use --wipe só se quiser zerar).
  • Log do app:  $ADB logcat | grep MCTesterRNU
  • Pacote do app: $PKG
  • .env (AppID, AccessToken, AppEndpoint, MID, perfil) na raiz: atualiza o app a cada ./run-android.sh.
  • (Firebase) google-services.json na raiz do repositório: lido no build a cada ./run-android.sh.
  • Primeira vez? Aba SDK → preencha → "Salvar e aplicar".
EOF
