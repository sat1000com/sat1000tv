<?php
/* =========================================================
   الإنكليزية في بلدنا
   GET  app-lang.php            مفعّلة أم لا، والكلمات التي عدّلها المدير
   POST do=on on=0|1            تشغيل وإيقاف، للمدير العام
   POST do=word k k2 v          ترجمة كلمة: k نصها في الموقع، k2 النص نفسه بالتركية، v الإنكليزية (فارغة = الأصل)
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
security_headers(); header('Cache-Control: no-store'); header('X-Robots-Tag: noindex, nofollow'); header('Content-Type: application/json; charset=utf-8');
if (!is_installed()) { http_response_code(503); exit('{}'); }
$out = function (array $o, int $c = 200): never { http_response_code($c); echo json_encode($o, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE); exit; };
try {
    $my = db()->getAttribute(PDO::ATTR_DRIVER_NAME) === 'mysql';
    db()->exec('CREATE TABLE IF NOT EXISTS lang_words (h CHAR(40) NOT NULL PRIMARY KEY, k VARCHAR(255) NOT NULL, v VARCHAR(400) NOT NULL, at INT NOT NULL)' . ($my ? ' ENGINE=InnoDB DEFAULT CHARSET=utf8mb4' : ''));
    if (!empty($_COOKIE)) start_session(); $boss = !empty($_SESSION) && is_admin() && empty($_SESSION['imp']);
    if ($_SERVER['REQUEST_METHOD'] === 'POST') {
        if (!$boss) $out(['err' => 'للمدير العام فقط'], 403); csrf_check();
        $s = fn(string $n, int $max): string => is_string($_POST[$n] ?? null) ? trim(mb_substr((string)preg_replace('/[\x00-\x09\x0B-\x1F]/u', '', $_POST[$n]), 0, $max)) : '';
        if ($s('do', 9) === 'on') set_setting('bl_english_on', $s('on', 1) === '0' ? '0' : '1');
        elseif ($s('do', 9) === 'word') { $k = $s('k', 255); $v = $s('v', 400); if ($k === '') $out(['err' => 'اكتب الكلمة أولاً'], 422);
            if ((int)val('SELECT COUNT(*) FROM lang_words') > 4000) $out(['err' => 'الكلمات كثيرة جداً'], 422);
            foreach (array_unique(array_filter([$k, $s('k2', 255)], fn($x) => $x !== '')) as $x) { q('DELETE FROM lang_words WHERE h = ?', [sha1($x)]); if ($v !== '') q('INSERT INTO lang_words (h, k, v, at) VALUES (?, ?, ?, ?)', [sha1($x), $x, $v, time()]); } }
        else $out(['err' => 'طلب غير معروف'], 422);
    }
    $w = []; foreach (q('SELECT k, v FROM lang_words ORDER BY at')->fetchAll(PDO::FETCH_ASSOC) as $r) $w[(string)$r['k']] = (string)$r['v'];
    $out(['ok' => true, 'on' => setting('bl_english_on', '1') === '0' ? 0 : 1, 'w' => (object)$w] + ($boss ? ['csrf' => csrf_token()] : []));
} catch (Throwable $e) { error_log('app-lang: ' . $e->getMessage()); $out(['err' => 'تعذّر التنفيذ الآن'], 500); }
