<?php
// جلب فيديوهات قائمة تشغيل يوتيوب (أو عنوان فيديو واحد) لصفحة المجلدات
header('Content-Type: application/json; charset=utf-8');header('Cache-Control: no-store');
function out($a,$c=200){http_response_code($c);echo json_encode($a,JSON_UNESCAPED_UNICODE);exit;}
function get($u){$ch=curl_init($u);curl_setopt_array($ch,[CURLOPT_RETURNTRANSFER=>1,CURLOPT_FOLLOWLOCATION=>1,CURLOPT_TIMEOUT=>25,CURLOPT_ENCODING=>'',
 CURLOPT_HTTPHEADER=>['User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36','Accept-Language: ar,en;q=0.8','Cookie: CONSENT=YES+1; SOCS=CAI']]);
 $r=curl_exec($ch);curl_close($ch);return $r?:'';}
if(!empty($_GET['ids'])){$items=[];foreach(array_slice(array_unique(explode(',',$_GET['ids'])),0,200) as $id)if(preg_match('~^[\w-]{11}$~',$id))$items[]=['id'=>$id,'title'=>''];fill($items);out(['ok'=>true,'type'=>'ids','items'=>$items]);}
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
      if(isset($n['lockupViewModel']['contentId'])){$v=$n['lockupViewModel'];$id=$v['contentId'];
        if(strlen($id)==11&&!isset($seen[$id])){$seen[$id]=1;$items[]=['id'=>$id,'title'=>$v['metadata']['lockupMetadataViewModel']['title']['content']??''];}return;}
      foreach($n as $c)$walk($c);};
    $walk($d);
  }
  if(!$items){preg_match_all('~"videoId":"([\w-]{11})"~',$html,$all);foreach(array_unique($all[1]) as $id)$items[]=['id'=>$id,'title'=>''];}
  if(!$items)out(['ok'=>false,'err'=>'لم أستطع قراءة القائمة (قد تكون خاصة)'],404);
  fill($items);
  out(['ok'=>true,'type'=>'playlist','title'=>$title,'items'=>$items]);
}
if(preg_match('~(?:youtu\.be/|[?&]v=|/live/|/shorts/|/embed/)([\w-]{11})~',$url,$m)){
  $o=json_decode(get('https://www.youtube.com/oembed?format=json&url='.urlencode('https://www.youtube.com/watch?v='.$m[1])),true);
  out(['ok'=>true,'type'=>'video','title'=>$o['title']??'','items'=>[['id'=>$m[1],'title'=>$o['title']??'']]]);
}
out(['ok'=>false,'err'=>'ليس رابط يوتيوب'],400);
// أسماء ناقصة: نجلبها من oEmbed دفعة واحدة بالتوازي
function fill(&$items){
  $mh=curl_multi_init();$hs=[];
  foreach($items as $k=>$it){if($it['title']!=='')continue;
    $ch=curl_init('https://www.youtube.com/oembed?format=json&url='.urlencode('https://www.youtube.com/watch?v='.$it['id']));
    curl_setopt_array($ch,[CURLOPT_RETURNTRANSFER=>1,CURLOPT_TIMEOUT=>15,CURLOPT_HTTPHEADER=>['Accept-Language: ar']]);curl_multi_add_handle($mh,$ch);$hs[$k]=$ch;}
  if(!$hs)return;do{curl_multi_exec($mh,$run);curl_multi_select($mh,1);}while($run>0);
  foreach($hs as $k=>$ch){$o=json_decode(curl_multi_getcontent($ch),true);if(!empty($o['title']))$items[$k]['title']=$o['title'];curl_multi_remove_handle($mh,$ch);}
  curl_multi_close($mh);
}
