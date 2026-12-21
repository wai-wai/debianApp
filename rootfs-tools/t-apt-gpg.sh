#!/bin/sh
# 强制重新下载索引，验证 GPG 校验链是否真的通
rm -rf /var/lib/apt/lists/*
mkdir -p /var/lib/apt/lists/partial
echo "=== apt-get update (完整输出) ==="
apt-get update
echo "update_rc=$?"
echo "=== 索引文件 ==="
ls -l /var/lib/apt/lists/ | head -20
echo "=== gpgv 自检 ==="
which gpgv
gpgv --version 2>&1 | head -2