<?php
/* =========================================================
   تسليم إعلان نشره المدير إلى صاحبه الحقيقي
   POST do=new  ad [mail]   المدير: رابط جديد لمرة واحدة، يعمل 30 يوماً (JSON)
   POST do=undo ad          المدير: إرجاع الإعلان إلى مالكه السابق (JSON)
   GET  ?ad=5               المدير: لمن الإعلان الآن (JSON)
   GET  ?t=رمز              صفحة الاستلام: يدخل صاحب الإعلان بحسابه ثم يضغط «استلام»
   الرمز نفسه لا يُحفظ في القاعدة، بل بصمته فقط
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('Referrer-Policy: no-referrer'); header('X-Robots-Tag: noindex, nofollow');
if (!is_installed()) { http_response_code(503); exit; }
start_session();
$json = function (array $o, int $c = 200): never { http_response_code($c); header('Content-Type: application/json; charset=utf-8'); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
$h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8');
$int = fn($v): int => is_string($v) && preg_match('/^\d{1,9}$/', $v) ? (int)$v : 0;
$now = time(); $life = 30 * 86400; $u = user(); $imp = !empty($_SESSION['imp']); $boss = $u && !$imp && is_admin();
$https = ($_SERVER['HTTPS'] ?? '') !== '' && $_SERVER['HTTPS'] !== 'off';
$cookie = function (string $v) use ($now, $https): void { setcookie('bl_claim', $v, ['expires' => $v === '' ? 1 : $now + 86400, 'path' => '/', 'secure' => $https, 'httponly' => false, 'samesite' => 'Lax']); };
$my = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
db()->exec('CREATE TABLE IF NOT EXISTS ad_claims (token_hash CHAR(64) NOT NULL PRIMARY KEY, ad_id INT NOT NULL, from_uid INT NOT NULL, by_uid INT NOT NULL, mail VARCHAR(190) NOT NULL DEFAULT \'\', created_at INT NOT NULL, used_by INT NOT NULL DEFAULT 0, used_at INT NOT NULL DEFAULT 0)' . ($my ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : ''));
$name = fn(int $id): string => (string)(val('SELECT name FROM users WHERE id = ?', [$id]) ?: '');
$last = fn(int $ad) => one('SELECT * FROM ad_claims WHERE ad_id = ? AND used_by > 0 ORDER BY used_at DESC LIMIT 1', [$ad]);
$do = $_SERVER['REQUEST_METHOD'] === 'POST' && is_string($_POST['do'] ?? null) ? $_POST['do'] : '';

// ---------- المدير ----------
if (in_array($do, ['new', 'undo'], true) || isset($_GET['ad'])) {
    if (!$boss) $json(['err' => 'للمدير العام فقط'], 403);
    if ($do !== '') csrf_check();
    $a = one('SELECT id, user_id, title FROM ads WHERE id = ?', [$int($do !== '' ? ($_POST['ad'] ?? '') : $_GET['ad'])]); if (!$a) $json(['err' => 'لم أجد الإعلان'], 404);
    $id = (int)$a['id']; $l = $last($id); $given = $l && (int)$l['used_by'] === (int)$a['user_id'];
    if ($do === 'undo') {
        if (!$given) $json(['err' => 'هذا الإعلان لم يُسلَّم عبر رابط'], 409);
        q('UPDATE ads SET user_id = ? WHERE id = ? AND user_id = ?', [(int)$l['from_uid'], $id, (int)$l['used_by']]); q('DELETE FROM ad_claims WHERE ad_id = ?', [$id]);
        if (function_exists('audit')) audit('إرجاع إعلان بعد تسليمه', '#' . $id);
        $json(['ok' => true, 'owner' => $name((int)$l['from_uid']), 'given' => false]);
    }
    if ($do === 'new') {
        $mail = strtolower(trim(is_string($_POST['mail'] ?? null) ? $_POST['mail'] : ''));
        if ($mail !== '' && (!filter_var($mail, FILTER_VALIDATE_EMAIL) || strlen($mail) > 190)) $json(['err' => 'البريد غير صحيح'], 422);
        if ($given) $json(['err' => 'الإعلان صار باسم ' . $name((int)$a['user_id'])], 409);
        q('DELETE FROM ad_claims WHERE ad_id = ? AND used_by = 0', [$id]);   // الرابط الجديد يلغي القديم
        $t = bin2hex(random_bytes(24)); q('INSERT INTO ad_claims (token_hash, ad_id, from_uid, by_uid, mail, created_at) VALUES (?, ?, ?, ?, ?, ?)', [hash('sha256', $t), $id, (int)$a['user_id'], (int)$u['id'], $mail, $now]);
        $json(['ok' => true, 'link' => 'app-claim.php?t=' . $t, 'title' => (string)$a['title']]);
    }
    $json(['ok' => true, 'owner' => $name((int)$a['user_id']), 'given' => $given, 'wait' => (bool)val('SELECT COUNT(*) FROM ad_claims WHERE ad_id = ? AND used_by = 0 AND created_at > ?', [$id, $now - $life])]);
}

// ---------- صاحب الإعلان ----------
$t = $_POST['t'] ?? $_GET['t'] ?? $_COOKIE['bl_claim'] ?? ''; $t = is_string($t) && preg_match('/^[a-f0-9]{48}$/', $t) ? $t : '';
if (!rate_limit('app_claim', 60, 600)) { http_response_code(429); exit('محاولات كثيرة، حاول بعد قليل'); }
$c = $t !== '' ? one('SELECT * FROM ad_claims WHERE token_hash = ?', [hash('sha256', $t)]) : null; $a = $c ? one('SELECT * FROM ads WHERE id = ?', [(int)$c['ad_id']]) : null; $err = ''; $done = false;
if ($do === 'out') { csrf_check(); session_unset(); session_regenerate_id(true); if ($t !== '') $cookie($t); header('Location: app-claim.php?t=' . $t, true, 303); exit; }
$mine = $c && $a && $u && (int)$c['used_by'] === (int)$u['id'] && (int)$a['user_id'] === (int)$u['id'];
$live = $c && $a && !(int)$c['used_by'] && (int)$c['created_at'] > $now - $life && (int)$a['user_id'] === (int)$c['from_uid'];
$who = '';   // لماذا لا يستطيع هذا الحساب الاستلام
if ($live && $u) { if ($imp) $who = 'أنت تتصفح الآن بحساب عضو آخر.'; elseif (is_admin()) $who = 'أنت داخل بحساب المدير. أرسل هذا الرابط إلى صاحب الإعلان ليستلمه بحسابه.'; elseif ((int)$u['id'] === (int)$c['from_uid']) $who = 'الإعلان باسم هذا الحساب أصلاً.'; elseif ($c['mail'] !== '' && strtolower((string)$u['email']) !== $c['mail']) $who = 'هذا الرابط مخصص لبريد آخر. ادخل بالبريد الذي أعطيته للإدارة.'; }
if ($do === 'take') {
    csrf_check();
    if ($live && $u && $who === '') {
        db()->beginTransaction();
        try {
            $x = q('UPDATE ad_claims SET used_by = ?, used_at = ? WHERE token_hash = ? AND used_by = 0', [(int)$u['id'], $now, $c['token_hash']])->rowCount();
            $y = $x === 1 ? q('UPDATE ads SET user_id = ? WHERE id = ? AND user_id = ?', [(int)$u['id'], (int)$a['id'], (int)$c['from_uid']])->rowCount() : 0;
            if ($y === 1) { db()->commit(); $mine = true; $done = true; $live = false; } else { db()->rollBack(); $live = false; }
        } catch (Throwable $e) { if (db()->inTransaction()) db()->rollBack(); error_log('app-claim: ' . $e->getMessage()); $err = 'تعذّر التنفيذ الآن، حاول بعد قليل'; }
        if ($done && function_exists('audit')) audit('استلام إعلان عبر رابط', '#' . (int)$a['id'] . ' ' . $u['email']);
    }
}
if ($live && !$u) $cookie($t); elseif (isset($_COOKIE['bl_claim'])) $cookie('');
$img = ''; if ($a && ($live || $mine)) { $f = val('SELECT file FROM ad_images WHERE ad_id = ? ORDER BY sort, id LIMIT 1', [(int)$a['id']]); $img = $f ? (string)img_url($f) : ''; }
$base = ($https ? 'https://' : 'http://') . preg_replace('/[^A-Za-z0-9.:\-]/', '', (string)($_SERVER['HTTP_HOST'] ?? '')) . '/';
if (!$live && !$mine) http_response_code(410);
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>استلام إعلانك — بلدنا</title>
<?php if ($live): ?><meta property="og:title" content="<?= $h('استلم إعلانك: ' . $a['title']) ?>"><meta property="og:description" content="ادخل بحسابك واضغط استلام ليصبح الإعلان باسمك في بلدنا"><?php if ($img !== ''): ?><meta property="og:image" content="<?= $h(preg_match('~^https?://~', $img) ? $img : $base . ltrim($img, '/')) ?>"><?php endif; endif ?>
<style>*{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;padding:18px;font:17px/1.75 system-ui,Tahoma,sans-serif;color:#1c1214;background:linear-gradient(160deg,#8a1123,#3d0410)}
.k{width:100%;max-width:430px;background:#fffdf9;border:2px solid #d9af4f;border-radius:26px;padding:24px 20px;text-align:center}h1{font-size:24px;margin:0 0 6px;color:#7a0c1a}p{margin:0 0 14px;color:#5f5452}b{color:#1c1214}
.ad{display:flex;gap:12px;align-items:center;text-align:start;border:1px solid #e6d9c2;border-radius:18px;padding:10px;margin:0 0 16px;background:#fff}.ad img{width:92px;height:80px;object-fit:cover;border-radius:12px;flex:none}.ad b{font-size:18px;line-height:1.5}
.b{display:block;width:100%;padding:14px;border-radius:15px;background:linear-gradient(#a01a2e,#6b0a17);color:#fff;font:700 18px system-ui,Tahoma,sans-serif;text-decoration:none;border:2px solid #d0a043;cursor:pointer;margin-top:10px}.g{background:#fff;color:#7a0c1a;border:1px solid #dcc9a4;font-size:16px}.e{background:#fdecec;color:#9c1420;border-radius:14px;padding:10px 12px}small{color:#857873}.app{display:grid;grid-template-columns:auto minmax(0,1fr);align-items:center;gap:10px 12px;text-align:start;text-decoration:none;margin:0 0 18px;padding:14px;border-radius:18px;background:linear-gradient(#fbf3df,#f4e4bd);border:1.5px solid #d9af4f}.app img{width:54px;height:54px;border-radius:14px}.app span{display:contents}.app b{color:#7a0c1a;font-size:18px;line-height:1.5}.app small{grid-column:1/-1;font-size:14px;line-height:1.7;color:#6b5a45}.app i{grid-column:1/-1;font-style:normal;font-weight:700;font-size:17px;text-align:center;color:#fff;background:#1f7a52;border-radius:14px;padding:11px}.app em{grid-column:1/-1;font-style:normal;font-weight:700;font-size:15px;text-align:center;color:#1f6b45}.app em+small{font-size:12.5px;text-align:center;margin-top:-6px}@media(max-width:380px){body{padding:10px}.k{padding:20px 14px}}</style></head><body><main class="k">
<?php if ($err !== ''): ?><p class="e"><?= $h($err) ?></p><?php endif ?>
<?php if ($live || $mine): ?>
<h1><?= $mine ? 'الإعلان صار باسمك ✅' : 'هذا إعلانك في بلدنا' ?></h1>
<?php if (!$mine): ?><p>نشرته الإدارة لك. استلمه ليصبح باسمك وتصلك رسائل المهتمين مباشرة. الرابط لهذا الإعلان وحده.</p><?php endif ?>
<div class="ad"><?php if ($img !== ''): ?><img src="<?= $h($img) ?>" alt=""><?php endif ?><div><b><?= $h($a['title']) ?></b><?php if (is_string($a['phone'] ?? null) && trim($a['phone']) !== ''): ?><br><small>رقم الإعلان: <bdi dir="ltr"><?= $h($a['phone']) ?></bdi></small><?php endif ?></div></div>
<?php if (!preg_match('/iPhone|iPad|Macintosh/i', (string)($_SERVER['HTTP_USER_AGENT'] ?? ''))): ?>
<a class="app" href="app-popup.php?dl=1"><img src="assets/baladna-app.png" alt=""><span><b>حمّل تطبيق بلدنا</b><small><?= $mine ? 'ادخل بنفس الحساب، وتصلك رسائل المهتمين على هاتفك' : 'استلم إعلانك من هذه الصفحة، ثم ادخل التطبيق بنفس الحساب' ?></small></span><i>تحميل مجاني لأندرويد</i><em>🛡️ الملف آمن، من موقع بلدنا الرسمي</em><small>قد يسألك الهاتف عن السماح بالتثبيت لأن التطبيق ليس على Google Play بعد. هذا طبيعي.</small></a>
<?php endif ?>
<?php endif ?>
<?php if ($mine): ?>
<p>راجع السعر ورقم هاتفك، فقد تكون البيانات بحاجة إلى تعديل.</p>
<a class="b" href="index.php?p=post&amp;id=<?= (int)$a['id'] ?>">مراجعة الإعلان وتعديله</a><a class="b g" href="index.php?p=ad&amp;id=<?= (int)$a['id'] ?>">عرض الإعلان</a>
<?php elseif ($live && $u && $who === ''): ?>
<form method="post" action="app-claim.php"><?= csrf_field() ?><input type="hidden" name="do" value="take"><input type="hidden" name="t" value="<?= $h($t) ?>"><button class="b">استلام الإعلان</button></form>
<p style="margin-top:14px">سيصبح باسم <b><?= $h($u['name']) ?></b><br><small><?= $h($u['email']) ?></small><br><small>بعد الاستلام تستطيع تعديله أو حذفه متى شئت.</small></p>
<form method="post" action="app-claim.php"><?= csrf_field() ?><input type="hidden" name="do" value="out"><input type="hidden" name="t" value="<?= $h($t) ?>"><button class="b g">استخدام حساب آخر</button></form>
<?php elseif ($live && $u): ?>
<p class="e"><?= $h($who) ?></p><?php if (!$imp): ?><form method="post" action="app-claim.php"><?= csrf_field() ?><input type="hidden" name="do" value="out"><input type="hidden" name="t" value="<?= $h($t) ?>"><button class="b g">الخروج واستخدام حساب آخر</button></form><?php endif ?>
<?php elseif ($live): ?>
<?php if (function_exists('google_on') && google_on()): ?><a class="b" href="index.php?p=google">الدخول بحساب Google</a><?php endif ?>
<a class="b g" href="index.php?p=login">الدخول بالبريد الإلكتروني</a><a class="b g" href="index.php?p=register">إنشاء حساب جديد</a>
<p style="margin:14px 0 0"><small>بعد الدخول تعود إلى هذه الصفحة. إن لم تعد، افتح الرابط نفسه مرة ثانية.</small></p>
<?php else: ?>
<h1>الرابط لم يعد يعمل</h1><p>إما أن الإعلان استُلم من قبل، أو انتهت مدة الرابط. اطلب من الإدارة رابطاً جديداً.</p><a class="b" href="index.php">الصفحة الرئيسية</a>
<?php endif ?></main></body></html>
