#!/usr/bin/env bash
# [React Native UNIFICADO] Abre o iPhone simulado (iOS Simulator), compila/instala o app e o inicia.
# Usa o Unified SDK (@sfmc/react-native-*). Projeto: esta pasta (react-native-unified), parte iOS.
#
# Uso:
#   ./run-ios.sh                    # usa o simulador padrão (iPhone 17 Pro, ou o 1º iPhone disponível)
#   ./run-ios.sh "iPhone 17"        # escolhe o simulador pelo nome
#   SIM="iPhone 17" ./run-ios.sh    # idem, via variável
#   ./run-ios.sh --list             # lista os simuladores disponíveis
#   ./run-ios.sh --push             # envia um push LOCAL de teste ao app (xcrun simctl push) e sai
#   ./run-ios.sh --wipe             # desinstala o app (APAGA as configs salvas nele)
#
# Se existir um .env na raiz do repositório, os valores (AppID, AccessToken, AppEndpoint, MID,
# SUBSCRIBER_KEY, FIRST_NAME/FISRT_NAME, LAST_NAME, EMAIL) são injetados no app a cada execução
# (variável de ambiente do processo; nada é gravado em arquivo). Se o simulador já estiver no ar,
# ele é mantido; o app é fechado e reaberto com a configuração nova.
# As configurações digitadas no app ficam em UserDefaults do simulador e são MANTIDAS entre execuções
# (o script instala por cima e nunca apaga dados, salvo com --wipe).
#
# Requisitos: macOS + Xcode (com o runtime de iOS), Node.js e CocoaPods (instalado via Homebrew se faltar).
set -euo pipefail
cd "$(dirname "$0")"

BUNDLE_ID="net.bombonato.mcpushtester.rnu"
RN_DIR="$(pwd)"
log() { printf '\033[1;34m▶ %s\033[0m\n' "$*"; }
die() { printf '\033[1;31m✖ %s\033[0m\n' "$*" >&2; exit 1; }

command -v xcrun >/dev/null || die "Xcode não encontrado. Instale o Xcode pela App Store e rode: sudo xcode-select -s /Applications/Xcode.app"

find_shared() { for d in . ..; do [ -f "$d/$1" ] && { echo "$d/$1"; return; }; done; echo ""; }
ENV_FILE="$(find_shared .env)"

sim_list() { xcrun simctl list devices available | grep -E "iPhone|iPad" || true; }

# --- escolhe o simulador -----------------------------------------------------------------------
if [ "${1:-}" = "--list" ]; then sim_list; exit 0; fi
MODE=run
case "${1:-}" in --push) MODE=push; shift;; --wipe) MODE=wipe; shift;; esac
WANT="${1:-${SIM:-iPhone 17 Pro}}"

UDID="$(xcrun simctl list devices available -j | python3 -I -c '
import json,sys
want=sys.argv[1]; d=json.load(sys.stdin)["devices"]
cands=[(rt,x) for rt,l in d.items() if "iOS" in rt for x in l if x.get("isAvailable")]
def key(c): return c[0]
exact=[c for c in cands if c[1]["name"]==want]
pool=exact or [c for c in cands if c[1]["name"].startswith("iPhone")]
pool.sort(key=key)
print(pool[-1][1]["udid"] if pool else "")
' "$WANT")"
[ -n "$UDID" ] || die "Nenhum simulador iOS disponível. Instale um runtime em Xcode > Settings > Components."
SIM_NAME="$(xcrun simctl list devices available | grep "$UDID" | sed -E 's/ \(.*//; s/^ +//')"

boot_sim() {
  local state; state="$(xcrun simctl list devices | grep "$UDID" | sed -E 's/.*\(([A-Za-z]+)\)[[:space:]]*$/\1/')"
  if [ "$state" = "Booted" ]; then log "Simulador já no ar ($SIM_NAME) — mantido."
  else log "Iniciando simulador $SIM_NAME..."; xcrun simctl boot "$UDID"; fi
  # Garante que a janela do simulador esteja aberta e na frente, mesmo se o aparelho já estava "Booted" sem janela.
  # Xcode <= 26: Simulator.app. Xcode 27+: o Simulator foi incorporado ao DeviceHub.app.
  DEV_DIR="$(xcode-select -p 2>/dev/null)"; XCAPPS="${DEV_DIR%/Developer}/Applications"
  SIM_APP=""
  for c in "$DEV_DIR/Applications/Simulator.app" "$XCAPPS/Simulator.app" "$XCAPPS/DeviceHub.app"; do
    [ -d "$c" ] && { SIM_APP="$c"; break; }
  done
  [ -n "$SIM_APP" ] || die "Não encontrei o app do simulador (Simulator.app / DeviceHub.app) no Xcode ativo ($DEV_DIR)."
  SIM_PROC="$(basename "$SIM_APP" .app)"
  if ! pgrep -x "$SIM_PROC" >/dev/null; then
    log "Abrindo $SIM_PROC..."
    open -a "$SIM_APP" || die "Não consegui abrir $SIM_APP."
    for _ in $(seq 1 30); do pgrep -x "$SIM_PROC" >/dev/null && break; sleep 1; done
  fi
  open -a "$SIM_APP" --args -CurrentDeviceUDID "$UDID" >/dev/null 2>&1 || true
  osascript -e "tell application \"$SIM_PROC\" to activate" >/dev/null 2>&1 || true
  xcrun simctl bootstatus "$UDID" -b >/dev/null
}

