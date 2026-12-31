<?php
/* =========================================================
   مركز التحديثات: يعمل من تطبيق المدير فقط
   GET ?state=1        النسخة الحالية، والتحديث المنتظر، والنسخ القديمة
   POST do=install&v=  يجلب التحديث ويثبّته (نسخة احتياطية قبله تلقائياً)
   POST do=back&id=    يرجع إلى نسخة قديمة
   كل تحديث موقّع بمفتاح عند المبرمج، ولا يُقبل ملف بلا توقيع صحيح. والتثبيت نفسه بأداة الموقع الأصلية app/updater.php
   ========================================================= */
const UC_BASE = '20.0.0';
const UC_FROM = 'https://raw.githubusercontent.com/sat1000com/sat1000tv/baladna-native/updates/';
const UC_KEEP = 3;
const UC_PUB = '-----BEGIN PUBLIC KEY-----
MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEAsv3k0Dw7nrYBWp06Am7G
qqAr7/8bHDUPb2y3fgZTH3vZkdOzpnHIUo8TFgzluHmZnKqA9YnRDXAgKV3pcM1w
O2WPfE3jwe6q07+HsHNMeOqUMgi5TIU5ty/SpUoJamXjF9clCGj1B+vX9n9oCuoE
sn0t+COcIZpYvjPXfK2iEIT8VWrR5InIOFd99CAXf0rwVVnHl+xU8L0ouK59Gm9U
Lqdz/+L3f9IvVvJdqiDxt17fncHTWmtbZJvp9Ut5rYBDk+9r6Hfxou5HdDYHJisa
HI3SGFkzfF5ubutmTTNj21wUJOoyj+OjQDdjpcHTcyTiIVnV82QgnXLa+MJKLlmE
93Xgzqi/z5ehRg0hPdasBWeDakun85fNIJ90zDP7bkp/rPccpta2AWlNPhJZoMjU
Ce05a67ZlZOZbU2kfLxLkH3QF04vGa7nIYGm5hFVy5dWULNHVhpdpRn8utJrbXi5
XuDSKeH49S8Sqv+RCGvdMwYAhcn46QaUVILuVkIsBwv3AgMBAAE=
-----END PUBLIC KEY-----';
require __DIR__ . '/app/bootstrap.php';
header('X-Robots-Tag: noindex, nofollow'); header('Cache-Control: no-store'); header('X-Content-Type-Options: nosniff'); header('Content-Type: application/json; charset=utf-8');
$out = function (array $a, int $c = 200): never { http_response_code($c); echo json_encode($a, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES); exit; };
if (!is_installed()) $out(['err' => 'الموقع غير مثبّت'], 503);
start_session();
if (!is_admin() || !empty($_SESSION['imp'])) $out(['err' => 'للمدير العام فقط'], 403);
if (!str_contains((string)($_SERVER['HTTP_USER_AGENT'] ?? ''), 'BaladnaApp')) $out(['err' => 'التحديث من تطبيق بلدنا فقط'], 403);
foreach (['upd_apply', 'upd_restore', 'upd_dir', 'upd_enabled'] as $f) if (!function_exists($f)) $out(['err' => 'أداة التحديث غير موجودة في هذه النسخة من الموقع'], 501);
if (!upd_enabled()) $out(['err' => 'التحديث متوقف في إعدادات الموقع'], 501);

