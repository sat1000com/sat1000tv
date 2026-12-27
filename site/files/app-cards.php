<?php
/* بيانات بطاقات الإعلانات لتطبيق بلدنا: المشاهدات وتقييم البائع والتوثيق — قراءة فقط، ولا يزيد عدد المشاهدات
   app-cards.php?ids=1,2,3 */
require __DIR__ . '/app/bootstrap.php';
header('Content-Type: application/json; charset=utf-8'); header('Cache-Control: private, max-age=120'); header('X-Robots-Tag: noindex');
if (!is_installed()) { http_response_code(503); exit('{}'); }
$ids = array_slice(array_values(array_unique(array_filter(array_map('intval', explode(',', is_string($_GET['ids'] ?? null) ? $_GET['ids'] : ''))))), 0, 60);
$out = [];
if ($ids) {
    $in = implode(',', $ids);
    try {
        $rows = q("SELECT a.id, a.views, a.user_id, u.verified FROM ads a JOIN users u ON u.id = a.user_id WHERE a.id IN ($in) AND a.status IN ('active','sold')")->fetchAll(PDO::FETCH_ASSOC);
        $rate = []; $u = implode(',', array_unique(array_map(fn($r) => (int)$r['user_id'], $rows)));
        if ($u !== '') foreach (q("SELECT seller_id, AVG(stars) a, COUNT(*) n FROM ratings WHERE seller_id IN ($u) GROUP BY seller_id")->fetchAll(PDO::FETCH_ASSOC) as $r) $rate[(int)$r['seller_id']] = [round((float)$r['a'], 1), (int)$r['n']];
        foreach ($rows as $r) { [$a, $n] = $rate[(int)$r['user_id']] ?? [0, 0]; $out[(string)(int)$r['id']] = ['v' => (int)$r['views'], 'a' => $a, 'n' => $n, 'ok' => !empty($r['verified'])]; }
    } catch (Throwable $e) { http_response_code(500); }
}
echo json_encode((object)$out);
