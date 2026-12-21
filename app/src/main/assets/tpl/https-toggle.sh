#!/bin/sh
# 3.4.89：HTTPS + SSL 一键联动（App 内「HTTPS 与证书」卡 / 影视站、Caddy 详情页共用）。
# 用法：https-toggle.sh on [局域网IP] | off
#
# on ：① 用同一套本地 CA 重新签发服务器证书（SAN 含当前 IP）
#      ② 装了 nginx + 影视站时铺 8090/8443 门户 + 8444 影视站 HTTPS
#      ③ 装了 Caddy 时在 Caddyfile 里挂 8448 HTTPS 统一导航页（同一张证书）并重启
# off：撤掉 nginx 门户软链 + 去掉 Caddy 8448 配置并重启；8091 / 8088 照旧。
set -u
export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
MODE="${1:-on}"
IP="${2:-}"
D=/etc/nginx

nginx_reload() {
  (nginx -s reload 2>/dev/null || kill -HUP "$(cat /run/nginx.pid 2>/dev/null)" 2>/dev/null \
    || kill -HUP "$(pgrep -f 'nginx: mast[e]r' | head -n 1)" 2>/dev/null)
  sleep 2
}

restart_caddy() {
  # $1=ensure 时即使当前没在跑也拉起来（开启 HTTPS 后统一导航应当可达）
  [ -f /opt/caddy/serve.sh ] || return 0
  p=$(cat /tmp/agentos-svc-8088.pid 2>/dev/null)
  if [ "${1:-}" = "ensure" ] || { [ -n "$p" ] && kill -0 "$p" 2>/dev/null; }; then
    if [ -n "$p" ] && kill -0 "$p" 2>/dev/null; then
      kill -9 "$p" 2>/dev/null
      sleep 1
    fi
    export HOME=/root
    ( cd /opt/caddy && setsid ./serve.sh </dev/null >/tmp/agentos-svc-8088.log 2>&1 & echo $! > /tmp/agentos-svc-8088.pid )
    sleep 2
    echo "Caddy 门户已重启"
  else
    echo "Caddy 当前没在跑，下次启动会直接带新配置"
  fi
}

if [ "$MODE" = "on" ]; then
  mkdir -p "$D/agentos-tls" "$D/snippets" "$D/sites-available" /opt/portal
  cp -f /tmp/agentos-maccms-tls-gen.sh /usr/local/sbin/agentos-tls-gen.sh 2>/dev/null
  chmod 755 /usr/local/sbin/agentos-tls-gen.sh 2>/dev/null
  if [ ! -f /usr/local/sbin/agentos-tls-gen.sh ]; then
    echo "缺少证书脚本（回 App 重新点一次 HTTPS）"; exit 1
  fi
  if [ -n "$IP" ]; then
    sh /usr/local/sbin/agentos-tls-gen.sh --ip "$IP" || { echo "证书没生成，没动任何入口"; exit 1; }
  else
    sh /usr/local/sbin/agentos-tls-gen.sh || { echo "证书没生成，没动任何入口"; exit 1; }
  fi

  # 顺手把 CA 也放进 Caddy 门户目录：https://<ip>:8448/agentos-ca.crt 可直接下载
  mkdir -p /opt/caddy/www 2>/dev/null
  cp -f "$D/agentos-tls/ca.crt" /opt/caddy/www/agentos-ca.crt 2>/dev/null

  if command -v nginx >/dev/null 2>&1 && [ -f "$D/sites-enabled/maccms.conf" ]; then
    cp -f "$D/sites-enabled/maccms.conf" /tmp/maccms.conf.bak 2>/dev/null
    cp -f /tmp/agentos-maccms-shared.conf "$D/snippets/maccms-shared.conf"
    cp -f /tmp/agentos-maccms-site.conf "$D/sites-enabled/maccms.conf"
    cp -f /tmp/agentos-portal.conf "$D/sites-available/agentos-portal.conf"
    cp -f /tmp/agentos-portal-index.html /opt/portal/index.html
    ln -sfn ../sites-available/agentos-portal.conf "$D/sites-enabled/agentos-portal.conf"
    if nginx -t >/tmp/tls-nginx-test.log 2>&1; then
      echo NGINX-CONF-OK
      nginx_reload
      curl -k -s -o /dev/null -w '门户 https 自测 %{http_code}\n' --max-time 4 https://127.0.0.1:8443/
      curl -k -s -o /dev/null -w '影视站 https 自测 %{http_code}\n' --max-time 4 https://127.0.0.1:8444/
    else
      rm -f "$D/sites-enabled/agentos-portal.conf"
      cp -f /tmp/maccms.conf.bak "$D/sites-enabled/maccms.conf" 2>/dev/null
      nginx -t >/dev/null 2>&1 && echo "nginx 配置没过，已回滚（影视站 8091 照旧）"
      tail -n 6 /tmp/tls-nginx-test.log
    fi
  else
    echo "没装影视站 / nginx，跳过 8090 / 8443 / 8444"
  fi

  if [ -f /opt/caddy/Caddyfile ]; then
    cp -f /tmp/agentos-caddy-tls.sh /opt/caddy/tls-toggle.sh
    chmod 755 /opt/caddy/tls-toggle.sh
    if sh /opt/caddy/tls-toggle.sh on; then
      restart_caddy ensure
      curl -s -o /dev/null -w '导航页 http 自测 %{http_code}\n' --max-time 3 http://127.0.0.1:8088/
      curl -k -s -o /dev/null -w '导航页 https 自测 %{http_code}\n' --max-time 4 https://127.0.0.1:8448/
    fi
  else
    echo "没装 Caddy 网站服务器，跳过统一门户 8448"
  fi
  echo HTTPS-ON
else
  if [ -L "$D/sites-enabled/agentos-portal.conf" ] || [ -f "$D/sites-enabled/agentos-portal.conf" ]; then
    rm -f "$D/sites-enabled/agentos-portal.conf"
    command -v nginx >/dev/null 2>&1 && nginx_reload
    echo "已撤掉 nginx 门户 8090 / 8443 / 8444"
  fi
  if [ -f /opt/caddy/Caddyfile ]; then
    # 每次关闭都用 App 里最新脚本覆盖旧的，避免旧版脚本去不干净 8448 块
    cp -f /tmp/agentos-caddy-tls.sh /opt/caddy/tls-toggle.sh 2>/dev/null
    chmod 755 /opt/caddy/tls-toggle.sh 2>/dev/null
    if [ -f /opt/caddy/tls-toggle.sh ]; then
      if sh /opt/caddy/tls-toggle.sh off; then
        restart_caddy ensure
      else
        echo "⚠ Caddy 8448 块没去掉，已回滚 Caddyfile（看任务页日志）"
      fi
    fi
  fi
  echo "HTTPS-OFF（8091 / 8088 照旧）"
fi