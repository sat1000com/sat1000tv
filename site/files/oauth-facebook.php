<?php
/* =========================================================
   الدخول عبر فيسبوك لموقع بلدنا وتطبيقه — ملف واحد لا يعدّل ملفات الموقع
   الإعداد للمدير:      oauth-facebook.php?setup=1
   عنوان الرجوع في Meta: https://kazzaz.site/oauth-facebook.php
   حذف البيانات في Meta: https://kazzaz.site/oauth-facebook.php?delete=1
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers();
header('Cache-Control: no-store'); header('Referrer-Policy: no-referrer'); header('X-Robots-Tag: noindex');
if (!is_installed()) { http_response_code(503); exit; }
start_session();
if (val('SELECT COUNT(*) FROM ip_bans WHERE ip = ?', [client_ip()])) { http_response_code(403); exit('Access denied'); }
const FB_VER = 'v25.0';
$h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8');
$g = fn(string $k): string => is_string($_GET[$k] ?? null) ? $_GET[$k] : '';
$fid = trim((string)setting('fb_app_id', '')); $sec = trim((string)setting('fb_app_secret', ''));
$on = setting('fb_on', '0') === '1' && $fid !== '' && $sec !== '';
if (isset($_GET['ping'])) { header('Content-Type: text/plain'); exit($on ? 'baladna-fb-1' : 'baladna-fb-0'); }
$base = function_exists('site_base_url') ? site_base_url() : 'https://kazzaz.site';
$ru = $base . '/oauth-facebook.php';
$note = fn(string $a, string $b = '') => function_exists('audit') ? audit($a, $b) : null;
function fb_table(): void { db()->exec('CREATE TABLE IF NOT EXISTS fb_accounts (fb_id VARCHAR(64) PRIMARY KEY, user_id INT NOT NULL, created_at INT NOT NULL)'); }
function fb_link(string $fb, int $uid): bool {
    fb_table(); $o = val('SELECT user_id FROM fb_accounts WHERE fb_id = ?', [$fb]);
    if ($o && (int)$o !== $uid) return false;
    if (!$o) { q('DELETE FROM fb_accounts WHERE user_id = ?', [$uid]); insert('fb_accounts', ['fb_id' => $fb, 'user_id' => $uid, 'created_at' => time()]); }
    return true;
}
$page = function (string $title, string $body, int $w = 420) use ($h): never { ?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title><?= $h($title) ?> — بلدنا</title>
<style>*{box-sizing:border-box}body{margin:0;min-height:100vh;display:grid;place-items:center;padding:18px;font:17px/1.75 system-ui,Tahoma,sans-serif;color:#14201a;background:linear-gradient(160deg,#0e5230,#04301b)}
.k{width:100%;max-width:<?= $w ?>px;background:#fefdf9;border:2px solid #d9af4f;border-radius:24px;padding:26px 22px}h1{font-size:23px;margin:0 0 8px;color:#0b4a2b}h2{font-size:18px;margin:22px 0 6px;color:#0b4a2b}p{margin:0 0 14px;color:#4c5a51}
.b{display:block;width:100%;margin-top:10px;padding:13px;border-radius:14px;background:#0b4a2b;color:#fff;font:700 17px system-ui,Tahoma,sans-serif;text-align:center;text-decoration:none;border:0;cursor:pointer}.o{background:none;color:#0b4a2b;border:1px solid #b9c9be}
label{display:block;margin:12px 0;font-weight:700}input[type=text],input[type=password]{width:100%;margin-top:5px;padding:12px;border:1px solid #b9c9be;border-radius:12px;font:16px monospace;direction:ltr;text-align:left}
code{display:block;direction:ltr;text-align:left;background:#eef4ef;border:1px solid #cfdcd3;border-radius:10px;padding:9px 11px;margin:6px 0;font-size:14px;overflow-wrap:anywhere;user-select:all}ol{padding-inline-start:22px;margin:0}li{margin-bottom:9px}.m{padding:10px 14px;border-radius:12px;background:#e2f2e6;margin:0 0 14px}.e{background:#fbe5e3}</style></head><body><main class="k"><h1><?= $h($title) ?></h1><?= $body ?></main></body></html><?php exit; };

// ---------- تعليمات حذف البيانات (تطلبها Meta) ----------
if (isset($_GET['delete'])) $page('حذف بياناتك · Data deletion', '<p>نحفظ من فيسبوك اسمك وبريدك ورقم معرّفك في تطبيقنا فقط، لتسجيل دخولك.</p><p>لحذفها: ادخل إلى حسابك، ثم «حسابي» ← «حذف حسابي». أو راسلنا من صفحة «اتصل بنا» واطلب الحذف.</p><p dir="ltr" style="text-align:left">We store only your name, email and app-scoped Facebook ID for sign-in. To delete them, sign in and choose “حذف حسابي” (Delete my account) in your account page, or send a request through our contact page.</p><a class="b" href="index.php?p=account">حسابي · My account</a><a class="b o" href="index.php?p=contact">اتصل بنا · Contact us</a>');

// ---------- إعداد المدير ----------
if (isset($_GET['setup'])) {
    if (!is_admin()) { http_response_code(403); $page('للمدير العام فقط', '<p>ادخل بحساب المدير في هذا المتصفح، ثم افتح هذه الصفحة من جديد.</p><a class="b" href="index.php?p=login">تسجيل الدخول</a>'); }
    $msg = '';
    if ($_SERVER['REQUEST_METHOD'] === 'POST') {
        csrf_check(); $a = trim((string)($_POST['app_id'] ?? '')); $s = trim((string)($_POST['app_secret'] ?? ''));
        if ($a !== '' && !preg_match('/^\d{8,24}$/', $a)) $msg = '<p class="m e">App ID يتكوّن من أرقام فقط.</p>';
        elseif ($s !== '' && !preg_match('/^[a-f0-9]{20,64}$/i', $s)) $msg = '<p class="m e">App Secret غير صحيح. انسخه كاملاً من صفحة Meta.</p>';
        else {
            set_setting('fb_app_id', $fid = $a); if ($s !== '') set_setting('fb_app_secret', $sec = $s);
            $want = !empty($_POST['on']); $ok = $fid !== '' && $sec !== ''; set_setting('fb_on', $want && $ok ? '1' : '0'); $on = $want && $ok;
            if ($ok) fb_table(); $note('إعداد الدخول عبر فيسبوك', $on ? 'مفعّل' : 'متوقف');
            $msg = $want && !$ok ? '<p class="m e">أدخل App ID و App Secret أولاً ليعمل الزر.</p>' : '<p class="m">' . ($on ? 'تم الحفظ ✅ زر فيسبوك ظاهر الآن في التطبيق.' : 'تم الحفظ. الزر متوقف.') . '</p>';
        }
    }
    $page('الدخول عبر فيسبوك', $msg . '<form method="post">' . csrf_field() . '<label>App ID<input type="text" name="app_id" inputmode="numeric" value="' . $h($fid) . '"></label><label>App Secret' . ($sec !== '' ? ' <small>(محفوظ ✓ اتركه فارغاً لإبقائه)</small>' : '') . '<input type="password" name="app_secret" autocomplete="off"></label><label><input type="checkbox" name="on" value="1"' . ($on || $fid === '' ? ' checked' : '') . '> تفعيل الدخول عبر فيسبوك</label><button class="b">حفظ</button></form>'
        . ($on ? '<a class="b o" href="oauth-facebook.php?go=1&amp;link=1">تجربة: ربط حسابي بفيسبوك</a>' : '')
        . '<h2>من أين تأتي بالمفتاحين؟ (مرة واحدة)</h2><ol><li>افتح developers.facebook.com وادخل بحساب فيسبوك فعّال، ثم My Apps ← Create App.</li><li>اختر حالة الاستخدام الخاصة بتسجيل الدخول: Authenticate and request data from users with Facebook Login.</li><li>في إعدادات Facebook Login، ضع هذا في Valid OAuth Redirect URIs:<code>' . $h($ru) . '</code></li><li>أضف صلاحية email إلى جانب public_profile.</li><li>في App settings ← Basic:<br>App Domains<code>' . $h((string)parse_url($base, PHP_URL_HOST)) . '</code>Privacy Policy URL<code>' . $h($base) . '/index.php?p=page&amp;slug=privacy</code>User data deletion<code>' . $h($ru) . '?delete=1</code></li><li>من الصفحة نفسها انسخ App ID و App Secret والصقهما في الأعلى.</li><li>انشر التطبيق (Publish / Live) حتى يعمل لكل الأعضاء. قبل النشر يعمل لحسابك أنت فقط.</li></ol>', 560);
}

$app = fn(): bool => time() - (int)($_SESSION['app_auth']['t'] ?? 0) < 900 && !empty($_SESSION['app_auth']['go']);
/* الدخول من التطبيق يعود إلى صفحة الربط، ومن المتصفح إلى حسابي */
$done = function () use ($app): never { header('Location: ' . ($app() ? 'app-login.php' : 'index.php?p=account'), true, 302); exit; };
$fail = function (string $m) use ($page, $h): never { $page('لم يكتمل الدخول', '<p>' . $h($m) . '</p><a class="b" href="oauth-facebook.php?go=1">المحاولة مجدداً</a><a class="b o" href="index.php?p=login">طرق الدخول الأخرى</a>'); };
if (!$on) $page('غير متاح الآن', '<p>الدخول عبر فيسبوك غير مفعّل بعد.</p><a class="b" href="index.php?p=login">تسجيل الدخول</a>');

