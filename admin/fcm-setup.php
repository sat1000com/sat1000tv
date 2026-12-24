<?php
// إعداد Firebase مرة واحدة: ارفع ملف «مفتاح الخدمة» واكتب مفاتيح التطبيق — يُحفظ على الموقع فقط
header('Content-Type: text/html; charset=utf-8');
$msg='';$CFG=dirname(__DIR__).'/config.json';
function passOk($pass){ if($pass==='')return false; $sch=(!empty($_SERVER['HTTPS'])&&$_SERVER['HTTPS']!=='off')?'https':'http';
  $ch=curl_init($sch.'://'.$_SERVER['HTTP_HOST'].dirname($_SERVER['SCRIPT_NAME']).'/custom_apply.php');
  curl_setopt_array($ch,[CURLOPT_POST=>1,CURLOPT_POSTFIELDS=>'{"action":"check"}',CURLOPT_RETURNTRANSFER=>1,CURLOPT_TIMEOUT=>15,CURLOPT_HTTPHEADER=>['X-Pass: '.$pass,'Content-Type: application/json'],CURLOPT_SSL_VERIFYPEER=>0,CURLOPT_SSL_VERIFYHOST=>0]);
  curl_exec($ch);$c=curl_getinfo($ch,CURLINFO_HTTP_CODE);curl_close($ch);return $c===200; }
if($_SERVER['REQUEST_METHOD']==='POST'){
  if(!passOk($_POST['pass']??''))$msg='❌ كلمة المرور غير صحيحة';
  else{
    // 🔄 لا يهم في أي خانة وُضع كل ملف: نتعرّف عليه من محتواه ونبدّلهما تلقائياً
    $rd=function($k){return empty($_FILES[$k]['tmp_name'])?null:json_decode(file_get_contents($_FILES[$k]['tmp_name']),true);};
    $a=$rd('gs');$b=$rd('key');
    if((($a['type']??'')==='service_account')||isset($b['project_info'])){$t=$_FILES['gs']??null;$_FILES['gs']=$_FILES['key']??null;$_FILES['key']=$t;}
    if(!empty($_FILES['key']['tmp_name'])){$j=json_decode(file_get_contents($_FILES['key']['tmp_name']),true);
      if(!$j||empty($j['private_key'])||empty($j['client_email']))$msg='❌ ملف المفتاح غير صالح';
      else{file_put_contents(__DIR__.'/fcm-key.json',json_encode($j));@chmod(__DIR__.'/fcm-key.json',0600);
        file_put_contents(__DIR__.'/.htaccess',(is_file(__DIR__.'/.htaccess')?file_get_contents(__DIR__.'/.htaccess'):'')."\n<Files \"fcm-key.json\">\nRequire all denied\n</Files>\n<Files \"fcm-token.json\">\nRequire all denied\n</Files>\n");}}
    if(!$msg&&!empty($_FILES['gs']['tmp_name'])){$g=json_decode(file_get_contents($_FILES['gs']['tmp_name']),true);
      $cl=null;foreach(($g['client']??[]) as $c)if(($c['client_info']['android_client_info']['package_name']??'')==='com.kazzaz.sat1000')$cl=$c;
      if(!$cl)$msg='❌ google-services.json لا يحتوي التطبيق com.kazzaz.sat1000';
      else{$cfg=json_decode(file_get_contents($CFG),true);@copy($CFG,__DIR__.'/backups/config_fcm_'.date('Ymd_His').'.json');
        $cfg['fcm']=['apiKey'=>$cl['api_key'][0]['current_key']??'','appId'=>$cl['client_info']['mobilesdk_app_id']??'','projectId'=>$g['project_info']['project_id']??'','senderId'=>$g['project_info']['project_number']??''];
        file_put_contents($CFG,json_encode($cfg,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES));}}
    if(!$msg)$msg='✅ تم الحفظ. '.(is_file(__DIR__.'/fcm-key.json')?'مفتاح الخدمة موجود. ':'').'جرّب: <a href="fcm.php?act=sync" style="color:#d9b44a">إرسال تجريبي</a>';
  }
}
$hasKey=is_file(__DIR__.'/fcm-key.json');$cfg=json_decode(@file_get_contents($CFG),true);$hasApp=!empty($cfg['fcm']['apiKey']);
?><!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>إعداد Firebase</title>
<style>body{font:17px Tahoma;background:#07051a;color:#fff;padding:24px;max-width:640px;margin:auto}h2{color:#d9b44a}.b{background:#17113f;border:1px solid #2c2366;border-radius:14px;padding:16px;margin:14px 0}
input{width:100%;padding:10px;margin:6px 0 12px;border-radius:10px;border:1px solid #2c2366;background:#0d0930;color:#fff}button{background:#d9b44a;border:0;border-radius:12px;padding:12px 22px;font-weight:700;font-size:16px}</style></head><body>
<h2>🔔 إعداد الإشعارات الفورية (Firebase)</h2>
<div class="b">الحالة: مفتاح الخدمة <?= $hasKey?'✅':'❌' ?> • مفاتيح التطبيق <?= $hasApp?'✅':'❌' ?></div>
<?php if($msg)echo "<div class='b'>$msg</div>"; ?>
<form method="post" enctype="multipart/form-data" class="b">
<label>1) ملف <b>google-services.json</b> (من إعدادات تطبيق أندرويد في Firebase)</label><input type="file" name="gs" accept=".json">
<label>2) ملف <b>مفتاح الخدمة</b> (Service account → Generate new private key)</label><input type="file" name="key" accept=".json">
<label>كلمة مرور لوحة التحكم</label><input type="password" name="pass">
<button>حفظ</button></form></body></html>
