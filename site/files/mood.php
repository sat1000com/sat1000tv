<?php
/* =========================================================
   مزاج بلدنا في المتصفح: kazzaz.site/mood.php
   نأخذ رأس الموقع وقائمته من صفحة ثابتة كما هي، ونضع المنتدى مكان محتواها. البيانات كلها من app-mood.php
   إن تعذّر ذلك ننتقل إلى الصفحة نفسها داخل الموقع ويضع app-skin.js المنتدى فيها
   ========================================================= */
ini_set('display_errors', '0');
ob_start(function (string $b): string {
    $n = 0; $h = preg_replace('~(<main\b[^>]*>).*</main>~s', '$1<div id="mz" translate="no"></div><noscript>JavaScript</noscript></main>', $b, 1, $n);
    if (!$n || $h === null) { if (!headers_sent()) { http_response_code(200); header_remove('Location'); } return '<!doctype html><meta charset="utf-8"><meta name="robots" content="noindex"><meta http-equiv="refresh" content="0;url=index.php?p=page&amp;slug=about&amp;mood=1"><a href="index.php?p=page&amp;slug=about&amp;mood=1">مزاج بلدنا</a>'; }
    if (!headers_sent()) { http_response_code(200); header_remove('Permissions-Policy'); header('Permissions-Policy: microphone=(self)');
        // معاينة الصورة والتسجيل قبل الرفع تحتاج blob
        foreach (headers_list() as $x) if (stripos($x, 'Content-Security-Policy:') === 0) { $p = trim(substr($x, 24)); foreach (['img-src', 'media-src'] as $d) { if (preg_match("~\\b$d\\s+([^;]*)~", $p, $m)) $p = str_replace($m[0], str_contains($m[0], "'none'") ? "$d 'self' blob:" : rtrim($m[0]) . ' blob:', $p); elseif (preg_match('~\bdefault-src\s+([^;]*)~', $p, $m)) $p .= "; $d " . str_replace("'none'", "'self'", trim($m[1])) . ' data: blob:'; } header('Content-Security-Policy: ' . $p); } }
    $h = preg_replace('~<title>.*?</title>~s', '<title>مزاج بلدنا — شارك أفكارك ويومك</title>', $h, 1) ?? $h;
    $h = preg_replace('~<link[^>]+rel="(?:canonical|alternate)"[^>]*>~i', '', $h) ?? $h; $h = preg_replace('~<script[^>]+application/ld\+json[^>]*>.*?</script>~is', '', $h) ?? $h;
    return preg_replace('~</head>~i', '<link rel="stylesheet" href="assets/app-mood.css?v=1"><script src="assets/app-mood.js?v=1" defer></script></head>', $h, 1) ?? $h;
});
$_GET = ['p' => 'page', 'slug' => 'about']; $_REQUEST = $_GET; $_SERVER['QUERY_STRING'] = 'p=page&slug=about';
foreach (['SCRIPT_NAME', 'PHP_SELF', 'SCRIPT_FILENAME'] as $k) if (isset($_SERVER[$k])) $_SERVER[$k] = preg_replace('~mood\.php$~', 'index.php', $_SERVER[$k]);
$_SERVER['REQUEST_URI'] = preg_replace('~mood\.php.*$~s', 'index.php?p=page&slug=about', (string)($_SERVER['REQUEST_URI'] ?? '/mood.php'));
require __DIR__ . '/index.php';
