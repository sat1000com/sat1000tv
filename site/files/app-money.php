<?php
/* =========================================================
   عملات الأسعار في بلدنا: عملة كل دولة في الموقع، والدولار
   GET  app-money.php?ids=1,2&v=2   سعر الصرف، وعملة بلد الزائر، والعملة التي اختارها البائع
   POST do=save ad cur amount base title   صاحب الإعلان أو المدير
   POST do=rate cur val                    سعر صرف عملة واحدة: المدير فقط، وفارغ = تلقائي
   POST do=rates syp try                   كما كانت ترسله نسخ التطبيق القديمة
   الموقع يحفظ السعر بعملته المعتادة، وهنا نحفظ ما كتبه البائع بعملته.
   سعر السوري والتركي يكتبهما المدير، والباقي يتحدّث وحده مرة في اليوم (currency-api برخصة CC0).
   إن تغيّر السعر في الموقع بعد ذلك يُهمل المحفوظ هنا، فلا يظهر سعر قديم.
   ========================================================= */
const CUR_RATES = ['SYP' => 142, 'TRY' => 51.6, 'USD' => 1, 'EUR' => 0.9486, 'JOD' => 0.709, 'SAR' => 3.75, 'AED' => 3.6725, 'KWD' => 0.3116, 'QAR' => 3.64, 'EGP' => 53.31, 'MAD' => 10.3, 'DZD' => 140.47, 'TND' => 3.137, 'LBP' => 88565, 'IQD' => 1516, 'LYD' => 6.566];
const CUR_LAND = ['TR' => 'TRY', 'SY' => 'SYP', 'JO' => 'JOD', 'SA' => 'SAR', 'AE' => 'AED', 'KW' => 'KWD', 'QA' => 'QAR', 'EG' => 'EGP', 'MA' => 'MAD', 'DZ' => 'DZD', 'TN' => 'TND', 'LB' => 'LBP', 'IQ' => 'IQD', 'LY' => 'LYD'];
const CUR_EURO = ['DE', 'AT', 'BE', 'BG', 'HR', 'CY', 'EE', 'FI', 'FR', 'GR', 'IE', 'IT', 'LV', 'LT', 'LU', 'MT', 'NL', 'PT', 'SK', 'SI', 'ES'];
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow'); header('Content-Type: application/json; charset=utf-8');
if (!is_installed()) { http_response_code(503); exit('{}'); }
$out = function (array $o, int $c = 200): never { http_response_code($c); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
$int = fn($v): int => is_string($v) && preg_match('/^\d{1,15}$/', $v) ? (int)$v : 0;
$rates = function (): array {
    $w = json_decode((string)setting('bl_rates', ''), true); $r = CUR_RATES; if (is_array($w)) foreach ($r as $k => $v) if (isset($w[$k]) && is_numeric($w[$k]) && $w[$k] > 0) $r[$k] = (float)$w[$k];
    $at = (int)setting('rate_at', '0'); $r['SYP'] = (float)setting('rate_syp', '142'); if ($at) $r['TRY'] = (float)setting('rate_try', '51.6');
    // ما كتبه المدير لعملة يغلب سعر اليوم، و0 تعني: تلقائي
    foreach (bl_own() as $k => $v) if (isset(CUR_RATES[$k])) { if ($v > 0) $r[$k] = (float)$v; elseif ($k === 'TRY') $r[$k] = is_array($w) && !empty($w['TRY']) ? (float)$w['TRY'] : CUR_RATES['TRY']; }
    $r['USD'] = 1; return $r + ['at' => $at];
};
/* مرة في اليوم، وبعد أن يصل الرد إلى الزائر. الرقم البعيد عن المعقول يُهمل */
$daily = function () use (&$rates): void {
    if ((int)setting('bl_rates_try', '0') > time() - 86400) return; set_setting('bl_rates_try', (string)time());
    foreach (['https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/usd.min.json', 'https://latest.currency-api.pages.dev/v1/currencies/usd.min.json'] as $url) {
        $b = ''; if (function_exists('curl_init')) { $c = curl_init($url); curl_setopt_array($c, [CURLOPT_RETURNTRANSFER => true, CURLOPT_TIMEOUT => 6, CURLOPT_CONNECTTIMEOUT => 3, CURLOPT_FOLLOWLOCATION => false]); $b = (string)curl_exec($c); if ((int)curl_getinfo($c, CURLINFO_RESPONSE_CODE) !== 200) $b = ''; }
        elseif (ini_get('allow_url_fopen')) $b = (string)@file_get_contents($url, false, stream_context_create(['http' => ['timeout' => 6]]));
        $new = bl_rates_read($b); if ($new) { set_setting('bl_rates', json_encode($new)); return; }
    }
    set_setting('bl_rates_try', (string)(time() - 79200)); // تعذّر: محاولة أخرى بعد ساعتين
};
function bl_own(): array { $o = json_decode((string)setting('bl_rates_own', ''), true); return is_array($o) ? array_map('floatval', $o) : []; }
/* العملات التي حدّد المدير سعرها بنفسه */
$manual = function (): array { $o = bl_own(); $l = ['SYP']; if ((int)setting('rate_at', '0') && !isset($o['TRY'])) $l[] = 'TRY'; foreach ($o as $k => $v) if ($v > 0 && !in_array($k, $l, true)) $l[] = $k; return $l; };
function bl_rates_read(string $b): array { $j = json_decode($b, true); $u = is_array($j) ? ($j['usd'] ?? null) : null; if (!is_array($u)) return []; $o = [];
    foreach (CUR_RATES as $k => $v) { $x = $u[strtolower($k)] ?? null; if ($k !== 'SYP' && $k !== 'USD' && is_numeric($x) && $x > $v / 3 && $x < $v * 3) $o[$k] = round((float)$x, 6); } return count($o) > 9 ? $o : []; }
$mine = function (): array { require_once __DIR__ . '/app-geo-lib.php'; $cc = bl_geo((string)client_ip());
    return [$cc, CUR_LAND[$cc] ?? (in_array($cc, CUR_EURO, true) ? 'EUR' : 'USD')]; };
try {
    $my = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    db()->exec('CREATE TABLE IF NOT EXISTS ad_money (ad_id INT NOT NULL PRIMARY KEY, cur CHAR(3) NOT NULL, amount BIGINT NOT NULL, base BIGINT NOT NULL, at INT NOT NULL)' . ($my ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : ''));
    if ($_SERVER['REQUEST_METHOD'] === 'POST') {
        start_session(); $u = user(); if (!$u) $out(['err' => 'سجّل الدخول أولاً'], 401); csrf_check(); $boss = is_admin();
        if (!empty($_SESSION['imp'])) $out(['err' => 'أنت تتصفح بحساب عضو آخر'], 403);
        if (($_POST['do'] ?? '') === 'rates') {
            if (!$boss) $out(['err' => 'للمدير العام فقط'], 403);
            $new = []; foreach (['syp', 'try'] as $k) { $v = is_string($_POST[$k] ?? null) ? $_POST[$k] : ''; if (!preg_match('/^\d{1,7}(\.\d{1,4})?$/', $v) || (float)$v <= 0) $out(['err' => 'اكتب سعر الصرف رقماً صحيحاً'], 422); $new[$k] = $v; }
            foreach ($new as $k => $v) set_setting('rate_' . $k, $v); $o = bl_own(); unset($o['SYP'], $o['TRY']); set_setting('bl_rates_own', json_encode($o ?: new stdClass)); set_setting('rate_at', (string)time()); $out(['ok' => true, 'rates' => $rates()]);
        }
        // سعر عملة واحدة من القائمة. فارغ = يعود تلقائياً
        if (($_POST['do'] ?? '') === 'rate') {
            if (!$boss) $out(['err' => 'للمدير العام فقط'], 403);
            $k = is_string($_POST['cur'] ?? null) ? $_POST['cur'] : ''; $v = is_string($_POST['val'] ?? null) ? trim($_POST['val']) : ''; if (!isset(CUR_RATES[$k]) || $k === 'USD') $out(['err' => 'بيانات ناقصة'], 422);
            if ($v === '' && $k === 'SYP') $out(['err' => 'الليرة السورية بلا سعر تلقائي. اكتب سعرها بنفسك'], 422);
            if ($v !== '' && (!preg_match('/^\d{1,7}(\.\d{1,6})?$/', $v) || (float)$v <= 0)) $out(['err' => 'اكتب سعر الصرف رقماً صحيحاً'], 422);
            if ($v !== '' && ((float)$v > CUR_RATES[$k] * 50 || (float)$v < CUR_RATES[$k] / 50)) $out(['err' => 'الرقم بعيد جداً عن السعر المعروف. تأكد منه'], 422);
            $o = bl_own(); if (!(int)setting('rate_at', '0') && !isset($o['TRY'])) $o['TRY'] = 0; $o[$k] = $v === '' ? 0 : (float)$v; set_setting('bl_rates_own', json_encode($o)); if ($k === 'SYP') set_setting('rate_syp', $v); set_setting('rate_at', (string)time());
            $out(['ok' => true, 'rates' => $rates(), 'own' => $manual()]);
        }
        $cur = is_string($_POST['cur'] ?? null) ? $_POST['cur'] : ''; $amount = $int($_POST['amount'] ?? ''); $base = $int($_POST['base'] ?? ''); $ad = $int($_POST['ad'] ?? '');
        if (!isset(CUR_RATES[$cur]) || $amount < 1) $out(['err' => 'بيانات ناقصة'], 422);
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
    // نسخ التطبيق القديمة تعرف ثلاث عملات فقط: نعطيها المبلغ بالدولار بدل أن تكتب عملة خاطئة
    $r = $rates(); if (($_GET['v'] ?? '') !== '2') foreach ($o as $k => $x) if (!in_array($x[0], ['SYP', 'TRY', 'USD'], true)) $o[$k] = ['USD', max(1, (int)round($x[1] / ($r[$x[0]] ?? 1)))];
    // رمز الحماية لنموذج الموقع، لمن له جلسة عضو فقط
    $tok = ''; if (isset($_GET['form']) && !empty($_COOKIE)) { start_session(); if (user() && preg_match('/value="([^"]+)"/', csrf_field(), $k)) $tok = html_entity_decode($k[1]); }
    [$cc, $my1] = $mine(); http_response_code(200); echo json_encode(['ok' => true, 'rates' => $r, 'ads' => (object)$o, 'cc' => $cc, 'mine' => $my1, 'own' => $manual()] + ($tok !== '' ? ['tok' => $tok] : []), JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);
    ignore_user_abort(true); if (session_status() === PHP_SESSION_ACTIVE) session_write_close(); if (function_exists('fastcgi_finish_request')) fastcgi_finish_request(); elseif (function_exists('litespeed_finish_request')) litespeed_finish_request();
    try { $daily(); } catch (Throwable $e) { error_log('app-money rates: ' . $e->getMessage()); } exit;
} catch (Throwable $e) { error_log('app-money: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
