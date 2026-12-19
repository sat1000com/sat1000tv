<?php
// جلب فيديوهات قائمة تشغيل يوتيوب (أو عنوان فيديو واحد) لصفحة المجلدات
header('Content-Type: application/json; charset=utf-8');header('Cache-Control: no-store');
function out($a,$c=200){http_response_code($c);echo json_encode($a,JSON_UNESCAPED_UNICODE);exit;}
function get($u){$ch=curl_init($u);curl_setopt_array($ch,[CURLOPT_RETURNTRANSFER=>1,CURLOPT_FOLLOWLOCATION=>1,CURLOPT_TIMEOUT=>25,CURLOPT_ENCODING=>'',
 CURLOPT_HTTPHEADER=>['User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36','Accept-Language: ar,en;q=0.8','Cookie: CONSENT=YES+1; SOCS=CAI']]);
 $r=curl_exec($ch);curl_close($ch);return $r?:'';}
$url=trim($_GET['url']??'');if($url==='')out(['ok'=>false,'err'=>'ضع الرابط'],400);
if(preg_match('~[?&]list=([\w-]+)~',$url,$m)){
  $html=get('https://www.youtube.com/playlist?list='.$m[1].'&hl=ar');
  $title='';if(preg_match('~<meta property="og:title" content="([^"]*)"~',$html,$t))$title=html_entity_decode($t[1],ENT_QUOTES,'UTF-8');
  $items=[];$seen=[];
  if(preg_match('~var ytInitialData = (\{.*?\});</script>~s',$html,$j)){
    $d=json_decode($j[1],true);
    $walk=function($n)use(&$walk,&$items,&$seen){if(!is_array($n))return;
      if(isset($n['playlistVideoRenderer']['videoId'])){$v=$n['playlistVideoRenderer'];$id=$v['videoId'];
        if(!isset($seen[$id])){$seen[$id]=1;$tt=$v['title']['runs'][0]['text']??($v['title']['simpleText']??'');$items[]=['id'=>$id,'title'=>$tt];}return;}
      foreach($n as $c)$walk($c);};
    $walk($d);
  }
  if(!$items){preg_match_all('~"videoId":"([\w-]{11})"~',$html,$all);foreach(array_unique($all[1]) as $id)$items[]=['id'=>$id,'title'=>''];}
  if(!$items)out(['ok'=>false,'err'=>'لم أستطع قراءة القائمة (قد تكون خاصة)'],404);
  out(['ok'=>true,'type'=>'playlist','title'=>$title,'items'=>$items]);
}
if(preg_match('~(?:youtu\.be/|[?&]v=|/live/|/shorts/|/embed/)([\w-]{11})~',$url,$m)){
  $o=json_decode(get('https://www.youtube.com/oembed?format=json&url='.urlencode('https://www.youtube.com/watch?v='.$m[1])),true);
  out(['ok'=>true,'type'=>'video','title'=>$o['title']??'','items'=>[['id'=>$m[1],'title'=>$o['title']??'']]]);
}
out(['ok'=>false,'err'=>'ليس رابط يوتيوب'],400);
