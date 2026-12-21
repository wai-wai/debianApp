#!/bin/sh
echo "1) ls -l 单个绝对文件"; ls -l /etc/hostname 2>&1
echo "2) ls -l 另一个文件";     ls -l /tmp/t4.sh 2>&1
echo "3) ls -l 第三文件";       ls -l /etc/apt/sources.list 2>&1
echo "4) ls -l 目录";           ls -l /etc/apt 2>&1 | head -3
echo "5) ls -l 目录带斜杠";     ls -l /etc/apt/ 2>&1 | head -3
echo "6) ls -ld 目录";          ls -ld /etc/apt 2>&1
echo "7) stat 目录";            stat -c '%n %F' /etc/apt 2>&1
echo "8) cd 后 ls -l 目录名";   cd /etc && ls -l apt 2>&1 | head -3
echo "9) ls -l 用 . 开头";      cd /etc/apt && ls -l . 2>&1 | head -3
echo "END"