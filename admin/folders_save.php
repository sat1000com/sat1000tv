<?php
// حفظ المجلدات والقنوات اليدوية من folders.html مباشرة إلى config.json
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');
function out($a,$c=200){http_response_code($c);echo json_encode($a,JSON_UNESCAPED_UNICODE);exit;}
if($_SERVER['REQUEST_METHOD']!=='POST')out(['ok'=>false,'err'=>'POST only'],405);
$pass=$_SERVER['HTTP_X_PASS']??'';
if($pass==='')out(['ok'=>false,'err'=>'كلمة المرور مطلوبة'],401);

// التحقق بنفس كلمة مرور اللوحة عبر custom_apply.php (نفس فحص وضع المدير في التطبيق)
$scheme=(!empty($_SERVER['HTTPS'])&&$_SERVER['HTTPS']!=='off')?'https':'http';
$u=$scheme.'://'.$_SERVER['HTTP_HOST'].dirname($_SERVER['SCRIPT_NAME']).'/custom_apply.php';
$ch=curl_init($u);
curl_setopt_array($ch,[CURLOPT_POST=>1,CURLOPT_POSTFIELDS=>'{"action":"check"}',CURLOPT_RETURNTRANSFER=>1,CURLOPT_TIMEOUT=>15,
 CURLOPT_HTTPHEADER=>['X-Pass: '.$pass,'Content-Type: application/json'],CURLOPT_SSL_VERIFYPEER=>0,CURLOPT_SSL_VERIFYHOST=>0]);
curl_exec($ch);$code=curl_getinfo($ch,CURLINFO_HTTP_CODE);curl_close($ch);
if($code!==200)out(['ok'=>false,'err'=>'كلمة المرور غير صحيحة'],403);

$in=json_decode(file_get_contents('php://input'),true);
if(!is_array($in)||!isset($in['channels'])||!is_array($in['channels']))out(['ok'=>false,'err'=>'بيانات غير صالحة'],400);

$file=dirname(__DIR__).'/config.json';
$cfg=json_decode(@file_get_contents($file),true);
if(!is_array($cfg))out(['ok'=>false,'err'=>'تعذر قراءة config.json'],500);

$clean=[];
foreach($in['channels'] as $c){
  if(!is_array($c)||empty($c['url']))continue;
  $sec=in_array($c['section']??'',['live','radio','movies','series'],true)?$c['section']:'live';
  $clean[]=['name'=>trim((string)($c['name']??'قناة'))?:'قناة','url'=>trim((string)$c['url']),'logo'=>trim((string)($c['logo']??'')),
   'group'=>trim(preg_replace('/\s+/u',' ',(string)($c['group']??'')))?:'عام','section'=>$sec];
}
@mkdir(__DIR__.'/backups',0755);
@copy($file,__DIR__.'/backups/config_'.date('Ymd_His').'.json');
$cfg['channels']=$clean;
if(isset($in['folderOrder'])&&is_array($in['folderOrder']))$cfg['folderOrder']=$in['folderOrder'];
if(isset($in['gmap'])&&is_array($in['gmap'])){$cfg['custom']=$cfg['custom']??[];$cfg['custom']['gmap']=(object)$in['gmap'];}
if(isset($in['hidden'])&&is_array($in['hidden'])){$cfg['custom']=$cfg['custom']??[];$cfg['custom']['hidden']=array_values(array_unique(array_map('strval',$in['hidden'])));}
if(isset($in['emptyFolders'])&&is_array($in['emptyFolders'])){$ef=[];foreach($in['emptyFolders'] as $k=>$v)if(is_array($v)&&$v)$ef[$k]=array_values(array_unique(array_map('strval',$v)));$cfg['emptyFolders']=(object)$ef;}
clearstatcache();$tmp=$file.'.tmp';
if(file_put_contents($tmp,json_encode($cfg,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES))===false||!rename($tmp,$file))out(['ok'=>false,'err'=>'تعذر الكتابة'],500);
if(function_exists('opcache_invalidate'))@opcache_invalidate($file,true);
$chk=json_decode(@file_get_contents($file),true);if(count($chk['channels']??[])!==count($clean))out(['ok'=>false,'err'=>'الكتابة لم تكتمل على الخادم'],500);
out(['ok'=>true,'channels'=>count($clean),'saved'=>time()]);
