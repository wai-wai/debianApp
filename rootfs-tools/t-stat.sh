#!/bin/sh
echo "--- 1 短绝对路径 ---"
stat -c '%n %s' /etc/apt/sources.list 2>&1
echo "--- 2 目录本身（无斜杠） ---"
stat -c '%n %F' /var/lib/apt/lists 2>&1
echo "--- 3 目录本身（带斜杠） ---"
stat -c '%n %F' /var/lib/apt/lists/ 2>&1
echo "--- 4 短名成员 ---"
stat -c '%n %s' /var/lib/apt/lists/lock 2>&1
echo "--- 5 中名成员 ---"
stat -c '%n %s' /var/lib/apt/lists/auxfiles 2>&1
echo "--- 6 长名成员 ---"
stat -c '%n %s' /var/lib/apt/lists/mirrors.aliyun.com_debian_dists_bookworm_InRelease 2>&1
echo "--- 7 超长名成员 ---"
stat -c '%n %s' /var/lib/apt/lists/mirrors.aliyun.com_debian_dists_bookworm_main_i18n_Translation-en 2>&1
echo "--- 8 ls -l /etc/apt ---"
ls -l /etc/apt 2>&1 | head -5
echo "--- 9 ls -ld 目录 ---"
ls -ld /var/lib/apt/lists 2>&1
echo "--- 10 ls 无 -l ---"
ls /var/lib/apt/lists 2>&1 | head -3
echo "--- 11 ls -l 用通配 ---"
ls -l /var/lib/apt/lists/*InRelease 2>&1 | head -3
echo "--- END ---"