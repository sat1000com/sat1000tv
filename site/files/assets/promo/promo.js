(function(){var b=document.getElementById('sh');if(!b)return;b.addEventListener('click',function(){var d=b.dataset;
if(navigator.share){navigator.share({title:d.t,text:d.d,url:d.u}).catch(function(){});return}
var ok=function(){b.textContent=d.ok};if(navigator.clipboard)navigator.clipboard.writeText(d.u).then(ok,function(){window.prompt(d.t,d.u)});else window.prompt(d.t,d.u)})})();
