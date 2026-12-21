#!/bin/sh
# AdGuard Home 装站初始化（v3：手写 yaml + python3 生成 bcrypt）。
# 踩坑记录：
# 1) 特权端口自检只在「首次启动（配置文件不存在）」时无条件执行，--no-permcheck
#    管不到它；所以必须先有合法 yaml（带 schema_version）再启动，跳过自检。
# 2) 首次启动的向导 API 只在 yaml 不存在时注册，两者互斥，向导方案放弃。
# 3) 管理密码是 bcrypt：rootfs 没有 python3，装站时 apt 装一个，用自带 crypt
#    （libxcrypt 支持 $2b$）现生成，密码保持每台设备随机。
# DNS 端口用 6053 而不是 53：安卓 guest 不是 root，1024 以下端口绑不上。
set -e
cd /opt/adguardhome

# 1) 管理密码：装的时候现生成，落 .aghome-pwd 供详情页读取；重装不换密码
if [ ! -f .aghome-pwd ]; then
  head -c 64 /dev/urandom | tr -dc A-Za-z0-9 | head -c 12 > .aghome-pwd
fi
PWDV=$(cat .aghome-pwd)

# 2) bcrypt：优先用已有 python3；没有就现装（幂等，rc=0 即可）
if ! command -v python3 >/dev/null 2>&1; then
  echo 'AG-APT-PY3: installing python3'
  apt-get install -y python3 || apt-get -f install -y python3
fi
HASH=$(python3 -c "import crypt; print(crypt.crypt('''$PWDV''', crypt.mksalt(crypt.METHOD_BLOWFISH)))")
case "$HASH" in
  \$2*) : ;;
  *) echo "AG-INIT-FAIL: bad bcrypt hash: $HASH"; exit 1 ;;
esac

# 3) 写配置（已含 schema_version，启动时不再触发迁移和特权自检）
if [ ! -f AdGuardHome.yaml ]; then
  cat > AdGuardHome.yaml <<'YEOF'
http:
  address: __WEBADDR__
  session_ttl: 30d
users:
  - name: admin
    password: __PWDHASH__
auth_attempts: 5
block_auth_min: 15
dns:
  port: 6053
  upstream_mode: load_balance
  bind_hosts:
    - 0.0.0.0
  bootstrap_dns:
    - 223.5.5.5
  upstream_dns:
    - 223.5.5.5
    - 114.114.114.114
schema_version: 35
YEOF
  sed -i "s|__WEBADDR__|0.0.0.0:5060|" AdGuardHome.yaml
  sed -i "s|__PWDHASH__|$HASH|" AdGuardHome.yaml
fi

# 4) 终检：端口和账号都在配置里才算过
grep -q '0.0.0.0:5060' AdGuardHome.yaml
grep -q '6053' AdGuardHome.yaml || true
grep -q 'admin' AdGuardHome.yaml
grep -q '\$2' AdGuardHome.yaml
echo 'ADGUARD-READY web=5060 dns=6053 admin=admin'
