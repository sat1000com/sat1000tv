<?php
/* =========================================================
   إعجاب وتعليق وتقييم الإعلانات في بلدنا، للتطبيق والموقع معاً
   app-social.php?ad=5      الأرقام والتعليقات (JSON)
   app-social.php?news=0    ما وصل العضو من تعليقات وردود
   app-social.php?admin=1   صفحة المدير: التشغيل والإيقاف والبلاغات والحذف
   جداوله مستقلة، ولا يعدّل أي ملف أو جدول من الموقع
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow');
if (!is_installed()) { http_response_code(503); exit('{}'); }
start_session();
function soc_db(): void {
    static $done = false; if ($done) return; $done = true;
    $my = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql'; $id = $my ? 'INT AUTO_INCREMENT PRIMARY KEY' : 'INTEGER PRIMARY KEY AUTOINCREMENT'; $end = $my ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : '';
    foreach (["soc_comments (id $id, ad_id INT NOT NULL, user_id INT NOT NULL, parent_id INT NOT NULL DEFAULT 0, body TEXT NOT NULL, created_at INT NOT NULL" . ($my ? ', KEY k_ad (ad_id), KEY k_user (user_id)' : '') . ')',
        'soc_likes (ad_id INT NOT NULL, user_id INT NOT NULL, kind INT NOT NULL DEFAULT 1, created_at INT NOT NULL, PRIMARY KEY (ad_id, user_id))',
        'soc_clikes (comment_id INT NOT NULL, user_id INT NOT NULL, PRIMARY KEY (comment_id, user_id))',
        'soc_rates (ad_id INT NOT NULL, user_id INT NOT NULL, stars INT NOT NULL, created_at INT NOT NULL, PRIMARY KEY (ad_id, user_id))',
        'soc_reports (comment_id INT NOT NULL, user_id INT NOT NULL, created_at INT NOT NULL, PRIMARY KEY (comment_id, user_id))'] as $t) db()->exec('CREATE TABLE IF NOT EXISTS ' . $t . $end);
}
function soc_all(string $s, array $p = []): array { return q($s, $p)->fetchAll(PDO::FETCH_ASSOC); }
function soc_n(string $s, array $p = []): int { return (int)val($s, $p); }
function soc_drop(int $id): void {
    $ids = array_map(fn($r) => (int)$r['id'], soc_all('SELECT id FROM soc_comments WHERE id = ? OR parent_id = ?', [$id, $id])); if (!$ids) return; $in = implode(',', $ids);
    foreach (['soc_clikes WHERE comment_id', 'soc_reports WHERE comment_id', 'soc_comments WHERE id'] as $t) q("DELETE FROM $t IN ($in)");
}
$json = function (array $o, int $code = 200): never { http_response_code($code); header('Content-Type: application/json; charset=utf-8'); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
$num = fn($v): int => is_scalar($v) ? (int)$v : 0;
$u = user(); $me = $u ? (int)$u['id'] : 0; $boss = $u && is_admin(); $on = setting('soc_on', '1') === '1';
$post = $_SERVER['REQUEST_METHOD'] === 'POST';

// ---------- صفحة المدير ----------
if (isset($_GET['admin'])) {
    header('Content-Type: text/html; charset=utf-8'); $h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); $msg = ''; $rows = [];
    if (!$boss) http_response_code(403);
    else {
        soc_db();
        if ($post) { csrf_check(); $do = (string)($_POST['do'] ?? '');
            if ($do === 'on' || $do === 'off') { set_setting('soc_on', $do === 'on' ? '1' : '0'); $on = $do === 'on'; $msg = $on ? 'التعليقات تعمل ✅' : 'أُوقفت التعليقات. لم يُحذف شيء.'; }
            if ($do === 'del') { soc_drop($num($_POST['id'] ?? 0)); $msg = 'حُذف التعليق.'; }
            if ($do === 'ok') { q('DELETE FROM soc_reports WHERE comment_id = ?', [$num($_POST['id'] ?? 0)]); $msg = 'أُبقي التعليق وأُغلق البلاغ.'; }
        }
        $rows = soc_all('SELECT c.*, u.name, a.title, (SELECT COUNT(*) FROM soc_reports r WHERE r.comment_id = c.id) AS rep FROM soc_comments c LEFT JOIN users u ON u.id = c.user_id LEFT JOIN ads a ON a.id = c.ad_id ORDER BY rep DESC, c.id DESC LIMIT 80');
    }
    ?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>التعليقات</title>
<style>*{box-sizing:border-box}body{margin:0;font:500 17px/1.8 system-ui,Tahoma,sans-serif;background:#faf7f1;color:#1c1214}header{background:linear-gradient(100deg,#480610,#7e1020,#480610);border-bottom:3px solid #d0a043;color:#fff;padding:18px 20px;font-size:21px;font-weight:700}main{max-width:720px;margin:0 auto;padding:18px}.b{background:#fff;border:1px solid #ece4dc;border-radius:18px;padding:16px;margin-bottom:12px;overflow-wrap:anywhere}.b.r{border:2px solid #c8262f}button,.a{border:0;border-radius:12px;padding:10px 20px;font:inherit;font-weight:700;background:#7a0c1a;color:#fff;text-decoration:none;cursor:pointer;display:inline-block}.g{background:#fff;color:#7a0c1a;border:1px solid #7a0c1a}form{display:inline}.m{padding:12px 16px;border-radius:14px;margin-bottom:14px;background:#e3f3e7;color:#14532d}.s{color:#756a69;font-size:15px}</style></head><body>
<header>💬 التعليقات والإعجابات</header><main>
<?php if (!$boss): ?><div class="b">هذه الصفحة للمدير العام فقط.<br><br><a class="a" href="index.php?p=login">تسجيل الدخول</a></div><?php else: ?>
<?php if ($msg !== ''): ?><div class="m"><?= $h($msg) ?></div><?php endif ?>
<div class="b">الحالة: <b><?= $on ? '🟢 تعمل' : '⚪ متوقفة' ?></b><br><form method="post"><?= csrf_field() ?><input type="hidden" name="do" value="<?= $on ? 'off' : 'on' ?>"><button<?= $on ? ' class="g"' : '' ?>><?= $on ? 'إيقاف' : 'تشغيل' ?></button></form></div>
<?php if (!$rows): ?><div class="b s">لا توجد تعليقات بعد.</div><?php endif ?>
<?php foreach ($rows as $r): ?><div class="b<?= $r['rep'] ? ' r' : '' ?>"><?php if ($r['rep']): ?><b>🚩 بلاغات: <?= (int)$r['rep'] ?></b><br><?php endif ?><b><?= $h($r['name'] ?? 'عضو محذوف') ?></b> <span class="s"><?= date('Y-m-d H:i', (int)$r['created_at']) ?></span><br><?= nl2br($h($r['body'])) ?><br><a class="s" href="index.php?p=ad&amp;id=<?= (int)$r['ad_id'] ?>"><?= $h($r['title'] ?? 'إعلان محذوف') ?></a><br>
<form method="post"><?= csrf_field() ?><input type="hidden" name="id" value="<?= (int)$r['id'] ?>"><button name="do" value="del">حذف</button><?php if ($r['rep']): ?> <button class="g" name="do" value="ok">إبقاء التعليق</button><?php endif ?></form></div><?php endforeach ?>
<?php endif ?></main></body></html><?php exit;
}

// من شاهد الإعلان، للمدير وحده
if (!$post && isset($_GET['ad']) && is_file(__DIR__ . '/app-seen-lib.php')) { require_once __DIR__ . '/app-seen-lib.php'; seen_add($num($_GET['ad']), is_string($_GET['v'] ?? null) ? $_GET['v'] : '', $me, (bool)$boss); }
// وقت نشر الإعلان بالثواني، ليكتبه التطبيق تاريخاً كاملاً
$born = function (int $ad): int { try { $t = val("SELECT created_at FROM ads WHERE id = ? AND status IN ('active','sold')", [$ad]); return is_numeric($t) ? (int)$t : (int)strtotime((string)$t); } catch (Throwable $e) { return 0; } };
if (!$on) $json(['off' => true, 'born' => $post ? 0 : $born($num($_GET['ad'] ?? 0))]);
try {
    soc_db();
    // ---------- جديد العضو ----------
    if (isset($_GET['news'])) {
        if (!$me) $json(['max' => 0, 'items' => []]);
        $w = "FROM soc_comments c JOIN ads a ON a.id = c.ad_id JOIN users u ON u.id = c.user_id LEFT JOIN soc_comments p ON p.id = c.parent_id WHERE u.status = 'active' AND a.status IN ('active','sold') AND c.user_id <> ? AND (a.user_id = ? OR p.user_id = ?)"; $arg = [$me, $me, $me];
        $max = soc_n("SELECT MAX(c.id) $w", $arg); $o = [];
        foreach (soc_all("SELECT c.id, c.ad_id, c.body, u.name, a.title $w AND c.id > ? ORDER BY c.id DESC LIMIT 5", [...$arg, $num($_GET['news'])]) as $r) $o[] = ['id' => (int)$r['id'], 'ad' => (int)$r['ad_id'], 'u' => (string)$r['name'], 't' => (string)$r['body'], 'title' => (string)$r['title']];
        $json(['max' => $max, 'items' => $o]);
    }
    $ad = $num($post ? ($_POST['ad'] ?? 0) : ($_GET['ad'] ?? 0)); $a = $ad > 0 ? one("SELECT id, user_id FROM ads WHERE id = ? AND status IN ('active','sold')", [$ad]) : null;
    if (!$a) $json(['err' => 'الإعلان غير متاح'], 404);
    $owner = (int)$a['user_id'];

    // ---------- الكتابة: للأعضاء فقط ----------
    if ($post) {
        if (!$me) $json(['err' => 'سجّل الدخول أولاً', 'login' => true], 401);
        csrf_check();
        if (!empty($_SESSION['imp'])) $json(['err' => 'أنت تتصفح بحساب عضو آخر، فلا يمكن الكتابة باسمه'], 403);
        if (val('SELECT COUNT(*) FROM ip_bans WHERE ip = ?', [client_ip()])) $json(['err' => 'غير مسموح'], 403);
        $do = (string)($_POST['do'] ?? ''); $id = $num($_POST['id'] ?? 0); $c = $id > 0 ? one('SELECT * FROM soc_comments WHERE id = ? AND ad_id = ?', [$id, $ad]) : null;
        if (!rate_limit($do === 'comment' ? 'soc_c' : 'soc_t', $do === 'comment' ? 15 : 80, 600)) $json(['err' => 'محاولات كثيرة، حاول بعد قليل'], 429);
        // التفاعل: 1 👍  2 ❤️  3 ملغى (كان 😂 ويُستعمل للاستهزاء)  4 😮  5 😢  6 😡 — نفس التفاعل مرة ثانية يلغيه
        if ($do === 'like') { $kind = $num($_POST['kind'] ?? 1); if ($kind < 1 || $kind > 6 || $kind === 3) $kind = 1; $had = soc_n('SELECT kind FROM soc_likes WHERE ad_id = ? AND user_id = ?', [$ad, $me]);
            q('DELETE FROM soc_likes WHERE ad_id = ? AND user_id = ?', [$ad, $me]); if ($had !== $kind) q('INSERT INTO soc_likes (ad_id, user_id, kind, created_at) VALUES (?, ?, ?, ?)', [$ad, $me, $kind, time()]); }
        elseif ($do === 'rate') { $s = $num($_POST['stars'] ?? 0); if ($s < 1 || $s > 5) $json(['err' => 'اختر من نجمة إلى خمس'], 422); if ($owner === $me) $json(['err' => 'لا يمكنك تقييم إعلانك'], 422);
            q('DELETE FROM soc_rates WHERE ad_id = ? AND user_id = ?', [$ad, $me]); q('INSERT INTO soc_rates (ad_id, user_id, stars, created_at) VALUES (?, ?, ?, ?)', [$ad, $me, $s, time()]); }
        elseif ($do === 'comment') { if (is_file(__DIR__ . '/app-perms-lib.php')) { require_once __DIR__ . '/app-perms-lib.php'; if (($why = pm_block_comment($me)) !== '') $json(['err' => $why], 403); }
            $t = is_string($_POST['text'] ?? null) ? trim((string)preg_replace(['/[^\P{C}\n]+/u', '/\n{3,}/'], ['', "\n\n"], str_replace("\r", '', $_POST['text']))) : '';
            if ($t === '') $json(['err' => 'اكتب تعليقك أولاً'], 422); if (mb_strlen($t) > 500) $json(['err' => 'التعليق طويل، الحد 500 حرف'], 422);
            if (preg_match('~https?://|www\.|t\.me/|wa\.me/~i', $t)) $json(['err' => 'الروابط غير مسموحة في التعليقات'], 422);
            $p = $num($_POST['parent'] ?? 0); if ($p > 0) { $x = one('SELECT id, parent_id FROM soc_comments WHERE id = ? AND ad_id = ?', [$p, $ad]); if (!$x) $json(['err' => 'التعليق لم يعد موجوداً'], 404); $p = (int)$x['parent_id'] ?: (int)$x['id']; }
            if (!soc_n('SELECT COUNT(*) FROM soc_comments WHERE ad_id = ? AND user_id = ? AND body = ? AND created_at > ?', [$ad, $me, $t, time() - 300])) q('INSERT INTO soc_comments (ad_id, user_id, parent_id, body, created_at) VALUES (?, ?, ?, ?, ?)', [$ad, $me, $p, $t, time()]); }
        elseif (in_array($do, ['clike', 'del', 'report'], true)) { if (!$c) $json(['err' => 'التعليق لم يعد موجوداً'], 404);
            if ($do === 'clike') { if (soc_n('SELECT COUNT(*) FROM soc_clikes WHERE comment_id = ? AND user_id = ?', [$id, $me])) q('DELETE FROM soc_clikes WHERE comment_id = ? AND user_id = ?', [$id, $me]); else q('INSERT INTO soc_clikes (comment_id, user_id) VALUES (?, ?)', [$id, $me]); }
            elseif ($do === 'report') { if (!soc_n('SELECT COUNT(*) FROM soc_reports WHERE comment_id = ? AND user_id = ?', [$id, $me])) q('INSERT INTO soc_reports (comment_id, user_id, created_at) VALUES (?, ?, ?)', [$id, $me, time()]); }
            else { if ((int)$c['user_id'] !== $me && !$boss) $json(['err' => 'لا يمكنك حذف هذا التعليق'], 403); soc_drop($id); } }
        else $json(['err' => 'طلب غير صالح'], 400);
    }

    // ---------- الحالة الكاملة ----------
    $r = one('SELECT COUNT(*) AS n, AVG(stars) AS a FROM soc_rates WHERE ad_id = ?', [$ad]); $who = val("SELECT u.name FROM soc_likes l JOIN users u ON u.id = l.user_id WHERE l.ad_id = ? AND u.status = 'active' ORDER BY l.created_at DESC LIMIT 1", [$ad]); $items = [];
    foreach (soc_all("SELECT c.*, u.name, (SELECT COUNT(*) FROM soc_clikes k WHERE k.comment_id = c.id) AS likes, (SELECT COUNT(*) FROM soc_clikes k WHERE k.comment_id = c.id AND k.user_id = ?) AS mine FROM soc_comments c JOIN users u ON u.id = c.user_id WHERE c.ad_id = ? AND u.status = 'active' ORDER BY c.id DESC LIMIT 300", [$me, $ad]) as $x)
        array_unshift($items, ['id' => (int)$x['id'], 'p' => (int)$x['parent_id'], 'u' => (string)$x['name'], 'uid' => (int)$x['user_id'], 't' => (string)$x['body'], 's' => max(0, time() - (int)$x['created_at']), 'n' => (int)$x['likes'], 'liked' => (int)$x['mine'] > 0, 'owner' => (int)$x['user_id'] === $owner, 'del' => $me > 0 && ((int)$x['user_id'] === $me || $boss)]);
    if (setting('soc_nolaugh', '') !== '1') { q('UPDATE soc_likes SET kind = 1 WHERE kind = 3'); set_setting('soc_nolaugh', '1'); }
    $kinds = []; foreach (soc_all('SELECT kind, COUNT(*) AS n FROM soc_likes WHERE ad_id = ? GROUP BY kind ORDER BY n DESC, kind', [$ad]) as $x) $kinds[] = [(int)$x['kind'], (int)$x['n']];
    $tok = $me && preg_match('/value="([^"]+)"/', csrf_field(), $k) ? html_entity_decode($k[1]) : '';
    $json(['ok' => true, 'born' => $born($ad), 'me' => $me, 'own' => $me === $owner && $me > 0, 'likes' => soc_n('SELECT COUNT(*) FROM soc_likes WHERE ad_id = ?', [$ad]), 'kind' => $me > 0 ? soc_n('SELECT kind FROM soc_likes WHERE ad_id = ? AND user_id = ?', [$ad, $me]) : 0, 'kinds' => $kinds, 'who' => $who === false || $who === null ? '' : (string)$who,
        'rn' => (int)$r['n'], 'ra' => round((float)$r['a'], 1), 'mine' => $me ? soc_n('SELECT stars FROM soc_rates WHERE ad_id = ? AND user_id = ?', [$ad, $me]) : 0, 'items' => $items, 'tok' => $tok]);
} catch (Throwable $e) { error_log('app-social: ' . $e->getMessage()); $json(['err' => 'تعذّر التنفيذ الآن'], 500); }
