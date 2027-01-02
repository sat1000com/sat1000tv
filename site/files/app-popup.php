<?php
/* =========================================================
   بطاقة «حمّل التطبيق» لزوار الموقع من هواتف أندرويد
   app-popup.php        صفحة المدير: تفعيل / إيقاف / عدد مرات التحميل
   app-popup.php?dl=1   زر التحميل: يحسب المرة ثم يحوّل إلى ملف التطبيق
   لا يستبدل أي ملف من ملفات الموقع، بل يضيف سطراً واحداً ويزيله عند الإيقاف
   ========================================================= */
const APK = 'https://github.com/sat1000com/sat1000tv/releases/download/baladna-native/Baladna.apk';
const TAG = '<script src="assets/app-popup.js?v=20" defer></script>';
const OLD = ['<script src="assets/app-popup.js?v=19" defer></script>', '<script src="assets/app-popup.js?v=18" defer></script>', '<script src="assets/app-popup.js?v=17" defer></script>', '<script src="assets/app-popup.js?v=16" defer></script>', '<script src="assets/app-popup.js?v=15" defer></script>', '<script src="assets/app-popup.js?v=14" defer></script>', '<script src="assets/app-popup.js?v=13" defer></script>', '<script src="assets/app-popup.js?v=12" defer></script>', '<script src="assets/app-popup.js?v=1" defer></script>', '<script src="assets/app-popup.js?v=2" defer></script>', '<script src="assets/app-popup.js?v=3" defer></script>', '<script src="assets/app-popup.js?v=4" defer></script>', '<script src="assets/app-popup.js?v=5" defer></script>', '<script src="assets/app-popup.js?v=6" defer></script>', '<script src="assets/app-popup.js?v=7" defer></script>', '<script src="assets/app-popup.js?v=8" defer></script>', '<script src="assets/app-popup.js?v=9" defer></script>', '<script src="assets/app-popup.js?v=10" defer></script>', '<script src="assets/app-popup.js?v=11" defer></script>'];
require __DIR__ . '/app/bootstrap.php';
header('X-Robots-Tag: noindex, nofollow'); header('Cache-Control: no-store');
if (isset($_GET['dl'])) {
    try { if (is_installed() && !preg_match('/bot|crawl|spider|preview/i', (string)($_SERVER['HTTP_USER_AGENT'] ?? ''))) set_setting('app_dl_n', (string)((int)setting('app_dl_n', '0') + 1)); } catch (Throwable $e) {}
    header('Location: ' . APK, true, 302); exit;
}
security_headers();
if (!is_installed()) { http_response_code(503); exit; }
start_session();
$h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8');
if (!is_admin()) { http_response_code(403); $deny = true; } else $deny = false;

