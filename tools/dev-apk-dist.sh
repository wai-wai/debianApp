#!/bin/sh
ROOT="${1:-files/rootfs}"
SITE="$ROOT/opt/maccms10"
mkdir -p "$SITE/apk"
P=$(pm path com.agentos.vmprobe 2>/dev/null | sed 's/^package://')
if [ -n "$P" ] && [ -f "$P" ]; then
  cp "$P" "$SITE/apk/agentos.apk"
  chmod 644 "$SITE/apk/agentos.apk"
  echo "apk: copied $(ls -l "$SITE/apk/agentos.apk" | awk '{print $5}') bytes"
else
  echo "apk: pm path failed"
fi