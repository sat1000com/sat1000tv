<?php
/* =========================================================
   محركات البحث
   GET app-seo.php?map=1    خريطة الإعلانات مع صورها (لجوجل)
   GET app-seo.php?feed=1   آخر 100 إعلان RSS
   GET app-seo.php?key=1    مفتاح IndexNow (ليس سراً، المحركات تقرؤه)
   GET app-seo.php          الحالة، للمدير   POST do=new|all  أرسل الآن، للمدير
   ========================================================= */
require __DIR__ . '/app/bootstrap.php'; require __DIR__ . '/app-seo-lib.php'; security_headers();
if (!is_installed()) { http_response_code(503); exit; }
$x = fn($s): string => htmlspecialchars((string)preg_replace('/[\x00-\x08\x0B\x0C\x0E-\x1F]/u', '', (string)$s), ENT_XML1 | ENT_QUOTES, 'UTF-8'); $b = seo_base();
$time = fn($v): int => is_numeric($v) ? (int)$v : (int)strtotime((string)$v); $abs = fn(string $u): string => preg_match('~^https?://~', $u) ? $u : $b . '/' . ltrim($u, '/');
try {
    if (isset($_GET['key'])) { header('Content-Type: text/plain; charset=utf-8'); exit(seo_key()); }
    if (isset($_GET['map'])) { header('Content-Type: application/xml; charset=utf-8'); header('Cache-Control: public, max-age=900');
        $img = []; foreach (q("SELECT i.ad_id, i.file FROM ad_images i JOIN ads a ON a.id = i.ad_id WHERE a.status = 'active' ORDER BY i.sort, i.id LIMIT 60000")->fetchAll(PDO::FETCH_ASSOC) as $r) if (count($img[(int)$r['ad_id']] ?? []) < 5) $img[(int)$r['ad_id']][] = (string)$r['file'];
        echo '<?xml version="1.0" encoding="UTF-8"?>', "\n", '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:image="http://www.google.com/schemas/sitemap-image/1.1">', "\n";
        foreach (q("SELECT id, created_at FROM ads WHERE status = 'active' ORDER BY id DESC LIMIT 20000") as $a) { $t = $time($a['created_at']); echo '<url><loc>', $x("$b/index.php?p=ad&id=" . (int)$a['id']), '</loc>', $t > 0 ? '<lastmod>' . gmdate('Y-m-d\TH:i:s\Z', $t) . '</lastmod>' : ''; foreach ($img[(int)$a['id']] ?? [] as $f) echo '<image:image><image:loc>', $x($abs((string)img_url($f))), '</image:loc></image:image>'; echo "</url>\n"; }
        exit('</urlset>'); }
    if (isset($_GET['feed'])) { header('Content-Type: application/rss+xml; charset=utf-8'); header('Cache-Control: public, max-age=600');
        echo '<?xml version="1.0" encoding="UTF-8"?>', "\n<rss version=\"2.0\"><channel><title>بلدنا: أحدث الإعلانات</title><link>", $x($b . '/'), "</link><description>أحدث إعلانات البيع والشراء والخدمات في بلدنا</description><language>ar</language>\n";
        foreach (q("SELECT * FROM ads WHERE status = 'active' ORDER BY id DESC LIMIT 100") as $a) { $u = $x("$b/index.php?p=ad&id=" . (int)$a['id']); $d = trim(mb_substr(preg_replace('/\s+/u', ' ', preg_replace('/[+\d][\d\s()-]{7,}\d/u', '', strip_tags((string)($a['description'] ?? $a['body'] ?? '')))), 0, 240)); echo '<item><title>', $x($a['title']), "</title><link>$u</link><guid>$u</guid><pubDate>", gmdate('D, d M Y H:i:s', $time($a['created_at'])), ' GMT</pubDate><description>', $x($d), "</description></item>\n"; }
        exit('</channel></rss>'); }
    header('Content-Type: application/json; charset=utf-8'); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow');
    $out = function (array $o, int $c = 200): never { http_response_code($c); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES); exit; };
    if (!empty($_COOKIE)) start_session(); if (empty($_SESSION) || !is_admin() || !empty($_SESSION['imp'])) $out(['err' => 'للمدير العام فقط'], 403);
    if ($_SERVER['REQUEST_METHOD'] === 'POST') { csrf_check(); $all = ($_POST['do'] ?? '') === 'all'; if ($all && (int)setting('seo_all', '0') > time() - 21600) $out(['err' => 'أُرسل الموقع كله قبل قليل. أعد المحاولة بعد 6 ساعات، فالإلحاح يضر ترتيب الموقع'], 429);
        seo_run($all); if ($all && in_array((int)setting('seo_code', '0'), [200, 202], true)) set_setting('seo_all', (string)time()); }
    $last = (int)setting('seo_last', '0');
    $out(['ok' => true, 'n' => (int)setting('seo_n', '0'), 'at' => (int)setting('seo_at', '0') ? time() - (int)setting('seo_at', '0') : -1, 'code' => (int)setting('seo_code', '0'), 'wait' => (int)val("SELECT COUNT(*) FROM ads WHERE status = 'active' AND id > ?", [$last]), 'ads' => (int)val("SELECT COUNT(*) FROM ads WHERE status = 'active'"), 'map' => "$b/app-seo.php?map=1", 'feed' => "$b/app-seo.php?feed=1", 'csrf' => csrf_token()]);
} catch (Throwable $e) { error_log('app-seo: ' . $e->getMessage()); http_response_code(500); exit('{"err":"تعذّر التنفيذ الآن"}'); }
