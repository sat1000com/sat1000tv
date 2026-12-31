<?php
/* الرابط القصير لحالة واتساب: kazzaz.site/get  وبالتركية kazzaz.site/get/?l=tr
   صفحة مستقلة لا تحتاج قاعدة البيانات، حتى تفتح بسرعة. التحميل يُحسب في app-popup.php */
header('X-Content-Type-Options: nosniff'); header('Referrer-Policy: strict-origin-when-cross-origin');
$tr = ($_GET['l'] ?? '') === 'tr'; $k = $tr ? 'tr' : 'ar';
$t = fn(string $ar, string $x): string => $tr ? $x : $ar;
$h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8');
$host = preg_match('/^[a-z0-9.-]+(:\d+)?$/i', (string)($_SERVER['HTTP_HOST'] ?? '')) ? $_SERVER['HTTP_HOST'] : 'kazzaz.site';
$root = 'https://' . $host . rtrim(str_replace('\\', '/', dirname((string)$_SERVER['SCRIPT_NAME'], 2)), '/') . '/';
$url = $root . 'get' . ($tr ? '/?l=tr' : '');
$title = $t('حمّل تطبيق بلدنا', 'Baladna uygulamasını indir'); $desc = $t('بيع وشراء مباشر، بدون عمولة. اضغط للتحميل.', 'Doğrudan al, sat. Komisyon yok. İndirmek için dokun.');
$cap = $t("📲 حمّل تطبيق بلدنا\nبيع وشراء مباشر، بدون عمولة\n👇 اضغط الرابط", "📲 Baladna uygulamasını indir\nDoğrudan al, sat. Komisyon yok.\n👇 Bağlantıya dokun") . "\n" . $url;
$ua = (string)($_SERVER['HTTP_USER_AGENT'] ?? ''); $ios = (bool)preg_match('/iPhone|iPad|iPod/i', $ua); $and = stripos($ua, 'Android') !== false;
$S = $tr ? [['Dosyayı aç', 'İndirme bitince telefonundaki bildirime dokun.'], ['Kuruluma izin ver', 'Uygulama henüz Google Play’de olmadığı için telefon sorar.'], ['Gir ve ilanını ver', 'Google hesabınla ya da e-postanla.']]
         : [['افتح الملف', 'بعد التحميل، اضغط الإشعار في هاتفك.'], ['اسمح بالتثبيت', 'الهاتف يسألك لأن التطبيق ليس على Google Play بعد.'], ['ادخل وأضف إعلانك', 'بحساب Google أو ببريدك.']];
?><!doctype html><html lang="<?= $k ?>" dir="<?= $tr ? 'ltr' : 'rtl' ?>"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title><?= $h($title) ?></title>
<meta name="description" content="<?= $h($desc) ?>"><link rel="canonical" href="<?= $h($url) ?>"><meta name="theme-color" content="#5a0713">
<meta property="og:type" content="website"><meta property="og:site_name" content="<?= $t('بلدنا', 'Baladna') ?>"><meta property="og:title" content="<?= $h($title) ?>"><meta property="og:description" content="<?= $h($desc) ?>"><meta property="og:url" content="<?= $h($url) ?>"><meta property="og:image" content="<?= $h($root) ?>assets/promo/<?= $tr ? 'tr-' : '' ?>share.png"><meta property="og:image:width" content="1200"><meta property="og:image:height" content="630"><meta name="twitter:card" content="summary_large_image">
<link rel="stylesheet" href="<?= $h($root) ?>get/get.css?v=1"><script src="<?= $h($root) ?>get/get.js?v=1" defer></script></head><body>
<main><img class="lg" src="<?= $h($root) ?>assets/baladna-app.png" alt="Baladna" width="116" height="116"><h1><?= $h($title) ?></h1><p class="s"><?= $t('سيارات وعقارات وموبايلات ووظائف وخدمات. تتواصل مع البائع مباشرة، بدون عمولة.', 'Araba, ev, telefon, iş ilanları ve hizmetler. Satıcıya doğrudan ulaş, komisyon yok.') ?></p>
<?php if ($ios): ?><a class="dl" href="<?= $h($root) ?>index.php"><?= $t('افتح الموقع', 'Siteyi aç') ?></a><p class="n"><?= $t('التطبيق لهواتف أندرويد فقط. من آيفون استخدم الموقع، وفيه الإعلانات نفسها.', 'Uygulama yalnızca Android için. iPhone’da siteyi kullan, ilanlar aynı.') ?></p>
<?php else: ?><a class="dl" id="dl" href="<?= $h($root) ?>app-popup.php?dl=1"><svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 4v11m-5-4.5 5 5 5-5M5 20h14"/></svg><?= $t('تحميل التطبيق', 'Uygulamayı indir') ?></a><p class="n"><?= $t('🛡️ ملف آمن من موقعنا · مجاني · لهواتف أندرويد', '🛡️ Güvenli dosya · Ücretsiz · Android için') ?></p>
<ol id="st"><?php foreach ($S as $i => $x): ?><li><i><?= $i + 1 ?></i><div><b><?= $h($x[0]) ?></b><span><?= $h($x[1]) ?></span></div></li><?php endforeach ?></ol><a class="w" href="<?= $h($root) ?>index.php"><?= $t('أو تصفّح الموقع بدون تحميل', 'Ya da indirmeden siteye göz at') ?></a><?php endif ?></main>
<section><img src="<?= $h($root) ?>get/status-<?= $k ?>.jpg" alt="" width="108" height="192"><div><h2><?= $t('ضعها في حالتك', 'Durumunda paylaş') ?></h2><p><?= $t('يفتح واتساب، فاختر «حالتي» ثم أرسل.', 'WhatsApp açılır; «Durumum»u seç ve gönder.') ?></p>
<button id="sh" type="button" data-img="<?= $h($root) ?>get/status-<?= $k ?>.jpg" data-cap="<?= $h($cap) ?>" data-wa="https://wa.me/?text=<?= rawurlencode($cap) ?>" data-ok="<?= $t('تم نسخ الكلام. الصقه تحت الصورة إن لم يظهر.', 'Metin kopyalandı. Görünmezse görselin altına yapıştır.') ?>"><?= $t('مشاركة في واتساب', 'WhatsApp’ta paylaş') ?></button><p id="ok" role="status"></p></div></section>
<a class="l" href="<?= $h($root) ?>get/<?= $tr ? '' : '?l=tr' ?>"><?= $tr ? 'العربية' : 'Türkçe' ?></a></body></html>