// ---------- البداية ----------
if ($g('code') === '' && $g('error') === '' && $g('error_code') === '') {
    if (user() && $g('link') !== '1') {
        $pd = $_SESSION['fb_pending'] ?? null;
        if ($pd && !$app()) { unset($_SESSION['fb_pending']); if (time() - (int)$pd['t'] < 900 && strtolower((string)user()['email']) === $pd['mail'] && fb_link($pd['fb'], (int)user()['id'])) $page('تم الربط ✅', '<p>تستطيع الآن الدخول إلى حسابك عبر فيسبوك.</p><a class="b" href="index.php?p=account">حسابي</a>'); }
        $done();
    }
    if (!rate_limit('fbstart', 20, 600)) $fail('محاولات كثيرة، حاول بعد قليل.');
    $st = bin2hex(random_bytes(24)); $_SESSION['fb_oauth'] = ['s' => $st, 't' => time(), 'link' => user() ? (int)user()['id'] : 0];
    header('Location: https://www.facebook.com/' . FB_VER . '/dialog/oauth?' . http_build_query(['client_id' => $fid, 'redirect_uri' => $ru, 'state' => $st, 'response_type' => 'code', 'scope' => 'public_profile,email', 'auth_type' => 'rerequest']), true, 302); exit;
}
// ---------- الرجوع من فيسبوك ----------
$s = $_SESSION['fb_oauth'] ?? null; unset($_SESSION['fb_oauth']);
if (!$s || time() - (int)$s['t'] > 900 || !hash_equals((string)$s['s'], $g('state'))) $fail('انتهت صلاحية طلب الدخول، حاول مجدداً.');
if ($g('code') === '') $fail($g('error') === 'access_denied' ? 'ألغيت الدخول عبر فيسبوك.' : 'تعذّر الدخول عبر فيسبوك، حاول مجدداً.');
if (strlen($g('code')) > 4096) $fail('طلب غير صالح.');
$graph = rtrim((string)($GLOBALS['CFG']['fb_graph_base'] ?? 'https://graph.facebook.com'), '/') . '/' . FB_VER;
$call = function (string $path, array $p) use ($graph): array {
    $ch = curl_init($graph . $path); curl_setopt_array($ch, [CURLOPT_POST => true, CURLOPT_POSTFIELDS => http_build_query($p), CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 12, CURLOPT_CONNECTTIMEOUT => 6, CURLOPT_HTTPHEADER => ['Accept: application/json']]);
    $r = curl_exec($ch); $c = (int)curl_getinfo($ch, CURLINFO_HTTP_CODE); curl_close($ch); $j = json_decode((string)$r, true);
    return [$c === 200 && is_array($j) ? $j : null, $c, is_array($j) ? mb_substr((string)($j['error']['message'] ?? ''), 0, 90) : ''];
};
[$j, $c, $e] = $call('/oauth/access_token', ['client_id' => $fid, 'client_secret' => $sec, 'redirect_uri' => $ru, 'code' => $g('code')]);
$tok = is_string($j['access_token'] ?? null) ? $j['access_token'] : '';
if ($tok === '') { $note('فشل الدخول عبر فيسبوك', "token $c $e"); $fail('لم يقبل فيسبوك الطلب. إن تكرر ذلك فعلى المدير مراجعة إعدادات الدخول عبر فيسبوك.'); }
[$me, $c, $e] = $call('/me', ['method' => 'get', 'fields' => 'id,name,email', 'access_token' => $tok, 'appsecret_proof' => hash_hmac('sha256', $tok, $sec)]);
$fb = (string)($me['id'] ?? ''); if (!preg_match('/^\d{1,32}$/', $fb)) { $note('فشل الدخول عبر فيسبوك', "me $c $e"); $fail('تعذّر التحقق من حساب فيسبوك.'); }
$mail = strtolower(trim((string)($me['email'] ?? ''))); if (!filter_var($mail, FILTER_VALIDATE_EMAIL)) $mail = '';
$name = trim(mb_substr(strip_tags((string)($me['name'] ?? '')), 0, 100)); if (function_exists('clean_text')) $name = clean_text($name, 100);

