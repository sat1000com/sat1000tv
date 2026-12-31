<?php
/* صفحة التعريف والترويج: kazzaz.site/promo.php وبالتركية promo.php?l=tr
   يراها الجميع. المدير يرى زراً يجلب الفيديو إلى الموقع مرة واحدة. */
require __DIR__ . '/app/bootstrap.php';
const PV_BASE = 'https://raw.githubusercontent.com/sat1000com/sat1000tv/baladna-native/design/promo/';
$tr = ($_GET['l'] ?? '') === 'tr'; $q = $tr ? '?l=tr' : '';
[$pvFile, $pvSha] = $tr ? ['baladna-promo-tr.mp4', '04e200e2c95a8fdd95ad0898dd1014adf09188160bfa194e7f332e16771dbc41'] : ['baladna-promo-web.mp4', '719ed27081af5781f1c72f9aa143e40c855224ff225409acb3928e3ffa88f446'];
security_headers();
if (!is_installed()) { http_response_code(503); exit; }
start_session();
$h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8');
$boss = is_admin(); $msg = ''; $dir = __DIR__ . '/assets/promo'; $vid = $dir . ($tr ? '/baladna-tr.mp4' : '/baladna.mp4');
$fresh = fn() => is_file($vid) && is_file($vid . '.txt') && trim((string)@file_get_contents($vid . '.txt')) === $pvSha;
if ($boss && $_SERVER['REQUEST_METHOD'] === 'POST') {
    csrf_check(); @set_time_limit(180); $tmp = $vid . '.new'; $ok = false;
    if (function_exists('curl_init') && ($f = @fopen($tmp, 'wb'))) {
        $c = curl_init(PV_BASE . $pvFile);
        curl_setopt_array($c, [CURLOPT_FILE => $f, CURLOPT_CONNECTTIMEOUT => 15, CURLOPT_TIMEOUT => 150, CURLOPT_FAILONERROR => true, CURLOPT_FOLLOWLOCATION => false]);
        $ok = curl_exec($c) === true; curl_close($c); fclose($f);
    }
    // لا نقبل إلا الملف نفسه الذي جهّزناه
    if ($ok && hash_equals($pvSha, (string)hash_file('sha256', $tmp)) && @rename($tmp, $vid)) { @chmod($vid, 0644); @file_put_contents($vid . '.txt', $pvSha); $msg = 'تم ✅ الفيديو ظاهر الآن للجميع.'; if (function_exists('audit')) audit('تركيب فيديو صفحة الترويج'); }
    else { @unlink($tmp); $msg = 'لم يصل الفيديو كاملاً. جرّب مرة ثانية بعد دقيقة.'; }
}
$has = is_file($vid);
$host = preg_match('/^[a-z0-9.-]+(:\d+)?$/i', (string)($_SERVER['HTTP_HOST'] ?? '')) ? $_SERVER['HTTP_HOST'] : 'kazzaz.site';
$base = 'https://' . $host . rtrim(str_replace('\\', '/', dirname((string)$_SERVER['SCRIPT_NAME'])), '/') . '/';
$url = $base . 'promo.php' . $q; $title = $tr ? 'Baladna: alım satım sitesi ve uygulaması' : 'بلدنا: موقع وتطبيق للبيع والشراء';
$desc = $tr ? 'Araba, ev, telefon, iş ilanları ve hizmetler. Satıcıya doğrudan ulaş, komisyon yok.' : 'سيارات وعقارات وموبايلات ووظائف وخدمات. تواصل مع البائع مباشرة، بدون عمولة.';
$share = rawurlencode($title . "\n" . $desc . "\n" . $url);
$t = fn(string $ar, string $x): string => $tr ? $x : $ar;
$P = $tr ? [
 ['home', 'Tüm kategoriler ana sayfada', 'Araba, emlak, telefon, mobilya, beyaz eşya, moda, iş ilanları, hizmetler ve makineler. Kategoriye dokun, ilanları gör. Ülkeni ve ilini seç, yakınındakiler çıksın.'],
 ['find', 'Seni anlayan arama', 'Yaz ya da söyle: «İstanbul kiralık daire 20 bin altı». Uygulama kategoriyi, şehri ve fiyatı kendisi anlar. Sonuçları en yeniye ya da en ucuza göre sırala.'],
 ['ad', 'İlan sayfası', 'Fotoğraflar, özellikler, açıklama ve konum. Fiyat satıcının para biriminde, yanında yaklaşık lira ve dolar karşılığı.'],
 ['chat', 'Doğrudan iletişim', 'Telefon, WhatsApp ya da uygulama içi mesaj. Sen ve satıcı, arada kimse yok.'],
 ['login', 'Üyelik ve giriş', 'Google hesabınla tek dokunuşta ya da e-posta ve şifreyle gir. Aynı hesap hem sitede hem uygulamada çalışır.'],
 ['prof', 'Profilin', 'Adını, numaranı, ilini ve kısa bir tanıtım ekle. Fotoğrafını telefonundan ya da hazır resimlerden seç. Dolu profil alıcıya güven verir.'],
 ['post', '4 adımda ilan ver', 'Fotoğraf, kategori, ayrıntılar, konum. Arabada yıl, vites ve yakıtı seçersin, açıklama senin için yazılır.'],
 ['urgent', 'Acil satılık ve son 24 saat', 'Acelen mi var? İlanını 3 gün «Acil satılık» yap. Alıcılar son 24 ya da 48 saatin ilanlarını tek dokunuşla açar.'],
 ['react', 'Beğeni, yorum ve puan', 'Satıcıya yorumlarda sor, beğenini bırak, ilana yıldız ver.'],
 ['seller', 'Satıcı kartı', 'Yazmadan önce satıcının puanına, ilanlarına, satışlarına ve üyelik tarihine bak. Çevrimiçi mi, onu da gör.'],
 ['account', 'Hesabım sayfası', 'İlanlarını düzenle ya da sil. İzlenmeleri, mesajları ve favorileri tek yerden takip et.'],
 ['tr', 'Türkçe ve Arapça', 'Arayüz iki dilde de tam. Üç renkten istediğini seç.'],
] : [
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
?><!doctype html><html lang="<?= $tr ? 'tr' : 'ar' ?>" dir="<?= $tr ? 'ltr' : 'rtl' ?>"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title><?= $h($title) ?></title><meta name="description" content="<?= $h($desc) ?>"><link rel="canonical" href="<?= $h($url) ?>"><meta name="theme-color" content="#5a0713">
<meta property="og:type" content="website"><meta property="og:site_name" content="<?= $t('بلدنا', 'Baladna') ?>"><meta property="og:title" content="<?= $h($title) ?>"><meta property="og:description" content="<?= $h($desc) ?>"><meta property="og:url" content="<?= $h($url) ?>"><meta property="og:image" content="<?= $h($base) ?>assets/promo/<?= $tr ? 'tr-' : '' ?>share.png"><meta property="og:image:width" content="1200"><meta property="og:image:height" content="630"><meta name="twitter:card" content="summary_large_image">
<link rel="stylesheet" href="assets/promo/promo.css?v=2"><script src="assets/promo/promo.js?v=2" defer></script></head><body>
<header><div class="w hero"><div class="tx"><img class="lg" src="assets/baladna-app.png" alt="Baladna" width="104" height="104">
<h1><?= $t('بِع واشترِ مباشرة', 'Doğrudan al, doğrudan sat') ?></h1><p><?= $t('بلدنا موقع وتطبيق للإعلانات. تتواصل مع البائع أو المشتري بنفسك، بدون عمولة.', 'Baladna bir ilan sitesi ve uygulaması. Alıcıyla ya da satıcıyla kendin konuşursun, komisyon yok.') ?></p>
<div class="bt"><a class="g" href="app-popup.php?dl=1"><?= $t('حمّل التطبيق', 'Uygulamayı indir') ?></a><a class="o" href="index.php"><?= $t('تصفّح الموقع', 'Siteye göz at') ?></a></div><small><?= $t('لهواتف أندرويد. ملف آمن من موقعنا.', 'Android için. Güvenli dosya, kendi sitemizden.') ?></small><a class="lg2" href="promo.php<?= $tr ? '' : '?l=tr' ?>"><?= $tr ? 'العربية' : 'Türkçe' ?></a></div>
<div class="vd"><?php if ($has): ?><video controls playsinline preload="metadata" poster="assets/promo/<?= $tr ? 'tr-' : '' ?>poster.webp" src="assets/promo/<?= basename($vid) ?>?v=<?= substr($pvSha, 0, 8) ?>"></video><?php else: ?><img src="assets/promo/<?= $tr ? 'tr-' : '' ?>poster.webp" alt="Baladna"><?php endif ?></div></div></header>
<?php if ($boss && (!$fresh() || $msg !== '')): ?><div class="w"><div class="boss"><b>للمدير فقط<?= $tr ? ' · الفيديو التركي' : '' ?></b><?php if ($msg !== ''): ?><p><?= $h($msg) ?></p><?php endif ?><?php if (!$fresh()): ?><p>اضغط مرة واحدة ليصل الفيديو إلى موقعك. قد يأخذ دقيقة.</p><form method="post"><?= csrf_field() ?><button>ضع الفيديو في الصفحة</button></form><?php endif ?></div></div><?php endif ?>
<main class="w"><h2><?= $t('شرح التطبيق جزءاً جزءاً', 'Uygulamayı adım adım tanı') ?></h2><div class="ps">
<?php foreach ($P as $i => $x): ?><section><img loading="lazy" src="assets/promo/<?= ($tr ? 'tr-' : '') . $x[0] ?>.webp" alt="<?= $h($x[1]) ?>" width="440" height="860"><div><h3><?= $h($x[1]) ?></h3><p><?= $h($x[2]) ?></p></div></section>
<?php endforeach ?></div>
<div class="web"><div><h2><?= $t('وعلى الكمبيوتر أيضاً', 'Bilgisayarda da var') ?></h2><p><?= $t('الموقع والتطبيق شيء واحد. ما تنشره من هاتفك يراه زوار الموقع، والحساب نفسه في الاثنين.', 'Site ve uygulama birdir. Telefondan verdiğin ilanı site ziyaretçileri de görür, hesabın ikisinde de aynıdır.') ?></p></div><img loading="lazy" src="assets/promo/<?= $tr ? 'tr-' : '' ?>web.webp" alt="kazzaz.site" width="1100" height="<?= $tr ? 536 : 382 ?>"></div>
<div class="safe"><h2><?= $t('🛡️ نصيحتنا لك', '🛡️ Bizden tavsiye') ?></h2><ul><li><?= $t('افحص السلعة قبل أن تدفع أي مبلغ.', 'Ürünü görmeden ödeme yapma.') ?></li><li><?= $t('قابل البائع في مكان عام.', 'Satıcıyla herkese açık bir yerde buluş.') ?></li><li><?= $t('لا ترسل رمز تحقق أو بيانات بنكية لأحد.', 'Doğrulama kodunu ve banka bilgilerini kimseyle paylaşma.') ?></li></ul></div>
<div class="sh"><h2><?= $t('أرسلها لأصدقائك', 'Arkadaşlarına gönder') ?></h2><div><button id="sh" type="button" data-u="<?= $h($url) ?>" data-t="<?= $h($title) ?>" data-d="<?= $h($desc) ?>" data-ok="<?= $t('تم نسخ الرابط ✓', 'Bağlantı kopyalandı ✓') ?>"><?= $t('مشاركة', 'Paylaş') ?></button><a href="https://wa.me/?text=<?= $share ?>" target="_blank" rel="noopener"><?= $t('واتساب', 'WhatsApp') ?></a><a href="https://www.facebook.com/sharer/sharer.php?u=<?= rawurlencode($url) ?>" target="_blank" rel="noopener"><?= $t('فيسبوك', 'Facebook') ?></a><a href="https://t.me/share/url?url=<?= rawurlencode($url) ?>&amp;text=<?= rawurlencode($title) ?>" target="_blank" rel="noopener"><?= $t('تيليغرام', 'Telegram') ?></a></div></div>
<p class="nt"><?= $t('الصور والأسعار داخل الشاشات للتوضيح.', 'Ekranlardaki görseller ve fiyatlar örnektir.') ?></p></main>
<div class="bar"><a class="g" href="app-popup.php?dl=1"><?= $t('حمّل التطبيق', 'Uygulamayı indir') ?></a><a class="o" href="index.php?p=post"><?= $t('أضف إعلانك', 'İlan ver') ?></a></div></body></html>
