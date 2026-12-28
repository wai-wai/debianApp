#!/bin/sh
# AGENTOS-SITE-GUARD-SH 2026122802
# 由 App 的 MaccmsSiteGuard 写入 rootfs 后执行：恢复 mac_group/分类授权 + reload nginx 路由。
OUT=/tmp/agentos-site-guard.log
: > "$OUT"
SQL=/opt/maccms10/agentos-site-guard.sql

MYSQL=""
for m in mysql mariadb /usr/bin/mysql /usr/bin/mariadb; do
  if command -v "$m" >/dev/null 2>&1 || [ -x "$m" ]; then MYSQL="$m"; break; fi
done
if [ -n "$MYSQL" ] && [ -f "$SQL" ]; then
  # 启动自愈时 App 往往比服务早就绪：先最多等 20 秒数据库端口，避免一次连接失败就判死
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
  else
    echo "SITE-GUARD-DB-SKIP-NOT-RUNNING"
  fi
else
  echo "SITE-GUARD-DB-SKIP"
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
      # 服务还没起时没有 master 进程可 reload；等 start-all.sh 起 nginx 时会直接读已打补丁的配置
      echo "SITE-GUARD-NGINX-SKIP-NOT-RUNNING"
    fi
  else
    echo "SITE-GUARD-NGINX-TEST-FAIL"
  fi
else
  echo "SITE-GUARD-NGINX-SKIP"
fi

# 清 PHP 模板/模型缓存，避免旧的会员入口 HTML 继续命中缓存
rm -rf /opt/maccms10/runtime/temp/* /opt/maccms10/runtime/cache/* 2>/dev/null
echo "SITE-GUARD-DONE"