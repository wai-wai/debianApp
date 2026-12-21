#!/bin/sh
echo "=== gpgv 直接验签 InRelease ==="
gpgv --keyring /usr/share/keyrings/debian-archive-keyring.gpg \
  /var/lib/apt/lists/mirrors.aliyun.com_debian_dists_bookworm_InRelease
echo "gpgv_rc=$?"

echo "=== apt 带 gpgv 调试 ==="
apt-get -o Debug::Acquire::gpgv=true update 2>&1 | grep -i -E "gpgv|signature|verify|keyring" | head -20
echo "=== 不带 --allow-unauthenticated 装包 ==="
apt-get install --reinstall -y hello
echo "install_rc=$?"