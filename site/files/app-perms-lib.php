<?php
/* =========================================================
   رتب الأعضاء وحدود النشر، مثل صلاحيات vBulletin
   الرتبة: كم إعلاناً في اليوم والأسبوع والشهر، وكم تعليقاً في اليوم، وهل يستعمل البيع العاجل
   النسبة: لعضو واحد، تضرب حدود رتبته (50% نصفها، 200% ضعفها، 0% ممنوع). -1 تعني بلا حد
   العدّ من سجل مستقل، فحذف الإعلان وإعادة نشره لا يفتح الحد. والمدير والمشرف بلا حدود
   ========================================================= */
const PM_WIN = ['d' => 86400, 'w' => 604800, 'm' => 2592000];
const PM_HOOK = "/* حدود النشر */ if (is_file(__DIR__ . '/../../app-perms-lib.php')) { require_once __DIR__ . '/../../app-perms-lib.php'; pm_gate(); }";
function pm_db(): void { static $d = false; if ($d) return; $d = true; $e = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql' ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : '';
    db()->exec('CREATE TABLE IF NOT EXISTS pm_users (user_id INT NOT NULL PRIMARY KEY, rank_id INT NOT NULL, pct INT NOT NULL DEFAULT 100, until_at INT NOT NULL DEFAULT 0)' . $e);
    db()->exec('CREATE TABLE IF NOT EXISTS pm_log (ad_id INT NOT NULL PRIMARY KEY, user_id INT NOT NULL, at INT NOT NULL)' . $e); }
function pm_on(): bool { return setting('pm_on', '0') === '1'; }
function pm_ranks(): array {
    $r = json_decode((string)setting('pm_ranks', ''), true); if (is_array($r) && $r) return $r;
    return [['id' => 1, 'name' => 'عضو', 'd' => 3, 'w' => 10, 'm' => 30, 'c' => 30, 'u' => 1], ['id' => 2, 'name' => 'عضو نشيط', 'd' => 6, 'w' => 25, 'm' => 80, 'c' => 60, 'u' => 1], ['id' => 3, 'name' => 'عضو مميز', 'd' => 12, 'w' => 50, 'm' => 160, 'c' => 120, 'u' => 1],
        ['id' => 4, 'name' => 'تاجر', 'd' => 40, 'w' => 200, 'm' => 600, 'c' => -1, 'u' => 1], ['id' => 5, 'name' => 'ممنوع من النشر', 'd' => 0, 'w' => 0, 'm' => 0, 'c' => 0, 'u' => 0]];
}
function pm_rank(int $id): ?array { foreach (pm_ranks() as $r) if ((int)$r['id'] === $id) return $r; return null; }
function pm_def(): int { $d = (int)setting('pm_def', '1'); return pm_rank($d) ? $d : (int)pm_ranks()[0]['id']; }
function pm_free(int $uid): bool { return in_array((string)val('SELECT role FROM users WHERE id = ?', [$uid]), ['admin', 'moderator'], true); }
/** صلاحية العضو بعد النسبة */
function pm_of(int $uid): array { pm_db();
    $x = one('SELECT * FROM pm_users WHERE user_id = ?', [$uid]); if ($x && (int)$x['until_at'] > 0 && (int)$x['until_at'] < time()) { q('DELETE FROM pm_users WHERE user_id = ?', [$uid]); $x = null; }
    $r = $x ? pm_rank((int)$x['rank_id']) : null; if (!$r) $r = pm_rank(pm_def()); $p = $x ? (int)$x['pct'] : 100;
    $k = fn(int $n): int => $p === 0 ? 0 : ($n < 0 ? -1 : (int)ceil($n * $p / 100));
    return ['rank' => (int)$r['id'], 'name' => (string)$r['name'], 'pct' => $p, 'until' => $x ? (int)$x['until_at'] : 0, 'own' => (bool)$x, 'd' => $k((int)$r['d']), 'w' => $k((int)$r['w']), 'm' => $k((int)$r['m']), 'c' => $k((int)$r['c']), 'u' => $p === 0 ? 0 : (int)$r['u']]; }
