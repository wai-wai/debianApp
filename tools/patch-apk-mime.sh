CF=/etc/nginx/conf.d/default.conf
if grep -q "application/vnd.android.package-archive" $CF; then
  echo "apk mime: already"
else
  cp $CF /tmp/default.conf.bak-apk
  sed -i 's|    location = /favicon.ico|    location ^~ /apk/ {\n        types { application/vnd.android.package-archive apk; }\n        try_files $uri $uri/ =404;\n    }\n\n    location = /favicon.ico|' $CF
  echo "apk mime: added"
fi
nginx -t 2>&1 && nginx -s reload && echo RELOADED