/* بلدنا: ما لا يستطيعه التنسيق وحده في شكل التطبيق. لا يحذف شيئاً من الصفحة */
(function () {
  if (!document.querySelector('link[href*="app-skin.css"]') || window.blSkin) return; window.blSkin = 1;
  var q = new URLSearchParams(location.search), p = q.get('p') || '', tr = document.documentElement.lang === 'tr';
  var el = function (t, c, h) { var e = document.createElement(t); if (c) e.className = c; if (h) e.innerHTML = h; return e; };
  var svg = function (d) { return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">' + d + '</svg>'; };
  var CLK = svg('<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>');
  // في التركية يقع اسم الدولة تحت قائمة الأعلى على الكمبيوتر، وهو مكتوب أصلاً في زر الدولة
  if (tr) document.head.appendChild(el('style', '', '@media(min-width:1000px){body:not(#_) .logo:not(.big) small{display:none}}'));
  // عدد الإعلانات رقماً في دائرة
  document.querySelectorAll('.tile .ct').forEach(function (e) { var n = (e.textContent.match(/[\d.,]+/) || [''])[0]; if (n) { e.title = e.textContent.trim(); e.textContent = n; if (n === '0') e.classList.add('z'); } });
  var grid = document.querySelector('.grid .ci-png'); grid = grid && grid.closest('.grid'); var home = !p || ['turkey', 'syria', 'germany', 'jordan', 'saudi', 'uae', 'kuwait', 'qatar', 'egypt', 'morocco', 'algeria', 'tunisia', 'lebanon', 'iraq', 'libya', 'home'].indexOf(p) >= 0;
  if (grid && home) {
    // لافتة وأزرار سريعة قبل الأقسام
    var top = el('div', 'sk-top'), quick = el('div', 'sk-q');
    quick.innerHTML = '<a href="index.php?p=search&sk=urgent">' + svg('<path d="M13 2 4 14h7l-1 8 9-12h-7z"/>') + (tr ? 'Acil satılık' : 'بيع عاجل') + '</a><a href="index.php?p=search&sk=24">' + CLK + (tr ? 'Son 24 saat' : 'آخر 24 ساعة') + '</a><a href="index.php?p=search&sk=48">' + CLK + (tr ? 'Son 48 saat' : 'آخر 48 ساعة') + '</a>';
    if (!document.querySelector('.banners')) top.appendChild(el('a', 'sk-ban', tr ? '<img src="assets/skin/banner-tr.webp" alt="En iyi fiyatlı araçlar">' : '<img src="assets/skin/banner.webp" alt="مركبات بأفضل الأسعار">')).href = 'index.php?p=cats&id=1'; else top.style.display = 'block';
    top.appendChild(quick); var t = grid.previousElementSibling; (t && t.classList.contains('sec-title') ? t : grid).before(top);
    // «عرض الكل» بجانب العنوانين
    var more = function (h, u) { if (h && h.classList.contains('sec-title') && !h.querySelector('a')) { var a = el('a', '', (tr ? 'Tümü' : 'عرض الكل') + ' ‹'); a.href = u; h.appendChild(a); } };
    more(t, 'index.php?p=cats'); var cards = document.querySelector('main .cards'); more(cards && cards.previousElementSibling, 'index.php?p=search');
  }
  // آخر 24 و48 ساعة، والبيع العاجل: فوق صفحة البحث نفسها
  var sk = p === 'search' ? q.get('sk') : '', box = document.querySelector('main .cards');
  var title = function (s) { var h = document.querySelector('main h1'); if (h) h.textContent = s; };
  var empty = function (s) { var e = el('div', 'empty'); e.textContent = s; box.before(e); };
  if (box && (sk === '24' || sk === '48')) {
    var left = 0; title(tr ? 'Son ' + sk + ' saat' : 'إعلانات آخر ' + sk + ' ساعة');
    Array.prototype.slice.call(box.children).forEach(function (c) { var s = c.textContent, m = s.match(/قبل\s*(\d+)?\s*(يوم|أسبوع|شهر|سنة)|(\d+)\s*(gün|hafta|ay|yıl)/), d = m ? (/يوم|gün/.test(m[2] || m[4]) ? parseInt(m[1] || m[3] || '1', 10) : 99) : 0; if (d >= (sk === '24' ? 1 : 2)) c.remove(); else left++; });
    if (!left) empty(tr ? 'Bu sürede yeni ilan yok' : 'لا إعلانات جديدة في هذه المدة');
  }
  if (box && sk === 'urgent') {
    title(tr ? '⚡ Acil satılık' : '⚡ بيع عاجل'); document.querySelectorAll('main .pager').forEach(function (e) { e.remove(); }); box.textContent = '';
    fetch('app-urgent.php?list=1').then(function (r) { return r.json(); }).then(function (j) { (j.items || []).forEach(function (x) {
      var a = el('a', 'card', '<div class="thumb"><img loading="lazy" alt=""></div><div class="card-b"><div class="ct"></div><div class="pr"></div><div class="meta"><span></span></div></div>');
      a.href = 'index.php?p=ad&id=' + parseInt(x.id, 10); a.querySelector('img').src = x.i || 'assets/noimg.svg'; a.querySelector('.ct').textContent = x.t; a.querySelector('.pr').textContent = x.p; a.querySelector('.meta span').textContent = x.c; box.appendChild(a); });
      if (!box.children.length) empty(tr ? 'Şu an acil ilan yok' : 'لا إعلانات عاجلة الآن'); }).catch(function () { empty(tr ? 'Bağlantı kurulamadı' : 'تعذّر الاتصال'); });
  }
  // علم دولة الإعلان فوق صورته
  // عنصر عادي لا صورة، وكل قياساته مثبّتة عليه: تنسيق الموقع يكبّر كل صورة داخل البطاقة
  var flag = function (box, src, big) { var n = document.createElement('i'), st = {position: 'absolute', display: 'block', width: big ? '44px' : '32px', height: big ? '30px' : '22px', 'min-width': '0', 'max-width': 'none', 'min-height': '0', margin: '0', padding: '0', 'box-sizing': 'border-box', border: '2px solid #fff', 'border-radius': '6px', background: '#fff center/100% 100% no-repeat', 'background-image': 'url("' + src.replace(/["\\]/g, '') + '")', 'box-shadow': '0 2px 7px rgba(0,0,0,.4)', 'z-index': '3', 'pointer-events': 'none', transform: 'none', 'inset-inline-start': '8px', 'inset-inline-end': 'auto', top: big ? '12px' : 'auto', bottom: big ? 'auto' : '8px'};
    for (var k in st) n.style.setProperty(k, st[k], 'important'); n.className = 'sk-fl'; n.setAttribute('aria-hidden', 'true'); if (getComputedStyle(box).position === 'static') box.style.position = 'relative'; box.appendChild(n); };
  var flags = function () { document.querySelectorAll('.card').forEach(function (c) { var f = c.querySelector('.meta img.flag'), t = c.querySelector('.thumb'); if (f && t && !t.querySelector('.sk-fl')) flag(t, f.src, false); });
    var g = document.querySelector('main .gallery'), f = document.querySelector('.ad-head .meta img.flag'); if (g && f && !g.querySelector('.sk-fl')) flag(g, f.src, true); };
  flags(); new MutationObserver(flags).observe(document.querySelector('main') || document.body, {childList: true, subtree: true});
  // صفحة الإعلان على الحاسوب: عمودان
  var hd = document.querySelector('main .ad-head');
  if (hd && matchMedia('(min-width:1000px)').matches) {
    var par = hd.parentElement, wrap = el('div', 'sk-ad'), a = el('div'), b = el('div'), kids = Array.prototype.slice.call(par.children), i = kids.findIndex(function (k) { return k.classList.contains('gallery') || k.querySelector('.gallery'); }); if (i < 0 || i > kids.indexOf(hd)) i = kids.indexOf(hd);
    kids[i].before(wrap); wrap.append(a, b); b.appendChild(hd);
    for (; i < kids.length; i++) { var k = kids[i]; if (k === hd) continue; if (k.classList.contains('sec-title') && kids[i + 1] && kids[i + 1].classList.contains('cards')) { i++; continue; } if (k.classList.contains('sticky-cta')) { hd.after(k); continue; } if (/^(SCRIPT|STYLE)$/.test(k.tagName)) continue; (k.querySelector('.seller') ? b : a).appendChild(k); }
  }
  // البريد لا يظهر في بطاقات الأعضاء
  if (p !== 'profile') document.querySelectorAll('.pinfo .pi, .pcard .pi').forEach(function (e) { var v = e.querySelector('.pi-v'); if (v && (v.querySelector('[data-cfemail], .__cf_email__') || /\S@\S+\.\S/.test(v.textContent))) e.remove(); });
  // تصميم صفحة الإعلان: بعد ترتيب العمودين
  if (hd && p === 'ad') { var ad = document.createElement('script'); ad.src = 'app-ad.php'; document.head.appendChild(ad); }
})();
