<?php
/* AGENTOS-VOD-SEARCH-INDEX v2 (InnoDB 防 MyISAM 崩溃) — 影视站站内搜索倒排索引构建器
   动作: action=init 建表/建触发器/排队全量; action=step 处理一小批队列; action=status 查看进度
   表: mac_agentos_search_postings(gram_hash,vod_id,vod_time,vod_status) / mac_agentos_search_queue / mac_agentos_search_meta
   用法: 后台线程反复请求 /vod-search-index.php?action=step&limit=400，直到 done=true；之后新片由 mac_vod 触发器自动入队。 */
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');
set_time_limit(25);

function agentos_si_out($arr) {
    echo json_encode($arr, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}
function agentos_si_hash($token) {
    return sprintf('%u', crc32($token));
}
/* 从一段文本提取倒排词元：CJK 连续串取 2-gram；英文/数字连续串取整词小写 */
function agentos_si_tokens($text) {
    $text = mb_strtolower((string)$text, 'UTF-8');
    if ($text === '') return [];
    $tokens = [];
    if (preg_match_all('/[\p{Han}\p{Hiragana}\p{Katakana}\p{Hangul}]+|[a-z0-9]+/u', $text, $m)) {
        foreach ($m[0] as $run) {
            if (preg_match('/^[a-z0-9]+$/', $run)) {
                $len = strlen($run);
                if ($len >= 2) $tokens[$run] = 1;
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
    if (!is_file($cfgFile)) agentos_si_out(['code' => 0, 'msg' => 'database config missing']);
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
    $action = isset($_GET['action']) ? $_GET['action'] : 'status';

    $ensure = function () use ($pdo, $vod, $post, $queue, $meta) {
        $pdo->exec("CREATE TABLE IF NOT EXISTS `$post` (
            gram_hash INT UNSIGNED NOT NULL,
            vod_id INT NOT NULL,
            vod_time INT NOT NULL DEFAULT 0,
            vod_status TINYINT NOT NULL DEFAULT 1,
            PRIMARY KEY (gram_hash, vod_id),
            KEY idx_gst (gram_hash, vod_status, vod_time),
            KEY idx_vod (vod_id)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        $pdo->exec("CREATE TABLE IF NOT EXISTS `$queue` (
            vod_id INT NOT NULL,
            queued_at INT NOT NULL DEFAULT 0,
            PRIMARY KEY (vod_id)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        $pdo->exec("CREATE TABLE IF NOT EXISTS `$meta` (
            k VARCHAR(32) NOT NULL,
            v VARCHAR(255) NOT NULL DEFAULT '',
            PRIMARY KEY (k)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
    };
    $metaGet = function ($k) use ($pdo, $meta) {
        $st = $pdo->prepare("SELECT v FROM `$meta` WHERE k = ? LIMIT 1");
        $st->execute([$k]);
        $v = $st->fetchColumn();
        return $v === false ? null : (string)$v;
    };
    $metaSet = function ($k, $v) use ($pdo, $meta) {
        $st = $pdo->prepare("INSERT INTO `$meta` (k,v) VALUES (?,?) ON DUPLICATE KEY UPDATE v=VALUES(v)");
        $st->execute([$k, (string)$v]);
    };
    $ensureTriggers = function () use ($pdo, $vod, $queue) {
        try {
            $pdo->exec("DROP TRIGGER IF EXISTS trg_agentos_search_vod_ai");
            $pdo->exec("CREATE TRIGGER trg_agentos_search_vod_ai AFTER INSERT ON `$vod` FOR EACH ROW INSERT IGNORE INTO `$queue` (vod_id,queued_at) VALUES (NEW.vod_id, UNIX_TIMESTAMP())");
            $pdo->exec("DROP TRIGGER IF EXISTS trg_agentos_search_vod_au");
            $pdo->exec("CREATE TRIGGER trg_agentos_search_vod_au AFTER UPDATE ON `$vod` FOR EACH ROW INSERT IGNORE INTO `$queue` (vod_id,queued_at) SELECT NEW.vod_id, UNIX_TIMESTAMP() FROM DUAL WHERE NOT (OLD.vod_name <=> NEW.vod_name) OR NOT (OLD.vod_en <=> NEW.vod_en) OR NOT (OLD.vod_actor <=> NEW.vod_actor) OR NOT (OLD.vod_director <=> NEW.vod_director) OR NOT (OLD.vod_status <=> NEW.vod_status) OR NOT (OLD.vod_recycle_time <=> NEW.vod_recycle_time) OR NOT (OLD.vod_time <=> NEW.vod_time)");
            $pdo->exec("DROP TRIGGER IF EXISTS trg_agentos_search_vod_ad");
            $pdo->exec("CREATE TRIGGER trg_agentos_search_vod_ad AFTER DELETE ON `$vod` FOR EACH ROW INSERT IGNORE INTO `$queue` (vod_id,queued_at) VALUES (OLD.vod_id, UNIX_TIMESTAMP())");
            return true;
        } catch (Throwable $e) {
            /* 触发器创建失败不影响手动增量接口；下次 init 再试 */
            return false;
        }
    };

    if ($action === 'init') {
        $ensure();
        if ($metaGet('triggers') !== '1') {
            if ($ensureTriggers()) $metaSet('triggers', '1');
        }
        $initialized = $metaGet('initialized');
        $force = !empty($_GET['force']);
        if ($initialized !== '1' || $force) {
            $pdo->exec("TRUNCATE TABLE `$post`");
            $pdo->exec("TRUNCATE TABLE `$queue`");
            $pdo->exec("INSERT IGNORE INTO `$queue` (vod_id,queued_at) SELECT vod_id, UNIX_TIMESTAMP() FROM `$vod`");
            $metaSet('initialized', '1');
            $metaSet('ready', '0');
            $metaSet('schema', '1');
        }
        $st = $pdo->query("SELECT COUNT(*) FROM `$queue`");
        agentos_si_out(['code' => 1, 'info' => ['initialized' => true, 'remaining' => (int)$st->fetchColumn(), 'ready' => $metaGet('ready') === '1']]);
    }

    if ($action === 'status') {
        $ensure();
        $remaining = (int)$pdo->query("SELECT COUNT(*) FROM `$queue`")->fetchColumn();
        $postings = (int)$pdo->query("SELECT COUNT(*) FROM `$post`")->fetchColumn();
        $triggers = [];
        try { $triggers = $pdo->query("SHOW TRIGGERS LIKE 'mac_vod'")->fetchAll(PDO::FETCH_COLUMN, 0); } catch (Throwable $e) {}
        agentos_si_out(['code' => 1, 'info' => ['initialized' => $metaGet('initialized') === '1', 'ready' => $metaGet('ready') === '1', 'remaining' => $remaining, 'postings' => $postings, 'triggers' => $triggers]]);
    }

    /* step */
    $ensure();
    if ($metaGet('initialized') !== '1') {
        agentos_si_out(['code' => 2, 'msg' => 'not initialized']);
    }
    $limit = isset($_GET['limit']) ? (int)$_GET['limit'] : 400;
    if ($limit < 50) $limit = 50;
    if ($limit > 1500) $limit = 1500;
    $lockPath = sys_get_temp_dir() . '/agentos-search-index.lock';
    $lock = @fopen($lockPath, 'c');
    if (!$lock || !@flock($lock, LOCK_EX | LOCK_NB)) {
        agentos_si_out(['code' => 1, 'info' => ['busy' => true, 'done' => false]]);
    }
    try {
        $remaining = (int)$pdo->query("SELECT COUNT(*) FROM `$queue`")->fetchColumn();
        if ($remaining === 0) {
            $metaSet('ready', '1');
            agentos_si_out(['code' => 1, 'info' => ['done' => true, 'remaining' => 0, 'processed' => 0]]);
        }
        $ids = $pdo->query("SELECT vod_id FROM `$queue` ORDER BY vod_id LIMIT $limit")->fetchAll(PDO::FETCH_COLUMN);
        $ids = array_map('intval', $ids);
        if (!$ids) {
            $metaSet('ready', '1');
            agentos_si_out(['code' => 1, 'info' => ['done' => true, 'remaining' => 0, 'processed' => 0]]);
        }
        $in = implode(',', $ids);
        $pdo->exec("DELETE FROM `$post` WHERE vod_id IN ($in)");
        $rows = $pdo->query("SELECT vod_id,vod_name,vod_en,vod_actor,vod_director,vod_time
            FROM `$vod` WHERE vod_id IN ($in) AND vod_status=1 AND vod_recycle_time=0")->fetchAll();
        $values = [];
        $tokenTotal = 0;
        foreach ($rows as $r) {
            $vid = (int)$r['vod_id'];
            $vtime = (int)$r['vod_time'];
            $text = trim((string)$r['vod_name']) . "\n" . trim((string)$r['vod_en']) . "\n" . trim((string)$r['vod_actor']) . "\n" . trim((string)$r['vod_director']);
            $tokens = agentos_si_tokens($text);
            foreach ($tokens as $tk) {
                $h = agentos_si_hash($tk);
                $values[] = '(' . $h . ',' . $vid . ',' . $vtime . ',1)';
                $tokenTotal++;
                if (count($values) >= 2000) {
                    $pdo->exec("INSERT INTO `$post` (gram_hash,vod_id,vod_time,vod_status) VALUES " . implode(',', $values));
                    $values = [];
                }
            }
        }
        if ($values) {
            $pdo->exec("INSERT INTO `$post` (gram_hash,vod_id,vod_time,vod_status) VALUES " . implode(',', $values));
            $values = [];
        }
        $pdo->exec("DELETE FROM `$queue` WHERE vod_id IN ($in)");
        $remaining = (int)$pdo->query("SELECT COUNT(*) FROM `$queue`")->fetchColumn();
        if ($remaining === 0) $metaSet('ready', '1');
        agentos_si_out(['code' => 1, 'info' => [
            'done' => $remaining === 0,
            'remaining' => $remaining,
            'processed' => count($ids),
            'active' => count($rows),
            'tokens' => $tokenTotal,
        ]]);
    } finally {
        @flock($lock, LOCK_UN);
        @fclose($lock);
    }
} catch (Throwable $e) {
    http_response_code(500);
    agentos_si_out(['code' => 0, 'msg' => 'index error: ' . $e->getMessage()]);
}