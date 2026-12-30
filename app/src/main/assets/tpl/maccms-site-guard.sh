#!/bin/sh
# AGENTOS-SITE-GUARD-SH 2026123001
# 由 App 的 MaccmsSiteGuard 写入 rootfs 后执行：恢复 mac_group/分类授权 + 搜索索引表自愈 + reload nginx 路由。
OUT=/tmp/agentos-site-guard.log
: > "$OUT"
SQL=/opt/maccms10/agentos-site-guard.sql

MYSQL=""
for m in mysql mariadb /usr/bin/mysql /usr/bin/mariadb; do
  if command -v "$m" >/dev/null 2>&1 || [ -x "$m" ]; then MYSQL="$m"; break; fi
done
TABLE_REPAIRED=0
TABLE_REBUILD=0
AJAXFIX=/opt/maccms10/agentos-fix-ajax-date.php
if [ -f "$AJAXFIX" ]; then
  PHPT=""
  for pb in php /usr/bin/php /usr/bin/php8.2 /usr/bin/php8.1 /usr/bin/php8.0 /usr/bin/php7.4; do
    if command -v "$pb" >/dev/null 2>&1 || [ -x "$pb" ]; then PHPT="$pb"; break; fi
  done
  if [ -n "$PHPT" ]; then
    AF=$("$PHPT" "$AJAXFIX" 2>&1)
    echo "SITE-GUARD-AJAX-DATE $AF" >> "$OUT"
    if echo "$AF" | grep -q "AJAX-DATE-FIX:UPDATED"; then
      echo "SITE-GUARD-AJAX-DATE-FIXED"
    fi
  fi
fi
if [ -n "$MYSQL" ] && [ -f "$SQL" ]; then
  up=0; i=0
  while [ $i -lt 20 ]; do
    if "$MYSQL" -h127.0.0.1 -P3306 -umac -pmac123 -N -e "select 1" >/dev/null 2>&1; then up=1; break; fi
    sleep 1; i=$((i+1))
  done
  if [ $up -eq 1 ]; then
    if "$MYSQL" -h127.0.0.1 -P3306 -umac -pmac123 maccms10 < "$SQL" >> "$OUT" 2>&1; then
      echo "SITE-GUARD-DB-OK"
    else
      echo "SITE-GUARD-DB-FAIL"
    fi
    for t in mac_agentos_search_postings mac_agentos_search_queue mac_agentos_search_meta; do
      EXISTS=$("$MYSQL" -h127.0.0.1 -P3306 -umac -pmac123 maccms10 -N -B -e "SHOW TABLES LIKE '$t'" 2>/dev/null)
      if [ -z "$EXISTS" ]; then continue; fi
      R=$("$MYSQL" -h127.0.0.1 -P3306 -umac -pmac123 maccms10 -N -B -e "CHECK TABLE \`$t\`" 2>&1)
      LAST=$(echo "$R" | awk -F'\t' 'END{print $NF}')
      if [ "$LAST" != "OK" ]; then
        echo "SITE-GUARD-TABLE-BAD $t :: $R" >> "$OUT"
        REP=$("$MYSQL" -h127.0.0.1 -P3306 -umac -pmac123 maccms10 -N -B -e "REPAIR TABLE \`$t\`" 2>&1)
        echo "SITE-GUARD-TABLE-REPAIR $t :: $REP" >> "$OUT"
        R2=$("$MYSQL" -h127.0.0.1 -P3306 -umac -pmac123 maccms10 -N -B -e "CHECK TABLE \`$t\`" 2>&1)
        LAST2=$(echo "$R2" | awk -F'\t' 'END{print $NF}')
        if [ "$LAST2" = "OK" ]; then
          TABLE_REPAIRED=$((TABLE_REPAIRED+1))
        else
          TABLE_REBUILD=1
        fi
      fi
    done
    if [ "$TABLE_REBUILD" -eq 1 ]; then
      "$MYSQL" -h127.0.0.1 -P3306 -umac -pmac123 maccms10 -e "DROP TABLE IF EXISTS \`mac_agentos_search_postings\`, \`mac_agentos_search_queue\`, \`mac_agentos_search_meta\`" >> "$OUT" 2>&1
      echo "SITE-GUARD-TABLE-REBUILD 1" >> "$OUT"
      if command -v curl >/dev/null 2>&1; then
        IR=$(curl -s -m 15 "http://127.0.0.1:8091/vod-search-index.php?action=init" 2>&1)
        echo "SITE-GUARD-TABLE-REINIT $IR" >> "$OUT"
      fi
    else
      echo "SITE-GUARD-TABLE-OK" >> "$OUT"
    fi
  else
    echo "SITE-GUARD-DB-SKIP-NOT-RUNNING"
  fi
else
  echo "SITE-GUARD-DB-SKIP"
fi
if [ "$TABLE_REBUILD" -eq 1 ]; then
  echo "SITE-GUARD-TABLE-REBUILD 1"
elif [ "$TABLE_REPAIRED" -gt 0 ]; then
  echo "SITE-GUARD-TABLE-REPAIR $TABLE_REPAIRED"
else
  echo "SITE-GUARD-TABLE-OK"
fi

NGX=""
for n in nginx /usr/sbin/nginx /usr/bin/nginx; do
  if command -v "$n" >/dev/null 2>&1 || [ -x "$n" ]; then NGX="$n"; break; fi
done
if [ -n "$NGX" ]; then
  if "$NGX" -t >/tmp/agentos-site-guard-nginx.log 2>&1; then
    if "$NGX" -s reload >> "$OUT" 2>&1; then
      echo "SITE-GUARD-NGINX-OK"
    else
      echo "SITE-GUARD-NGINX-SKIP-NOT-RUNNING"
    fi
  else
    echo "SITE-GUARD-NGINX-TEST-FAIL"
  fi
else
  echo "SITE-GUARD-NGINX-SKIP"
fi

rm -rf /opt/maccms10/runtime/temp/* /opt/maccms10/runtime/cache/* 2>/dev/null
echo "SITE-GUARD-DONE"