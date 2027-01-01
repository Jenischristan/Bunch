#!/usr/bin/env bash
# Give the local Droidloom cell outbound IPv6 via this host (ULA + NAT66),
# including re-applying Droidloom supervisor's nftables allow rules if they reset.
# Runs as root (installed via /etc/systemd/system/bunch-droidloom-ipv6.service).

set -u

HOST_IF="${BUNCH_DROIDLOOM_HOST_IF:-dlh1000}"
WAN_IF="${BUNCH_DROIDLOOM_WAN_IF:-wlo1}"
ULA_PREFIX="fd00:b00c::/64"
HOST_ADDR="fd00:b00c::1"
CELL_ADDR="fd00:b00c::2"
CELL_TABLE="1002" # Android netd's "wlan0" routing table

log() { printf '%s %s\n' "$(date -Is)" "$*" >> /var/log/bunch-droidloom-ipv6.log; }

cell_pid() {
  local p
  for p in $(pgrep -f '/vendor/bin/droidloom-lmkd-compat' || true); do
    if [[ "$(readlink "/proc/$p/ns/net")" != "$(readlink /proc/self/ns/net)" ]]; then
      printf '%s\n' "$p"
      return 0
    fi
  done
  return 1
}

while true; do
  if ip link show "$HOST_IF" >/dev/null 2>&1 && pid="$(cell_pid)"; then
    sysctl -q -w net.ipv6.conf.all.forwarding=1

    ip -6 addr show dev "$HOST_IF" | grep -q "$HOST_ADDR" \
      || { ip -6 addr add "$HOST_ADDR/64" dev "$HOST_IF"; log "added $HOST_ADDR to $HOST_IF"; }

    ip6tables -t nat -C POSTROUTING -s "$ULA_PREFIX" -o "$WAN_IF" -j MASQUERADE 2>/dev/null \
      || { ip6tables -t nat -A POSTROUTING -s "$ULA_PREFIX" -o "$WAN_IF" -j MASQUERADE; log "added NAT66 masquerade"; }

    if nft list chain inet droidloom_u1000 input >/dev/null 2>&1; then
      nft list chain inet droidloom_u1000 input | grep -q "ip6 saddr $ULA_PREFIX accept" \
        || { nft insert rule inet droidloom_u1000 input iifname "$HOST_IF" ip6 saddr "$ULA_PREFIX" accept; log "allowed IPv6 input"; }
      nft list chain inet droidloom_u1000 forward | grep -q "ip6 saddr $ULA_PREFIX accept" \
        || { nft insert rule inet droidloom_u1000 forward iifname "$HOST_IF" ip6 saddr "$ULA_PREFIX" accept; log "allowed IPv6 forward out"; }
      nft list chain inet droidloom_u1000 forward | grep -q "ip6 daddr $ULA_PREFIX ct state established,related accept" \
        || { nft insert rule inet droidloom_u1000 forward oifname "$HOST_IF" ip6 daddr "$ULA_PREFIX" ct state established,related accept; log "allowed IPv6 forward in"; }
    fi

    nsenter -n -t "$pid" ip -6 addr show dev wlan0 | grep -q "$CELL_ADDR" \
      || { nsenter -n -t "$pid" ip -6 addr add "$CELL_ADDR/64" dev wlan0; log "added $CELL_ADDR to Droidloom wlan0"; }

    nsenter -n -t "$pid" ip -6 route show default | grep -q "$HOST_ADDR" \
      || { nsenter -n -t "$pid" ip -6 route replace default via "$HOST_ADDR" dev wlan0; log "added main IPv6 default route in Droidloom"; }

    nsenter -n -t "$pid" ip -6 route show table "$CELL_TABLE" | grep -q "^default via $HOST_ADDR" \
      || { nsenter -n -t "$pid" ip -6 route replace default via "$HOST_ADDR" dev wlan0 table "$CELL_TABLE"; log "added table $CELL_TABLE IPv6 default route in Droidloom"; }
  fi
  sleep 30
done
