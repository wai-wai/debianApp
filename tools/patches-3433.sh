#!/bin/sh
# 3.4.33 站点侧补丁（对已装好的站点手动刷一次）
# 用法: sh patches-3433.sh files/rootfs
B="${1:-files/rootfs}"
A="$B/opt/maccms10"
NGX="$B/etc/nginx/sites-enabled/maccms.conf"

# 1) 撤掉 4 条 204，只留纯广告样式那一条
if [ -f "$NGX" ] && grep -q 'vod-play-tagwall.js' "$NGX" 2>/dev/null; then
  sed -i '\|asset/js/vendor-lottie.js|d; \|asset/js/mac-logo-lottie.js|d; \|asset/js/vod-play-tagwall.js|d; \|asset/css/vod-play-tagwall.css|d' "$NGX" 2>/dev/null
  echo "nginx: 4 x 204 removed"
fi
# 备份绝不能留在 sites-enabled 里，nginx 会当配置加载
rm -f "$B"/etc/nginx/sites-enabled/*.bak* 2>/dev/null

# 2) 底部导航去掉硬编码的「会员」
BN="$A/template/default/asset/js/bottom-nav.js"
if [ -f "$BN" ] && grep -q 'role:"user"' "$BN" 2>/dev/null; then
  [ -f "$BN.bak-33" ] || cp -f "$BN" "$BN.bak-33" 2>/dev/null
  sed -i 's|i\.push({role:"user",href:a,dataLang:"string_hy",label:[^}]*icons:y()}),i}|i}|' "$BN" 2>/dev/null
  grep -q 'role:"user"' "$BN" 2>/dev/null && echo "bottom-nav: STILL HAS USER" || echo "bottom-nav: user removed"
fi

# 3) 资源加版本号，绕开 WebView 老缓存
H="$A/template/default/html"
sed -i 's|asset/js/bottom-nav\.js?v=[0-9]*|asset/js/bottom-nav.js?v=202612141433|g; s|asset/js/bottom-nav\.js"|asset/js/bottom-nav.js?v=202612141433"|g' "$H/widget/foot_nav.html" 2>/dev/null
sed -i 's|vod-play-tagwall\.js?v=[0-9]*|vod-play-tagwall.js?v=202612141433|g' "$H/module/vod_tagwall_script_js.html" 2>/dev/null
sed -i 's|vod-play-tagwall\.css?v=[0-9]*|vod-play-tagwall.css?v=202612141433|g' "$H/module/vod_tagwall_link_css.html" 2>/dev/null

# 4) 清模板缓存
rm -rf "$A/runtime/temp/"* "$A/runtime/cache/"* 2>/dev/null
echo DONE