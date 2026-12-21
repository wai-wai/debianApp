#!/bin/sh
# 清掉站点 apk/ 目录里的历史安装包，只留当前 agentos.apk 与最近两版（3.4.27 / 3.4.28）做回退
D="${1:-files/rootfs}/opt/maccms10/apk"
cd "$D" || { echo "no dir: $D"; exit 1; }
echo "before: $(du -sm . | awk '{print $1}') MB"
for f in agentos-debian-*.apk; do
  [ -f "$f" ] || continue
  case "$f" in
    agentos-debian-3.4.27.apk|agentos-debian-3.4.28.apk) echo "keep $f" ;;
    *) rm -f "$f" && echo "rm $f" ;;
  esac
done
echo "after: $(du -sm . | awk '{print $1}') MB"
ls -1
echo DONE