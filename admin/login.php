<?php
// 🔒 قفل لوحة التحكم: صفحات اللوحة لا تُفتح إلا بعد إدخال كلمة المرور (كوكي سري يتحقق منه الخادم)
$T=__DIR__.'/.adm_token';$H=__DIR__.'/.htaccess';
function block($tok){return "# SAT1000-LOCK-BEGIN\n<IfModule mod_rewrite.c>\nRewriteEngine On\nRewriteCond %{HTTP_COOKIE} !(^|;\\s*)sat_admin=$tok\nRewriteRule (^$|\\.html$) login.php [L]\n</IfModule>\n<Files \".adm_token\">\nRequire all denied\n</Files>\n# SAT1000-LOCK-END\n";}
function lock($tok,$H){$old=is_file($H)?file_get_contents($H):'';$old=preg_replace('/# SAT1000-LOCK-BEGIN.*?# SAT1000-LOCK-END\n?/s','',$old);file_put_contents($H,block($tok).$old);}
$err='';
if(isset($_GET['logout'])){$t=bin2hex(random_bytes(20));file_put_contents($T,$t);lock($t,$H);setcookie('sat_admin','',time()-3600,'/');echo '<script>try{localStorage.removeItem("flpL");localStorage.removeItem("flpA");sessionStorage.removeItem("flp")}catch(e){};location.href="login.php"</script>';exit;}
if($_SERVER['REQUEST_METHOD']==='POST'){$pass=$_POST['p']??'';
  $sch=(!empty($_SERVER['HTTPS'])&&$_SERVER['HTTPS']!=='off')?'https':'http';
  $ch=curl_init($sch.'://'.$_SERVER['HTTP_HOST'].dirname($_SERVER['SCRIPT_NAME']).'/custom_apply.php');
  curl_setopt_array($ch,[CURLOPT_POST=>1,CURLOPT_POSTFIELDS=>'{"action":"check"}',CURLOPT_RETURNTRANSFER=>1,CURLOPT_TIMEOUT=>15,CURLOPT_HTTPHEADER=>['X-Pass: '.$pass,'Content-Type: application/json'],CURLOPT_SSL_VERIFYPEER=>0,CURLOPT_SSL_VERIFYHOST=>0]);
  curl_exec($ch);$code=curl_getinfo($ch,CURLINFO_HTTP_CODE);curl_close($ch);
  // حماية من التخمين: 6 محاولات خاطئة = قفل 15 دقيقة
  $F=__DIR__.'/.adm_fail';$f=is_file($F)?json_decode(file_get_contents($F),true):['n'=>0,'t'=>0];
  if($f['n']>=6&&time()-$f['t']<900)$err='محاولات كثيرة — انتظر 15 دقيقة';
  elseif($code===200){@unlink($F);$t=is_file($T)?trim(file_get_contents($T)):'';if(strlen($t)!==40){$t=bin2hex(random_bytes(20));file_put_contents($T,$t);}lock($t,$H);
    // نضمن أن اللوحة الرئيسية تحمّل أحدث «folders-link.js» (دخول واحد لكل الصفحات)
    $IX=__DIR__.'/index.html';if(is_file($IX)){$ix=file_get_contents($IX);$v='folders-link.js?v='.filemtime(__DIR__.'/folders-link.js');
      if(strpos($ix,'folders-link.js')!==false)$ix=preg_replace('~folders-link\.js(\?v=\d+)?~',$v,$ix);else $ix=str_replace('</body>','<!--folders-link--><script src="'.$v.'"></script></body>',$ix);
      @file_put_contents($IX,$ix);}
    setcookie('sat_admin',$t,['expires'=>time()+30*86400,'path'=>'/','secure'=>$sch==='https','httponly'=>true,'samesite'=>'Strict']);
    echo '<script>try{sessionStorage.setItem("flp",'.json_encode($pass).');localStorage.setItem("flpL",'.json_encode($pass).')}catch(e){};location.href="index.html"</script>';exit;}
  else{file_put_contents($F,json_encode(['n'=>($f['n']>=6?0:$f['n'])+1,'t'=>time()]));$err='كلمة المرور غير صحيحة';}}
?><!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>دخول — SAT 1000</title>
<style>*{box-sizing:border-box;font-family:Tahoma,sans-serif}body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:radial-gradient(circle at 50% 0,#1c3558,#081324 70%);color:#fff}
.c{width:min(380px,92vw);background:#0f1f3a;border:1.5px solid #d9b44a88;border-radius:22px;padding:30px;text-align:center;box-shadow:0 0 40px #d9b44a22}
h1{margin:6px 0 2px;color:#e8c565;font-size:30px}small{color:#e0c477;letter-spacing:2px;font-size:10px}
input{width:100%;margin:22px 0 12px;padding:14px;border-radius:12px;border:1px solid #2c4a70;background:#081324;color:#fff;font-size:17px;text-align:center}
button{width:100%;padding:14px;border:0;border-radius:12px;background:linear-gradient(#f6dd8c,#b98a2c);color:#2a1e05;font-weight:700;font-size:17px;cursor:pointer}.e{color:#ff8a80;margin-top:12px}</style></head>
<body><form class="c" method="post"><div style="font-size:46px">🔒</div><h1>SAT 1000 TV</h1><small>PREMIUM 4K UHD • لوحة التحكم</small>
<input type="password" name="p" placeholder="كلمة مرور لوحة التحكم" autofocus required><button>دخول</button><?php if($err)echo '<div class="e">❌ '.htmlspecialchars($err).'</div>';?></form></body></html>
