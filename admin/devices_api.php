<?php
// إدارة الأجهزة والباقات (للمدير فقط)
header('Content-Type: application/json; charset=utf-8');header('Cache-Control: no-store');
function out($a,$c=200){http_response_code($c);echo json_encode($a,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES);exit;}
$pass=$_SERVER['HTTP_X_PASS']??'';if($pass==='')out(['ok'=>false,'err'=>'كلمة المرور مطلوبة'],401);
$scheme=(!empty($_SERVER['HTTPS'])&&$_SERVER['HTTPS']!=='off')?'https':'http';
$ch=curl_init($scheme.'://'.$_SERVER['HTTP_HOST'].dirname($_SERVER['SCRIPT_NAME']).'/custom_apply.php');
curl_setopt_array($ch,[CURLOPT_POST=>1,CURLOPT_POSTFIELDS=>'{"action":"check"}',CURLOPT_RETURNTRANSFER=>1,CURLOPT_TIMEOUT=>15,
 CURLOPT_HTTPHEADER=>['X-Pass: '.$pass,'Content-Type: application/json'],CURLOPT_SSL_VERIFYPEER=>0,CURLOPT_SSL_VERIFYHOST=>0]);
curl_exec($ch);$code=curl_getinfo($ch,CURLINFO_HTTP_CODE);curl_close($ch);if($code!==200)out(['ok'=>false,'err'=>'كلمة المرور غير صحيحة'],403);
$D=dirname(__DIR__).'/devices';$CF=dirname(__DIR__).'/config.json';$cfg=json_decode(@file_get_contents($CF),true)?:[];
$in=json_decode(file_get_contents('php://input'),true)?:[];$act=$in['act']??'list';
function saveCfg($cfg,$CF){@mkdir(dirname($CF).'/backups');@copy($CF,dirname($CF).'/backups/config_'.date('Ymd_His').'.json');file_put_contents($CF,json_encode($cfg,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES|JSON_PRETTY_PRINT));}
if($act==='list'){$dev=[];foreach(glob("$D/*.json")?:[] as $f){$d=json_decode(file_get_contents($f),true);if(!$d)continue;$id=implode(':',str_split(basename($f,'.json'),2));
    $dev[]=['id'=>$id,'label'=>$d['label']??'','model'=>$d['model']??'','seen'=>$d['seen']??($d['updated']??''),'created'=>$d['created']??'','lists'=>count($d['playlists']??[]),'backup'=>!empty($d['backup']),'packages'=>$d['packages']??null,'playlists'=>$d['playlists']??[]];}
  usort($dev,fn($a,$b)=>strcmp($b['seen'],$a['seen']));
  $groups=[];foreach($cfg['channels']??[] as $c){$g=explode(' / ',$c['group']??'عام')[0];$groups[$c['section']??'live'][$g]=1;}
  foreach($cfg['sources']??[] as $s){ // مجموعات القوائم المرفوعة (group-title)
    if(!preg_match('~/sapro/(playlists/[^?#]+)$~',parse_url($s['url']??'',PHP_URL_PATH)??'',$m))continue;$f=dirname(__DIR__).'/'.$m[1];if(!is_file($f))continue;
    if(preg_match_all('/group-title="([^"]*)"/',file_get_contents($f),$mm))foreach(array_unique($mm[1]) as $g)if($g!=='')$groups[$s['section']??'live'][$g]=1;}
  out(['ok'=>true,'devices'=>$dev,'packages'=>$cfg['packages']??[],'packagesDefault'=>$cfg['packagesDefault']??null,'groups'=>array_map('array_keys',$groups)]);}
if($act==='packages'){$p=[];foreach($in['packages']??[] as $x){$p[]=['id'=>preg_replace('/\W/','',$x['id']??'')?:bin2hex(random_bytes(3)),'name'=>mb_substr(trim($x['name']??'باقة'),0,40),'groups'=>array_values(array_filter($x['groups']??[],'is_string'))];}
  $cfg['packages']=$p;$cfg['packagesDefault']=isset($in['packagesDefault'])&&is_array($in['packagesDefault'])?array_values($in['packagesDefault']):null;if($cfg['packagesDefault']===null)unset($cfg['packagesDefault']);
  saveCfg($cfg,$CF);out(['ok'=>true]);}
if($act==='device'){$id=strtoupper(preg_replace('/[^0-9A-Fa-f]/','',$in['id']??''));$f="$D/$id.json";if(strlen($id)!==12||!is_file($f))out(['ok'=>false,'err'=>'جهاز غير موجود'],404);
  $d=json_decode(file_get_contents($f),true);if(array_key_exists('packages',$in))$d['packages']=is_array($in['packages'])?array_values($in['packages']):null;
  if(isset($in['label']))$d['label']=mb_substr(trim($in['label']),0,40);if(!empty($in['delete'])){unlink($f);out(['ok'=>true]);}
  file_put_contents($f,json_encode($d,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES));out(['ok'=>true]);}
// المدير يضيف سيرفر/قائمة/قناة لجهاز محدد — تصل للجهاز تلقائياً عند فتح التطبيق
if($act==='addList'||$act==='delList'||$act==='toggleList'){$id=strtoupper(preg_replace('/[^0-9A-Fa-f]/','',$in['id']??''));$f="$D/$id.json";if(strlen($id)!==12||!is_file($f))out(['ok'=>false,'err'=>'جهاز غير موجود'],404);
  $d=json_decode(file_get_contents($f),true);$d['playlists']=$d['playlists']??[];
  if($act==='addList'){$url=trim($in['url']??'');
    if(!empty($in['host'])){$h=rtrim(trim($in['host']),'/');if(!preg_match('~^https?://~',$h))$h='http://'.$h;$url=$h.'/get.php?username='.rawurlencode(trim($in['user']??'')).'&password='.rawurlencode(trim($in['pass']??'')).'&type=m3u_plus&output=ts';}
    if(!preg_match('~^https?://~',$url))out(['ok'=>false,'err'=>'ضع رابطاً يبدأ بـ http']);
    $sec=in_array($in['section']??'',['auto','live','movies','series','radio'])?$in['section']:'auto';
    $d['playlists'][]=['name'=>mb_substr(trim($in['name']??'')?:'من الإدارة',0,40),'url'=>$url,'section'=>$sec,'on'=>true,'id'=>bin2hex(random_bytes(4)),'admin'=>true];}
  if($act==='delList')$d['playlists']=array_values(array_filter($d['playlists'],fn($p)=>$p['id']!==($in['pid']??'')));
  if($act==='toggleList')foreach($d['playlists'] as &$p)if($p['id']===($in['pid']??''))$p['on']=!$p['on'];unset($p);
  $d['updated']=date('c');file_put_contents($f,json_encode($d,JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES));out(['ok'=>true,'playlists'=>$d['playlists']]);}
out(['ok'=>false,'err'=>'act'],400);
