<?php
// 广告拦截埋点：记录被拦下的外域跳转/注入，便于定位来源
$k = isset($_GET['k']) ? substr(preg_replace('/[^a-zA-Z0-9_\-]/', '', $_GET['k']), 0, 40) : 'x';
$u = isset($_GET['u']) ? substr($_GET['u'], 0, 300) : '';
$p = isset($_GET['p']) ? substr($_GET['p'], 0, 200) : '';
$x = isset($_GET['x']) ? substr($_GET['x'], 0, 300) : '';
$ip = isset($_SERVER['REMOTE_ADDR']) ? $_SERVER['REMOTE_ADDR'] : '';
$ua = isset($_SERVER['HTTP_USER_AGENT']) ? substr($_SERVER['HTTP_USER_AGENT'], 0, 160) : '';
$line = sprintf("%s\t%s\t%s\t%s\t%s\t%s\t%s\n", date('Y-m-d H:i:s'), $ip, $k, $u, $p, $x, $ua);
@file_put_contents(__DIR__ . '/runtime/adcatch.log', $line, FILE_APPEND | LOCK_EX);
header('Content-Type: image/gif');
header('Cache-Control: no-store');
echo base64_decode('R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7');