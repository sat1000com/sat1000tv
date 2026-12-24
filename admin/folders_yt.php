<?php
// جلب فيديوهات قائمة تشغيل يوتيوب (أو عنوان فيديو واحد) لصفحة المجلدات
header('Content-Type: application/json; charset=utf-8');header('Cache-Control: no-store');
function out($a,$c=200){http_response_code($c);echo json_encode($a,JSON_UNESCAPED_UNICODE);exit;}
function get($u){$ch=curl_init($u);curl_setopt_array($ch,[CURLOPT_RETURNTRANSFER=>1,CURLOPT_FOLLOWLOCATION=>1,CURLOPT_TIMEOUT=>25,CURLOPT_ENCODING=>'',
 CURLOPT_HTTPHEADER=>['User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36','Accept-Language: ar,en;q=0.8','Cookie: CONSENT=YES+1; SOCS=CAI']]);
 $r=curl_exec($ch);curl_close($ch);return $r?:'';}
if(!empty($_GET['ids'])){$items=[];foreach(array_slice(array_unique(explode(',',$_GET['ids'])),0,200) as $id)if(preg_match('~^[\w-]{11}$~',$id))$items[]=['id'=>$id,'title'=>''];fill($items);out(['ok'=>true,'type'=>'ids','items'=>$items]);}
$url=trim($_GET['url']??'');if($url==='')out(['ok'=>false,'err'=>'ضع الرابط'],400);
// 📺 قناة يوتيوب كاملة: @اسم أو /channel/UC.. أو /c/ أو /user/ ← قائمة «كل الفيديوهات» UU..
if(preg_match('~youtube\.com/(@[^/?#]+|channel/UC[\w-]{22}|c/[^/?#]+|user/[^/?#]+)~',$url,$m)&&!preg_match('~[?&]list=~',$url)){
  if(preg_match('~channel/(UC[\w-]{22})~',$m[1],$c))$cid=$c[1];
  else{$h=get('https://www.youtube.com/'.$m[1].'?hl=ar');
    // القناة نفسها فقط (الرابط الأساسي للصفحة) — لا نأخذ أي قناة أخرى مقترحة في الصفحة
    if(!preg_match('~<link rel="canonical" href="https://www\.youtube\.com/channel/(UC[\w-]{22})"~',$h,$c)&&!preg_match('~<meta itemprop="(?:identifier|channelId)" content="(UC[\w-]{22})"~',$h,$c)
       &&!preg_match('~"externalId":"(UC[\w-]{22})"~',$h,$c)&&!preg_match('~"browseId":"(UC[\w-]{22})"~',$h,$c))out(['ok'=>false,'err'=>'لم أجد القناة'],404);
    $cid=$c[1];}
  if(!empty($_GET['pls'])){ // 📋 قوائم تشغيل القناة (للاختيار)
    $h2=get("https://www.youtube.com/channel/$cid/playlists?hl=ar");$pl=[];$seen=[];
    if(preg_match('~var ytInitialData = (\{.*?\});</script>~s',$h2,$j)){$w=function($n)use(&$w,&$pl,&$seen){if(!is_array($n))return;
        if(isset($n['lockupViewModel']['contentId'])&&($n['lockupViewModel']['contentType']??'')==='LOCKUP_CONTENT_TYPE_PLAYLIST'){$v=$n['lockupViewModel'];$id=$v['contentId'];
          if(!isset($seen[$id])){$seen[$id]=1;$cnt='';array_walk_recursive($v,function($x,$k)use(&$cnt){if($cnt===''&&$k==='text'&&is_string($x)&&preg_match('~^\d+\s~u',$x))$cnt=(int)$x;});
            $pl[]=['id'=>$id,'title'=>$v['metadata']['lockupMetadataViewModel']['title']['content']??'','count'=>$cnt,'thumb'=>$v['contentImage']['collectionThumbnailViewModel']['primaryThumbnail']['thumbnailViewModel']['image']['sources'][0]['url']??''];}return;}
        if(isset($n['gridPlaylistRenderer']['playlistId'])){$v=$n['gridPlaylistRenderer'];$id=$v['playlistId'];if(!isset($seen[$id])){$seen[$id]=1;$pl[]=['id'=>$id,'title'=>$v['title']['runs'][0]['text']??($v['title']['simpleText']??''),'count'=>(int)($v['videoCountText']['runs'][0]['text']??0),'thumb'=>$v['thumbnail']['thumbnails'][0]['url']??''];}return;}
        foreach($n as $c)$w($c);};$w(json_decode($j[1],true));}
    $ct='';if(preg_match('~<meta property="og:title" content="([^"]*)"~',$h2,$t))$ct=html_entity_decode($t[1],ENT_QUOTES,'UTF-8');
    out(['ok'=>true,'type'=>'playlists','title'=>$ct,'playlists'=>$pl]);}
  $ctitle='';if(isset($h)&&preg_match('~<meta property="og:title" content="([^"]*)"~',$h,$t))$ctitle=html_entity_decode($t[1],ENT_QUOTES,'UTF-8');
  // UULF = فيديوهات القناة العادية فقط (بدون شورتس/ريلز وبدون البث المباشر)؛ إن لم تتوفر نرجع لكل الرفع
  $r=plist('UULF'.substr($cid,2),2000);if(!$r['items'])$r=plist('UU'.substr($cid,2),2000);if($ctitle)$r['title']=$ctitle;
  if(!$r['items'])out(['ok'=>false,'err'=>'القناة لا تحتوي فيديوهات عامة'],404);
  fill($r['items']);out(['ok'=>true,'type'=>'channel','title'=>preg_replace('~^(Uploads from |تحميلات من |الفيديوهات المحمّلة من )~u','',$r['title']),'items'=>$r['items']]);
}
if(preg_match('~[?&]list=([\w-]+)~',$url,$m)){
  $r=plist($m[1],2000);
  if(!$r['items'])out(['ok'=>false,'err'=>'لم أستطع قراءة القائمة (قد تكون خاصة)'],404);
  fill($r['items']);
  out(['ok'=>true,'type'=>'playlist','title'=>$r['title'],'items'=>$r['items']]);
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

// قائمة تشغيل كاملة: الصفحة الأولى (100) ثم الصفحات التالية عبر continuation حتى $max فيديو
function plist($id,$max){
  $html=get('https://www.youtube.com/playlist?list='.$id.'&hl=ar');
  $title='';if(preg_match('~<meta property="og:title" content="([^"]*)"~',$html,$t))$title=html_entity_decode($t[1],ENT_QUOTES,'UTF-8');
  $items=[];$seen=[];$cont=null;
  $walk=function($n)use(&$walk,&$items,&$seen,&$cont){if(!is_array($n))return;
    if(isset($n['playlistVideoRenderer']['videoId'])){$v=$n['playlistVideoRenderer'];$id=$v['videoId'];
      if(!isset($seen[$id])){$seen[$id]=1;$items[]=['id'=>$id,'title'=>$v['title']['runs'][0]['text']??($v['title']['simpleText']??'')];}return;}
    if(isset($n['lockupViewModel']['contentId'])){$v=$n['lockupViewModel'];$id=$v['contentId'];
      if(strlen($id)==11&&!isset($seen[$id])){$seen[$id]=1;$items[]=['id'=>$id,'title'=>$v['metadata']['lockupMetadataViewModel']['title']['content']??''];}return;}
    if(isset($n['continuationCommand']['token']))$cont=$n['continuationCommand']['token'];
    foreach($n as $c)$walk($c);};
  if(preg_match('~var ytInitialData = (\{.*?\});</script>~s',$html,$j))$walk(json_decode($j[1],true));
  $key=preg_match('~"INNERTUBE_API_KEY":"([^"]+)"~',$html,$k)?$k[1]:'';$ver=preg_match('~"INNERTUBE_CLIENT_VERSION":"([^"]+)"~',$html,$v)?$v[1]:'2.20241201.00.00';
  for($p=0;$cont&&count($items)<$max&&$p<40;$p++){$tok=$cont;$cont=null;
    $ch=curl_init('https://www.youtube.com/youtubei/v1/browse?prettyPrint=false'.($key?'&key='.$key:''));
    curl_setopt_array($ch,[CURLOPT_RETURNTRANSFER=>1,CURLOPT_TIMEOUT=>25,CURLOPT_POST=>1,CURLOPT_ENCODING=>'',CURLOPT_HTTPHEADER=>['Content-Type: application/json','Cookie: CONSENT=YES+1; SOCS=CAI','X-YouTube-Client-Name: 1','X-YouTube-Client-Version: '.$ver,'Origin: https://www.youtube.com','User-Agent: Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36'],
      CURLOPT_POSTFIELDS=>json_encode(['context'=>['client'=>['clientName'=>'WEB','clientVersion'=>$ver,'hl'=>'ar']],'continuation'=>$tok])]);
    $d=json_decode((string)curl_exec($ch),true);curl_close($ch);if(!$d)break;$n0=count($items);$walk($d);if(count($items)==$n0&&!$cont)break;}
  if(!$items){preg_match_all('~"videoId":"([\w-]{11})"~',$html,$all);foreach(array_unique($all[1]) as $i)$items[]=['id'=>$i,'title'=>''];}
  return ['title'=>$title,'items'=>array_slice($items,0,$max)];
}