function pm_used(int $uid): array { $o = []; foreach (PM_WIN as $k => $s) $o[$k] = (int)val('SELECT COUNT(*) FROM pm_log WHERE user_id = ? AND at > ?', [$uid, time() - $s]); return $o; }
function pm_wait(int $s): string { if ($s < 3600) return 'بعد ' . max(1, (int)ceil($s / 60)) . ' دقيقة'; if ($s < 86400) return 'بعد ' . (int)ceil($s / 3600) . ' ساعة'; return 'بعد ' . (int)ceil($s / 86400) . ' يوم'; }
/** سبب المنع من نشر إعلان جديد، أو نص فارغ */
function pm_block(int $uid): string {
    if (!pm_on() || $uid <= 0 || pm_free($uid)) return ''; $p = pm_of($uid);
    if ($p['d'] === 0 || $p['w'] === 0 || $p['m'] === 0) return 'رتبتك «' . $p['name'] . '» لا تسمح بنشر إعلانات. راسل الإدارة.';
    $u = pm_used($uid); $N = ['d' => 'اليوم', 'w' => 'الأسبوع', 'm' => 'الشهر']; $worst = null;
    foreach (PM_WIN as $k => $s) if ($p[$k] > 0 && $u[$k] >= $p[$k]) { $t = (int)val('SELECT at FROM pm_log WHERE user_id = ? AND at > ? ORDER BY at DESC LIMIT 1 OFFSET ' . ($p[$k] - 1), [$uid, time() - $s]); $w = $t + $s - time(); if (!$worst || $w > $worst[0]) $worst = [$w, $k]; }
    return $worst ? 'وصلت حد النشر في ' . $N[$worst[1]] . ' (' . $p[$worst[1]] . '). تستطيع النشر ' . pm_wait($worst[0]) . '.' : '';
}
/** سبب المنع من التعليق */
function pm_block_comment(int $uid): string {
    if (!pm_on() || $uid <= 0 || pm_free($uid)) return ''; $c = pm_of($uid)['c']; if ($c < 0) return ''; if ($c === 0) return 'رتبتك لا تسمح بالتعليق. راسل الإدارة.';
    return (int)val('SELECT COUNT(*) FROM soc_comments WHERE user_id = ? AND created_at > ?', [$uid, time() - 86400]) >= $c ? "وصلت حد التعليقات في اليوم ($c). حاول غداً." : '';
}
function pm_can_urgent(int $uid): bool { return !pm_on() || pm_free($uid) || pm_of($uid)['u'] === 1; }
/** تعمل في أول صفحة النشر: تمنع الإعلان الجديد عند الحد، ولا تمس التعديل. وأي خطأ فيها لا يوقف النشر */
function pm_gate(): void {
    try {
        if (!pm_on()) return; $me = user(); if (!$me) return; $uid = (int)$me['id'];
        $id = $_GET['id'] ?? $_POST['id'] ?? 0; if (is_scalar($id) && (int)$id > 0) return;
        $why = pm_block($uid);
        if ($why !== '') { if (function_exists('flash')) flash($why, 'err'); header('Location: index.php?p=my-ads', true, 303); exit; }
        if ($_SERVER['REQUEST_METHOD'] !== 'POST' || pm_free($uid)) return;
        $last = (int)val('SELECT COALESCE(MAX(id), 0) FROM ads'); $t = time();
        register_shutdown_function(function () use ($uid, $last, $t) { try { foreach (q('SELECT id FROM ads WHERE user_id = ? AND id > ?', [$uid, $last])->fetchAll(PDO::FETCH_COLUMN) as $a) if (!(int)val('SELECT COUNT(*) FROM pm_log WHERE ad_id = ?', [(int)$a])) q('INSERT INTO pm_log (ad_id, user_id, at) VALUES (?, ?, ?)', [(int)$a, $uid, $t]); } catch (Throwable $e) { error_log('app-perms: ' . $e->getMessage()); } });
    } catch (Throwable $e) { error_log('app-perms: ' . $e->getMessage()); }
}
/** سطر واحد في أول app/pages/post.php. يعيد true إن كان موجوداً */
function pm_hook(bool $on): bool {
    $f = __DIR__ . '/app/pages/post.php'; if (!is_file($f)) return false; $s = (string)file_get_contents($f); $has = str_contains($s, PM_HOOK);
    if ($has === $on) return $on;
    if ($on) { if (!preg_match('/^<\?php\b[ \t]*\r?\n?(\s*declare\s*\([^)]*\)\s*;[ \t]*\r?\n?)?/', $s, $m)) return false; $new = rtrim($m[0]) . "\n" . PM_HOOK . "\n" . substr($s, strlen($m[0])); }
    else $new = str_replace(PM_HOOK . "\n", '', $s);
    try { token_get_all($new, TOKEN_PARSE); } catch (Throwable $e) { return $has; }
    $t = $f . '.new'; if (@file_put_contents($t, $new) !== strlen($new)) { @unlink($t); return $has; } @chmod($t, fileperms($f) & 0777);
    if (!@rename($t, $f)) { @unlink($t); return $has; } if (function_exists('opcache_invalidate')) @opcache_invalidate($f, true); return $on;
}
