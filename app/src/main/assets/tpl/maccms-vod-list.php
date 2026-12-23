<?php
/* AGENTOS-VOD-LIST v1 — 轻量分页片库接口（避开苹果CMS列表 API 的 OR 条件与重复 COUNT）
   参数: type_id（0/不传=全部片库）, offset, limit（12~48，默认24）, with_total（1 首次载入返回总数）
   返回: {code:1, info:{offset,limit,total,has_more,rows:[{vod_id,vod_name,vod_pic,vod_remarks,vod_year,vod_area,vod_score,type_id,vod_link}]}} */
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');
function agentos_vod_fail($msg, $code = 500) {
    http_response_code($code);
    echo json_encode(['code' => 0, 'msg' => $msg], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}
try {
    $cfgFile = __DIR__ . '/application/database.php';
    if (!is_file($cfgFile)) agentos_vod_fail('database config missing', 500);
    $cfg = require $cfgFile;
    $host = isset($cfg['hostname']) && $cfg['hostname'] !== '' ? $cfg['hostname'] : '127.0.0.1';
    $port = isset($cfg['hostport']) && $cfg['hostport'] !== '' ? (int)$cfg['hostport'] : 3306;
    $db   = isset($cfg['database']) && $cfg['database'] !== '' ? $cfg['database'] : 'maccms10';
    $user = isset($cfg['username']) ? $cfg['username'] : 'mac';
    $pass = isset($cfg['password']) ? $cfg['password'] : '';
    $pre  = isset($cfg['prefix']) && $cfg['prefix'] !== '' ? $cfg['prefix'] : 'mac_';
    $dsn = 'mysql:host=' . $host . ';port=' . $port . ';dbname=' . $db . ';charset=utf8';
    $pdo = new PDO($dsn, $user, $pass, [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_TIMEOUT => 8,
        PDO::MYSQL_ATTR_INIT_COMMAND => 'SET NAMES utf8',
    ]);

    $typeId = isset($_GET['type_id']) ? (int)$_GET['type_id'] : 0;
    $offset = isset($_GET['offset']) ? (int)$_GET['offset'] : 0;
    if ($offset < 0) $offset = 0;
    $limit = isset($_GET['limit']) ? (int)$_GET['limit'] : 24;
    if ($limit < 12) $limit = 12;
    if ($limit > 48) $limit = 48;
    $wantTotal = !empty($_GET['with_total']);

    $where = 'vod_status = 1';
    $params = [];
    $typeName = '';
    $kind = 'all';
    if ($typeId > 0) {
        $st = $pdo->prepare('SELECT type_id,type_pid,type_name FROM `' . $pre . 'type` WHERE type_id = ? LIMIT 1');
        $st->execute([$typeId]);
        $type = $st->fetch();
        if (!$type) {
            echo json_encode(['code' => 1, 'info' => ['offset' => $offset, 'limit' => $limit, 'total' => 0, 'has_more' => false, 'rows' => []]], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
            exit;
        }
        $typeName = (string)$type['type_name'];
        if ((int)$type['type_pid'] === 0) {
            /* 顶级分类：片库里影片多挂在子分类，type_id_1 就是顶级分类号，走单列索引 */
            $where .= ' AND type_id_1 = ?';
            $params[] = $typeId;
            $kind = 'root';
        } else {
            $where .= ' AND type_id = ?';
            $params[] = $typeId;
            $kind = 'sub';
        }
    }

    /* 总数缓存 5 分钟：分页翻页时不用每一批都 COUNT 全表 */
    $total = -1;
    $cacheFile = sys_get_temp_dir() . '/agentos-vod-count-' . ($typeId > 0 ? $typeId : 'all') . '.json';
    if (is_file($cacheFile)) {
        $cached = json_decode((string)@file_get_contents($cacheFile), true);
        if (is_array($cached) && isset($cached['total'], $cached['at']) && (time() - (int)$cached['at']) < 300) {
            $total = (int)$cached['total'];
        }
    }
    if ($total < 0) {
        $cnt = $pdo->prepare('SELECT COUNT(*) FROM `' . $pre . 'vod` WHERE ' . $where);
        $cnt->execute($params);
        $total = (int)$cnt->fetchColumn();
        @file_put_contents($cacheFile, json_encode(['total' => $total, 'at' => time()]));
    }

    $sql = 'SELECT vod_id,vod_name,vod_pic,vod_remarks,vod_year,vod_area,vod_score,vod_time,type_id,type_id_1 FROM `' . $pre . 'vod` WHERE ' . $where . ' ORDER BY vod_time DESC LIMIT ' . $limit . ' OFFSET ' . $offset;
    $st = $pdo->prepare($sql);
    $st->execute($params);
    $rows = $st->fetchAll();

    $out = [];
    foreach ($rows as $r) {
        $pic = (string)($r['vod_pic'] ?? '');
        if ($pic !== '' && $pic[0] !== '/' && stripos($pic, 'http://') !== 0 && stripos($pic, 'https://') !== 0 && strpos($pic, '//') !== 0) {
            $pic = '/' . ltrim($pic, '/');
        }
        $id = (int)$r['vod_id'];
        $out[] = [
            'vod_id' => $id,
            'vod_name' => (string)$r['vod_name'],
            'vod_pic' => $pic,
            'vod_remarks' => (string)($r['vod_remarks'] ?? ''),
            'vod_year' => (string)($r['vod_year'] ?? ''),
            'vod_area' => (string)($r['vod_area'] ?? ''),
            'vod_score' => (string)($r['vod_score'] ?? ''),
            'type_id' => (int)$r['type_id'],
            'vod_link' => '/index.php/vod/detail/id/' . $id . '.html',
        ];
    }
    $served = count($out);
    $hasMore = ($offset + $served) < $total;
    if (!$wantTotal) $total = 0; /* 首屏才下发总数，后续页不重复 COUNT */
    echo json_encode(['code' => 1, 'info' => [
        'offset' => $offset,
        'limit' => $limit,
        'total' => $total,
        'has_more' => $hasMore,
        'rows' => $out,
    ]], JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
} catch (Throwable $e) {
    agentos_vod_fail('list error: ' . $e->getMessage(), 500);
}