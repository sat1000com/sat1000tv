<?php
/* بيانات بطاقات الإعلانات لتطبيق بلدنا: المشاهدات وتقييم البائع والتوثيق — قراءة فقط، ولا يزيد عدد المشاهدات
   app-cards.php?ids=1,2,3   |   app-cards.php?seller=5  ما علّمه البائع «تم البيع» */
require __DIR__ . '/app/bootstrap.php';
header('Content-Type: application/json; charset=utf-8'); header('Cache-Control: private, max-age=120'); header('X-Robots-Tag: noindex');
if (!is_installed()) { http_response_code(503); exit('{}'); }
if (isset($_GET['seller'])) {
    $sid = is_string($_GET['seller']) ? (int)$_GET['seller'] : 0; $o = ['sold' => 0, 'items' => []];
    try {
        if ($sid > 0 && val("SELECT COUNT(*) FROM users WHERE id = ? AND status = 'active'", [$sid])) {
            $o['sold'] = (int)val("SELECT COUNT(*) FROM ads WHERE user_id = ? AND status = 'sold'", [$sid]);
            foreach (q("SELECT * FROM ads WHERE user_id = ? AND status = 'sold' ORDER BY updated_at DESC, id DESC LIMIT 40", [$sid])->fetchAll(PDO::FETCH_ASSOC) as $a) {
                $f = val('SELECT file FROM ad_images WHERE ad_id = ? ORDER BY sort, id LIMIT 1', [(int)$a['id']]);
                $o['items'][] = ['id' => (int)$a['id'], 't' => (string)$a['title'], 'p' => trim(html_entity_decode(strip_tags((string)money($a['price'] ?? null, $a['country'] ?? null)), ENT_QUOTES, 'UTF-8')),
                    'c' => (string)($a['city'] ?? ''), 'cc' => (string)($a['country'] ?? ''), 'i' => $f ? (string)img_url($f) : null];
            }
        }
    } catch (Throwable $e) { http_response_code(500); exit('{}'); }
    exit(json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE));
}
/* app-cards.php?hot=1&cc=SY  الأقسام الفرعية مرتبة: ما فيه أحدث إعلان أولاً */
if (isset($_GET['hot'])) {
    $cc = is_string($_GET['cc'] ?? null) ? strtolower(substr($_GET['cc'], 0, 2)) : ''; $o = ['list' => [], 'order' => []];
    try {
        $cat = []; foreach (q('SELECT id, parent_id, name_ar, name_tr FROM categories')->fetchAll(PDO::FETCH_ASSOC) as $r) $cat[(int)$r['id']] = $r;
        foreach (q("SELECT id, category_id, country, created_at FROM ads WHERE status = 'active' ORDER BY id DESC LIMIT 400")->fetchAll(PDO::FETCH_ASSOC) as $a) {
            if ($cc !== '' && strtolower((string)$a['country']) !== $cc) continue;
            $c = (int)$a['category_id']; if (!isset($cat[$c])) continue;
            $t = is_numeric($a['created_at']) ? (int)$a['created_at'] : (int)strtotime((string)$a['created_at']); $new = $t > time() - 172800 ? 1 : 0;
            for ($x = $c, $i = 0; isset($cat[$x]) && $i < 6; $x = (int)$cat[$x]['parent_id'], $i++) { $o['order'][$x] ??= [(int)$a['id'], 0]; $o['order'][$x][1] += $new; }
            if (count($o['list']) < 12 && !isset($seen[$c])) { $seen[$c] = 1; $up = $cat[(int)$cat[$c]['parent_id']] ?? null; $o['list'][] = ['id' => $c, 'ar' => (string)$cat[$c]['name_ar'], 'tr' => (string)$cat[$c]['name_tr'], 'uar' => (string)($up['name_ar'] ?? ''), 'utr' => (string)($up['name_tr'] ?? '')]; }
        }
    } catch (Throwable $e) { http_response_code(500); exit('{}'); }
    $o['order'] = (object)$o['order']; exit(json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE));
}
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
