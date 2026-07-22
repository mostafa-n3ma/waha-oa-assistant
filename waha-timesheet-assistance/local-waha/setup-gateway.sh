#!/bin/zsh
set -euo pipefail

DOCKER_BIN="/Applications/Docker.app/Contents/Resources/bin/docker"
CONTAINER_NAME="waha-timesheet-gateway"
SESSION_VOLUME="waha-timesheet-sessions"
API_KEY_SERVICE="com.mostafanema.wahatimesheet.waha-api-key"
DASHBOARD_PASSWORD_SERVICE="com.mostafanema.wahatimesheet.waha-dashboard-password"

if "$DOCKER_BIN" container inspect "$CONTAINER_NAME" >/dev/null 2>&1; then
  echo "Container $CONTAINER_NAME already exists; setup was not changed."
  exit 2
fi

API_KEY="$(openssl rand -hex 32)"
API_KEY_HASH="$(printf '%s' "$API_KEY" | shasum -a 512 | awk '{print $1}')"
DASHBOARD_PASSWORD="$(openssl rand -hex 24)"

security add-generic-password -U -a local -s "$API_KEY_SERVICE" -w "$API_KEY" >/dev/null
security add-generic-password -U -a local -s "$DASHBOARD_PASSWORD_SERVICE" -w "$DASHBOARD_PASSWORD" >/dev/null

"$DOCKER_BIN" volume create "$SESSION_VOLUME" >/dev/null
"$DOCKER_BIN" run -d \
  --name "$CONTAINER_NAME" \
  --restart unless-stopped \
  --publish 127.0.0.1:3000:3000 \
  --env "WAHA_API_KEY=sha512:$API_KEY_HASH" \
  --env "WAHA_DASHBOARD_USERNAME=waha" \
  --env "WAHA_DASHBOARD_PASSWORD=$DASHBOARD_PASSWORD" \
  --env "WHATSAPP_DEFAULT_ENGINE=GOWS" \
  --env "WAHA_PRINT_QR=false" \
  --volume "$SESSION_VOLUME:/app/.sessions" \
  devlikeapro/waha:arm

echo "Created $CONTAINER_NAME with localhost-only API access and persistent sessions."
