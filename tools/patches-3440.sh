#!/bin/sh
# 3.4.40 站点去广告补丁（对已在跑的老站点也能直接用）
#
# 背景：皮肤作者在 template/default/asset/js/public-home-stack.js 末尾塞了一段
#       混淆的「授权校验」，运行时把 https://check.maccms.la/auth/template?v=<ts>
#       当脚本插进页面。这个远程脚本就是看视频中途弹广告（11166.zhenduandashi.com）
#       的元凶，并且加载失败时会给 <html> 加 license-locked 把整页隐藏。
#       static/js/player.js 是加密混淆版，Show() 里还有一段只在手机上执行的
#       union.maccms.la/html/top10.js 注入，属于同一条链。
#
# 用法： sh patches-3440.sh [/opt/maccms10]
set -e
SITE=${1:-/opt/maccms10}
HERE=$(cd "$(dirname "$0")" && pwd)
N="$HERE/noads"
[ -d "$N" ] || { echo "缺少 $N"; exit 1; }
[ -d "$SITE" ] || { echo "站点目录不存在：$SITE"; exit 1; }

echo "[1/8] 播放器：补全头部 IIFE 与 MacPlayer.Init()，并去掉 top10.js 注入"
cp "$N/player.js" "$SITE/static/js/player.js"
chmod 644 "$SITE/static/js/player.js"

echo "[2/8] 兜底守护脚本与拦截埋点"
cp "$N/noads-guard.js" "$SITE/static/js/noads-guard.js"
cp "$N/adcatch.php" "$SITE/adcatch.php"
chmod 644 "$SITE/static/js/noads-guard.js" "$SITE/adcatch.php"

echo "[3/8] 删掉皮肤作者的授权校验行（注入 check.maccms.la 的那段）"
for f in public-home-stack.js user-home-stack.js; do
  p="$SITE/template/default/asset/js/$f"
  if [ -f "$p" ]; then
    sed -i '/license-locked/d' "$p"
    echo "    $f 已处理"
  fi
done

echo "[4/8] 换缓存戳（静态资源 30 天强缓存，不换戳浏览器不会重取）"
sed -i -f "$N/allphp.sed" "$SITE/application/common/controller/All.php"
sed -i -f "$N/bump.sed" "$SITE/application/common/controller/All.php"
for inc in public/include.html user/include.html; do
  p="$SITE/template/default/html/$inc"
  [ -f "$p" ] || continue
  grep -q noads-guard "$p" || sed -i '1a <script type="text/javascript" src="{$maccms.path}static/js/noads-guard.js?v=20261216"></script>' "$p"
  sed -i 's|home-stack\.js?v=202607301|home-stack.js?v=202612152|g' "$p"
done

echo "[5/8] 去掉右上角会员入口（模板 + CSS 兜底）"
for f in widget/head_block_mobile_default.html widget/head_block_pc.html module/mac_catalog_filter_head.html; do
  q="$SITE/template/default/html/$f"
  [ -f "$q" ] || continue
  sed -i '/class="mac_user top_link"/,/<\/li>/d' "$q"
done
CSS="$SITE/template/default/asset/css/agentos-ui.css"
if [ -f "$CSS" ] && ! grep -q 'agentos-hide-vip-entry' "$CSS"; then
  printf '\n/* agentos-hide-vip-entry: 顶部右上角会员入口去掉 */\n.head_user .mac_user, .head_user li:has(> .mac_user){display:none !important;}\n' >> "$CSS"
fi

echo "[6/8] 播放器壳：播完自动下一集，且不整页跳转（不再丢全屏）"
if [ -f "$N/dplayer.html" ] && [ -d "$SITE/static/player" ]; then
  cp -f "$N/dplayer.html" "$SITE/static/player/dplayer.html"
  chmod 644 "$SITE/static/player/dplayer.html"
fi
if [ -f "$N/hnm3u8.js" ] && [ -d "$SITE/static/player" ]; then
  for pf in hnm3u8 ffm3u8 gsm3u8 gsyun mdzy dplayer; do
    cp -f "$N/hnm3u8.js" "$SITE/static/player/$pf.js"
  done
fi
echo "[7/8] 放开网页全屏脚本的加载条件（采集源 from 不是 dplayer 时也要有网页全屏）"
if [ -f "$N/fixplayfull.php" ] && [ -f "$SITE/template/default/html/vod/play.html" ]; then
  php "$N/fixplayfull.php" "$SITE/template/default/html/vod/play.html" || echo "    跳过（php 不可用或不匹配）"
fi
echo "[8/8] 清模板编译缓存（不改这一步，前面的模板改动不会生效）"
rm -rf "$SITE/runtime/temp/"* 2>/dev/null || true

echo "完成。验证：curl -s http://127.0.0.1:8091/index.php/vod/play/id/1/sid/1/nid/1.html | grep -o 'player.js?t=[^\"]*'"
echo "拦截日志：$SITE/runtime/adcatch.log"