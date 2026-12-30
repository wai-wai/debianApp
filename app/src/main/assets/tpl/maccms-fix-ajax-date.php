<?php
// AGENTOS-FIX-AJAX-DATE 2026123002
// 3.5.145：修复 PHP 8 下苹果CMS /index.php/ajax/data 500（date(): Argument #2 must be ?int, string given）。
// 根因：Ajax::data() 先把 vod_time 格式化成日期字符串，随后 mac_url_vod_detail($v) -> mac_url() 在
// application/common.php 里把 $info['vod_time'] 当时间戳传给 date()；PHP 8 对非数字字符串直接 TypeError。
// 处理：common.php 所有 date('Y|m|d',$info['{vod,manga,art}_time']) 兼容数字时间戳/日期字符串；Ajax.php 原两行同样兼容。
// 只改输出格式化表达式，不动数据库/片库/配置；重复执行幂等。
$targets = array(
    '/opt/maccms10/application/common.php' => array(
        "date('Y',\$info['vod_time'])" => "date('Y', is_numeric(\$info['vod_time']) ? (int)\$info['vod_time'] : (int)strtotime((string)\$info['vod_time']))",
        "date('m',\$info['vod_time'])" => "date('m', is_numeric(\$info['vod_time']) ? (int)\$info['vod_time'] : (int)strtotime((string)\$info['vod_time']))",
        "date('d',\$info['vod_time'])" => "date('d', is_numeric(\$info['vod_time']) ? (int)\$info['vod_time'] : (int)strtotime((string)\$info['vod_time']))",
        "date('Y',\$info['manga_time'])" => "date('Y', is_numeric(\$info['manga_time']) ? (int)\$info['manga_time'] : (int)strtotime((string)\$info['manga_time']))",
        "date('m',\$info['manga_time'])" => "date('m', is_numeric(\$info['manga_time']) ? (int)\$info['manga_time'] : (int)strtotime((string)\$info['manga_time']))",
        "date('d',\$info['manga_time'])" => "date('d', is_numeric(\$info['manga_time']) ? (int)\$info['manga_time'] : (int)strtotime((string)\$info['manga_time']))",
        "date('Y',\$info['art_time'])" => "date('Y', is_numeric(\$info['art_time']) ? (int)\$info['art_time'] : (int)strtotime((string)\$info['art_time']))",
        "date('m',\$info['art_time'])" => "date('m', is_numeric(\$info['art_time']) ? (int)\$info['art_time'] : (int)strtotime((string)\$info['art_time']))",
        "date('d',\$info['art_time'])" => "date('d', is_numeric(\$info['art_time']) ? (int)\$info['art_time'] : (int)strtotime((string)\$info['art_time']))",
    ),
    '/opt/maccms10/application/index/controller/Ajax.php' => array(
        "\$v[\$pre.'_time'] = date('Y-m-d H:i:s',\$v[\$pre.'_time']);" => "\$v[\$pre.'_time'] = date('Y-m-d H:i:s', is_numeric(\$v[\$pre.'_time']) ? (int)\$v[\$pre.'_time'] : (int)strtotime((string)\$v[\$pre.'_time']));",
        "\$v[\$pre.'_time_add'] = date('Y-m-d H:i:s',\$v[\$pre.'_time_add']);" => "\$v[\$pre.'_time_add'] = date('Y-m-d H:i:s', is_numeric(\$v[\$pre.'_time_add']) ? (int)\$v[\$pre.'_time_add'] : (int)strtotime((string)\$v[\$pre.'_time_add']));",
    ),
);
$updated = 0;
$okFiles = 0;
foreach ($targets as $f => $pairs) {
    $s = @file_get_contents($f);
    if ($s === false) { echo "AJAX-DATE-FIX:NOFILE:" . basename($f) . "\n"; continue; }
    $changed = 0;
    foreach ($pairs as $needle => $repl) {
        if (strpos($s, $needle) !== false) {
            $n = 0;
            $s = str_replace($needle, $repl, $s, $n);
            $changed += $n;
        }
    }
    if ($changed > 0) {
        if (@file_put_contents($f, $s) === false) { echo "AJAX-DATE-FIX:WRITEFAIL:" . basename($f) . "\n"; exit(1); }
        $updated += $changed;
    } elseif (strpos($s, "is_numeric(\$info['vod_time'])") !== false || strpos($s, "is_numeric(\$v[\$pre.'_time'])") !== false) {
        $okFiles++;
    }
}
if ($updated > 0) { echo "AJAX-DATE-FIX:UPDATED:$updated\n"; exit(0); }
if ($okFiles >= 2) { echo "AJAX-DATE-FIX:OK\n"; exit(0); }
echo "AJAX-DATE-FIX:NOMATCH\n";
