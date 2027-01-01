#!/usr/bin/env bash
# Keep Bunch's SUPABASE_URL (and optionally a DDNS AAAA record / debug APK) in sync
# with this host's global IPv6 address on BUNCH_IPV6_IFACE.
#
# Optional environment (put secrets in ~/.config/bunch-ipv6.env, chmod 600):
#   BUNCH_IPV6_IFACE=wlo1       interface to watch (default: wlo1)
#   BUNCH_IPV6_PORT=54321       Supabase API port (default: 54321)
#   BUNCH_REBUILD_APK=1         rebuild debug APK when the address changes
#   BUNCH_DUCKDNS_DOMAIN=...    DuckDNS hostname (without .duckdns.org)
#   BUNCH_DUCKDNS_TOKEN=...     DuckDNS token
#   BUNCH_CF_TOKEN=...          Cloudflare API token (DNS edit permission)
#   BUNCH_CF_ZONE=...           Cloudflare zone ID
#   BUNCH_CF_RECORD=...         Cloudflare AAAA record ID
#   BUNCH_CF_NAME=...           Cloudflare record name (e.g. bunch.example.com)
#
# Usage: bunch-ipv6-watch.sh [--once]

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${BUNCH_ENV_FILE:-$ROOT_DIR/.env}"
STATE_DIR="${XDG_STATE_HOME:-$HOME/.local/state}/bunch-ipv6"
STATE_FILE="$STATE_DIR/address"
LOG_FILE="$STATE_DIR/watch.log"
INTERFACE="${BUNCH_IPV6_IFACE:-wlo1}"
PORT="${BUNCH_IPV6_PORT:-54321}"

mkdir -p "$STATE_DIR"
touch "$LOG_FILE"

log() { printf '%s %s\n' "$(date -Is)" "$*" >> "$LOG_FILE"; }

current_address() {
  if [[ -n "${BUNCH_TEST_ADDR:-}" ]]; then
    printf '%s\n' "$BUNCH_TEST_ADDR"
    return
  fi
  ip -6 -o addr show dev "$INTERFACE" scope global |
    awk '{print $4}' | cut -d/ -f1 |
    grep -v -E '^(fe80|::1)' | head -n 1 || true
}

endpoint_url() {
  local addr="$1"
  if [[ -n "${BUNCH_DUCKDNS_DOMAIN:-}" ]]; then
    printf 'http://%s.duckdns.org:%s\n' "$BUNCH_DUCKDNS_DOMAIN" "$PORT"
  elif [[ -n "${BUNCH_CF_NAME:-}" && "${BUNCH_CF_NAME}" != "@" ]]; then
    printf 'http://%s:%s\n' "$BUNCH_CF_NAME" "$PORT"
  else
    printf 'http://[%s]:%s\n' "$addr" "$PORT"
  fi
}

update_env() {
  local addr="$1" url line
  url="$(endpoint_url "$addr")"
  if [[ ! -f "$ENV_FILE" ]]; then
    log "ERROR: $ENV_FILE not found"
    return 1
  fi
  if grep -q '^SUPABASE_URL=' "$ENV_FILE"; then
    line="$(grep '^SUPABASE_URL=' "$ENV_FILE" | head -n 1)"
    if [[ "$line" != "SUPABASE_URL=$url" ]]; then
      sed -i "s|^SUPABASE_URL=.*|SUPABASE_URL=$url|" "$ENV_FILE"
      log "updated $ENV_FILE -> $url"
    fi
  else
    printf 'SUPABASE_URL=%s\n' "$url" >> "$ENV_FILE"
    log "added SUPABASE_URL=$url to $ENV_FILE"
  fi
}

update_duckdns() {
  local addr="$1" response
  [[ -n "${BUNCH_DUCKDNS_DOMAIN:-}" && -n "${BUNCH_DUCKDNS_TOKEN:-}" ]] || return 0
  response="$(curl -fsS --max-time 15 \
    "https://www.duckdns.org/update?domains=${BUNCH_DUCKDNS_DOMAIN}&token=${BUNCH_DUCKDNS_TOKEN}&ipv6=${addr}")"
  if [[ "$response" == "OK" ]]; then
    log "DuckDNS ${BUNCH_DUCKDNS_DOMAIN}.duckdns.org -> $addr"
  elif [[ "$response" == *"not updated"* ]]; then
    log "DuckDNS already points at $addr"
  else
    log "ERROR: DuckDNS update returned: $response"
  fi
}

update_cloudflare() {
  local addr="$1" response
  [[ -n "${BUNCH_CF_TOKEN:-}" && -n "${BUNCH_CF_ZONE:-}" && -n "${BUNCH_CF_RECORD:-}" ]] || return 0
  response="$(curl -fsS --max-time 15 -X PUT \
    "https://api.cloudflare.com/client/v4/zones/${BUNCH_CF_ZONE}/dns_records/${BUNCH_CF_RECORD}" \
    -H "Authorization: Bearer ${BUNCH_CF_TOKEN}" \
    -H 'Content-Type: application/json' \
    --data "{\"type\":\"AAAA\",\"name\":\"${BUNCH_CF_NAME:-@}\",\"content\":\"${addr}\",\"ttl\":60}")"
  if grep -q '"success":true' <<< "$response"; then
    log "Cloudflare ${BUNCH_CF_NAME:-@} AAAA -> $addr"
  else
    log "ERROR: Cloudflare update failed: $response"
  fi
}

rebuild_apk() {
  [[ "${BUNCH_REBUILD_APK:-0}" == "1" ]] || return 0
  log "rebuilding debug APK..."
  (cd "$ROOT_DIR" && ./gradlew assembleDebug -q >> "$LOG_FILE" 2>&1) \
    && log "debug APK rebuilt" || log "ERROR: APK rebuild failed"
}

check_once() {
  local addr previous
  addr="$(current_address)"
  [[ -n "$addr" ]] || { log "no global IPv6 on $INTERFACE yet"; return 0; }
  previous="$(cat "$STATE_FILE" 2>/dev/null || true)"
  if [[ "$addr" == "$previous" ]]; then
    return 0
  fi
  log "IPv6 changed: ${previous:-none} -> $addr"
  update_env "$addr"
  update_duckdns "$addr"
  update_cloudflare "$addr"
  rebuild_apk
  printf '%s\n' "$addr" > "$STATE_FILE"
}

if [[ "${1:-}" == "--once" ]]; then
  check_once
  exit 0
fi

log "watching $INTERFACE (port $PORT)"
while true; do
  check_once || log "check failed, will retry"
  sleep 30
done
