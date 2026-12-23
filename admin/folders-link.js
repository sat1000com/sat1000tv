// يربط لوحة التحكم الرئيسية بصفحة المجلدات
(function(){
  function addBtn(){
    var nav=document.querySelector('nav');if(!nav||nav.querySelector('.fl-btn'))return;
    var b=document.createElement('button');b.className='fl-btn';b.textContent='📁 المجلدات';
    b.style.cssText='background:linear-gradient(135deg,#f3d77a,#d9b44a);color:#1a1300;font-weight:700;border:0;border-radius:10px;padding:8px 14px;cursor:pointer';
    b.onclick=function(){location.href='folders.html'};
    nav.insertBefore(b,nav.firstChild);
    var d=document.createElement('button');d.className='fl-dev';d.textContent='📺 الأجهزة والباقات';d.style.cssText=b.style.cssText;
    d.onclick=function(){location.href='devices.html'};nav.insertBefore(d,b.nextSibling);
  }
  // إذا حُفظت المجلدات من صفحة المجلدات بعد فتح هذه اللوحة: نبّه حتى لا تُحفظ بيانات قديمة فوقها
  var opened=Date.now();
  function check(){
    var t=0;try{t=+localStorage.getItem('foldersSavedAt')||0}catch(e){}
    if(t>opened&&!document.getElementById('fl-bar')){
      var d=document.createElement('div');d.id='fl-bar';
      d.style.cssText='position:fixed;top:0;left:0;right:0;z-index:9999;background:#c0392b;color:#fff;padding:12px;text-align:center;font:600 15px Tahoma;cursor:pointer';
      d.textContent='📁 تم تعديل المجلدات من صفحة المجلدات — اضغط هنا لإعادة تحميل اللوحة قبل الحفظ';
      d.onclick=function(){location.reload()};document.body.appendChild(d);
    }
  }
  // after any «حفظ» in the panel: tell every device to refresh now (Firebase) — fcm.php only sends if config.json really changed
  document.addEventListener('click',function(e){var b=e.target.closest&&e.target.closest('button');if(!b||!/حفظ|نشر/.test(b.textContent))return;
    [5000,20000].forEach(function(t){setTimeout(function(){fetch('fcm.php?act=sync').catch(function(){})},t)});},true);
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',addBtn);else addBtn();
  setTimeout(addBtn,1500);
  window.addEventListener('focus',check);window.addEventListener('storage',check);
})();
