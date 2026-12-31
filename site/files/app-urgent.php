<?php
/* =========================================================
   البيع العاجل في بلدنا
   GET  app-urgent.php?list=1&cc=SY   الإعلانات العاجلة الآن، والباقي من مدتها، وعدد إعلانات 24 و48 ساعة
   GET  app-urgent.php?id=5           حالة إعلان، وهل يحق لك تفعيله
   POST do=on|off id                  صاحب الإعلان أو المدير، لمدة 3 أيام
   للعضو إعلانان عاجلان معاً، ولا يعاد الإعلان نفسه قبل 7 أيام. المدير بلا حد.
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow'); header('Content-Type: application/json; charset=utf-8');
if (!is_installed()) { http_response_code(503); exit('{}'); }
$out = function (array $o, int $c = 200): never { http_response_code($c); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
$int = fn($v): int => is_string($v) && preg_match('/^\d{1,9}$/', $v) ? (int)$v : 0; $now = time();
try {
    $my = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    db()->exec('CREATE TABLE IF NOT EXISTS ad_urgent (ad_id INT NOT NULL PRIMARY KEY, at INT NOT NULL, until_at INT NOT NULL)' . ($my ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : ''));
    if ($_SERVER['REQUEST_METHOD'] === 'POST') {
        start_session(); $u = user(); if (!$u) $out(['err' => 'سجّل الدخول أولاً'], 401); csrf_check(); $boss = is_admin();
        if (!empty($_SESSION['imp'])) $out(['err' => 'أنت تتصفح بحساب عضو آخر'], 403);
        $a = one('SELECT id, user_id, status FROM ads WHERE id = ?', [$int($_POST['id'] ?? '')]); $do = $_POST['do'] ?? '';
        if (!$a) $out(['err' => 'لم أجد الإعلان'], 404);
        if ((int)$a['user_id'] !== (int)$u['id'] && !$boss) $out(['err' => 'ليس إعلانك'], 403);
        $id = (int)$a['id']; $r = one('SELECT at, until_at FROM ad_urgent WHERE ad_id = ?', [$id]);
        if ($do === 'off') { q('UPDATE ad_urgent SET until_at = ? WHERE ad_id = ? AND until_at > ?', [$now, $id, $now]); $out(['ok' => true, 'until' => 0, 'can' => true]); }
        if ($do !== 'on') $out(['err' => 'بيانات ناقصة'], 422);
        if ($a['status'] !== 'active') $out(['err' => 'الإعلان غير منشور'], 409);
        if ($r && (int)$r['until_at'] > $now) $out(['ok' => true, 'until' => (int)$r['until_at'], 'can' => true]);
        $end = $now + 259200; $at = $now; // أوقفه ثم عاد قبل انتهاء الأيام الثلاثة: يكمل المدة نفسها
        if (!$boss) {
            if (is_file(__DIR__ . '/app-perms-lib.php')) { require_once __DIR__ . '/app-perms-lib.php'; if (!pm_can_urgent((int)$u['id'])) $out(['err' => 'رتبتك لا تسمح بالبيع العاجل. راسل الإدارة.'], 403); }
            if ($r && (int)$r['at'] > $now - 259200) { $at = (int)$r['at']; $end = $at + 259200; }
            elseif ($r && (int)$r['at'] > $now - 604800) $out(['err' => 'يمكنك إعادة البيع العاجل لهذا الإعلان بعد 7 أيام من آخر مرة'], 429);
            if ((int)val("SELECT COUNT(*) FROM ad_urgent g JOIN ads a ON a.id = g.ad_id WHERE a.user_id = ? AND a.status = 'active' AND g.until_at > ?", [(int)$u['id'], $now]) >= 2) $out(['err' => 'لديك إعلانان عاجلان الآن. أوقف أحدهما أولاً'], 429);
        }
        q('DELETE FROM ad_urgent WHERE ad_id = ?', [$id]); q('INSERT INTO ad_urgent (ad_id, at, until_at) VALUES (?, ?, ?)', [$id, $now, $now + 259200]);
        $out(['ok' => true, 'until' => $now + 259200, 'can' => true]);
    }
    if (isset($_GET['list'])) {
        $cc = is_string($_GET['cc'] ?? null) ? strtolower(substr($_GET['cc'], 0, 2)) : ''; $l = [];
        foreach (q("SELECT a.*, g.until_at AS u_end FROM ad_urgent g JOIN ads a ON a.id = g.ad_id WHERE a.status = 'active' AND g.until_at > ? ORDER BY g.at DESC LIMIT 200", [$now])->fetchAll(PDO::FETCH_ASSOC) as $a) {
            if ($cc !== '' && strtolower((string)$a['country']) !== $cc) continue; if (count($l) >= 40) break;
            $f = val('SELECT file FROM ad_images WHERE ad_id = ? ORDER BY sort, id LIMIT 1', [(int)$a['id']]);
            $l[] = ['id' => (int)$a['id'], 't' => (string)$a['title'], 'p' => trim(html_entity_decode(strip_tags((string)money($a['price'] ?? null, $a['country'] ?? null)), ENT_QUOTES, 'UTF-8')), 'c' => (string)($a['city'] ?? ''), 'cc' => (string)($a['country'] ?? ''), 'i' => $f ? (string)img_url($f) : null, 'left' => max(0, (int)$a['u_end'] - $now)];
        }
        $n = [0, 0];
        try {
            foreach (q("SELECT country, created_at FROM ads WHERE status = 'active' ORDER BY id DESC LIMIT 1000")->fetchAll(PDO::FETCH_ASSOC) as $a) {
                if ($cc !== '' && strtolower((string)$a['country']) !== $cc) continue;
                $t = is_numeric($a['created_at']) ? (int)$a['created_at'] : (int)strtotime((string)$a['created_at']); $n[0] += $t > $now - 86400 ? 1 : 0; $n[1] += $t > $now - 172800 ? 1 : 0;
            }
        } catch (Throwable $e) { error_log('app-urgent n: ' . $e->getMessage()); $n = null; }
        $out(['ok' => true, 'items' => $l] + ($n ? ['n24' => $n[0], 'n48' => $n[1]] : []));
    }
    $a = one('SELECT id, user_id, status FROM ads WHERE id = ?', [$int($_GET['id'] ?? '')]); if (!$a) $out(['err' => 'لم أجد الإعلان'], 404);
    $can = false; if (!empty($_COOKIE)) { start_session(); $u = user(); $can = $u && empty($_SESSION['imp']) && $a['status'] === 'active' && ((int)$a['user_id'] === (int)$u['id'] || is_admin()); }
    $t = (int)val('SELECT until_at FROM ad_urgent WHERE ad_id = ?', [(int)$a['id']]);
    $out(['ok' => true, 'until' => $t > $now ? $t : 0, 'can' => $can]);
} catch (Throwable $e) { error_log('app-urgent: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
