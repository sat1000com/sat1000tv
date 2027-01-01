<?php
/* =========================================================
   بطاقة العضو: نشاطه المهني، ومنطقته، وعدد زيارات ملفه
   GET  app-member.php?id=5         ما كتبه العضو، ورتبته، وزيارات ملفه
   POST do=see id                   زيارة: تُحسب مرة في اليوم لكل زائر، ولا تُحسب زيارته لنفسه
   POST do=save company craft trade work area [id]   العضو لنفسه، والمدير لغيره
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow'); header('Content-Type: application/json; charset=utf-8');
if (!is_installed()) { http_response_code(503); exit('{}'); }
const MB_F = ['company', 'craft', 'trade', 'work', 'area'];
$out = function (array $o, int $c = 200): never { http_response_code($c); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
$num = fn($v): int => is_string($v) && preg_match('/^\d{1,9}$/', $v) ? (int)$v : 0; $now = time(); $post = $_SERVER['REQUEST_METHOD'] === 'POST'; $do = is_string($_POST['do'] ?? null) ? $_POST['do'] : '';
try {
    $e = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql' ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : '';
    db()->exec("CREATE TABLE IF NOT EXISTS bl_member (user_id INT NOT NULL PRIMARY KEY, company VARCHAR(80) NOT NULL DEFAULT '', craft VARCHAR(80) NOT NULL DEFAULT '', trade VARCHAR(80) NOT NULL DEFAULT '', work VARCHAR(80) NOT NULL DEFAULT '', area VARCHAR(80) NOT NULL DEFAULT '', views INT NOT NULL DEFAULT 0)" . $e);
    db()->exec('CREATE TABLE IF NOT EXISTS bl_member_seen (user_id INT NOT NULL, day INT NOT NULL, who CHAR(20) NOT NULL, PRIMARY KEY (user_id, day, who))' . $e);
    $id = $num($post ? ($_POST['id'] ?? '') : ($_GET['id'] ?? '')); $make = function (int $id): void { if (!val('SELECT COUNT(*) FROM bl_member WHERE user_id = ?', [$id])) { try { q('INSERT INTO bl_member (user_id) VALUES (?)', [$id]); } catch (Throwable $e) {} } };
    if ($post && $do === 'see') {
        if (!$id || !val("SELECT COUNT(*) FROM users WHERE id = ? AND status = 'active'", [$id])) $out(['ok' => false]); if (preg_match('/bot|crawl|spider|slurp/i', (string)($_SERVER['HTTP_USER_AGENT'] ?? '')) || !rate_limit('mb_see', 120, 600)) $out(['ok' => true]);
        $me = 0; if (!empty($_COOKIE)) { start_session(); $me = (int)(user()['id'] ?? 0); } if ($me === $id) $out(['ok' => true]);
        $salt = (string)setting('bl_mb_salt', ''); if ($salt === '') { $salt = bin2hex(random_bytes(12)); set_setting('bl_mb_salt', $salt); }
        $who = substr(hash('sha256', $salt . '|' . ($me ? 'u' . $me : client_ip() . '|' . ($_SERVER['HTTP_USER_AGENT'] ?? ''))), 0, 20); $day = (int)date('Ymd');
        if (!val('SELECT COUNT(*) FROM bl_member_seen WHERE user_id = ? AND day = ? AND who = ?', [$id, $day, $who])) { $new = true; try { q('INSERT INTO bl_member_seen (user_id, day, who) VALUES (?, ?, ?)', [$id, $day, $who]); } catch (Throwable $e) { $new = false; } if ($new) { $make($id); q('UPDATE bl_member SET views = views + 1 WHERE user_id = ?', [$id]); } q('DELETE FROM bl_member_seen WHERE day < ?', [(int)date('Ymd', $now - 172800)]); }
        $out(['ok' => true]);
    }
    if ($post) {
        start_session(); $u = user(); if (!$u) $out(['err' => 'سجّل الدخول أولاً'], 401); csrf_check(); if (!empty($_SESSION['imp'])) $out(['err' => 'أنت تتصفح بحساب عضو آخر'], 403); if ($do !== 'save') $out(['err' => 'بيانات ناقصة'], 422);
        $id = $id ?: (int)$u['id']; if ($id !== (int)$u['id'] && !is_admin()) $out(['err' => 'ليس حسابك'], 403); if (!val('SELECT COUNT(*) FROM users WHERE id = ?', [$id])) $out(['err' => 'لم أجد العضو'], 404);
        $set = []; foreach (MB_F as $f) if (isset($_POST[$f]) && is_string($_POST[$f])) $set[$f] = mb_substr(trim((string)preg_replace('/\s+/u', ' ', str_replace(['<', '>'], '', strip_tags((string)preg_replace('/[\x00-\x1F\x7F]+/u', ' ', $_POST[$f]))))), 0, 80);
        if (!$set) $out(['err' => 'بيانات ناقصة'], 422); $make($id); q('UPDATE bl_member SET ' . implode(', ', array_map(fn($f) => $f . ' = ?', array_keys($set))) . ' WHERE user_id = ?', [...array_values($set), $id]); $out(['ok' => true]);
    }
    $u = $id ? one("SELECT id, role FROM users WHERE id = ? AND status = 'active'", [$id]) : null; if (!$u) $out(['err' => 'لم أجد العضو'], 404);
    $r = one('SELECT * FROM bl_member WHERE user_id = ?', [$id]) ?: []; $o = ['ok' => true, 'id' => $id, 'views' => (int)($r['views'] ?? 0), 'rank' => '']; foreach (MB_F as $f) $o[$f] = (string)($r[$f] ?? '');
    if (is_file(__DIR__ . '/app-perms-lib.php')) { require_once __DIR__ . '/app-perms-lib.php'; if (pm_on() && !pm_free($id)) { $p = pm_of($id); if ($p['own'] && $p['d'] !== 0) $o['rank'] = $p['name']; } }
    $out($o);
} catch (Throwable $e) { error_log('app-member: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
