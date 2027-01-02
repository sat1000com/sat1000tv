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
  // «مزاج» في الشريط مكان الأقسام كما في التطبيق، وبجانبها على الحاسوب. والأقسام في الرئيسية وفي القائمة
  (function () { var en = false, page = /\/mood\.php$/.test(location.pathname) || q.get('mood') === '1'; try { var lm = localStorage.getItem('bl_lang'); en = tr && (lm === 'en' || (!lm && /^en\b/i.test(navigator.language || ''))); } catch (e) {} var name = en ? 'Mood' : tr ? 'Ruh hali' : 'مزاج', nav = document.querySelector('nav.bottom'), cat = nav && nav.querySelector('a[href*="p=cats"]');
    document.head.appendChild(el('style', '', 'body:not(#_) nav.bottom a.sk-md{position:relative;--ni:url("data:image/svg+xml,<svg xmlns=\'http://www.w3.org/2000/svg\' viewBox=\'0 0 24 24\' fill=\'none\' stroke=\'black\' stroke-width=\'1.9\' stroke-linecap=\'round\' stroke-linejoin=\'round\'><circle cx=\'12\' cy=\'12\' r=\'9\'/><path d=\'M8 14c1 2 2.500 3 4 3s3-1 4-3M9 9.500h.01M15 9.500h.01\'/></svg>")}body:not(#_) nav.bottom a.sk-md b{position:absolute;top:-4px;inset-inline-start:50%;margin-inline-start:5px;background:#f6d58a;color:#2a0a0d;border-radius:99px;font-size:11px;padding:0 6px;line-height:1.6}@media(max-width:1299px){body:not(#_) nav.bottom a.sk-cat{display:none}}@media(min-width:1000px) and (max-width:1219px){body:not(#_) nav.bottom{gap:15px;transform:none}body:not(#_) nav.bottom a{font-size:14.5px;gap:5px}body:not(#_) nav.bottom a.plus{padding:8px 14px}}'));
    if (nav && !nav.querySelector('.sk-md')) { var a = el('a', 'sk-md' + (page ? ' on' : '')); a.href = 'mood.php'; a.setAttribute('translate', 'no'); a.textContent = name; if (page) nav.querySelectorAll('a.on').forEach(function (x) { if (x !== a) x.classList.remove('on'); }); if (cat) { cat.classList.add('sk-cat'); cat.after(a); } else nav.insertBefore(a, nav.children[1] || null);
      var show = function (n) { var b = a.querySelector('b'); if (b) b.remove(); if (n > 0) a.appendChild(el('b', '', n > 99 ? '99+' : String(parseInt(n, 10)))); }; window.blMoodN = function (n) { show(n); try { sessionStorage.setItem('bl_mz', Date.now() + ':' + n); } catch (e) {} };
      if (!nav.querySelector('a[href*="p=login"]') && !page) { var c = (function () { try { return (sessionStorage.getItem('bl_mz') || '').split(':'); } catch (e) { return []; } })(); if (c.length === 2 && Date.now() - c[0] < 90000) show(parseInt(c[1], 10)); else fetch('app-mood.php?do=state', {credentials: 'same-origin'}).then(function (r) { return r.json(); }).then(function (j) { if (j.ok) window.blMoodN((j.req || 0) + (j.new || 0)); }).catch(function () {}); } }
    var side = document.querySelector('aside nav a[href*="p=cats"]'); if (side && !document.querySelector('aside nav .sk-md')) { var s = side.cloneNode(false); s.removeAttribute('id'); s.classList.remove('on'); s.classList.add('sk-md'); s.href = 'mood.php'; s.setAttribute('translate', 'no'); s.textContent = '😊 ' + (en ? 'Baladna Mood' : tr ? 'Baladna Ruh Hali' : 'مزاج بلدنا'); side.after(s); }
    // احتياط: إن لم تُبنَ الصفحة في الخادم نضع المنتدى هنا
    if (q.get('mood') === '1' && !document.getElementById('mz')) { var m = document.querySelector('main'); if (m) { m.textContent = ''; var r = el('div'); r.id = 'mz'; r.setAttribute('translate', 'no'); m.appendChild(r); var l = el('link'); l.rel = 'stylesheet'; l.href = 'assets/app-mood.css?v=3'; document.head.appendChild(l); var j = el('script'); j.src = 'assets/app-mood.js?v=3'; document.head.appendChild(j); } }
  })();
  // NEW: قسم أو فرع نزل فيه إعلان خلال يومين ولم يفتحه الزائر بعد. شارة فوق الزاوية لا تغيّر المقاس
  (function () { var of = function (u) { var m = (u || '').match(/[?&]p=(?:cats&id|search&cat)=(\d+)$/); return m ? m[1] : null; }, all = [].slice.call(document.querySelectorAll('main a[href]')).filter(function (a) { return of(a.getAttribute('href')) && !a.closest('.crumbs,.sk-top,.sk-q,.card,.pager'); }), here = p === 'cats' ? q.get('id') : p === 'search' ? q.get('cat') : null; if (!all.length && !here) return;
    var cc = {turkey: 'tr', syria: 'sy', germany: 'de', jordan: 'jo', saudi: 'sa', uae: 'ae', kuwait: 'kw', qatar: 'qa', egypt: 'eg', morocco: 'ma', algeria: 'dz', tunisia: 'tn', lebanon: 'lb', iraq: 'iq', libya: 'ly'}[p] || '', seen = {}; try { seen = JSON.parse(localStorage.getItem('bl_seen') || '{}') || {}; } catch (e) {}
    var show = function (o) { if (here && o[here] && o[here][0] > (seen[here] || 0)) { seen[here] = o[here][0]; try { localStorage.setItem('bl_seen', JSON.stringify(seen)); } catch (e) {} }
      all.forEach(function (a) { var c = of(a.getAttribute('href')), x = o[c]; if (c === here || !x || !x[1] || x[0] <= (seen[c] || 0) || a.querySelector('.sk-new') || a.offsetHeight < 40) return; if (getComputedStyle(a).position === 'static') a.style.position = 'relative'; var n = el('i', 'sk-new'); n.textContent = 'NEW'; n.setAttribute('translate', 'no'); a.appendChild(n); }); };
    document.head.appendChild(el('style', '', 'body:not(#_) .sk-new{position:absolute!important;top:5px;inset-inline-start:6px;z-index:2;margin:0;padding:0 5px;width:auto;height:auto;font:800 9.5px/14px Tajawal,Cairo,sans-serif;letter-spacing:.3px;color:#fff;background:linear-gradient(#f0304e,#b80f2b);border:1px solid #f6dc93;border-radius:7px;pointer-events:none}'));
    var k = 'bl_hot' + cc, s = null; try { s = JSON.parse(sessionStorage.getItem(k) || 'null'); } catch (e) {} if (s && Date.now() - s.at < 60000) return show(s.o); fetch('app-cards.php?hot=1&cc=' + cc).then(function (r) { return r.json(); }).then(function (j) { var o = j.order || {}; try { sessionStorage.setItem(k, JSON.stringify({at: Date.now(), o: o})); } catch (e) {} show(o); }).catch(function () {}); })();
  // البريد لا يظهر في بطاقات الأعضاء
  if (p !== 'profile') document.querySelectorAll('.pinfo .pi, .pcard .pi').forEach(function (e) { var v = e.querySelector('.pi-v'); if (v && (v.querySelector('[data-cfemail], .__cf_email__') || /\S@\S+\.\S/.test(v.textContent))) e.remove(); });
  // تصميم صفحة الإعلان: بعد ترتيب العمودين
  if (hd && p === 'ad') { var ad = document.createElement('script'); ad.src = 'app-ad.php'; document.head.appendChild(ad); }
})();
