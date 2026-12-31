<?php
/* صفحة التعريف والترويج: kazzaz.site/promo.php
   يراها الجميع. المدير يرى زراً يجلب الفيديو إلى الموقع مرة واحدة. */
require __DIR__ . '/app/bootstrap.php';
const PV_URL = 'https://raw.githubusercontent.com/sat1000com/sat1000tv/baladna-native/design/promo/baladna-promo-web.mp4';
const PV_SHA = '719ed27081af5781f1c72f9aa143e40c855224ff225409acb3928e3ffa88f446';
security_headers();
if (!is_installed()) { http_response_code(503); exit; }
start_session();
$h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8');
$boss = is_admin(); $msg = ''; $dir = __DIR__ . '/assets/promo'; $vid = $dir . '/baladna.mp4';
$fresh = fn() => is_file($vid) && is_file($vid . '.txt') && trim((string)@file_get_contents($vid . '.txt')) === PV_SHA;
if ($boss && $_SERVER['REQUEST_METHOD'] === 'POST') {
    csrf_check(); @set_time_limit(180); $tmp = $vid . '.new'; $ok = false;
    if (function_exists('curl_init') && ($f = @fopen($tmp, 'wb'))) {
        $c = curl_init(PV_URL);
        curl_setopt_array($c, [CURLOPT_FILE => $f, CURLOPT_CONNECTTIMEOUT => 15, CURLOPT_TIMEOUT => 150, CURLOPT_FAILONERROR => true, CURLOPT_FOLLOWLOCATION => false]);
        $ok = curl_exec($c) === true; curl_close($c); fclose($f);
    }
    // لا نقبل إلا الملف نفسه الذي جهّزناه
    if ($ok && hash_equals(PV_SHA, (string)hash_file('sha256', $tmp)) && @rename($tmp, $vid)) { @chmod($vid, 0644); @file_put_contents($vid . '.txt', PV_SHA); $msg = 'تم ✅ الفيديو ظاهر الآن للجميع.'; if (function_exists('audit')) audit('تركيب فيديو صفحة الترويج'); }
    else { @unlink($tmp); $msg = 'لم يصل الفيديو كاملاً. جرّب مرة ثانية بعد دقيقة.'; }
}
$has = is_file($vid);
$host = preg_match('/^[a-z0-9.-]+(:\d+)?$/i', (string)($_SERVER['HTTP_HOST'] ?? '')) ? $_SERVER['HTTP_HOST'] : 'kazzaz.site';
$base = 'https://' . $host . rtrim(str_replace('\\', '/', dirname((string)$_SERVER['SCRIPT_NAME'])), '/') . '/';
$url = $base . 'promo.php'; $title = 'بلدنا: موقع وتطبيق للبيع والشراء';
$desc = 'سيارات وعقارات وموبايلات ووظائف وخدمات. تواصل مع البائع مباشرة، بدون عمولة.';
$share = rawurlencode($title . "\n" . $desc . "\n" . $url);
$P = [
 ['home', 'كل الأقسام في الواجهة', 'سيارات، عقارات، موبايلات، أثاث، أجهزة، أزياء، وظائف، خدمات، ومعدات. اضغط القسم وشاهد إعلاناته، واختر بلدك ومحافظتك ليظهر لك القريب منك.'],
 ['find', 'بحث يفهم كلامك', 'اكتب أو تكلّم: «شقة للإيجار في إسطنبول أقل من 20 ألف». التطبيق يعرف القسم والمدينة والسعر وحده، ثم رتّب النتائج بالأحدث أو الأرخص.'],
 ['ad', 'صفحة الإعلان', 'الصور والمواصفات والوصف والموقع. السعر بعملة البائع، ومعه تحويل تقريبي إلى الليرة والدولار.'],
 ['chat', 'تواصل مباشر', 'اتصال أو واتساب أو رسالة داخل التطبيق. أنت والبائع مباشرة، بدون وسيط.'],
 ['login', 'العضوية والتسجيل', 'ادخل بحساب Google بضغطة واحدة، أو ببريدك الإلكتروني وكلمة مرور. الحساب نفسه يعمل في الموقع والتطبيق.'],
 ['prof', 'ملفك الشخصي', 'أضف اسمك ورقمك ومحافظتك ونبذة عنك. اختر صورة من هاتفك أو من الصور الجاهزة. الملف المكتمل يزيد ثقة المشتري.'],
 ['post', 'أضف إعلانك في 4 خطوات', 'الصور، ثم القسم، ثم التفاصيل، ثم المكان. في السيارات مثلاً تختار السنة وناقل الحركة والوقود، ويُكتب الوصف عنك.'],
 ['urgent', 'بيع عاجل وآخر 24 ساعة', 'مستعجل؟ اجعل إعلانك «بيع عاجل» لثلاثة أيام. والمشتري يفتح إعلانات آخر 24 أو 48 ساعة بضغطة واحدة.'],
 ['react', 'إعجاب وتعليق وتقييم', 'اسأل البائع في التعليقات، وضع إعجابك، وقيّم الإعلان بالنجوم.'],
 ['seller', 'بطاقة البائع', 'قبل أن تتواصل، شاهد تقييم البائع وإعلاناته ومبيعاته وتاريخ عضويته، وهل هو متصل الآن.'],
 ['account', 'صفحة «حسابي»', 'عدّل إعلاناتك أو احذفها، وتابع المشاهدات والرسائل والمفضلة من مكان واحد.'],
 ['tr', 'عربي وتركي', 'الواجهة كاملة باللغتين العربية والتركية، وبثلاثة ألوان تختار منها.'],
];
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title><?= $h($title) ?></title><meta name="description" content="<?= $h($desc) ?>"><link rel="canonical" href="<?= $h($url) ?>"><meta name="theme-color" content="#5a0713">
<meta property="og:type" content="website"><meta property="og:site_name" content="بلدنا"><meta property="og:title" content="<?= $h($title) ?>"><meta property="og:description" content="<?= $h($desc) ?>"><meta property="og:url" content="<?= $h($url) ?>"><meta property="og:image" content="<?= $h($base) ?>assets/promo/share.png"><meta property="og:image:width" content="1200"><meta property="og:image:height" content="630"><meta name="twitter:card" content="summary_large_image">
<link rel="stylesheet" href="assets/promo/promo.css?v=1"><script src="assets/promo/promo.js?v=1" defer></script></head><body>
<header><div class="w hero"><div class="tx"><img class="lg" src="assets/baladna-app.png" alt="شعار بلدنا" width="104" height="104">
<h1>بِع واشترِ مباشرة</h1><p>بلدنا موقع وتطبيق للإعلانات. تتواصل مع البائع أو المشتري بنفسك، بدون عمولة.</p>
<div class="bt"><a class="g" href="app-popup.php?dl=1">حمّل التطبيق</a><a class="o" href="index.php">تصفّح الموقع</a></div><small>لهواتف أندرويد. ملف آمن من موقعنا.</small></div>
<div class="vd"><?php if ($has): ?><video controls playsinline preload="metadata" poster="assets/promo/poster.webp" src="assets/promo/baladna.mp4?v=<?= substr(PV_SHA, 0, 8) ?>"></video><?php else: ?><img src="assets/promo/poster.webp" alt="تطبيق بلدنا"><?php endif ?></div></div></header>
<?php if ($boss && (!$fresh() || $msg !== '')): ?><div class="w"><div class="boss"><b>للمدير فقط</b><?php if ($msg !== ''): ?><p><?= $h($msg) ?></p><?php endif ?><?php if (!$fresh()): ?><p>اضغط مرة واحدة ليصل الفيديو إلى موقعك. قد يأخذ دقيقة.</p><form method="post"><?= csrf_field() ?><button>ضع الفيديو في الصفحة</button></form><?php endif ?></div></div><?php endif ?>
<main class="w"><h2>شرح التطبيق جزءاً جزءاً</h2><div class="ps">
<?php foreach ($P as $i => $x): ?><section><img loading="lazy" src="assets/promo/<?= $x[0] ?>.webp" alt="<?= $h($x[1]) ?>" width="440" height="860"><div><h3><?= $h($x[1]) ?></h3><p><?= $h($x[2]) ?></p></div></section>
<?php endforeach ?></div>
<div class="web"><div><h2>وعلى الكمبيوتر أيضاً</h2><p>الموقع والتطبيق شيء واحد. ما تنشره من هاتفك يراه زوار الموقع، والحساب نفسه في الاثنين.</p></div><img loading="lazy" src="assets/promo/web.webp" alt="موقع بلدنا على الكمبيوتر" width="1100" height="382"></div>
<div class="safe"><h2>🛡️ نصيحتنا لك</h2><ul><li>افحص السلعة قبل أن تدفع أي مبلغ.</li><li>قابل البائع في مكان عام.</li><li>لا ترسل رمز تحقق أو بيانات بنكية لأحد.</li></ul></div>
<div class="sh"><h2>أرسلها لأصدقائك</h2><div><button id="sh" type="button" data-u="<?= $h($url) ?>" data-t="<?= $h($title) ?>" data-d="<?= $h($desc) ?>">مشاركة</button><a href="https://wa.me/?text=<?= $share ?>" target="_blank" rel="noopener">واتساب</a><a href="https://www.facebook.com/sharer/sharer.php?u=<?= rawurlencode($url) ?>" target="_blank" rel="noopener">فيسبوك</a><a href="https://t.me/share/url?url=<?= rawurlencode($url) ?>&amp;text=<?= rawurlencode($title) ?>" target="_blank" rel="noopener">تيليغرام</a></div></div>
<p class="nt">الصور والأسعار داخل الشاشات للتوضيح.</p></main>
<div class="bar"><a class="g" href="app-popup.php?dl=1">حمّل التطبيق</a><a class="o" href="index.php?p=post">أضف إعلانك</a></div></body></html>
