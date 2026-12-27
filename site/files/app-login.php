<?php
/* =========================================================
   ربط تطبيق بلدنا بالدخول عبر Google
   1) التطبيق يفتح app-login.php?c=بصمة_سر_عشوائي في المتصفح
   2) العضو يدخل بـ Google كالمعتاد
   3) نعطي التطبيق رمزاً لمرة واحدة (دقيقتان) لا ينفع بدون السر المحفوظ داخل التطبيق نفسه
   ========================================================= */
if (isset($_GET['ping'])) { header('Content-Type: text/plain'); exit('baladna-app-login-1'); }
require __DIR__ . '/app/bootstrap.php';
security_headers();
header('Cache-Control: no-store'); header('Referrer-Policy: no-referrer'); header('X-Robots-Tag: noindex');
if (!is_installed()) { http_response_code(503); exit; }
start_session();
if (val('SELECT COUNT(*) FROM ip_bans WHERE ip = ?', [client_ip()])) { http_response_code(403); exit('Access denied'); }
const APP_CODE_TTL = 120;
function app_codes(): void { db()->exec('CREATE TABLE IF NOT EXISTS app_login_codes (code_hash VARCHAR(64) PRIMARY KEY, challenge VARCHAR(64) NOT NULL, user_id INT NOT NULL, created_at INT NOT NULL)'); }

// ---- التطبيق يستبدل الرمز بجلسة دخول ----
if ($_SERVER['REQUEST_METHOD'] === 'POST' && ($_POST['do'] ?? '') === 'exchange') {
    header('Content-Type: application/json; charset=utf-8');
    $out = function (bool $ok, string $msg = ''): never { echo json_encode(['ok' => $ok, 'msg' => $msg], JSON_UNESCAPED_UNICODE); exit; };
    $code = $_POST['code'] ?? ''; $ver = $_POST['v'] ?? '';
    if (!is_string($code) || !is_string($ver) || !preg_match('/^[a-f0-9]{64}$/', $code) || !preg_match('/^[a-f0-9]{64}$/', $ver)) $out(false, 'طلب غير صالح');
    if (!rate_limit('app_ex', 20, 600)) $out(false, 'محاولات كثيرة، حاول بعد قليل');
    app_codes(); $h = hash('sha256', $code);
    $r = one('SELECT * FROM app_login_codes WHERE code_hash = ?', [$h]);
    if (!$r) $out(false, 'انتهت صلاحية الطلب، حاول مجدداً');
    $del = db()->prepare('DELETE FROM app_login_codes WHERE code_hash = ?'); $del->execute([$h]);   // مرة واحدة فقط
    if ($del->rowCount() !== 1 || time() - (int)$r['created_at'] > APP_CODE_TTL || !hash_equals((string)$r['challenge'], hash('sha256', $ver))) $out(false, 'انتهت صلاحية الطلب، حاول مجدداً');
    $u = one('SELECT * FROM users WHERE id = ?', [(int)$r['user_id']]);
    if (!$u || $u['status'] !== 'active') $out(false, 'هذا الحساب موقوف. تواصل مع الإدارة.');
    login_user($u);
    if (function_exists('log_login')) log_login((int)$u['id'], (string)$u['email'], true, 'app');
    $out(true, (string)$u['name']);
}
// ---- حساب آخر ----
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    csrf_check(); $keep = $_SESSION['app_auth'] ?? null;
    session_unset(); session_regenerate_id(true);
    if ($keep) $_SESSION['app_auth'] = ['c' => $keep['c'], 't' => time(), 'go' => 1];
    header('Location: index.php?p=google', true, 303); exit;
}
// ---- المتصفح ----
$c = $_GET['c'] ?? null;
if ($c !== null) {
    if (!is_string($c) || !preg_match('/^[a-f0-9]{64}$/', $c)) { http_response_code(400); exit('طلب غير صالح'); }
    $_SESSION['app_auth'] = ['c' => $c, 't' => time(), 'go' => 1];
    if (!user() && function_exists('google_on') && google_on()) { header('Location: index.php?p=google', true, 302); exit; }
    $_SESSION['app_auth']['go'] = 0; $back = false;
} else { $back = !empty($_SESSION['app_auth']['go']); if (isset($_SESSION['app_auth'])) $_SESSION['app_auth']['go'] = 0; }
$a = $_SESSION['app_auth'] ?? null; $live = $a && time() - (int)$a['t'] < 900; $u = user(); $link = '';
if ($u && $live && empty($_SESSION['imp'])) {
    app_codes(); q('DELETE FROM app_login_codes WHERE created_at < ?', [time() - 600]);
    $code = bin2hex(random_bytes(32));
    insert('app_login_codes', ['code_hash' => hash('sha256', $code), 'challenge' => $a['c'], 'user_id' => (int)$u['id'], 'created_at' => time()]);
    $link = 'baladna://auth?code=' . $code;
}
$h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8');
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>بلدنا — العودة إلى التطبيق</title>
<?php if ($link && $back): /* رجع الآن من Google: نعيده إلى التطبيق مباشرة */ ?><meta http-equiv="refresh" content="0;url=<?= $h($link) ?>"><?php endif ?>
<style>*{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;padding:20px;font:17px/1.7 system-ui,Tahoma,sans-serif;color:#14201a;background:linear-gradient(160deg,#0e5230,#04301b)}
.k{width:100%;max-width:400px;background:#fefdf9;border:2px solid #d9af4f;border-radius:24px;padding:28px 22px;text-align:center}h1{font-size:23px;margin:0 0 6px;color:#0b4a2b}p{margin:0 0 18px;color:#5b685f}b{color:#14201a}
.b{display:block;width:100%;padding:14px;border-radius:14px;background:#0b4a2b;color:#fff;font:700 18px system-ui,Tahoma,sans-serif;text-decoration:none;border:0;cursor:pointer}.g{margin-top:10px;background:none;color:#0b4a2b;border:1px solid #b9c9be;font-size:16px}</style></head><body><main class="k">
<?php if ($link): ?>
<h1><?= $back ? 'تم الدخول ✅' : 'الدخول إلى التطبيق' ?></h1><p>ستدخل تطبيق بلدنا باسم <b><?= $h($u['name']) ?></b><br><small><?= $h($u['email']) ?></small></p>
<a class="b" href="<?= $h($link) ?>">المتابعة إلى التطبيق</a>
<form method="post"><?= csrf_field() ?><button class="b g">استخدام حساب Google آخر</button></form>
<?php elseif ($live && $back): ?>
<h1>لم يكتمل الدخول</h1><p>أُلغي الدخول عبر Google أو تعذّر. يمكنك المحاولة مجدداً.</p><form method="post"><?= csrf_field() ?><button class="b">المحاولة مجدداً</button></form>
<?php elseif (!function_exists('google_on') || !google_on()): ?>
<h1>غير متاح الآن</h1><p>الدخول عبر Google غير مفعّل في الموقع. ارجع إلى التطبيق وادخل بالبريد وكلمة المرور.</p>
<?php else: ?>
<h1>انتهت صلاحية الطلب</h1><p>ارجع إلى تطبيق بلدنا واضغط «الدخول بحساب Google» من جديد.</p>
<?php endif ?></main></body></html>
