<?php
/* إبلاغ محركات البحث بالإعلانات الجديدة فور نشرها (IndexNow: بينغ وياندكس وغيرهما يتشاركون البلاغ).
   جوجل لا يقبل البلاغ المباشر لهذه الصفحات، فيقرأ خريطة الموقع: app-seo.php?map=1 */
function seo_base(): string { $b = function_exists('site_base_url') ? (string)site_base_url() : ''; return rtrim($b !== '' ? $b : 'https://kazzaz.site', '/'); }
/** المفتاح، وملفه في جذر الموقع كما يطلب البروتوكول */
function seo_key(): string {
    $k = (string)setting('seo_key', ''); if (!preg_match('/^[a-f0-9]{32}$/', $k)) { $k = bin2hex(random_bytes(16)); set_setting('seo_key', $k); }
    $f = __DIR__ . '/' . $k . '.txt'; if (!is_file($f)) @file_put_contents($f, $k); return $k;
}
function seo_send(array $urls): int {
    if (!$urls || !function_exists('curl_init')) return 0;
    $k = seo_key(); $b = seo_base(); $loc = is_file(__DIR__ . '/' . $k . '.txt') ? "$b/$k.txt" : "$b/app-seo.php?key=1";
    $c = curl_init((string)($GLOBALS['CFG']['indexnow'] ?? 'https://api.indexnow.org/indexnow'));
    curl_setopt_array($c, [CURLOPT_POST => true, CURLOPT_RETURNTRANSFER => true, CURLOPT_CONNECTTIMEOUT => 5, CURLOPT_TIMEOUT => 12, CURLOPT_HTTPHEADER => ['Content-Type: application/json; charset=utf-8'],
        CURLOPT_POSTFIELDS => json_encode(['host' => (string)parse_url($b, PHP_URL_HOST), 'key' => $k, 'keyLocation' => $loc, 'urlList' => array_values($urls)], JSON_UNESCAPED_SLASHES)]);
    curl_exec($c); $s = (int)curl_getinfo($c, CURLINFO_RESPONSE_CODE); curl_close($c); return $s;
}
/** يرسل ما نُشر بعد آخر مرة. $all: الموقع كله من جديد */
function seo_run(bool $all = false): void {
    $last = $all ? 0 : (int)setting('seo_last', '0'); $b = seo_base();
    $ids = array_map('intval', q("SELECT id FROM ads WHERE status = 'active' AND id > ? ORDER BY id LIMIT 5000", [$last])->fetchAll(PDO::FETCH_COLUMN)); if (!$ids && !$all) return;
    $u = array_map(fn($i) => "$b/index.php?p=ad&id=$i", $ids);
    if ($last === 0) { foreach (['', 'index.php?p=cats', 'index.php?p=search', 'index.php?p=turkey', 'index.php?p=syria', 'index.php?p=germany'] as $x) $u[] = "$b/$x"; try { foreach (q('SELECT id FROM categories ORDER BY id LIMIT 3000')->fetchAll(PDO::FETCH_COLUMN) as $i) $u[] = "$b/index.php?p=cats&id=" . (int)$i; } catch (Throwable $e) {} }
    else $u[] = "$b/index.php?p=search";
    $s = seo_send($u); set_setting('seo_code', (string)$s); set_setting('seo_at', (string)time());
    if ($s === 200 || $s === 202) { if ($ids) set_setting('seo_last', (string)max($ids)); set_setting('seo_n', (string)((int)setting('seo_n', '0') + count($u))); }
}
/** يُستدعى مع زيارات الموقع: مرة كل عشر دقائق على الأكثر، وبعد أن يستلم الزائر صفحته */
function seo_tick(): void {
    try { $now = time(); if ((int)setting('seo_try', '0') > $now - ((int)setting('seo_code', '200') >= 300 || (int)setting('seo_code', '200') === 0 ? 3600 : 600)) return; set_setting('seo_try', (string)$now);
        register_shutdown_function(function () { ignore_user_abort(true); if (function_exists('fastcgi_finish_request')) fastcgi_finish_request(); elseif (function_exists('litespeed_finish_request')) litespeed_finish_request(); else return; try { seo_run(); } catch (Throwable $e) { error_log('app-seo: ' . $e->getMessage()); } });
    } catch (Throwable $e) {}
}
