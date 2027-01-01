<?php
/* =========================================================
   الإعلانات الأكثر مشاهدة ومن شاهدها، للمدير العام فقط (JSON)
   GET app-seen.php?top=0    الكل، بعدد مشاهدات الموقع
   GET app-seen.php?top=1    اليوم،  ?top=7 آخر 7 أيام، بعدد من شاهدوا
   GET app-seen.php?ad=5     من شاهد إعلاناً واحداً
   ========================================================= */
require __DIR__ . '/app/bootstrap.php'; require __DIR__ . '/app-seen-lib.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow'); header('Content-Type: application/json; charset=utf-8');
if (!is_installed()) { http_response_code(503); exit('{}'); }
$out = function (array $o, int $c = 200): never { http_response_code($c); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
if (!empty($_COOKIE)) start_session();
if (empty($_SESSION) || !is_admin()) $out(['err' => 'للمدير العام فقط'], 403);
try {
    seen_db(); $now = time(); $n = fn(string $k): int => is_string($_GET[$k] ?? null) && preg_match('/^\d{1,9}$/', $_GET[$k]) ? (int)$_GET[$k] : 0;
    $card = function (array $a): array { $f = ''; try { $f = (string)val('SELECT file FROM ad_images WHERE ad_id = ? ORDER BY sort, id LIMIT 1', [(int)$a['id']]); } catch (Throwable $e) {}
        $c = one('SELECT COUNT(*) AS p, SUM(CASE WHEN uid > 0 THEN 1 ELSE 0 END) AS m FROM ad_seen WHERE ad_id = ?', [(int)$a['id']]);
        return ['id' => (int)$a['id'], 't' => (string)$a['title'], 'v' => (int)$a['views'], 'd' => is_numeric($a['created_at']) ? (int)$a['created_at'] : (int)strtotime((string)$a['created_at']), 'i' => $f !== '' ? (string)img_url($f) : null, 'p' => (int)($c['p'] ?? 0), 'm' => (int)($c['m'] ?? 0)]; };
    if (isset($_GET['ad'])) {
        $a = one('SELECT id, title, views, created_at FROM ads WHERE id = ?', [$n('ad')]); if (!$a) $out(['err' => 'الإعلان غير موجود'], 404);
        $l = array_map(fn($r) => ['u' => (int)$r['uid'], 'n' => (string)($r['name'] ?? ''), 's' => (string)$r['src'], 'm' => (string)$r['dev'], 'c' => (int)$r['n'], 'at' => max(0, $now - (int)$r['last_at'])],
            q('SELECT s.*, u.name FROM ad_seen s LEFT JOIN users u ON u.id = s.uid WHERE s.ad_id = ? ORDER BY CASE WHEN s.uid > 0 THEN 0 ELSE 1 END, s.last_at DESC LIMIT 200', [(int)$a['id']])->fetchAll(PDO::FETCH_ASSOC));
        $out(['ok' => true, 'ad' => $card($a), 'list' => $l]);
    }
    $d = $n('top'); $rows = $d > 0
        ? q("SELECT a.id, a.title, a.views, a.created_at, COUNT(*) AS k FROM ad_seen s JOIN ads a ON a.id = s.ad_id WHERE s.last_at > ? AND a.status IN ('active','sold') GROUP BY a.id, a.title, a.views, a.created_at ORDER BY k DESC, a.views DESC LIMIT 30", [$now - min($d, 90) * 86400])->fetchAll(PDO::FETCH_ASSOC)
        : q("SELECT id, title, views, created_at FROM ads WHERE status IN ('active','sold') ORDER BY views DESC, id DESC LIMIT 30")->fetchAll(PDO::FETCH_ASSOC);
    $out(['ok' => true, 'since' => (int)val('SELECT MIN(first_at) FROM ad_seen'), 'items' => array_map(fn($a) => $card($a) + ['k' => (int)($a['k'] ?? 0)], $rows)]);
} catch (Throwable $e) { error_log('app-seen: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
