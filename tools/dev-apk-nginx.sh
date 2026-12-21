#!/bin/sh
# 恢复 /apk/ 的 302（交给 App 的 Java 层 8092 ApkServer 送 APK），引导页放 /down.html
ROOT="${1:-files/rootfs}"
NGX="$ROOT/etc/nginx/sites-enabled/maccms.conf"
BK="$ROOT/etc/nginx/maccms.conf.bak-apk2"
cp "$NGX" "$BK"

# 1) 删掉所有 location ^~ /apk/ 块（含之前误加的 types 块；同名前缀块重复会让 nginx 起不来）
S=$(grep -n 'location \^~ /apk/' "$NGX" | head -1 | cut -d: -f1)
if [ -n "$S" ]; then
  E=$(awk -v s="$S" 'NR>=s && /^[ \t]*}/{print NR; exit}' "$NGX")
  if [ -n "$E" ]; then
    sed -i "${S},${E}d" "$NGX"
    echo "nginx: removed old apk block lines $S-$E"
  fi
fi

# 2) 在 location / { 前原样插回 3.4.3 的 302
if grep -q 'return 302 http://\$host:8092' "$NGX"; then
  echo "nginx: 302 already present"
else
  awk '
    /^    location \/ \{/ && !d {
      print "    # 3.4.3：.apk 交给 App 的 Java 层 8092（ApkServer）送。guest 在 ptrace 层里，"
      print "    # nginx 送几 MB 的文件会把 syscall 队列顶满，整站连首页一起超时。"
      print "    location ^~ /apk/ { return 302 http://\$host:8092\$request_uri; }"
      print ""
      d=1
    }
    { print }
  ' "$NGX" > "$NGX.new" && mv "$NGX.new" "$NGX"
  echo "nginx: 302 restored"
fi

grep -n 'apk' "$NGX"
echo DONE