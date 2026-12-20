<?php
// إشعار فوري لكل أجهزة SAT 1000 عند الحفظ (Firebase Cloud Messaging v1, topic «sat1000»)
// fcm.php?act=sync  → يرسل فقط إذا تغيّر config.json منذ آخر إرسال (آمن للاستدعاء من أي مكان)
header('Content-Type: application/json; charset=utf-8');header('Cache-Control: no-store');
function out($a,$c=200){http_response_code($c);echo json_encode($a,JSON_UNESCAPED_UNICODE);exit;}
$KEY=__DIR__.'/fcm-key.json';$STATE=__DIR__.'/fcm-state.json';$CFG=dirname(__DIR__).'/config.json';
if(!is_file($KEY))out(['ok'=>false,'err'=>'Firebase غير مُعد — افتح fcm-setup.php']);
function b64($s){return rtrim(strtr(base64_encode($s),'+/','-_'),'=');}
function token($sa){
  $cache=__DIR__.'/fcm-token.json';$c=json_decode(@file_get_contents($cache),true);
  if($c&&($c['exp']??0)>time()+60)return $c['t'];
  $now=time();$h=b64(json_encode(['alg'=>'RS256','typ'=>'JWT']));
  $p=b64(json_encode(['iss'=>$sa['client_email'],'scope'=>'https://www.googleapis.com/auth/firebase.messaging','aud'=>'https://oauth2.googleapis.com/token','iat'=>$now,'exp'=>$now+3600]));
  openssl_sign("$h.$p",$sig,$sa['private_key'],'SHA256');$jwt="$h.$p.".b64($sig);
  $ch=curl_init('https://oauth2.googleapis.com/token');curl_setopt_array($ch,[CURLOPT_POST=>1,CURLOPT_RETURNTRANSFER=>1,CURLOPT_TIMEOUT=>20,
    CURLOPT_POSTFIELDS=>http_build_query(['grant_type'=>'urn:ietf:params:oauth:grant-type:jwt-bearer','assertion'=>$jwt])]);
  $r=json_decode(curl_exec($ch),true);curl_close($ch);
  if(empty($r['access_token']))return null;
  file_put_contents($cache,json_encode(['t'=>$r['access_token'],'exp'=>$now+($r['expires_in']??3000)]));return $r['access_token'];
}
function send($sa,$data,$notif=null){
  $t=token($sa);if(!$t)return [false,'token'];
  $msg=['topic'=>'sat1000','data'=>$data,'android'=>['priority'=>'high']];
  if($notif)$msg['notification']=$notif;
  $ch=curl_init('https://fcm.googleapis.com/v1/projects/'.$sa['project_id'].'/messages:send');
  curl_setopt_array($ch,[CURLOPT_POST=>1,CURLOPT_RETURNTRANSFER=>1,CURLOPT_TIMEOUT=>20,CURLOPT_HTTPHEADER=>['Authorization: Bearer '.$t,'Content-Type: application/json'],
    CURLOPT_POSTFIELDS=>json_encode(['message'=>$msg],JSON_UNESCAPED_UNICODE)]);
  $r=curl_exec($ch);$code=curl_getinfo($ch,CURLINFO_HTTP_CODE);curl_close($ch);return [$code==200,$r];
}
$sa=json_decode(file_get_contents($KEY),true);
$st=json_decode(@file_get_contents($STATE),true)?:['mt'=>0,'at'=>0];
$act=$_REQUEST['act']??'sync';
if($act==='sync'){
  clearstatcache();$mt=@filemtime($CFG)?:0;
  if($mt<=$st['mt'])out(['ok'=>true,'sent'=>false,'why'=>'لا تغيير']);
  if(time()-$st['at']<15)out(['ok'=>true,'sent'=>false,'why'=>'قبل قليل']);
  [$ok,$r]=send($sa,['type'=>'sync','t'=>(string)$mt]);
  if($ok){$st=['mt'=>$mt,'at'=>time()];file_put_contents($STATE,json_encode($st));}
  out(['ok'=>$ok,'sent'=>$ok,'resp'=>$ok?null:$r]);
}
out(['ok'=>false,'err'=>'act'],400);
