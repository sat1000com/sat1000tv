<?php
/* صلاحيات الأعضاء، من التطبيق
   GET ?me=1   للعضو: رتبته وما بقي له     GET ?state=1 | ?uid= | ?q=   للمدير     POST للمدير: on off rank delrank def member */
require __DIR__ . '/app/bootstrap.php'; require_once __DIR__ . '/app-perms-lib.php';
header('X-Robots-Tag: noindex, nofollow'); header('Cache-Control: no-store'); header('X-Content-Type-Options: nosniff'); header('Content-Type: application/json; charset=utf-8');
$out = function (array $a, int $c = 200): never { http_response_code($c); echo json_encode($a, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
if (!is_installed()) $out(['err' => 'الموقع غير مثبّت'], 503);
start_session(); $u = user(); if (!$u) $out(['err' => 'سجّل الدخول أولاً'], 401);
$boss = is_admin() && empty($_SESSION['imp']); $n = fn($v): int => is_scalar($v) ? (int)$v : 0; $S = fn($v): string => is_string($v) ? trim($v) : '';
try {
    pm_db();
    if (isset($_GET['me'])) { $id = (int)$u['id']; $free = pm_free($id); $on = pm_on() && !$free; $out(['ok' => true, 'on' => $on] + ($on ? pm_of($id) + ['used' => pm_used($id), 'why' => pm_block($id)] : [])); }
    if (!$boss) $out(['err' => 'للمدير العام فقط'], 403);
    $member = function (int $id) use ($out): array { $m = one('SELECT id, name, role FROM users WHERE id = ?', [$id]); if (!$m) $out(['err' => 'العضو غير موجود'], 404); $o = one('SELECT rank_id FROM pm_users WHERE user_id = ?', [$id]);
        return ['uid' => $id, 'who' => (string)$m['name'], 'free' => pm_free($id)] + pm_of($id) + ['used' => pm_used($id)]; };
    $state = function () { $c = []; foreach (q('SELECT rank_id, COUNT(*) AS n FROM pm_users GROUP BY rank_id')->fetchAll(PDO::FETCH_ASSOC) as $r) $c[(int)$r['rank_id']] = (int)$r['n'];
        return ['ok' => true, 'csrf' => csrf_token(), 'on' => pm_on(), 'hook' => pm_on() ? pm_hook(true) : true, 'def' => pm_def(), 'ranks' => array_map(fn($r) => $r + ['n' => $c[(int)$r['id']] ?? 0], pm_ranks())]; };
    if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
        if (isset($_GET['uid'])) $out(['ok' => true, 'on' => pm_on()] + $member($n($_GET['uid'])));
        if (isset($_GET['q'])) { $s = mb_substr($S($_GET['q']), 0, 60); $l = '%' . strtr($s, ['%' => '', '_' => '']) . '%';
            $rows = q('SELECT id, name FROM users WHERE name LIKE ? OR email LIKE ? OR id = ? ORDER BY id DESC LIMIT 30', [$l, $l, $n($s)])->fetchAll(PDO::FETCH_ASSOC);
            $out(['ok' => true, 'list' => array_map(function ($r) { $p = pm_of((int)$r['id']); return ['id' => (int)$r['id'], 'name' => (string)$r['name'], 'rank' => $p['name'], 'pct' => $p['pct'], 'own' => $p['own'], 'free' => pm_free((int)$r['id'])]; }, $rows)]); }
        $out($state());
    }
    csrf_check(); $do = $S($_POST['do'] ?? ''); $R = pm_ranks(); $save = fn(array $r) => set_setting('pm_ranks', json_encode(array_values($r), JSON_UNESCAPED_UNICODE)); $log = function (string $t) { if (function_exists('audit')) audit('صلاحيات الأعضاء', $t); };
    if ($do === 'on') { if (!pm_hook(true)) $out(['err' => 'لم نجد صفحة النشر في الموقع، فلم نشغّل الحدود. أرسل هذه الرسالة للمبرمج.'], 501); set_setting('pm_on', '1'); $log('تشغيل'); $out($state()); }
    if ($do === 'off') { set_setting('pm_on', '0'); pm_hook(false); $log('إيقاف'); $out($state()); }
    if ($do === 'rank') { $id = $n($_POST['id'] ?? 0); $name = mb_substr(preg_replace('/[\p{C}<>]+/u', '', $S($_POST['name'] ?? '')), 0, 30); if ($name === '') $out(['err' => 'اكتب اسم الرتبة'], 422);
        $x = ['name' => $name]; foreach (['d', 'w', 'm', 'c'] as $k) { $v = $S($_POST[$k] ?? ''); if (!preg_match('/^(-1|\d{1,4})$/', $v)) $out(['err' => 'اكتب أرقاماً صحيحة'], 422); $x[$k] = (int)$v; } $x['u'] = $n($_POST['u'] ?? 0) ? 1 : 0;
        $i = null; foreach ($R as $k => $r) if ((int)$r['id'] === $id) $i = $k; if ($id > 0 && $i === null) $out(['err' => 'الرتبة غير موجودة'], 404);
        if ($i === null) { if (count($R) >= 20) $out(['err' => 'عشرون رتبة تكفي'], 422); $R[] = ['id' => max(array_map(fn($r) => (int)$r['id'], $R)) + 1] + $x; } else $R[$i] = ['id' => $id] + $x;
        $save($R); $log("رتبة $name"); $out($state()); }
    if ($do === 'delrank') { $id = $n($_POST['id'] ?? 0); if ($id === pm_def()) $out(['err' => 'هذه رتبة كل الأعضاء. اختر غيرها لهم أولاً.'], 422); if (!pm_rank($id)) $out(['err' => 'الرتبة غير موجودة'], 404);
        $save(array_filter($R, fn($r) => (int)$r['id'] !== $id)); q('DELETE FROM pm_users WHERE rank_id = ?', [$id]); $log("حذف رتبة $id"); $out($state()); }
    if ($do === 'def') { $id = $n($_POST['id'] ?? 0); if (!pm_rank($id)) $out(['err' => 'الرتبة غير موجودة'], 404); set_setting('pm_def', (string)$id); $log("رتبة كل الأعضاء $id"); $out($state()); }
    if ($do === 'member') { $id = $n($_POST['uid'] ?? 0); $member($id); $rk = $n($_POST['rank'] ?? 0); $p = $S($_POST['pct'] ?? '100'); $days = $n($_POST['days'] ?? 0);
        if (!pm_rank($rk)) $out(['err' => 'الرتبة غير موجودة'], 404); if (!preg_match('/^\d{1,3}$/', $p) || (int)$p > 500 || $days < 0 || $days > 3650) $out(['err' => 'بيانات غير صحيحة'], 422);
        q('DELETE FROM pm_users WHERE user_id = ?', [$id]); if ($rk !== pm_def() || (int)$p !== 100) q('INSERT INTO pm_users (user_id, rank_id, pct, until_at) VALUES (?, ?, ?, ?)', [$id, $rk, (int)$p, $days ? time() + $days * 86400 : 0]);
        $log("عضو $id: رتبة {$rk}، {$p}%"); $out(['ok' => true, 'on' => pm_on()] + $member($id)); }
    $out(['err' => 'طلب غير معروف'], 422);
} catch (Throwable $e) { error_log('app-perms: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
