#!/bin/sh
# 3.4.89：给 Caddy 统一门户加 / 去掉 HTTPS（8448），复用 nginx 那套自签证书。
# 3.4.94：按 /opt/caddy/.https-map（每行「加密端口 上游端口」）为内置服务生成 HTTPS 反向代理块（8449 起），
#         同一张证书 + 同一套 Basic Auth（Caddy 随机密码），防止明文口令在局域网裸奔、挡住直接爆破。
# 用法：sh caddy-tls.sh on | off
# 只改 Caddyfile 里我们自己的标记块，用户自己写的内容不动；校验不过自动还原备份。
CF=/opt/caddy/Caddyfile
MAP=/opt/caddy/.https-map
MODE="${1:-on}"
[ -f "$CF" ] || { echo "没有 $CF，Caddy 还没装"; exit 1; }
cp -f "$CF" /tmp/caddy.Caddyfile.bak
# 去掉旧的 8448 块、反代块与全局标记行
awk 'BEGIN{s=0}
 /^# AGENTOS-TLS-BEGIN$/{s=1;next} /^# AGENTOS-TLS-END$/{s=0;next}
 /^# AGENTOS-PROXY-BEGIN/{s=1;next} /^# AGENTOS-PROXY-END$/{s=0;next}
 /AGENTOS-TLS-GLOBAL/{next}
 s==0{print}' "$CF" > /tmp/caddy.Caddyfile.new