/** جلب ملف من مجلد التحديثات، بحجم محدود */
function uc_get(string $name, int $max, ?string $to = null): ?string {
    if (!function_exists('curl_init')) return null;
    $buf = ''; $n = 0; $f = $to ? @fopen($to, 'wb') : null; if ($to && !$f) return null;
    $c = curl_init(UC_FROM . $name);
    curl_setopt_array($c, [CURLOPT_CONNECTTIMEOUT => 12, CURLOPT_TIMEOUT => $to ? 180 : 15, CURLOPT_FAILONERROR => true, CURLOPT_FOLLOWLOCATION => false,
        CURLOPT_WRITEFUNCTION => function ($c, $d) use (&$buf, &$n, $max, $f) { $n += strlen($d); if ($n > $max) return 0; if ($f) return (int)fwrite($f, $d); $buf .= $d; return strlen($d); }]);
    $ok = curl_exec($c) === true && $n > 0; curl_close($c); if ($f) fclose($f);
    return $ok ? ($to ?? $buf) : null;
}
/** بيان آخر تحديث، بعد التحقق من توقيعه */
function uc_check(string $json, string $sig): ?array {
    $s = base64_decode(trim($sig), true); if ($s === false || openssl_verify($json, $s, UC_PUB, OPENSSL_ALGO_SHA256) !== 1) return null;
    $m = json_decode($json, true); if (!is_array($m) || ($m['product'] ?? '') !== 'baladna') return null;
    if (!preg_match('/^\d+(\.\d+){1,3}$/', (string)($m['version'] ?? '')) || !preg_match('/^[a-f0-9]{64}$/', (string)($m['sha256'] ?? '')) || ($m['file'] ?? '') !== 'baladna-' . $m['version'] . '.zip') return null;
    return $m;
}
function uc_latest(bool $fresh): array {
    $c = json_decode((string)setting('uc_cache', ''), true);
    if (!$fresh && is_array($c) && time() - (int)($c['at'] ?? 0) < 600 && ($m = uc_check((string)$c['j'], (string)$c['s']))) return [$m, ''];
    $j = uc_get('latest.json', 65536); $s = $j === null ? null : uc_get('latest.sig', 4096);
    if ($j === null || $s === null) return [null, 'تعذّر الوصول إلى مجلد التحديثات. جرّب بعد قليل.'];
    if (!($m = uc_check($j, $s))) return [null, 'التحديث الموجود توقيعه غير صحيح، فلم نقبله.'];
    set_setting('uc_cache', json_encode(['at' => time(), 'j' => $j, 's' => $s], JSON_UNESCAPED_UNICODE)); return [$m, ''];
}
function uc_cur(): string { $v = (string)setting('uc_v', ''); return $v !== '' && version_compare($v, UC_BASE, '>') ? $v : UC_BASE; }
/** النسخ التي أخذها الموقع قبل كل تحديث، من الأحدث. لا تشمل النسخ الكاملة التي طلبها المدير */
function uc_backs(): array { $o = []; foreach (glob(upd_dir('backups') . '/*.zip') ?: [] as $f) if (preg_match('/^(\d{8}-\d{6}-[a-f0-9]{6})\.zip$/', basename($f), $x)) $o[] = $x[1]; rsort($o); return $o; }
function uc_hist(): array { return json_decode((string)setting('uc_hist', '[]'), true) ?: []; }
function uc_prune(): void {
    foreach (array_slice(uc_backs(), UC_KEEP) as $id) @unlink(upd_dir('backups') . "/$id.zip");
    $z = glob(upd_dir('updates/center') . '/*.zip') ?: []; usort($z, fn($a, $b) => version_compare(basename($b, '.zip'), basename($a, '.zip')));
    foreach (array_slice($z, UC_KEEP + 1) as $f) @unlink($f);
}
/** النسخ القابلة للرجوع: التي ثبّتها هذا المركز، وملفها ما زال موجوداً */
function uc_old(): array { $b = array_slice(uc_backs(), 0, UC_KEEP); return array_values(array_filter(uc_hist(), fn($h) => in_array($h['id'], $b, true))); }
/** هل تفتح الرئيسية؟ 0 إن تعذّر السؤال */
function uc_home(): int {
    if (!function_exists('curl_init')) return 0;
    $h = (string)($_SERVER['HTTP_HOST'] ?? ''); if (!preg_match('/^[a-z0-9.-]+(:\d+)?$/i', $h)) return 0;
    $ssl = (!empty($_SERVER['HTTPS']) && $_SERVER['HTTPS'] !== 'off') || ($_SERVER['HTTP_X_FORWARDED_PROTO'] ?? '') === 'https';
    $c = curl_init(($ssl ? 'https://' : 'http://') . $h . rtrim(str_replace('\\', '/', dirname((string)$_SERVER['SCRIPT_NAME'])), '/') . '/index.php');
    curl_setopt_array($c, [CURLOPT_RETURNTRANSFER => true, CURLOPT_CONNECTTIMEOUT => 6, CURLOPT_TIMEOUT => 15, CURLOPT_FOLLOWLOCATION => false, CURLOPT_USERAGENT => 'BaladnaApp-check']);
    curl_exec($c); $s = (int)curl_getinfo($c, CURLINFO_RESPONSE_CODE); curl_close($c); return $s;
}
/** ملفات PHP في الحزمة سليمة على هذا الخادم؟ يعيد اسم الملف المعطوب */
function uc_bad(string $zip): ?string {
    $z = new ZipArchive; if ($z->open($zip) !== true) return 'zip';
    for ($i = 0; $i < $z->numFiles; $i++) { $n = (string)$z->getNameIndex($i); if (!str_ends_with($n, '.php')) continue; try { token_get_all((string)$z->getFromIndex($i), TOKEN_PARSE); } catch (Throwable $e) { $z->close(); return basename($n); } }
    $z->close(); return null;
}
$state = function (bool $fresh) {
    [$m, $err] = uc_latest($fresh); $cur = uc_cur(); $new = $m && version_compare((string)$m['version'], $cur, '>');
    return ['ok' => true, 'csrf' => csrf_token(), 'cur' => $cur, 'err' => $err, 'new' => $new ? ['v' => (string)$m['version'], 'date' => (string)($m['date'] ?? ''), 'size' => (int)($m['size'] ?? 0), 'notes' => array_values(array_map('strval', (array)($m['notes_ar'] ?? [])))] : null,
        'old' => array_map(fn($h) => ['id' => (string)$h['id'], 'v' => (string)$h['from'], 'at' => time() - (int)$h['time']], uc_old())];
};
try {
    if ($_SERVER['REQUEST_METHOD'] !== 'POST') $out($state(isset($_GET['fresh'])));
    csrf_check(); $do = (string)($_POST['do'] ?? '');
    if (!in_array($do, ['install', 'back'], true)) $out(['err' => 'طلب غير معروف'], 422);
    @set_time_limit(300); ignore_user_abort(true);
    $dir = upd_dir('updates/center'); $lock = @fopen($dir . '/.lock', 'c'); if (!$lock || !flock($lock, LOCK_EX | LOCK_NB)) $out(['err' => 'هناك تحديث يعمل الآن. انتظر دقيقة.'], 409);
    if ($do === 'install') {
        [$m, $err] = uc_latest(true); if (!$m) $out(['err' => $err], 502);
        $v = (string)$m['version']; $cur = uc_cur();
        if ($v !== (string)($_POST['v'] ?? '')) $out(['err' => 'وصل تحديث أحدث. افتح الصفحة من جديد.'], 409);
        if (!version_compare($v, $cur, '>')) $out(['err' => 'هذه النسخة مثبّتة أصلاً'], 409);
        $zip = "$dir/$v.zip"; $good = fn() => is_file($zip) && hash_equals((string)$m['sha256'], (string)hash_file('sha256', $zip));
        if (!$good()) { $t = $zip . '.part'; if (uc_get((string)$m['file'], 62914560, $t) === null || !hash_equals((string)$m['sha256'], (string)hash_file('sha256', $t)) || !@rename($t, $zip)) { @unlink($t); $out(['err' => 'لم يصل ملف التحديث كاملاً. لم يتغيّر شيء في الموقع، جرّب مرة ثانية.'], 502); } }
        if (($b = uc_bad($zip)) !== null) $out(['err' => "ملف في التحديث لا يعمل على خادمك ($b). لم يتغيّر شيء في الموقع."], 422);
        $was = uc_home(); $r = upd_apply($zip);
        if (empty($r[0])) { if (function_exists('audit')) audit('فشل تحديث من التطبيق', (string)($r[1] ?? '')); $out(['err' => (string)($r[1] ?? 'فشل التثبيت')], 500); }
        $id = (string)($r[2] ?? '') ?: (uc_backs()[0] ?? ''); $now = $was === 200 ? uc_home() : 0;
        if ($now >= 500 && $id !== '') { // الموقع كان يعمل وتوقف بعد التحديث: نرجع فوراً
            upd_restore($id, false); @unlink(upd_dir('backups') . "/$id.zip"); if (function_exists('audit')) audit('رجوع تلقائي بعد تحديث معطوب', $v);
            $out(['err' => 'الموقع لم يعمل بعد التحديث، فأرجعناه تلقائياً إلى النسخة السابقة.'], 500);
        }
        set_setting('uc_v', $v); set_setting('uc_hist', json_encode(array_slice(array_merge([['id' => $id, 'from' => $cur, 'to' => $v, 'time' => time()]], uc_hist()), 0, 20)));
        uc_prune(); if (function_exists('audit')) audit('تحديث من التطبيق', "{$cur} ← {$v}");
        $out(['msg' => "تم التحديث إلى $v"] + $state(false));
    }
    $id = (string)($_POST['id'] ?? ''); $to = null; foreach (uc_old() as $h) if ($h['id'] === $id) $to = $h;
    if (!$to) $out(['err' => 'هذه النسخة لم تعد موجودة'], 404);
    // كل نسخة تحفظ ما تغيّر بعدها فقط، لذلك نرجع خطوة خطوة من الأحدث إلى المطلوبة
    foreach (uc_backs() as $b) { if (strcmp($b, $id) < 0) break;
        $r = upd_restore($b, false); if (empty($r[0])) $out(['err' => (string)($r[1] ?? 'فشل الرجوع')], 500);
        @unlink(upd_dir('backups') . "/$b.zip"); foreach (uc_hist() as $h) if ($h['id'] === $b) set_setting('uc_v', (string)$h['from']); }
    set_setting('uc_hist', json_encode(array_values(array_filter(uc_hist(), fn($h) => strcmp((string)$h['id'], $id) < 0))));
    if (function_exists('audit')) audit('رجوع إلى نسخة قديمة من التطبيق', (string)$to['from']);
    $out(['msg' => 'رجع الموقع إلى ' . $to['from']] + $state(false));
} catch (Throwable $e) { error_log('app-update: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
