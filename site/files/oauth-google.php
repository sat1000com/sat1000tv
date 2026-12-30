<?php
/* عنوان الرجوع من Google — يُسجَّل في Google Cloud Console كما هو:
   https://kazzaz.site/oauth-google.php */
$_GET['p'] = 'google';
// إن بدأ الدخول من تطبيق بلدنا نعيد العضو إلى صفحة الربط بدل صفحة حسابي (لا يؤثر على دخول الموقع العادي)
header_register_callback(function () {
    if (http_response_code() === 302 && time() - (int)($_SESSION['app_auth']['t'] ?? 0) < 900 && !empty($_SESSION['app_auth']['go'])) header('Location: app-login.php', true, 302);
    // جاء من رابط استلام إعلان: نعيده إلى صفحة الاستلام
    elseif (http_response_code() === 302 && !empty($_COOKIE['bl_claim'])) header('Location: app-claim.php', true, 302);
});
require __DIR__ . '/index.php';
