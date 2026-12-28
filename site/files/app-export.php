<?php
/* =========================================================
   ملفات الموقع للمبرمج: زر واحد يجمع ملفات البرنامج في ملف zip
   للمدير العام فقط. لا يقرأ الإعدادات السرية ولا قاعدة البيانات ولا صور الأعضاء، ولا يغيّر شيئاً
   ========================================================= */
require __DIR__ . '/app/bootstrap.php';
header('X-Robots-Tag: noindex, nofollow'); header('Cache-Control: no-store');
security_headers();
if (!is_installed()) { http_response_code(503); exit; }
start_session();
$h = fn($s) => htmlspecialchars((string)$s, ENT_QUOTES, 'UTF-8'); $msg = ''; $deny = !is_admin() || !empty($_SESSION['imp']);
if ($deny) http_response_code(403);
/** ملفات البرنامج فقط */
function export_files(string $root): array {
    $out = []; $skip = '~(^|/)(config[^/]*|install|secret[^/]*|.*\.(key|sqlite3?|db|log|bak|env|sql))(\.php)?$~i';
    foreach (glob($root . '/*.php') ?: [] as $f) $out[] = basename($f);
    foreach (['app' => 'php', 'assets' => 'css|js'] as $d => $ext) {
        if (!is_dir("$root/$d")) continue;
        $it = new RecursiveIteratorIterator(new RecursiveDirectoryIterator("$root/$d", FilesystemIterator::SKIP_DOTS));
        foreach ($it as $f) if ($f->isFile() && !$f->isLink() && $f->getSize() < 3000000 && preg_match("~\.($ext)$~i", $f->getFilename())) $out[] = $d . '/' . str_replace('\\', '/', substr($f->getPathname(), strlen("$root/$d") + 1));
    }
    $out = array_values(array_filter($out, fn($f) => !preg_match($skip, $f))); sort($out); return $out;
}
/** هل في الملف مفتاح سري مكتوب داخله؟ */
function export_secret(string $s): bool { return (bool)preg_match('~sk-ant-[\w-]{10}|sk-[A-Za-z0-9]{24}|AIza[\w-]{30}|GOCSPX-[\w-]{10}|EAA[A-Za-z0-9]{40}|-----BEGIN [A-Z ]*PRIVATE KEY|gh[pousr]_[A-Za-z0-9]{30}~', $s); }
if (!$deny && $_SERVER['REQUEST_METHOD'] === 'POST') {
    csrf_check(); $tmp = tempnam(sys_get_temp_dir(), 'bx'); $z = new ZipArchive; $left = [];
    if ($tmp && $z->open($tmp, ZipArchive::OVERWRITE) === true) {
        foreach (export_files(__DIR__) as $f) { $s = (string)file_get_contents(__DIR__ . '/' . $f); if (export_secret($s)) $left[] = $f; else $z->addFromString('baladna/' . $f, $s); }
        $z->addFromString('baladna/_info.txt', 'PHP ' . PHP_VERSION . "\nschema " . setting('schema_version', '?') . "\nskipped: " . implode(', ', $left) . "\n"); $z->close();
        if (function_exists('audit')) audit('تنزيل ملفات البرنامج');
        while (ob_get_level()) ob_end_clean();
        header('Content-Type: application/zip'); header('Content-Disposition: attachment; filename="baladna-files.zip"'); header('Content-Length: ' . filesize($tmp)); readfile($tmp); @unlink($tmp); exit;
    }
    $msg = 'تعذّر إنشاء الملف على الاستضافة.';
}
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>ملفات الموقع</title>
<style>*{box-sizing:border-box}body{margin:0;font:500 17px/1.8 system-ui,Tahoma,sans-serif;background:#faf7f1;color:#1c1214}header{background:linear-gradient(100deg,#480610,#7e1020,#480610);border-bottom:3px solid #d0a043;color:#fff;padding:18px 20px;font-size:21px;font-weight:700}main{max-width:620px;margin:0 auto;padding:18px}.b{background:#fff;border:1px solid #ece4dc;border-radius:18px;padding:18px;margin-bottom:14px}button,.a{display:block;width:100%;border:0;border-radius:16px;background:#7e1020;color:#fff;font:700 20px system-ui,Tahoma;padding:17px;text-align:center;text-decoration:none}.s{color:#756a69;font-size:15px;margin:10px 0 0}.x{background:#fde8e8;color:#a01022}</style></head><body>
<header>📦 ملفات الموقع</header><main>
<?php if ($deny): ?><div class="b">هذه الصفحة للمدير العام فقط.<br><br><a class="a" href="admin.php">تسجيل الدخول</a></div>
<?php else: ?><?php if ($msg !== ''): ?><div class="b x"><?= $h($msg) ?></div><?php endif ?>
<div class="b"><p style="margin-top:0">زر واحد ينزّل ملفات البرنامج في ملف باسم <b dir="ltr">baladna-files.zip</b>. أرسله في المحادثة.</p><form method="post"><?= csrf_field() ?><button>تنزيل الملفات</button></form>
<p class="s">لا يحتوي على كلمات السر ولا الإعدادات ولا بيانات الأعضاء ولا صورهم، ولا يغيّر شيئاً في الموقع.</p></div><?php endif ?></main></body></html>
