<?php
// لوحة تحكم تطبيق بلدنا — kazzaz.site/app/admin.php
session_start();
$CFG = __DIR__.'/config.json'; $PW = __DIR__.'/.admin_pass';
$msg = '';
if (!file_exists($PW) && isset($_POST['newpass']) && strlen($_POST['newpass']) >= 6) {
  file_put_contents($PW, password_hash($_POST['newpass'], PASSWORD_DEFAULT)); $_SESSION['ok'] = 1;
}
if (isset($_POST['pass']) && file_exists($PW) && password_verify($_POST['pass'], file_get_contents($PW))) $_SESSION['ok'] = 1;
if (isset($_GET['logout'])) { session_destroy(); header('Location: admin.php'); exit; }
$c = json_decode(@file_get_contents($CFG), true) ?: [];
if (!empty($_SESSION['ok']) && isset($_POST['save'])) {
  $tabs = [];
  foreach (($_POST['t_title'] ?? []) as $i => $t) if (trim($t) !== '')
    $tabs[] = ['title' => trim($t), 'url' => trim($_POST['t_url'][$i]), 'on' => isset($_POST['t_on'][$i])];
  $c['color'] = preg_match('/^#[0-9a-fA-F]{6}$/', $_POST['color']) ? $_POST['color'] : '#0B7A3E';
  $c['tabs'] = array_slice($tabs, 0, 5);
  $old = $c['notice']['id'] ?? '';
  $nt = trim($_POST['n_text']);
  $c['notice'] = ['id' => isset($_POST['n_send']) && $nt !== '' ? (string)time() : $old,
    'title' => trim($_POST['n_title']), 'text' => $nt, 'url' => trim($_POST['n_url'])];
  $c['update'] = ['versionCode' => (int)$_POST['u_code'], 'versionName' => trim($_POST['u_name']),
    'apk' => trim($_POST['u_apk']), 'changelog' => trim($_POST['u_log']), 'force' => isset($_POST['u_force'])];
  $c['maintenance'] = isset($_POST['maint']); $c['maintenanceText'] = trim($_POST['maint_text']);
  file_put_contents($CFG, json_encode($c, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_PRETTY_PRINT));
  $msg = 'تم الحفظ ✔ — يصل للتطبيق عند فتحه التالي';
}
function e($s) { return htmlspecialchars((string)$s, ENT_QUOTES); }
?><!doctype html><html dir="rtl" lang="ar"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>لوحة تحكم تطبيق بلدنا</title><style>
body{font-family:Tahoma,sans-serif;background:#eef5f0;margin:0}header{background:#0B7A3E;color:#fff;padding:14px 18px;display:flex;justify-content:space-between}
header a{color:#F2B705}.w{max-width:760px;margin:auto;padding:14px}.card{background:#fff;border-radius:12px;padding:16px;margin-bottom:14px;box-shadow:0 1px 4px #0002}
h3{margin:0 0 10px;color:#0B7A3E}input,textarea{width:100%;box-sizing:border-box;padding:9px;border:1px solid #ccc;border-radius:8px;margin:4px 0 8px;font:inherit}
.row{display:flex;gap:6px;align-items:center}.row input[type=text]{flex:1}button{background:#0B7A3E;color:#fff;border:0;padding:12px 22px;border-radius:8px;font-size:16px;width:100%}
.ok{background:#d4f5df;padding:10px;border-radius:8px;margin-bottom:10px}label{font-size:14px}input[type=checkbox]{width:auto}</style></head><body>
<header><b>📱 لوحة تحكم تطبيق بلدنا</b><?php if(!empty($_SESSION['ok'])):?><a href="?logout">خروج</a><?php endif?></header><div class="w">
<?php if (empty($_SESSION['ok'])): ?>
<form method="post" class="card"><?php if(!file_exists($PW)):?><h3>إنشاء كلمة سر للوحة</h3><input type="password" name="newpass" placeholder="6 أحرف على الأقل">
<?php else:?><h3>تسجيل الدخول</h3><input type="password" name="pass" placeholder="كلمة السر"><?php endif?><button>دخول</button></form>
<?php else: ?>
<?php if($msg) echo "<div class=ok>$msg</div>"; ?>
<form method="post"><input type="hidden" name="save" value="1">
<div class="card"><h3>🎨 لون التطبيق</h3><input type="color" name="color" value="<?=e($c['color']??'#0B7A3E')?>" style="height:44px"></div>
<div class="card"><h3>📑 أزرار الشريط السفلي (حتى 5)</h3>
<?php $tabs=$c['tabs']??[]; for($i=0;$i<5;$i++): $t=$tabs[$i]??['title'=>'','url'=>'','on'=>true]; ?>
<div class="row"><input type="checkbox" name="t_on[<?=$i?>]" <?=!empty($t['on'])?'checked':''?>>
<input type="text" name="t_title[<?=$i?>]" value="<?=e($t['title'])?>" placeholder="الاسم" style="max-width:120px">
<input type="text" name="t_url[<?=$i?>]" value="<?=e($t['url'])?>" placeholder="https://kazzaz.site/..." dir="ltr"></div>
<?php endfor ?></div>
<div class="card"><h3>🔔 إشعار / إعلان للمستخدمين</h3>
<input name="n_title" value="<?=e($c['notice']['title']??'')?>" placeholder="العنوان">
<textarea name="n_text" rows="3" placeholder="نص الإشعار"><?=e($c['notice']['text']??'')?></textarea>
<input name="n_url" value="<?=e($c['notice']['url']??'')?>" placeholder="رابط يفتح عند الضغط (اختياري)" dir="ltr">
<label><input type="checkbox" name="n_send"> إرسال كإشعار جديد الآن</label></div>
<div class="card"><h3>⬆️ تحديث التطبيق</h3>
<div class="row"><input name="u_code" type="number" value="<?=e($c['update']['versionCode']??1)?>" placeholder="رقم الإصدار versionCode">
<input name="u_name" value="<?=e($c['update']['versionName']??'1.0')?>" placeholder="اسم الإصدار"></div>
<input name="u_apk" value="<?=e($c['update']['apk']??'')?>" placeholder="رابط ملف APK" dir="ltr">
<textarea name="u_log" rows="2" placeholder="ما الجديد"><?=e($c['update']['changelog']??'')?></textarea>
<label><input type="checkbox" name="u_force" <?=!empty($c['update']['force'])?'checked':''?>> تحديث إجباري</label></div>
<div class="card"><h3>🛠️ وضع الصيانة</h3><label><input type="checkbox" name="maint" <?=!empty($c['maintenance'])?'checked':''?>> إيقاف التطبيق مؤقتاً</label>
<input name="maint_text" value="<?=e($c['maintenanceText']??'')?>"></div>
<button>💾 حفظ</button></form>
<?php endif ?></div></body></html>
