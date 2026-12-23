<?php
/* AGENTOS-VOD-SEARCH v1 — 影视站轻量搜索接口（倒排索引，按 vod_time 倒序分页）
   参数: wd 关键字（至少 2 个字符；空格分词）, page（默认1）, offset（可选，覆盖 page）, limit（12~48 默认24）
   返回: {code:1, info:{offset,limit,total:0,has_more,rows:[...],terms:[...]}}
   code=2 表示搜索索引尚在后台建立，info.remaining 为剩余条目，前端可稍后重试。 */
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');

function agentos_vs_out($arr, $http = 200) {
    if ($http !== 200) http_response_code($http);
    echo json_encode($arr, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}
function agentos_vs_hash($token) {
    return sprintf('%u', crc32($token));
}
function agentos_vs_tokens($text) {
    $text = mb_strtolower((string)$text, 'UTF-8');
    if ($text === '') return [];
    $tokens = [];
    if (preg_match_all('/[\p{Han}\p{Hiragana}\p{Katakana}\p{Hangul}]+|[a-z0-9]+/u', $text, $m)) {
        foreach ($m[0] as $run) {
            if (preg_match('/^[a-z0-9]+$/', $run)) {
                if (strlen($run) >= 2) $tokens[$run] = 1;
            } else {
                $len = mb_strlen($run, 'UTF-8');
                for ($i = 0; $i < $len - 1; $i++) {
                    $g = mb_substr($run, $i, 2, 'UTF-8');
                    if (strlen($g) >= 3) $tokens[$g] = 1;
                }
            }
        }
    }
    return array_keys($tokens);
}

try {
    $cfgFile = __DIR__ . '/application/database.php';
    if (!is_file($cfgFile)) agentos_vs_out(['code' => 0, 'msg' => 'database config missing'], 500);
    $cfg = require $cfgFile;
    $host = isset($cfg['hostname']) && $cfg['hostname'] !== '' ? $cfg['hostname'] : '127.0.0.1';
    $port = isset($cfg['hostport']) && $cfg['hostport'] !== '' ? (int)$cfg['hostport'] : 3306;
    $db   = isset($cfg['database']) && $cfg['database'] !== '' ? $cfg['database'] : 'maccms10';
    $user = isset($cfg['username']) ? $cfg['username'] : 'mac';
    $pass = isset($cfg['password']) ? $cfg['password'] : '';
    $pre  = isset($cfg['prefix']) && $cfg['prefix'] !== '' ? $cfg['prefix'] : 'mac_';
    $pdo = new PDO('mysql:host=' . $host . ';port=' . $port . ';dbname=' . $db . ';charset=utf8mb4', $user, $pass, [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_TIMEOUT => 8,
        PDO::MYSQL_ATTR_INIT_COMMAND => 'SET NAMES utf8mb4',
    ]);
    $vod = $pre . 'vod';
    $post = $pre . 'agentos_search_postings';
    $queue = $pre . 'agentos_search_queue';
    $meta = $pre . 'agentos_search_meta';

    $wdRaw = isset($_GET['wd']) ? trim((string)$_GET['wd']) : '';
    if ($wdRaw === '') agentos_vs_out(['code' => 1001, 'msg' => '请输入搜索关键字']);
    if (mb_strlen($wdRaw, 'UTF-8') > 50) $wdRaw = mb_substr($wdRaw, 0, 50, 'UTF-8');
    $page = isset($_GET['page']) ? max(1, (int)$_GET['page']) : 1;
    $limit = isset($_GET['limit']) ? (int)$_GET['limit'] : 24;
    if ($limit < 12) $limit = 12;
    if ($limit > 48) $limit = 48;
    $offset = isset($_GET['offset']) ? max(0, (int)$_GET['offset']) : (($page - 1) * $limit);

    $parts = preg_split('/[\s\x{3000}]+/u', $wdRaw);
    $terms = [];
    foreach ($parts as $p) {
        $p = mb_strtolower(trim($p), 'UTF-8');
        if ($p !== '') $terms[] = $p;
    }
    if (!$terms) agentos_vs_out(['code' => 1001, 'msg' => '请输入搜索关键字']);
    if (mb_strlen($terms[0], 'UTF-8') < 2 && count($terms) === 1) {
        agentos_vs_out(['code' => 1001, 'msg' => '请至少输入 2 个字或字符']);
    }

    $tokens = [];
    foreach ($terms as $tm) {
        foreach (agentos_vs_tokens($tm) as $tk) $tokens[$tk] = 1;
    }
    $tokens = array_keys($tokens);
    if (!$tokens) agentos_vs_out(['code' => 1001, 'msg' => '请至少输入 2 个字或字符']);

    /* 索引是否就绪 */
    try {
        $ready = $pdo->query("SELECT v FROM `$meta` WHERE k='ready' LIMIT 1")->fetchColumn();
        $inited = $pdo->query("SELECT v FROM `$meta` WHERE k='initialized' LIMIT 1")->fetchColumn();
    } catch (Throwable $e) {
        agentos_vs_out(['code' => 2, 'msg' => '搜索索引尚未建立', 'info' => ['building' => true, 'remaining' => 0]]);
    }
    if ($inited !== '1' || $ready !== '1') {
        $remaining = 0;
        try { $remaining = (int)$pdo->query("SELECT COUNT(*) FROM `$queue`")->fetchColumn(); } catch (Throwable $e) {}
        agentos_vs_out(['code' => 2, 'msg' => '搜索索引准备中', 'info' => ['building' => true, 'remaining' => $remaining]]);
    }

    /* 统计每个词元的倒排条数，挑最稀有的词元做驱动；任一必需词元没有记录 -> 无结果 */
    $hashes = [];
    foreach ($tokens as $tk) $hashes[$tk] = agentos_vs_hash($tk);
    $uniq = array_values(array_unique(array_values($hashes)));
    $inH = [];
    foreach ($uniq as $h) $inH[] = $h;
    $counts = [];
    $st = $pdo->query("SELECT gram_hash, COUNT(*) AS c FROM `$post` WHERE gram_hash IN (" . implode(',', $inH) . ") AND vod_status=1 GROUP BY gram_hash");
    foreach ($st->fetchAll() as $cr) $counts[(string)$cr['gram_hash']] = (int)$cr['c'];
    $present = [];
    foreach ($hashes as $tk => $h) {
        $c = isset($counts[$h]) ? $counts[$h] : 0;
        if ($c <= 0) {
            agentos_vs_out(['code' => 1, 'info' => ['offset' => $offset, 'limit' => $limit, 'total' => 0, 'has_more' => false, 'rows' => [], 'terms' => $terms]]);
        }
        $present[] = ['hash' => $h, 'count' => $c];
    }
    usort($present, function ($a, $b) {
        if ($a['count'] === $b['count']) return 0;
        return $a['count'] < $b['count'] ? -1 : 1;
    });
    $use = array_slice($present, 0, 6);
    $driverHash = $use[0]['hash'];
    $joinHashes = [];
    for ($i = 1; $i < count($use); $i++) $joinHashes[] = $use[$i]['hash'];

    $fetchRows = function (array $ids) use ($pdo, $vod) {
        if (!$ids) return [];
        $in = implode(',', array_map('intval', $ids));
        $rows = $pdo->query("SELECT vod_id,vod_name,vod_pic,vod_remarks,vod_year,vod_area,vod_score,vod_time,type_id,type_id_1,vod_en,vod_actor,vod_director
            FROM `$vod` WHERE vod_id IN ($in) AND vod_status=1 AND vod_recycle_time=0")->fetchAll();
        $map = [];
        $hay = [];
        foreach ($rows as $r) {
            $id = (int)$r['vod_id'];
            $map[$id] = $r;
            $hay[$id] = mb_strtolower(trim((string)$r['vod_name']) . "\n" . trim((string)$r['vod_en']) . "\n" . trim((string)$r['vod_actor']) . "\n" . trim((string)$r['vod_director']), 'UTF-8');
        }
        return [$map, $hay];
    };
    $matchTerms = function ($haystack, array $terms) {
        foreach ($terms as $tm) {
            if ($tm !== '' && mb_stripos($haystack, $tm, 0, 'UTF-8') === false) return false;
        }
        return true;
    };

    $need = $offset + $limit + 1;
    $collected = [];
    $exhausted = false;

    if (count($use) === 1) {
        /* 单 token：直接按倒序取一页 */
        $st = $pdo->prepare("SELECT vod_id FROM `$post` WHERE gram_hash = ? AND vod_status=1 ORDER BY vod_time DESC, vod_id DESC LIMIT " . ($limit + 8) . " OFFSET $offset");
        $st->execute([$driverHash]);
        $ids = array_map('intval', $st->fetchAll(PDO::FETCH_COLUMN));
        list($map, $hay) = $fetchRows($ids);
        foreach ($ids as $id) {
            if (!isset($map[$id])) continue;
            if (!$matchTerms($hay[$id], $terms)) continue;
            $collected[] = $map[$id];
            if (count($collected) > $limit) break;
        }
        $pageRows = array_slice($collected, 0, $limit);
        $hasMore = count($collected) > $limit;
    } else {
        $joinSql = '';
        foreach ($joinHashes as $jh) $joinSql .= " JOIN `$post` pj" . $jh . " ON pj" . $jh . ".vod_id = p0.vod_id AND pj" . $jh . ".gram_hash = $jh";
        $sql = "SELECT p0.vod_id FROM `$post` p0" . $joinSql . " WHERE p0.gram_hash = " . $driverHash . " AND p0.vod_status=1 ORDER BY p0.vod_time DESC, p0.vod_id DESC";
        $scan = 0;
        $cap = 1600;
        $chunkSize = 100;
        while ($scan < $cap) {
            $sqlNow = $sql . " LIMIT $chunkSize OFFSET $scan";
            $ids = array_map('intval', $pdo->query($sqlNow)->fetchAll(PDO::FETCH_COLUMN));
            if (!$ids) { $exhausted = true; break; }
            $scan += count($ids);
            list($map, $hay) = $fetchRows($ids);
            foreach ($ids as $id) {
                if (!isset($map[$id])) continue;
                if (!$matchTerms($hay[$id], $terms)) continue;
                $collected[] = $map[$id];
            }
            if (count($collected) >= $need) break;
            if (count($ids) < $chunkSize) { $exhausted = true; break; }
        }
        $pageRows = array_slice($collected, $offset, $limit);
        $hasMore = count($collected) > ($offset + $limit);
        if (!$hasMore && !$exhausted && $scan >= $cap) $hasMore = true;
    }

    $out = [];
    foreach ($pageRows as $r) {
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
    agentos_vs_out(['code' => 1, 'info' => [
        'offset' => $offset,
        'limit' => $limit,
        'total' => 0,
        'has_more' => $hasMore,
        'rows' => $out,
        'terms' => $terms,
    ]]);
} catch (Throwable $e) {
    agentos_vs_out(['code' => 0, 'msg' => 'search error: ' . $e->getMessage()], 500);
}