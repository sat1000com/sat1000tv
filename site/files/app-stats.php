<?php
/* =========================================================
   عدّاد الزوار الفعليين: كل جهاز يُحسب مرة واحدة في اليوم
   POST app-stats.php   v=رقم عشوائي للجهاز  s=app|web  m=طراز الجهاز  g,i,t=الصفحة المفتوحة في المتصفح
   عنوان الإنترنت ودولته والصفحة للمدير العام وحده، وتُمحى بعد 30 يوماً
   GET  app-stats.php   الأرقام، للمدير العام فقط (JSON)   ?uid=5 أجهزة عضو
   GET  app-stats.php?live=5  من دخل بعد السجل رقم 5، لتنبيه المدير. الدخول يُسجّل عند أول زيارة أو بعد غياب نصف ساعة
   لا يُحسب المدير ولا برامج محركات البحث
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow'); header('Content-Type: application/json; charset=utf-8');
if (!is_installed()) { http_response_code(503); exit('{}'); }
$out = function (array $o, int $c = 200): never { http_response_code($c); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
if (!empty($_COOKIE)) start_session(); // لا ننشئ جلسة لزائر ليس له جلسة
$boss = !empty($_SESSION) && is_admin();
$post = $_SERVER['REQUEST_METHOD'] === 'POST';
// المتصفحات تحتفظ بالملف القديم، فنرفع رقم نسخته في القالب مرة واحدة. يكفي أن يدخل أي زائر بعد التحديث
$fresh = function (): string { $f = __DIR__ . '/app/layout.php'; $a = '~assets/app-popup\.js\?v=(?:[1-9]|1[0-3])"~'; $code = is_file($f) ? (string)file_get_contents($f) : '';
    if (preg_match($a, $code)) { $new = (string)preg_replace($a, 'assets/app-popup.js?v=14"', $code); $good = true; try { token_get_all($new, TOKEN_PARSE); } catch (Throwable $e) { $good = false; } $t = $f . '.' . bin2hex(random_bytes(4)) . '.new';
        if ($good && @file_put_contents($t, $new) === strlen($new)) { @chmod($t, fileperms($f) & 0777); if (@rename($t, $f)) { if (function_exists('opcache_invalidate')) @opcache_invalidate($f, true); } } @unlink($t); $code = (string)@file_get_contents($f); }
    return $code; };
if (!$post && !$boss) $out(['err' => 'للمدير العام فقط'], 403);
try {
    $my = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    db()->exec('CREATE TABLE IF NOT EXISTS stat_visits (day INT NOT NULL, vid CHAR(24) NOT NULL, src CHAR(3) NOT NULL, uid INT NOT NULL DEFAULT 0, fresh INT NOT NULL DEFAULT 0, first_at INT NOT NULL, last_at INT NOT NULL, PRIMARY KEY (day, vid))' . ($my ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : ''));
    try { q('SELECT dev FROM stat_visits LIMIT 1'); } catch (Throwable $e) { db()->exec("ALTER TABLE stat_visits ADD COLUMN dev VARCHAR(60) NOT NULL DEFAULT ''"); }
    try { q('SELECT ttl FROM stat_visits LIMIT 1'); } catch (Throwable $e) { foreach (['ip VARCHAR(45)', 'cc VARCHAR(2)', 'page VARCHAR(40)', 'ttl VARCHAR(90)'] as $c) try { db()->exec("ALTER TABLE stat_visits ADD COLUMN $c NOT NULL DEFAULT ''"); } catch (Throwable $e) {} }
    try { q('SELECT id FROM stat_enter LIMIT 1'); } catch (Throwable $e) { db()->exec('CREATE TABLE IF NOT EXISTS stat_enter (id INTEGER PRIMARY KEY ' . ($my ? 'AUTO_INCREMENT' : 'AUTOINCREMENT') . ", at INT NOT NULL, vid CHAR(24) NOT NULL, uid INT NOT NULL DEFAULT 0, src CHAR(3) NOT NULL, dev VARCHAR(60) NOT NULL DEFAULT '', fresh INT NOT NULL DEFAULT 0)" . ($my ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : '')); }
    $now = time(); $day = (int)date('Ymd');
    if (!$post && isset($_GET['live'])) {
        $at = is_string($_GET['live']) && preg_match('/^\d{1,9}$/', $_GET['live']) ? (int)$_GET['live'] : 0;
        $l = array_map(fn($r) => ['id' => (int)$r['id'], 'at' => max(0, $now - (int)$r['at']), 'u' => (int)$r['uid'], 'n' => (int)$r['uid'] > 0 ? (string)val('SELECT name FROM users WHERE id = ?', [(int)$r['uid']]) : '', 's' => (string)$r['src'], 'm' => (string)$r['dev'], 'f' => (int)$r['fresh']],
            q('SELECT * FROM stat_enter WHERE id > ? ORDER BY id DESC LIMIT 40', [$at])->fetchAll(PDO::FETCH_ASSOC));
        $out(['ok' => true, 'max' => (int)val('SELECT MAX(id) FROM stat_enter'), 'online' => (int)val('SELECT COUNT(*) FROM stat_visits WHERE day >= ? AND last_at > ?', [(int)date('Ymd', $now - 86400), $now - 420]), 'items' => $l]);
    }
    if ($post) {
        if (setting('bl_tag', '') !== '14') { set_setting('bl_tag', '14'); $fresh(); }
        $v = is_string($_POST['v'] ?? null) ? $_POST['v'] : ''; $s = ($_POST['s'] ?? '') === 'app' ? 'app' : 'web';
        if (!preg_match('/^[a-f0-9]{32}$/', $v)) $out(['err' => 'bad'], 422);
        if ($boss || !empty($_SESSION['imp']) || preg_match('/bot|crawl|spider|slurp|preview|lighthouse|headless|facebookexternalhit|python|curl|wget/i', (string)($_SERVER['HTTP_USER_AGENT'] ?? 'bot'))) $out(['ok' => true]);
        if (!rate_limit('stat', 1500, 3600)) $out(['ok' => true]);
        $id = substr(hash('sha256', 'baladna-visit|' . $v), 0, 24); $u = !empty($_SESSION) ? user() : null; $uid = $u ? (int)$u['id'] : 0;
        $m = $s === 'app' && is_string($_POST['m'] ?? null) ? trim(mb_substr((string)preg_replace('/[^\p{L}\p{N} ._+()\-]/u', '', $_POST['m']), 0, 60)) : '';
        $row = q('SELECT uid, dev FROM stat_visits WHERE day = ? AND vid = ?', [$day, $id])->fetch(); $last = (int)val('SELECT MAX(last_at) FROM stat_visits WHERE vid = ?', [$id]);
        if ($row) q('UPDATE stat_visits SET last_at = ?, uid = ?, dev = ? WHERE day = ? AND vid = ?', [$now, $uid ?: (int)$row['uid'], $m !== '' ? $m : (string)$row['dev'], $day, $id]);
        else {
            $old = (int)val('SELECT COUNT(*) FROM stat_visits WHERE vid = ?', [$id]) > 0;
            try { q('INSERT INTO stat_visits (day, vid, src, uid, fresh, first_at, last_at, dev) VALUES (?, ?, ?, ?, ?, ?, ?, ?)', [$day, $id, $s, $uid, $old ? 0 : 1, $now, $now, $m]); } catch (Throwable $e) {} // وصل الطلب نفسه مرتين معاً
            if (random_int(1, 20) === 1) q("UPDATE stat_visits SET ip = '', cc = '', page = '', ttl = '' WHERE day < ? AND (ip <> '' OR page <> '')", [(int)date('Ymd', $now - 30 * 86400)]);
            if (random_int(1, 200) === 1) q('DELETE FROM stat_visits WHERE day < ?', [(int)date('Ymd', $now - 400 * 86400)]);
        }
        // من أين، وأي صفحة. الصفحات الخاصة (المحادثة والحساب) يُحفظ نوعها فقط بلا عنوان
        $ip = (string)client_ip(); if (!filter_var($ip, FILTER_VALIDATE_IP)) $ip = ''; $cc = ''; if ($ip !== '' && is_file(__DIR__ . '/app-geo-lib.php')) { require_once __DIR__ . '/app-geo-lib.php'; $cc = bl_geo($ip); }
        $g = $s === 'web' && is_string($_POST['g'] ?? null) && preg_match('/^[a-z-]{1,20}$/', $_POST['g']) ? $_POST['g'] : ''; $i = $g !== '' && is_string($_POST['i'] ?? null) && preg_match('/^[1-9]\d{0,8}$/', $_POST['i']) ? ':' . $_POST['i'] : '';
        $open = in_array($g, ['home', 'ad', 'cats', 'search', 'seller', 'page', 'near'], true); if (!$open) $i = '';
        $t = $open && $g !== 'home' && is_string($_POST['t'] ?? null) ? trim(mb_substr((string)preg_replace(['/[\x00-\x1F<>]/u', '/\s*[|·—–-]\s*(بلدنا|kazzaz).*$/iu'], ' ', $_POST['t']), 0, 80)) : '';
        q('UPDATE stat_visits SET ip = ?, cc = ?, page = ?, ttl = ? WHERE day = ? AND vid = ?', [$ip, $cc, $g . $i, $t, $day, $id]);
        if ($now - $last > 1800 && rate_limit('enter', 120, 3600)) {
            q('INSERT INTO stat_enter (at, vid, uid, src, dev, fresh) VALUES (?, ?, ?, ?, ?, ?)', [$now, $id, $uid ?: (int)($row['uid'] ?? 0), $s, $m, $last === 0 ? 1 : 0]);
            if (random_int(1, 50) === 1) q('DELETE FROM stat_enter WHERE at < ?', [$now - 7 * 86400]);
        }
        if (is_file(__DIR__ . '/app-seo-lib.php')) { require_once __DIR__ . '/app-seo-lib.php'; seo_tick(); }
        $out(['ok' => true]);
    }
    // العضو الذي دخل من جهازين يُحسب شخصاً واحداً
    // والجهاز الذي تصفح ضيفاً ثم دخل لا يُحسب مرتين
    $people = function (string $w, array $p): int { return (int)val("SELECT COUNT(DISTINCT CASE WHEN t.u > 0 THEN t.u END) + COALESCE(SUM(CASE WHEN t.u = 0 THEN 1 ELSE 0 END), 0) FROM (SELECT vid, MAX(uid) AS u FROM stat_visits WHERE $w GROUP BY vid) t", $p); };
    $ago = fn(int $n): int => (int)date('Ymd', strtotime("-$n day", $now)); $days = [];
    for ($i = 13; $i >= 0; $i--) { $d = $ago($i); $days[] = ['d' => $d, 'n' => $people('day = ?', [$d])]; }
    // الأجهزة: طرازها وصاحبها إن كان عضواً وآخر دخول. المدير وحده يراها
    $where = []; foreach (q("SELECT vid, ip, cc, page, ttl FROM stat_visits WHERE day >= ? AND (ip <> '' OR page <> '') ORDER BY last_at", [$ago(30)])->fetchAll(PDO::FETCH_ASSOC) as $r) $where[(string)$r['vid']] = $r;
    $devices = fn(string $w): array => array_map(fn($r) => ['ip' => (string)($where[(string)$r['vid']]['ip'] ?? ''), 'cc' => (string)($where[(string)$r['vid']]['cc'] ?? ''), 'pg' => (string)($where[(string)$r['vid']]['page'] ?? ''), 'pt' => (string)($where[(string)$r['vid']]['ttl'] ?? ''), 'm' => (string)$r['m'], 'u' => (int)$r['u'], 'n' => (int)$r['u'] > 0 ? (string)val('SELECT name FROM users WHERE id = ?', [(int)$r['u']]) : '', 'at' => $now - (int)$r['at'], 's' => (string)$r['s'], 't' => (int)$r['d'] === $day ? 1 : 0],
        q("SELECT vid, MAX(dev) AS m, MAX(uid) AS u, MAX(last_at) AS at, MIN(src) AS s, MAX(day) AS d FROM stat_visits GROUP BY vid HAVING $w ORDER BY MAX(last_at) DESC LIMIT 200")->fetchAll(PDO::FETCH_ASSOC));
    if (isset($_GET['uid'])) $out(['ok' => true, 'devices' => is_string($_GET['uid']) && preg_match('/^[1-9]\d{0,8}$/', $_GET['uid']) ? $devices('MAX(uid) = ' . (int)$_GET['uid']) : []]);
    $phones = array_merge($devices("MIN(src) = 'app'"), $devices("MIN(src) = 'web' AND MAX(day) = $day"));
    $code = $fresh();
    // شكل التطبيق للموقع: يُفعّل مرة واحدة، ولا يعود إن أوقفه المدير من app-skin.php
    if (setting('app_skin', '') !== '0' && is_file(__DIR__ . '/app-skin-lib.php')) { require_once __DIR__ . '/app-skin-lib.php'; if (!bl_skin_on() && bl_skin_set(true)) set_setting('app_skin', '1'); }
    $out(['ok' => true, 'today' => end($days)['n'], 'yesterday' => $days[12]['n'], 'week' => $people('day >= ?', [$ago(6)]), 'month' => $people('day >= ?', [$ago(29)]), 'online' => $people('last_at > ?', [$now - 420]),
        // من فتحوا التطبيق نفسه
        'apps' => ['total' => $people("src = 'app'", []), 'today' => $people("src = 'app' AND day = ?", [$day]), 'week' => $people("src = 'app' AND day >= ?", [$ago(6)]), 'month' => $people("src = 'app' AND day >= ?", [$ago(29)]),
            'fresh' => $people("src = 'app' AND fresh = 1 AND day = ?", [$day]), 'members' => (int)val("SELECT COUNT(DISTINCT uid) FROM stat_visits WHERE src = 'app' AND uid > 0"), 'online' => $people("src = 'app' AND last_at > ?", [$now - 420])], 'phones' => $phones,
        // زوار المتصفح وحدهم
        'web' => ['today' => $people("src = 'web' AND day = ?", [$day]), 'yesterday' => $people("src = 'web' AND day = ?", [$ago(1)]), 'week' => $people("src = 'web' AND day >= ?", [$ago(6)]), 'month' => $people("src = 'web' AND day >= ?", [$ago(29)]), 'online' => $people("src = 'web' AND last_at > ?", [$now - 420]), 'days' => array_map(fn($x) => $people("src = 'web' AND day = ?", [$x['d']]), $days)],
        'since' => (int)val('SELECT MIN(day) FROM stat_visits'), 'site' => str_contains($code, 'app-popup.js'), 'days' => $days]);
} catch (Throwable $e) { error_log('app-stats: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
