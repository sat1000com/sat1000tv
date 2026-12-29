/* يعرض السعر بالعملة التي اختارها البائع في بطاقات الموقع وصفحة الإعلان */
(function () {
  var tr = document.documentElement.lang === 'tr', SYM = {SYP: tr ? 'Yeni SYP' : 'ل.س جديدة', TRY: '₺', USD: '$'}, at = {}, here = new URLSearchParams(location.search);
  var add = function (id, e) { if (id > 0 && e) (at[id] = at[id] || []).push(e); };
  document.querySelectorAll('a[href*="p=ad"]').forEach(function (a) { var m = /[?&]p=ad&(?:.*&)?id=(\d+)/.exec(a.getAttribute('href') || ''); if (m) add(+m[1], a.querySelector('.pr') || (a.closest('.ad') || a).querySelector('.pr')); });
  if (here.get('p') === 'ad') add(parseInt(here.get('id') || '0', 10), document.querySelector('.ad-head .pr'));
  var ids = Object.keys(at).slice(0, 80); if (!ids.length) return;
  fetch('app-money.php?ids=' + ids.join(',')).then(function (r) { return r.json(); }).then(function (j) { if (!j.ok) return;
    Object.keys(j.ads).forEach(function (id) { var m = j.ads[id], t = Number(m[1]).toLocaleString('en-US') + ' ' + SYM[m[0]] + ' ';
      at[id].forEach(function (e) { if (e.dataset.blm) return; e.dataset.blm = '1'; Array.from(e.childNodes).forEach(function (n) { if (!(n.nodeType === 1 && n.classList.contains('nego'))) n.remove(); }); e.insertBefore(document.createTextNode(t), e.firstChild); }); }); }).catch(function () {});
})();
