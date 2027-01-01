/* الإنكليزية للموقع: صفحات الموقع تصل بالتركية، وهنا تُترجم القوائم والأقسام والمدن والمواصفات.
   ما كتبه الناس في إعلاناتهم يبقى كما هو. يُحمّل هذا الملف لمن لغته إنكليزية فقط */
(function () {
  if (window.blEnOn) return; window.blEnOn = 1;
  var W = {}, L = /[A-Za-z\u00C0-\u024F\u0600-\u06FF]/, seen = new WeakMap(), LAND = ['Türkiye', 'Suriye', 'Almanya', 'Ürdün', 'S. Arabistan', 'Suudi Arabistan', 'BAE', 'Birleşik Arap Emirlikleri', 'Kuveyt', 'Katar', 'Mısır', 'Fas', 'Cezayir', 'Tunus', 'Lübnan', 'Irak', 'Libya'];
  var U = {dakika: 'min', dk: 'min', saat: 'h', sa: 'h', 'gün': 'day', hafta: 'week', ay: 'month', 'yıl': 'year', saniye: 'sec'}, N = {ilan: 'ad', 'sonuç': 'result', yorum: 'comment', oy: 'vote', 'fotoğraf': 'photo', yeni: 'new'};
  function many(n, u) { return n + ' ' + u + (n === '1' || /^(min|h|sec|new)$/.test(u) ? '' : 's'); }
  function w(s) { return Object.prototype.hasOwnProperty.call(W, s) ? W[s] : null; }
  function tx(s, d) { var m, x, p, q, i; if (!L.test(s)) return null; if ((x = w(s)) !== null) return x; if (d > 4) return null;
    if ((m = /^([^\p{L}\p{N}]*)([\s\S]*?)([^\p{L}\p{N})?!.]*)$/u.exec(s)) && m[2] && m[2].length < s.length && (x = tx(m[2], d + 1)) !== null) return m[1] + x + m[3];
    if ((m = /^(\d+) (dakika|dk|saat|sa|gün|hafta|ay|yıl|saniye) önce$/.exec(s))) return many(m[1], U[m[2]]) + ' ago';
    if ((m = /^([\d.,+]+) (ilan|sonuç|yorum|oy|fotoğraf|yeni)$/.exec(s))) return many(m[1], N[m[2]]);
    if ((m = /^(\d{4}-\d\d?) tarihinden beri üye$/.exec(s))) return 'Member since ' + m[1];
    if ((m = /^5 üzerinden ([\d.,]+)(?: \((\d+) oy\))?$/.exec(s))) return m[1] + ' out of 5' + (m[2] ? ' (' + many(m[2], 'vote') + ')' : '');
    if ((m = /^Şu an çevrimiçi: (\d+) \(Üye (\d+)\)$/.exec(s))) return 'Online now: ' + m[1] + ' (members ' + m[2] + ')';
    if ((m = /^24 saatlik ziyaret: (.+)$/.exec(s))) return 'Visits in 24 hours: ' + m[1];
    if ((m = /^Tekil ziyaretçi: (.+)$/.exec(s))) return 'Unique visitors: ' + m[1];
    if ((m = /^Son (\d+) saat$/.exec(s))) return 'Last ' + m[1] + ' hours';
    if ((m = /^Son görülme (.+)$/.exec(s))) return 'Last seen ' + (tx(m[1], d + 1) || m[1]);
    if ((m = /^(.+) sitesi$/.exec(s)) && (x = tx(m[1], d + 1) || (LAND.indexOf(m[1]) >= 0 ? m[1] : null))) return x + ' site';
    if ((m = /^≈ ([\d.,]+) Yeni SYP$/.exec(s))) return '≈ ' + m[1] + ' new SYP';
    if ((m = /^([\d.,]+) Yeni SYP$/.exec(s))) return m[1] + ' new SYP';
    if ((m = /^(?:🌐 )?Dil$/.exec(s))) return 'Language';
    if ((m = /^(.+) ilanları$/.exec(s))) return (x = tx(m[1], d + 1)) ? x + ' ads' : 'Ads by ' + m[1];
    var S = [' · ', ' — ', ' › ']; for (i = 0; i < 3; i++) if (s.indexOf(S[i]) >= 0) { p = s.split(S[i]); q = p.map(function (y) { return tx(y, d + 1); }); if (q.some(function (y) { return y !== null; })) return p.map(function (y, j) { return q[j] === null ? y : q[j]; }).join(S[i]); }
    S = [': ', ', ', '، ']; for (i = 0; i < 3; i++) if (s.indexOf(S[i]) >= 0) { q = s.split(S[i]).map(function (y) { var z = tx(y, d + 1); return z === null && !L.test(y) ? y : z; }); if (q.every(function (y) { return y !== null; })) return q.join(i ? ', ' : ': '); }
    for (i = 0; i < LAND.length; i++) if (s.indexOf(LAND[i] + ' ') === 0) { x = s.slice(LAND[i].length + 1); return (w(LAND[i]) || LAND[i]) + ' ' + (tx(x, d + 1) || x); }
    if ((m = /^بلدنا (.+)$/.exec(s))) return 'Baladna ' + (tx(m[1], d + 1) || m[1]);
    if ((m = /^(.*) · TR$/.exec(s))) return (tx(m[1], d + 1) || m[1]) + ' · EN';
    return null; }
  function T(s) { if (!s || s.length > 260) return null; var m = /^(\s*)([\s\S]*?)(\s*)$/.exec(s), c = m[2].replace(/\s+/g, ' '), r = tx(c, 0); if (/ · TR\b/.test(c)) r = (r || c).replace(/ · TR\b/, ' · EN'); return r === null || r === c ? null : m[1] + r + m[3]; }
  // نص الوصف والتعليقات والرسائل كتبه الناس، فلا نمسه
  var SKIP = '[translate=no],script,style,textarea,.ad-body,.desc,.bs-t,.msg,.bubble,[contenteditable]';
  function one(n) { var p = n.parentElement; if (!p || p.closest(SKIP) || seen.get(n) === n.nodeValue) return; var r = n.nodeValue.trim() === 'Ara' && p.closest('a[href^="tel:"]') ? 'Call' : T(n.nodeValue); if (r !== null) n.nodeValue = r; seen.set(n, n.nodeValue); }
  function attrs(e) { ['placeholder', 'aria-label', 'title', 'alt'].forEach(function (a) { var v = e.getAttribute(a), r = v && T(v); if (r) e.setAttribute(a, r); }); if (e.tagName === 'INPUT' && /^(submit|button)$/.test(e.type)) { var r = T(e.value); if (r) e.value = r; } if (e.tagName === 'IMG' && /banner-tr\.webp/.test(e.src)) e.src = e.src.replace('banner-tr', 'banner-en'); }
  function walk(root) { if (root.nodeType === 3) return one(root); if (root.nodeType !== 1 || root.matches('script,style')) return; attrs(root); root.querySelectorAll('[placeholder],[aria-label],[title],[alt],input[type=submit],input[type=button]').forEach(attrs); var t = document.createTreeWalker(root, 4), l = [], n; while ((n = t.nextNode())) l.push(n); l.forEach(one); }
  function run() { document.body.setAttribute('lang', 'en'); walk(document.body); var r = T(document.title); if (r) document.title = r;
    new MutationObserver(function (l) { l.forEach(function (m) { if (m.type === 'characterData') one(m.target); else if (m.type === 'attributes') attrs(m.target); else m.addedNodes.forEach(walk); }); }).observe(document.body, {childList: true, subtree: true, characterData: true, attributes: true, attributeFilter: ['placeholder', 'aria-label', 'title']}); document.documentElement.style.visibility = ''; }
  var box = window.blEnMine || {}; window.blEnT = T;
  fetch('assets/app-en.json?v=2').then(function (r) { return r.json(); }).then(function (j) { W = j; for (var k in box) W[k] = box[k]; run(); }).catch(function () { document.documentElement.style.visibility = ''; });
})();
