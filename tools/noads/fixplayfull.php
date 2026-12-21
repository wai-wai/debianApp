<?php
/* 3.4.43/3.4.44 播放页改造（幂等，可反复跑）：
   ① 原模板只在 from 为 dplayer 或 videojs 时才加载 vod-play-fullscreen.js，
      采集来的源（hnm3u8/gsm3u8…）因此拿不到「网页全屏」，连播/换源就会被踢出全屏 → 去掉这条判断；
   ② 在 body 结束前引入 vod-play-next.js，让「下集」和选集按钮在播放器内原地换源，不再整页跳。
   用法：php fixplayfull.php /opt/maccms10/template/default/html/vod/play.html */
if ($argc < 2) { fwrite(STDERR, "usage: php fixplayfull.php <play.html>\n"); exit(2); }
$f = $argv[1];
$t = @file_get_contents($f);
if ($t === false) { fwrite(STDERR, "read fail: $f\n"); exit(1); }

$bak = $f . '.bak-full';
if (!file_exists($bak)) { @copy($f, $bak); }

$changed = array();

$old = <<<'TXT'
 && ($obj['vod_play_list'][$param['sid']]['player_info']['from'] eq 'dplayer' || $obj['vod_play_list'][$param['sid']]['player_info']['from'] eq 'videojs')
TXT;
$old = rtrim($old, "\r\n");
if (strpos($t, $old) !== false) {
    $t = str_replace($old, '', $t);
    $changed[] = 'fullscreen-condition';
}

$ver = '202612206';
if (preg_match('/vod-play-next\.js\?v=(\d+)/', $t, $mm)) {
    if ($mm[1] !== $ver) {
        $t = preg_replace('/vod-play-next\.js\?v=\d+/', 'vod-play-next.js?v=' . $ver, $t);
        $changed[] = 'next-version';
    }
} elseif (strpos($t, '</body>') !== false) {
    $tag = '<script defer src="{$maccms.path_tpl}/asset/js/vod-play-next.js?v=' . $ver . '"></script>' . "\n</body>";
    $t = str_replace("</body>", $tag, $t);
    $changed[] = 'next-inplace';
}

if (!$changed) {
    echo "skip (already patched)\n";
    exit(0);
}
file_put_contents($f, $t);
echo "patched: " . implode(',', $changed) . "\n";