mv /tmp/caddy.Caddyfile.new "$CF"
if [ "$MODE" = "on" ]; then
  HASH=""
  [ -s /opt/caddy/.admin-hash ] && HASH=$(cat /opt/caddy/.admin-hash)
  if [ -n "$HASH" ]; then
    printf '\n# AGENTOS-TLS-BEGIN\n:8448 {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\tbasic_auth {\n\t\tadmin %s\n\t}\n\troot * /opt/caddy/www\n\tfile_server browse\n}\n# AGENTOS-TLS-END\n' "$HASH" >> "$CF"
  else
    printf '\n# AGENTOS-TLS-BEGIN\n:8448 {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\troot * /opt/caddy/www\n\tfile_server browse\n}\n# AGENTOS-TLS-END\n' >> "$CF"
  fi
  # 3.4.94：内置服务 HTTPS 反向代理
  CNT=0
  if [ -f "$MAP" ]; then
    while read -r TP UP FLAG; do
      case "$TP" in ''|'#'*) continue;; esac
      case "$TP$UP" in *[!0-9]*) continue;; esac
      if [ "$CNT" -ge 24 ]; then break; fi
      # FLAG：改 Host 为指定值（qBittorrent 校验 Host 端口，不改会 401）
      if [ -n "$HASH" ] && [ "$FLAG" = "strip" ]; then
        # 3.4.99：Vaultwarden 走自己的表单/会话登录，剥掉外层 Basic 头免得被上游误解
        printf '\n# AGENTOS-PROXY-BEGIN\n:%s {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\tbasic_auth {\n\t\tadmin %s\n\t}\n\treverse_proxy 127.0.0.1:%s {\n\t\theader_up -Authorization\n\t}\n}\n# AGENTOS-PROXY-END\n' "$TP" "$HASH" "$UP" >> "$CF"
      elif [ -n "$FLAG" ] && [ "$FLAG" != "host" ] && [ "${FLAG#auth:}" = "$FLAG" ]; then
        if [ -n "$HASH" ]; then
          printf '\n# AGENTOS-PROXY-BEGIN\n:%s {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\tbasic_auth {\n\t\tadmin %s\n\t}\n\treverse_proxy 127.0.0.1:%s {\n\t\theader_up Host %s\n\t\theader_up -Authorization\n\t}\n}\n# AGENTOS-PROXY-END\n' "$TP" "$HASH" "$UP" "$FLAG" >> "$CF"
        else
          printf '\n# AGENTOS-PROXY-BEGIN\n:%s {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\treverse_proxy 127.0.0.1:%s {\n\t\theader_up Host %s\n\t\theader_up -Authorization\n\t}\n}\n# AGENTOS-PROXY-END\n' "$TP" "$UP" "$FLAG" >> "$CF"
        fi
      elif [ -n "$HASH" ] && [ "$UP" = "5255" ]; then
        # 3.4.95：Gotify 前端用的是 Vite module/crossorigin 静态资源，浏览器不带 Basic 凭据会被外层 401 拦成白屏；
        # 只放行 /static/* 与 favicon（纯前端资源），首页 HTML、/api、WebSocket 仍需外层 Basic Auth。
        printf '\n# AGENTOS-PROXY-BEGIN\n:%s {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\t@protected {\n\t\tnot path /static/* /favicon.ico\n\t}\n\tbasic_auth @protected {\n\t\tadmin %s\n\t}\n\treverse_proxy 127.0.0.1:%s\n}\n# AGENTOS-PROXY-END\n' "$TP" "$HASH" "$UP" >> "$CF"
      elif [ -n "$HASH" ] && [ "${FLAG#auth:}" != "$FLAG" ]; then
        # 3.4.98/3.4.99：Syncthing / Radicale / ntfy 上游自己也要 Basic Auth；外层验证通过后把上游凭据换上再转发
        SP=""
        case "$UP" in
          8384) SP=$(tr -d '\r\n' < /opt/syncthing/.admin-pwd 2>/dev/null);;
          5232) SP=$(tr -d '\r\n' < /opt/radicale/.admin-pwd 2>/dev/null);;
          8093) SP=$(tr -d '\r\n' < /opt/ntfy/.admin-pwd 2>/dev/null);;
          8096) SP=$(tr -d '\r\n' < /opt/restic/.admin-pwd 2>/dev/null);;
          8097) SP=$(tr -d '\r\n' < /opt/gatus/.admin-pwd 2>/dev/null);;
        esac
        ST=$(printf 'admin:%s' "$SP" | base64 | tr -d '\r\n')
        if [ -n "$SP" ] && [ -n "$ST" ]; then
          printf '\n# AGENTOS-PROXY-BEGIN\n:%s {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\tbasic_auth {\n\t\tadmin %s\n\t}\n\treverse_proxy 127.0.0.1:%s {\n\t\theader_up Host 127.0.0.1:%s\n\t\theader_up Authorization "Basic %s"\n\t}\n}\n# AGENTOS-PROXY-END\n' "$TP" "$HASH" "$UP" "$UP" "$ST" >> "$CF"
        else
          printf '\n# AGENTOS-PROXY-BEGIN\n:%s {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\tbasic_auth {\n\t\tadmin %s\n\t}\n\treverse_proxy 127.0.0.1:%s\n}\n# AGENTOS-PROXY-END\n' "$TP" "$HASH" "$UP" >> "$CF"
        fi
      elif [ -n "$HASH" ]; then
        printf '\n# AGENTOS-PROXY-BEGIN\n:%s {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\tbasic_auth {\n\t\tadmin %s\n\t}\n\treverse_proxy 127.0.0.1:%s\n}\n# AGENTOS-PROXY-END\n' "$TP" "$HASH" "$UP" >> "$CF"
      else
        printf '\n# AGENTOS-PROXY-BEGIN\n:%s {\n\ttls /etc/nginx/agentos-tls/site.crt /etc/nginx/agentos-tls/site.key\n\treverse_proxy 127.0.0.1:%s\n}\n# AGENTOS-PROXY-END\n' "$TP" "$UP" >> "$CF"
      fi
      CNT=$((CNT + 1))
    done < "$MAP"
  fi
  # 关掉 Caddy 自动开的 :80 → https 跳转：Android 非 root 绑不了 80 端口，带着它 Caddy 会整个起不来
  if grep -q '^[[:space:]]*{[[:space:]]*$' "$CF"; then
    awk 'BEGIN{done=0} { print; if(!done && $0 ~ /^[[:space:]]*\{[[:space:]]*$/){ print "\tauto_https disable_redirects # AGENTOS-TLS-GLOBAL"; done=1 } }' "$CF" > /tmp/caddy.Caddyfile.new
    mv /tmp/caddy.Caddyfile.new "$CF"
  else
    printf '{\n\tauto_https disable_redirects # AGENTOS-TLS-GLOBAL\n}\n\n' | cat - "$CF" > /tmp/caddy.Caddyfile.new
    mv /tmp/caddy.Caddyfile.new "$CF"
  fi
fi
cd /opt/caddy 2>/dev/null || { echo "进不去 /opt/caddy"; exit 1; }
if XDG_DATA_HOME=/opt/caddy/data XDG_CONFIG_HOME=/opt/caddy/data ./caddy validate --config "$CF" --adapter caddyfile >/tmp/caddy-tls-check.log 2>&1; then
  if [ "$MODE" = "on" ]; then echo "CADDY-TLS-OK（8448 + HTTPS 反代 $CNT 个服务）"; else echo "CADDY-TLS-OFF"; fi
else
  cp -f /tmp/caddy.Caddyfile.bak "$CF"
  echo "CADDY-TLS-FAIL，已还原 Caddyfile"
  tail -n 6 /tmp/caddy-tls-check.log
  exit 1
fi