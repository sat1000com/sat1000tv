<?php
// تشغيل مرة واحدة: يضيف زر «📁 المجلدات» إلى لوحة التحكم ويربطها بصفحة folders.html
header('Content-Type: text/html; charset=utf-8');
$MARK='<!--folders-link-->';
$inj=$MARK.'<script src="folders-link.js?v=2"></script>';
$done=[];
foreach(['index.php','index.html'] as $f){
  $p=__DIR__.'/'.$f; if(!is_file($p))continue;
  $s=file_get_contents($p);
  if(strpos($s,$MARK)!==false){$done[]="$f: مربوط مسبقاً";continue;}
  if(stripos($s,'</body>')===false){$done[]="$f: لم أجد نهاية الصفحة";continue;}
  copy($p,$p.'.bak-'.date('Ymd_His'));
  $s=preg_replace('~</body>~i',$inj."\n</body>",$s,1);
  file_put_contents($p,$s);$done[]="$f: ✅ تم الربط (حُفظت نسخة احتياطية)";
}
if(!$done)$done[]='لم أجد ملف لوحة التحكم index في هذا المجلد';
echo '<div dir="rtl" style="font:18px Tahoma;padding:30px;background:#07051a;color:#fff;min-height:100vh"><h2 style="color:#d9b44a">ربط لوحة التحكم</h2><p>'.implode('<br>',array_map('htmlspecialchars',$done)).'</p><p><a style="color:#d9b44a" href="./">← فتح لوحة التحكم</a> &nbsp; <a style="color:#d9b44a" href="folders.html">📁 فتح المجلدات</a></p></div>';
