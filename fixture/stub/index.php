<?php require __DIR__.'/app/bootstrap.php'; start_session(); $p=$_GET['p']??'';
if($p==='google'){ if(isset($_GET['code'])){login_user(one('SELECT * FROM users WHERE id=1'));header('Location: index.php?p=account',true,302);exit;} if(isset($_GET['error'])){header('Location: index.php?p=login',true,302);exit;} if(user()){header('Location: index.php?p=account',true,302);exit;} header('Location: https://accounts.google.com/x',true,302);exit;}
echo user()?'USER '.user()['name']:'GUEST';
