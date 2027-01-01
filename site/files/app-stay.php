<?php
/* =========================================================
   البقاء مسجّلاً: الاستضافة تمسح الجلسات الخاملة بعد دقائق، فيخرج العضو وحده.
   بعد الدخول يأخذ الجهاز مفتاحاً عشوائياً، وإن مُسحت الجلسة أعادها به دون سؤال.
   المفتاح لا يُحفظ هنا، بل بصمته فقط. يبطل بتسجيل الخروج، أو تغيير كلمة السر، أو إيقاف الحساب، أو 180 يوماً بلا استعمال.
   POST do=keep            العضو الداخل الآن يأخذ مفتاحاً (أو يجدّد مفتاحه)
   POST do=back key        إعادة الجلسة
   POST do=drop key        تسجيل الخروج من هذا الجهاز
   POST do=dropall         إبطال مفاتيح العضو في كل الأجهزة
   web=1                   للمتصفح: المفتاح في ملف ارتباط لا تقرؤه الصفحات
   GET  ?cfg=1             بعد كم إعلان يطلب التطبيق تسجيل الدخول
   POST do=gate n          يضبطه المدير، و0 يوقفه
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow'); header('Content-Type: application/json; charset=utf-8');
if (!is_installed()) { http_response_code(503); exit('{}'); }
const STAY_DAYS = 180;
$out = function (array $o, int $c = 200): never { http_response_code($c); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
$gate = fn(): int => max(0, min(50, (int)setting('bl_gate', '3')));
if ($_SERVER['REQUEST_METHOD'] !== 'POST') $out(['ok' => true, 'gate' => $gate()]);
$https = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') || ($_SERVER['HTTP_X_FORWARDED_PROTO'] ?? '') === 'https';
$web = !empty($_POST['web']); $do = is_string($_POST['do'] ?? null) ? $_POST['do'] : ''; $now = time();
// طلبات المتصفح من صفحات الموقع نفسه فقط
$from = (string)($_SERVER['HTTP_ORIGIN'] ?? ''); if ($from !== '' && parse_url($from, PHP_URL_HOST) !== preg_replace('/:\d+$/', '', (string)($_SERVER['HTTP_HOST'] ?? ''))) $out(['err' => 'طلب غير صالح'], 403);
$cookie = function (string $v) use ($now, $https): void { $e = $v === '' ? 1 : $now + STAY_DAYS * 86400;
    setcookie('bl_stay', $v, ['expires' => $e, 'path' => '/', 'secure' => $https, 'httponly' => true, 'samesite' => 'Lax']); setcookie('bl_in', $v === '' ? '' : '1', ['expires' => $e, 'path' => '/', 'secure' => $https, 'httponly' => false, 'samesite' => 'Lax']); };
$key = $web ? ($_COOKIE['bl_stay'] ?? '') : ($_POST['key'] ?? ''); if (!is_string($key) || !preg_match('/^[a-f0-9]{64}$/', $key)) $key = '';
$mark = fn(array $u): string => hash('sha256', $u['id'] . '|' . ($u['password'] ?? $u['password_hash'] ?? $u['pass'] ?? ''));
$tok = function (): string { return preg_match('/value="([^"]+)"/', csrf_field(), $m) ? html_entity_decode($m[1]) : ''; };
try {
    $my = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    db()->exec('CREATE TABLE IF NOT EXISTS app_stay (kh CHAR(64) NOT NULL PRIMARY KEY, user_id INT NOT NULL, mark CHAR(64) NOT NULL, web INT NOT NULL DEFAULT 0, at INT NOT NULL, last_at INT NOT NULL)' . ($my ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : ''));
    $h = $key === '' ? '' : hash('sha256', $key); start_session(); $u = user(); $imp = !empty($_SESSION['imp']);
    if ($do === 'back') {
        if ($u) $out(['ok' => true, 'csrf' => $tok()]);
        if ($h === '') { if ($web) $cookie(''); $out(['gone' => true]); }
        if (!rate_limit('app_stay', 40, 600)) $out(['err' => 'محاولات كثيرة، حاول بعد قليل'], 429);
        if (val('SELECT COUNT(*) FROM ip_bans WHERE ip = ?', [client_ip()])) $out(['err' => 'غير مسموح'], 403);
        $r = one('SELECT * FROM app_stay WHERE kh = ?', [$h]); $m = $r ? one('SELECT * FROM users WHERE id = ?', [(int)$r['user_id']]) : null;
        if (!$m || $m['status'] !== 'active' || (int)$r['last_at'] < $now - STAY_DAYS * 86400 || !hash_equals((string)$r['mark'], $mark($m))) { if ($r) q('DELETE FROM app_stay WHERE kh = ?', [$h]); if ($web) $cookie(''); $out(['gone' => true]); }
        login_user($m); q('UPDATE app_stay SET last_at = ? WHERE kh = ?', [$now, $h]); if ($web) $cookie($key); $out(['ok' => true, 'csrf' => $tok()]);
    }
    if ($do === 'drop') { if ($h !== '') q('DELETE FROM app_stay WHERE kh = ?', [$h]); if ($web) $cookie(''); $out(['ok' => true]); }
    if (!$u) $out(['err' => 'سجّل الدخول أولاً'], 401);
    csrf_check(); if ($imp) $out(['err' => 'أنت تتصفح بحساب عضو آخر'], 403);
    if ($do === 'gate') { if (!is_admin()) $out(['err' => 'للمدير العام فقط'], 403); $n = $_POST['n'] ?? ''; if (!is_string($n) || !preg_match('/^\d{1,2}$/', $n) || (int)$n > 50) $out(['err' => 'بيانات ناقصة'], 422); set_setting('bl_gate', $n); $out(['ok' => true, 'gate' => $gate()]); }
    if ($do === 'dropall') { q('DELETE FROM app_stay WHERE user_id = ?', [(int)$u['id']]); if ($web) $cookie(''); $out(['ok' => true]); }
    if ($do !== 'keep') $out(['err' => 'بيانات ناقصة'], 422);
    $me = one('SELECT * FROM users WHERE id = ?', [(int)$u['id']]);
    if ($h !== '') { $r = one('SELECT user_id, mark FROM app_stay WHERE kh = ?', [$h]); if ($r && (int)$r['user_id'] === (int)$u['id'] && hash_equals((string)$r['mark'], $mark($me))) { q('UPDATE app_stay SET last_at = ? WHERE kh = ?', [$now, $h]); if ($web) $cookie($key); $out(['ok' => true]); } if ($r) q('DELETE FROM app_stay WHERE kh = ?', [$h]); }
    q('DELETE FROM app_stay WHERE last_at < ?', [$now - STAY_DAYS * 86400]);
    // عشرة أجهزة على الأكثر لكل عضو: الأقدم يخرج
    $old = q('SELECT kh FROM app_stay WHERE user_id = ? ORDER BY last_at DESC', [(int)$u['id']])->fetchAll(PDO::FETCH_COLUMN); foreach (array_slice($old, 9) as $k) q('DELETE FROM app_stay WHERE kh = ?', [$k]);
    $key = bin2hex(random_bytes(32)); q('INSERT INTO app_stay (kh, user_id, mark, web, at, last_at) VALUES (?, ?, ?, ?, ?, ?)', [hash('sha256', $key), (int)$u['id'], $mark($me), $web ? 1 : 0, $now, $now]);
    if ($web) { $cookie($key); $out(['ok' => true]); } $out(['ok' => true, 'key' => $key]);
} catch (Throwable $e) { error_log('app-stay: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