$file = __DIR__ . '/app/layout.php'; $msg = ''; $bad = false;
$read = fn() => is_file($file) ? str_replace(OLD, TAG, (string)file_get_contents($file)) : '';
/* السطر يجب أن يقع في نص الصفحة نفسه لا داخل شيفرة، وأن يبقى الملف سليماً */
$check = function (string $code): bool {
    try { $in = false; foreach (token_get_all($code, TOKEN_PARSE) as $t) if (is_array($t) && $t[0] === T_INLINE_HTML && str_contains($t[1], TAG)) $in = true; return $in; } catch (Throwable $e) { return false; }
};
$save = function (string $code) use ($file): bool {
    $tmp = $file . '.new'; if (@file_put_contents($tmp, $code) !== strlen($code)) { @unlink($tmp); return false; }
    @chmod($tmp, fileperms($file) & 0777); if (!@rename($tmp, $file)) { @unlink($tmp); return false; }
    if (function_exists('opcache_invalidate')) @opcache_invalidate($file, true);
    return true;
};
if (!$deny && $_SERVER['REQUEST_METHOD'] === 'POST') {
    csrf_check(); $do = (string)($_POST['do'] ?? ''); $code = $read();
    if ($do === 'on' && !str_contains($code, TAG)) {
        $new = ''; $at = strlen($code);
        // نجرّب كل </body> من الأخير إلى الأول حتى نجد الموضع الصحيح
        while ($at > 0 && ($p = strripos(substr($code, 0, $at), '</body>')) !== false) { $try = substr($code, 0, $p) . TAG . "\n" . substr($code, $p); if ($check($try)) { $new = $try; break; } $at = $p; }
        if ($new === '') { $msg = 'لم أجد المكان المناسب في قالب الموقع، فلم أغيّر شيئاً. أرسل صورة هذه الصفحة لمن جهّز التحديث.'; $bad = true; }
        elseif (!$save($new)) { $msg = 'الاستضافة لا تسمح بتعديل الملف app/layout.php، فلم يتغيّر شيء.'; $bad = true; }
        else { $msg = 'تم التفعيل ✅ ستظهر البطاقة لزوار أندرويد.'; if (function_exists('audit')) audit('تفعيل بطاقة تحميل التطبيق'); }
    }
    if ($do === 'off' && str_contains($code, TAG)) {
        $new = str_replace([TAG . "\n", TAG], '', $code);
        if ($save($new)) { $msg = 'تم الإيقاف. عاد الموقع كما كان.'; if (function_exists('audit')) audit('إيقاف بطاقة تحميل التطبيق'); } else { $msg = 'تعذّر تعديل الملف app/layout.php.'; $bad = true; }
    }
    foreach (['cache_clear', 'cache_flush', 'cache_purge'] as $f) if (function_exists($f)) { try { $f(); } catch (Throwable $e) {} }
}
$on = !$deny && str_contains($read(), TAG);
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>بطاقة تحميل التطبيق</title>
<style>*{box-sizing:border-box}body{margin:0;font:500 17px/1.8 system-ui,Tahoma,sans-serif;background:#faf7f1;color:#1c1214}header{background:linear-gradient(100deg,#480610,#7e1020,#480610);border-bottom:3px solid #d0a043;color:#fff;padding:18px 20px;font-size:21px;font-weight:700}main{max-width:620px;margin:0 auto;padding:18px}.b{background:#fff;border:1px solid #ece4dc;border-radius:18px;padding:18px;margin-bottom:14px}.n{font-size:34px;font-weight:700;color:#7a0c1a}button,.a{display:block;width:100%;border:0;border-radius:14px;padding:14px;font:inherit;font-weight:700;background:#7a0c1a;color:#fff;text-align:center;text-decoration:none;cursor:pointer}.g{background:#fff;color:#7a0c1a;border:1px solid #7a0c1a}.m{padding:12px 16px;border-radius:14px;margin-bottom:14px;background:#e3f3e7;color:#14532d}.m.x{background:#fbe3e1;color:#8c1d18}.s{color:#756a69;font-size:15px}</style></head><body>
<header>📲 بطاقة تحميل التطبيق</header><main>
<?php if ($deny): ?><div class="b">هذه الصفحة للمدير العام فقط.<br><br><a class="a" href="index.php?p=login">تسجيل الدخول</a></div>
<?php else: ?>
<?php if ($msg !== ''): ?><div class="m<?= $bad ? ' x' : '' ?>"><?= $h($msg) ?></div><?php endif ?>
<div class="b">الحالة: <b><?= $on ? '🟢 مفعّلة' : '⚪ متوقفة' ?></b><p class="s">تظهر لزوار هواتف أندرويد فقط. من يضغط «المتابعة على الموقع» لا تعود إليه إلا بعد 3 أيام.</p>
<form method="post"><?= csrf_field() ?><input type="hidden" name="do" value="<?= $on ? 'off' : 'on' ?>"><button<?= $on ? ' class="g"' : '' ?>><?= $on ? 'إيقاف البطاقة' : 'تفعيل البطاقة' ?></button></form></div>
<div class="b">عدد الضغطات على «تحميل التطبيق»<div class="n"><?= number_format((int)setting('app_dl_n', '0')) ?></div></div>
<?php if ($on): ?><div class="b"><a class="a g" href="index.php?app_popup=1">شاهد البطاقة الآن</a><p class="s">يعمل هذا الزر من أي جهاز، للتجربة فقط.</p></div><?php endif ?>
<p class="s">إن ركّبت لاحقاً تحديثاً يغيّر قالب الموقع ووجدت الحالة «متوقفة»، فاضغط «تفعيل» مرة أخرى.</p>
<?php endif ?></main></body></html>