// ربط بحساب دخل صاحبه أصلاً
if ($s['link']) {
    if (!user() || (int)user()['id'] !== (int)$s['link']) $fail('انتهت جلستك، ادخل ثم حاول مجدداً.');
    if (!fb_link($fb, (int)$s['link'])) $fail('حساب فيسبوك هذا مربوط بعضو آخر.');
    $note('ربط حساب فيسبوك', $mail); $page('تم الربط ✅', '<p>تستطيع الآن الدخول إلى حسابك عبر فيسبوك.</p><a class="b" href="index.php?p=account">حسابي</a>');
}
fb_table(); $u = one('SELECT u.* FROM fb_accounts f JOIN users u ON u.id = f.user_id WHERE f.fb_id = ?', [$fb]); $new = false;
if (!$u) {
    q('DELETE FROM fb_accounts WHERE fb_id = ?', [$fb]);
    if ($mail === '') $page('حسابك بلا بريد', '<p>حساب فيسبوك هذا لا يعطينا بريداً إلكترونياً. اسمح بمشاركة البريد وحاول مجدداً، أو سجّل بطريقة أخرى.</p><a class="b" href="oauth-facebook.php?go=1">المحاولة مجدداً</a><a class="b o" href="index.php?p=register">التسجيل بالبريد</a>');
    // بريد مسجّل عندنا: لا نسلّم الحساب لمجرد تطابق البريد، بل يثبت صاحبه ملكيته مرة واحدة
    if (one('SELECT id FROM users WHERE LOWER(email) = ?', [$mail])) {
        $_SESSION['fb_pending'] = ['fb' => $fb, 'mail' => $mail, 't' => time()]; $goo = function_exists('google_on') && google_on();
        $page('لديك حساب عندنا', '<p>البريد <b dir="ltr">' . $h($mail) . '</b> مسجّل في بلدنا. ادخل مرة واحدة بطريقتك المعتادة لنربطه بفيسبوك، وبعدها يكفي زر فيسبوك.</p>' . ($goo ? '<a class="b" href="index.php?p=google">المتابعة بحساب Google</a>' : '') . '<a class="b o" href="index.php?p=login">الدخول بكلمة المرور</a>' . ($app() ? '<p style="margin-top:12px"><small>إن دخلت بكلمة المرور فارجع بعدها إلى التطبيق واضغط زر فيسبوك مرة أخرى.</small></p>' : ''));
    }
    if (setting('registration', '1') !== '1') $fail('التسجيل مغلق حالياً.');
    $id = (int)insert('users', ['name' => $name !== '' ? $name : explode('@', $mail)[0], 'email' => $mail, 'phone' => null, 'phone_verified' => 0, 'password' => password_hash(bin2hex(random_bytes(24)), PASSWORD_DEFAULT), 'pass_set' => 0, 'role' => 'user', 'status' => 'active',
        'city' => null, 'home_site' => (function_exists('site_country') ? site_country() : '') ?: null, 'bio' => null, 'created_at' => time(), 'last_login' => null, 'avatar' => function_exists('random_preset') ? random_preset() : null, 'country' => null, 'signup_src' => 'facebook']);
    $u = one('SELECT * FROM users WHERE LOWER(email) = ?', [$mail]); if (!$u || !fb_link($fb, (int)$u['id'])) $fail('تعذّر إنشاء الحساب، حاول مجدداً.');
    $new = true; $note('تسجيل حساب جديد عبر فيسبوك', $mail);
}
if ($u['status'] !== 'active') $page('الحساب موقوف', '<p>هذا الحساب موقوف. تواصل مع الإدارة.</p><a class="b" href="index.php?p=contact">اتصل بنا</a>');
login_user($u); if (function_exists('log_login')) log_login((int)$u['id'], (string)$u['email'], true, 'facebook');
if (function_exists('flash') && !$app()) flash($new ? 'تم إنشاء حسابك بنجاح 🎉' : 'أهلاً بعودتك 👋');
$done();