if [ "$MODE" = "wipe" ]; then
  xcrun simctl uninstall "$UDID" "$BUNDLE_ID" 2>/dev/null && log "App desinstalado (configs apagadas)." || log "App não estava instalado."
  exit 0
fi

if [ "$MODE" = "push" ]; then
  boot_sim
  PAYLOAD="$(mktemp -t mcpush).apns"
  cat > "$PAYLOAD" <<JSON
{ "aps": { "alert": { "title": "Teste local", "body": "Push de teste via simctl (não passa pelo Marketing Cloud)" }, "sound": "default" } }
JSON
  xcrun simctl push "$UDID" "$BUNDLE_ID" "$PAYLOAD"
  rm -f "$PAYLOAD"
  log "Push local enviado. Observação: ele NÃO passa pelo APNs/Marketing Cloud (veja docs/manual-react-native-unified.md)."
  exit 0
fi

# --- dependências (npm + CocoaPods) --------------------------------------------------------------
[ -d "$RN_DIR/node_modules" ] || { log "Instalando dependências npm..."; (cd "$RN_DIR" && npm install); }
if ! command -v pod >/dev/null; then
  command -v brew >/dev/null || die "CocoaPods não encontrado e o Homebrew também não. Instale: https://brew.sh e depois 'brew install cocoapods'."
  log "Instalando CocoaPods via Homebrew..."; brew install cocoapods
fi
if [ ! -d "$RN_DIR/ios/Pods" ] || [ "$RN_DIR/package.json" -nt "$RN_DIR/ios/Podfile.lock" ] || [ "$RN_DIR/ios/Podfile" -nt "$RN_DIR/ios/Podfile.lock" ]; then
  log "Instalando pods (pode levar alguns minutos na primeira vez)..."
  (cd "$RN_DIR/ios" && LANG=en_US.UTF-8 pod install --repo-update) || die "pod install falhou."
fi

boot_sim

log "Compilando (Release: o JavaScript já vai embutido, não precisa do Metro)..."
(cd "$RN_DIR/ios" && xcodebuild -workspace McPushTesterRNU.xcworkspace -scheme McPushTesterRNU -configuration Release \
  -sdk iphonesimulator -destination "id=$UDID" -derivedDataPath build \
  CODE_SIGN_IDENTITY=- CODE_SIGNING_REQUIRED=NO -quiet build) \
  || die "Falha na compilação. Rode o xcodebuild sem '-quiet' (veja o manual) para detalhes."
APP="$RN_DIR/ios/build/Build/Products/Release-iphonesimulator/McPushTesterRNU.app"
[ -d "$APP" ] || die "App compilado não encontrado em $APP"

log "Instalando no simulador..."
xcrun simctl terminate "$UDID" "$BUNDLE_ID" >/dev/null 2>&1 || true
xcrun simctl install "$UDID" "$APP"

# --- injeta o .env (mesmo modelo do Android) ---------------------------------------------------
env_get() {
  grep -E "^[[:space:]]*$1[[:space:]]*=" "$ENV_FILE" | tail -1 | sed -E "s/^[^=]*=[[:space:]]*//; s/[[:space:]]+\$//; s/\r\$//; s/^\"(.*)\"\$/\\1/; s/^'(.*)'\$/\\1/"
}
MC_JSON=""; PROFILE_JSON=""
add() {  # $1=var alvo (MC_JSON|PROFILE_JSON) $2=chave do .env $3=exemplo $4=campo do JSON
  local v; v="$(env_get "$2" || true)"
  [ -z "$v" ] || [ "$v" = "$3" ] && return 0
  v="${v//\\/\\\\}"; v="${v//\"/\\\"}"
  printf -v "$1" '%s' "${!1:+${!1},}\"$4\":\"$v\""
}
if [ -n "$ENV_FILE" ]; then
  add MC_JSON AppID APPID appId
  add MC_JSON AccessToken TOKEN accessToken
  add MC_JSON MID MID mid
  add MC_JSON AppEndpoint APPENDPOINT serverUrl
  add PROFILE_JSON SUBSCRIBER_KEY SUBSCRIBER_KEY contactKey
  add PROFILE_JSON FIRST_NAME FIRST_NAME FirstName
  add PROFILE_JSON FISRT_NAME FIRST_NAME FirstName
  add PROFILE_JSON LAST_NAME LAST_NAME LastName
  add PROFILE_JSON EMAIL EMAIL EmailAddress
  [ -z "$PROFILE_JSON" ] || MC_JSON="${MC_JSON:+$MC_JSON,}\"profile\":{$PROFILE_JSON}"
fi

log "Abrindo o app..."
if [ -n "$MC_JSON" ]; then
  log "Enviando dados do .env para o app..."
  SIMCTL_CHILD_MC_CONFIG_B64="$(printf '{%s}' "$MC_JSON" | base64 | tr -d '\n')" \
    xcrun simctl launch "$UDID" "$BUNDLE_ID" >/dev/null
else
  xcrun simctl launch "$UDID" "$BUNDLE_ID" >/dev/null
fi
log "Pronto! App rodando em $SIM_NAME. Configurações já salvas no app são mantidas."
