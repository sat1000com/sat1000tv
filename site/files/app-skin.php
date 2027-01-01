<?php
/* صفحة المدير: شكل التطبيق للموقع، تفعيل أو رجوع إلى الشكل القديم */
require __DIR__ . '/app/bootstrap.php'; require __DIR__ . '/app-skin-lib.php';
header('X-Robots-Tag: noindex, nofollow'); header('Cache-Control: no-store'); security_headers();
if (!is_installed()) { http_response_code(503); exit; }
start_session(); $boss = is_admin(); $msg = ''; if (!$boss) http_response_code(403);
if ($boss && $_SERVER['REQUEST_METHOD'] === 'POST') { csrf_check(); if (in_array($_POST['do'] ?? '', ['ad-new', 'ad-old'], true)) { $n = $_POST['do'] === 'ad-new'; set_setting('bl_ad_old', $n ? '0' : '1'); $msg = $n ? 'صفحة الإعلان الآن بالتصميم الجديد ✅' : 'عادت صفحة الإعلان إلى شكلها السابق ✅'; } else { $want = ($_POST['do'] ?? '') === 'on';
    if (bl_skin_set($want)) { set_setting('app_skin', $want ? '1' : '0'); $msg = $want ? 'تم التفعيل ✅ الموقع الآن بشكل التطبيق.' : 'عاد الموقع إلى شكله القديم.'; if (function_exists('audit')) audit($want ? 'تفعيل شكل التطبيق للموقع' : 'إيقاف شكل التطبيق للموقع'); } else $msg = 'تعذّر تعديل قالب الموقع، فلم يتغيّر شيء.';
    foreach (['cache_clear', 'cache_flush', 'cache_purge'] as $f) if (function_exists($f)) { try { $f(); } catch (Throwable $e) {} } } }
$on = $boss && bl_skin_on();
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>شكل الموقع</title>
<style>*{box-sizing:border-box}body{margin:0;font:500 17px/1.8 system-ui,Tahoma,sans-serif;background:#faf7f1;color:#1c1214}header{background:linear-gradient(100deg,#480610,#7e1020,#480610);border-bottom:3px solid #d0a043;color:#fff;padding:18px 20px;font-size:21px;font-weight:700}main{max-width:620px;margin:0 auto;padding:18px}.b{background:#fff;border:1px solid #ece4dc;border-radius:18px;padding:18px;margin-bottom:14px}button,.a{display:block;width:100%;border:0;border-radius:14px;padding:14px;font:inherit;font-weight:700;background:#7a0c1a;color:#fff;text-align:center;text-decoration:none;cursor:pointer;margin-top:12px}.g{background:#fff;color:#7a0c1a;border:1.5px solid #b98088}</style></head><body>
<header>🎨 شكل الموقع</header><main>
<?php if (!$boss): ?><div class="b">هذه الصفحة للمدير العام فقط.<a class="a" href="index.php?p=login">تسجيل الدخول</a></div>
<?php else: if ($msg !== ''): ?><div class="b"><?= $msg ?></div><?php endif ?>
<div class="b">الشكل الحالي: <b><?= $on ? '🟢 مثل التطبيق' : '⚪ القديم' ?></b><form method="post"><?= csrf_field() ?><input type="hidden" name="do" value="<?= $on ? 'off' : 'on' ?>"><button<?= $on ? ' class="g"' : '' ?>><?= $on ? 'الرجوع إلى الشكل القديم' : 'تفعيل شكل التطبيق' ?></button></form><a class="a g" href="index.php">فتح الموقع</a></div>
<?php if ($on): $ad = setting('bl_ad_old', '') !== '1' ?><div class="b">صفحة الإعلان: <b><?= $ad ? '🟢 تصميمك الجديد' : '⚪ الشكل السابق' ?></b><form method="post"><?= csrf_field() ?><input type="hidden" name="do" value="<?= $ad ? 'ad-old' : 'ad-new' ?>"><button<?= $ad ? ' class="g"' : '' ?>><?= $ad ? 'الرجوع إلى الشكل السابق' : 'تفعيل التصميم الجديد' ?></button></form></div><?php endif ?>
<?php endif ?></main></body></html>
