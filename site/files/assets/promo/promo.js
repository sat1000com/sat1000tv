(function(){var b=document.getElementById('sh');if(!b)return;b.addEventListener('click',function(){var d=b.dataset;
if(navigator.share){navigator.share({title:d.t,text:d.d,url:d.u}).catch(function(){});return}
var ok=function(){b.textContent='تم نسخ الرابط ✓'};if(navigator.clipboard)navigator.clipboard.writeText(d.u).then(ok,function(){window.prompt('انسخ الرابط',d.u)});else window.prompt('انسخ الرابط',d.u)})})();
