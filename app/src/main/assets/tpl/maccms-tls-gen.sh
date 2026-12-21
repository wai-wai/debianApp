#!/bin/sh
# 3.4.72：站点自签证书（CA + 服务器证书）。http 照旧 8091，https 走 8443。
#
# 为什么用「本地 CA + 服务器证书」而不是单张自签证书：
#   ① 手机装一次 CA 之后，系统浏览器打开 https://<手机IP>:8443 也不再拦（单张自签要每次点继续）；
#   ② App 内置浏览器按证书指纹放行，用同一份 site.crt 就能校验，不用另配一套。
#
# SAN 里写的是「当时这块网卡的局域网 IP」，换 WiFi 网段变了，证书就和地址对不上：
# 所以本脚本每次都比对 $D/ip.txt，IP 变了就自动重发；App 详情页也留了「刷新证书」。
#
# 用法：
#   sh tls-gen.sh                 # IP 没变就什么都不做
#   sh tls-gen.sh --force         # 强制重发
#   sh tls-gen.sh --ip 192.168.0.14   # App 直接告诉它地址（最准）
set -u
export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin

D=/etc/nginx/agentos-tls
CRT=$D/site.crt
KEY=$D/site.key
CA=$D/ca.crt
CAK=$D/ca.key
STAMP=$D/ip.txt
FP=$D/fp.txt

IP=""
FORCE=0
while [ $# -gt 0 ]; do
  case "$1" in
    --force) FORCE=1; shift ;;
    --ip) IP="${2:-}"; shift 2 ;;
    *) shift ;;
  esac
done

if [ -z "$IP" ]; then
  IP=$(ip route get 1.1.1.1 2>/dev/null | sed -n 's/.* src \([0-9.]*\).*/\1/p' | head -n 1)
fi
if [ -z "$IP" ]; then
  IP=$(hostname -I 2>/dev/null | awk '{print $1}')
fi
if [ -z "$IP" ]; then
  IP=127.0.0.1
fi

mkdir -p "$D" || exit 1
chmod 755 "$D" 2>/dev/null

if [ "$FORCE" != "1" ] && [ -s "$CRT" ] && [ -s "$KEY" ] && [ -s "$CA" ] \
   && [ "$(cat "$STAMP" 2>/dev/null)" = "$IP" ]; then
  echo "证书已就绪（$IP），不用重发"
  exit 0
fi

command -v openssl >/dev/null 2>&1 || { echo "没装 openssl，先 apt install openssl"; exit 1; }

# ① 根证书：十年，只用来签这一张（不装也不影响 App 内置浏览器）
if [ ! -s "$CA" ] || [ ! -s "$CAK" ]; then
  openssl req -x509 -newkey rsa:2048 -sha256 -days 3650 -nodes \
    -keyout "$CAK" -out "$CA" \
    -subj "/CN=AgentOS 本机站点 CA" \
    -addext "basicConstraints=critical,CA:TRUE,pathlen:0" \
    -addext "keyUsage=critical,keyCertSign,cRLSign" \
    >/dev/null 2>&1 || { echo "根证书生成失败"; exit 1; }
  chmod 600 "$CAK"
fi

# ② 服务器证书：三年，SAN 写当前局域网 IP + 回环
cat > "$D/site.ext" <<EOF
basicConstraints=CA:FALSE
keyUsage=critical,digitalSignature,keyEncipherment
extendedKeyUsage=serverAuth
subjectAltName=DNS:localhost,DNS:agentos,IP:127.0.0.1,IP:$IP
EOF

openssl req -newkey rsa:2048 -sha256 -nodes -keyout "$KEY" -out "$D/site.csr" \
  -subj "/CN=agentos-site" >/dev/null 2>&1 || { echo "服务器密钥生成失败"; exit 1; }
openssl x509 -req -in "$D/site.csr" -CA "$CA" -CAkey "$CAK" -CAcreateserial \
  -out "$CRT" -days 1095 -sha256 -extfile "$D/site.ext" >/dev/null 2>&1 \
  || { echo "服务器证书签发失败"; exit 1; }

chmod 600 "$KEY"
chmod 644 "$CRT" "$CA"
rm -f "$D/site.csr" "$D/site.ext"

printf '%s' "$IP" > "$STAMP"
openssl x509 -in "$CRT" -outform DER 2>/dev/null | sha256sum | awk '{print $1}' > "$FP"

echo "证书已生成：SAN 含 $IP / 127.0.0.1，有效期 3 年"
echo "指纹 $(cut -c1-16 "$FP" 2>/dev/null)…"
exit 0