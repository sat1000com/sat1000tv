<?php
/* =========================================================
   عملات الأسعار في بلدنا: ليرة سورية جديدة، ليرة تركية، دولار
   GET  app-money.php?ids=1,2   سعر الصرف والعملة التي اختارها البائع
   POST do=save ad cur amount base title   صاحب الإعلان أو المدير
   POST do=rates syp try                   سعر الصرف: المدير فقط
   الموقع يحفظ السعر بعملته المعتادة، وهنا نحفظ ما كتبه البائع بعملته.
   إن تغيّر السعر في الموقع بعد ذلك يُهمل المحفوظ هنا، فلا يظهر سعر قديم.
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow'); header('Content-Type: application/json; charset=utf-8');
if (!is_installed()) { http_response_code(503); exit('{}'); }
$out = function (array $o, int $c = 200): never { http_response_code($c); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
$int = fn($v): int => is_string($v) && preg_match('/^\d{1,15}$/', $v) ? (int)$v : 0;
$rates = fn(): array => ['SYP' => (float)setting('rate_syp', '142'), 'TRY' => (float)setting('rate_try', '51.6'), 'at' => (int)setting('rate_at', '0')];
try {
    $my = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    db()->exec('CREATE TABLE IF NOT EXISTS ad_money (ad_id INT NOT NULL PRIMARY KEY, cur CHAR(3) NOT NULL, amount BIGINT NOT NULL, base BIGINT NOT NULL, at INT NOT NULL)' . ($my ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : ''));
    if ($_SERVER['REQUEST_METHOD'] === 'POST') {
        start_session(); $u = user(); if (!$u) $out(['err' => 'سجّل الدخول أولاً'], 401); csrf_check(); $boss = is_admin();
        if (!empty($_SESSION['imp'])) $out(['err' => 'أنت تتصفح بحساب عضو آخر'], 403);
        if (($_POST['do'] ?? '') === 'rates') {
            if (!$boss) $out(['err' => 'للمدير العام فقط'], 403);
            $new = []; foreach (['syp', 'try'] as $k) { $v = is_string($_POST[$k] ?? null) ? $_POST[$k] : ''; if (!preg_match('/^\d{1,7}(\.\d{1,4})?$/', $v) || (float)$v <= 0) $out(['err' => 'اكتب سعر الصرف رقماً صحيحاً'], 422); $new[$k] = $v; }
            foreach ($new as $k => $v) set_setting('rate_' . $k, $v); set_setting('rate_at', (string)time()); $out(['ok' => true, 'rates' => $rates()]);
        }
        $cur = is_string($_POST['cur'] ?? null) ? $_POST['cur'] : ''; $amount = $int($_POST['amount'] ?? ''); $base = $int($_POST['base'] ?? ''); $ad = $int($_POST['ad'] ?? '');
        if (!in_array($cur, ['SYP', 'TRY', 'USD'], true) || $amount < 1) $out(['err' => 'بيانات ناقصة'], 422);
        // الإعلان الجديد لا يعرف التطبيق رقمه: نأخذ أحدث إعلان للعضو نفسه بالعنوان نفسه
        if (!$ad) { $a = one('SELECT id, user_id, title, price FROM ads WHERE user_id = ? ORDER BY id DESC LIMIT 1', [(int)$u['id']]); $sp = fn($s) => preg_replace('/\s+/u', '', (string)$s); if ($a && $sp($a['title']) !== $sp($_POST['title'] ?? '')) $a = null; }
        else $a = one('SELECT id, user_id, title, price FROM ads WHERE id = ?', [$ad]);
        if (!$a) $out(['err' => 'لم أجد الإعلان'], 404);
        if ((int)$a['user_id'] !== (int)$u['id'] && !$boss) $out(['err' => 'ليس إعلانك'], 403);
        if ((int)round((float)$a['price']) !== $base) $out(['err' => 'السعر لم يُحفظ في الموقع'], 409);
        q('DELETE FROM ad_money WHERE ad_id = ?', [(int)$a['id']]); q('INSERT INTO ad_money (ad_id, cur, amount, base, at) VALUES (?, ?, ?, ?, ?)', [(int)$a['id'], $cur, $amount, $base, time()]);
        $out(['ok' => true, 'id' => (int)$a['id']]);
    }
    $ids = array_slice(array_values(array_unique(array_filter(array_map('intval', explode(',', is_string($_GET['ids'] ?? null) ? $_GET['ids'] : ''))))), 0, 80); $o = [];
    if ($ids) foreach (q('SELECT m.*, a.price FROM ad_money m JOIN ads a ON a.id = m.ad_id WHERE m.ad_id IN (' . implode(',', $ids) . ')')->fetchAll(PDO::FETCH_ASSOC) as $r)
        if ((int)round((float)$r['price']) === (int)$r['base']) $o[(string)$r['ad_id']] = [(string)$r['cur'], (int)$r['amount']];
    // رمز الحماية لنموذج الموقع، لمن له جلسة عضو فقط
    $tok = ''; if (isset($_GET['form']) && !empty($_COOKIE)) { start_session(); if (user() && preg_match('/value="([^"]+)"/', csrf_field(), $k)) $tok = html_entity_decode($k[1]); }
    $out(['ok' => true, 'rates' => $rates(), 'ads' => (object)$o] + ($tok !== '' ? ['tok' => $tok] : []));
} catch (Throwable $e) { error_log('app-money: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
