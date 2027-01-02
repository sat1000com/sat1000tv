/* بطاقة «حمّل التطبيق» لزوار أندرويد. تنتظر رسالة الكوكيز، ولا تقاطع الدخول أو النشر أو المحادثة */
/* بيانات الإعلان لمحركات البحث: السعر والصورة والتوفر، فيظهر السعر في نتيجة البحث. تعمل لبرامج المحركات أيضاً */
(function () { try { if (new URLSearchParams(location.search).get('p') !== 'ad') return; var old = Array.prototype.map.call(document.querySelectorAll('script[type="application/ld+json"]'), function (e) { return e.textContent; }).join(''); if (/"(Product|Vehicle|Car|Offer)"/.test(old)) return;
  var h = document.querySelector('.ad-head h1'), p = document.querySelector('.ad-head .pr'); if (!h || !p) return; var raw = p.textContent, n = (raw.match(/\d[\d.,]*/) || [''])[0].replace(/,/g, ''), cur = /\$/.test(raw) ? 'USD' : /₺|TL|ل\.ت/.test(raw) ? 'TRY' : /€/.test(raw) ? 'EUR' : /ل\.س|SYP/.test(raw) ? 'SYP' : '';
  if (!(parseFloat(n) > 0) || !cur) return; var im = []; document.querySelectorAll('.gallery img').forEach(function (e) { if (e.src && im.indexOf(e.src) < 0 && im.length < 6) im.push(e.src); }); var d = document.querySelector('main .desc'), t = h.cloneNode(true); t.querySelectorAll('.pill').forEach(function (e) { e.remove(); });
  var id = new URLSearchParams(location.search).get('id'), j = {'@context': 'https://schema.org', '@type': 'Product', name: t.textContent.trim(), sku: String(id), description: (d ? d.textContent : t.textContent).replace(/\s+/g, ' ').trim().slice(0, 500), offers: {'@type': 'Offer', price: n, priceCurrency: cur, availability: 'https://schema.org/InStock', url: location.origin + location.pathname + '?p=ad&id=' + id}}; if (im.length) j.image = im;
  var e = document.createElement('script'); e.type = 'application/ld+json'; e.textContent = JSON.stringify(j); document.head.appendChild(e); } catch (e) {} })();
(function () { var l = document.createElement('link'); l.rel = 'alternate'; l.type = 'application/rss+xml'; l.title = 'بلدنا'; l.href = 'app-seo.php?feed=1'; document.head.appendChild(l); })();
/* البقاء مسجّلاً: إن مسحت الاستضافة الجلسة نعيدها بهدوء، ولا يبطل ذلك إلا حين يخرج العضو بنفسه */
(function () { try { if (/BaladnaApp|bot|crawl|spider/i.test(navigator.userAgent)) return;
  var has = /(?:^|; )bl_in=1/.test(document.cookie), call = function (o) { o.web = '1'; return fetch('app-stay.php', {method: 'POST', credentials: 'same-origin', keepalive: true, body: new URLSearchParams(o)}).then(function (r) { return r.json(); }); };
  var outs = document.querySelectorAll('form[action*="p=logout"],a[href*="p=logout"]'), guest = !outs.length && document.querySelector('a[href$="p=login"]'), tok = document.querySelector('input[name="_csrf"]');
  if (guest && has) { var last = parseInt(sessionStorage.getItem('bl_back') || '0', 10); if (Date.now() - last < 6e4) return; sessionStorage.setItem('bl_back', String(Date.now())); call({do: 'back'}).then(function (j) { if (j.ok) location.reload(); }).catch(function () {}); return; }
  if (!outs.length) return;
  if (tok && (!has || Date.now() - parseInt(localStorage.getItem('bl_kept') || '0', 10) > 6048e5)) call({do: 'keep', _csrf: tok.value}).then(function (j) { if (j.ok) localStorage.setItem('bl_kept', String(Date.now())); }).catch(function () {});
  var free = false, leave = function (what, then) { var t = setTimeout(go, 2500), d = false; function go() { if (d) return; d = true; clearTimeout(t); free = true; then(); } call(what).then(go, go); };
  outs.forEach(function (e) { if (e.tagName === 'A') e.addEventListener('click', function (v) { if (free) return; v.preventDefault(); leave({do: 'drop'}, function () { location.href = e.href; }); }); });
  document.addEventListener('submit', function (v) { var f = v.target, a = f.getAttribute('action') || '', by = v.submitter; if (free) return; var all = /session/i.test(a + location.search) && /خروج|إنهاء|إلغاء|Çıkış|Kapat|Sonlandır/i.test((by || f).textContent); if (!/p=logout/.test(a) && !all) return; v.preventDefault(); leave(all && tok ? {do: 'dropall', _csrf: tok.value} : {do: 'drop'}, function () { if (f.requestSubmit) f.requestSubmit(by || undefined); else f.submit(); }); }, true);
} catch (e) {} })();
/* دخل بحسابه بعد أن فتح رابط استلام إعلان: نعيده إلى صفحة الاستلام */
(function () { try { if (/(?:^|; )bl_claim=[a-f0-9]{48}/.test(document.cookie) && !document.querySelector('a[href$="p=login"]') && ['login', 'register', 'google'].indexOf(new URLSearchParams(location.search).get('p') || '') < 0) location.replace('app-claim.php'); } catch (e) {} })();
/* الإنكليزية: لمن لغة جهازه إنكليزية، أو اختارها من القائمة. صفحات الموقع تُطلب بالتركية وتُترجم هنا */
(function () { try {
  var ua = navigator.userAgent; if (/bot|crawl|spider|lighthouse|slurp|preview|BaladnaApp/i.test(ua) || (navigator.webdriver && !window.blTest)) return;
  var get = function (k) { try { return localStorage.getItem(k) || ''; } catch (e) { return ''; } }, put = function (k, v) { try { localStorage.setItem(k, v); } catch (e) {} };
  var mode = get('bl_lang'), want = mode === 'en' || (!mode && /^en\b/i.test(navigator.language || '')), root = document.documentElement, to = function (l) { return fetch('index.php?p=lang&to=' + l, {credentials: 'same-origin'}); };
  var start = function (o) { if (!o.on) return;
    // «English» بجانب رابط اللغة، وعند تشغيلها رابطا العربية والتركية
    document.querySelectorAll('a[href*="p=lang"]').forEach(function (a) { var two = a.parentNode.querySelectorAll('a[href*="p=lang"]').length > 1, mine = a.href.match(/to=(ar|tr)/);
      // قائمة فيها رابطا العربية والتركية معاً: نضيف الإنكليزية مرة واحدة فقط
      if (two && mine) { a.addEventListener('click', function () { put('bl_lang', mine[1]); }); if (mine[1] === 'ar' || a.parentNode.querySelector('.bl-en')) return; var g = a.cloneNode(false); g.removeAttribute('id'); g.classList.add('bl-en'); g.href = '#'; g.setAttribute('translate', 'no'); g.textContent = want ? 'English ✓' : 'English'; g.onclick = function (e) { e.preventDefault(); if (want) return; put('bl_lang', 'en'); (root.lang === 'tr' ? Promise.resolve() : to('tr')).then(function () { location.reload(); }); }; a.parentNode.insertBefore(g, a.nextSibling); if (want) a.textContent = a.textContent.replace(/\s*✓/, ''); return; }
      var en = a.cloneNode(false), other = /to=tr/.test(a.href) ? 'tr' : 'ar'; en.removeAttribute('id'); en.href = '#'; en.setAttribute('translate', 'no');
      if (!want) { en.textContent = '🌐 English'; en.onclick = function (e) { e.preventDefault(); put('bl_lang', 'en'); (root.lang === 'tr' ? Promise.resolve() : to('tr')).then(function () { location.reload(); }); }; a.addEventListener('click', function () { put('bl_lang', other); }); }
      else { a.addEventListener('click', function () { put('bl_lang', other); }); en.textContent = other === 'ar' ? '🌐 Türkçe' : '🌐 العربية'; en.onclick = function (e) { e.preventDefault(); var l = other === 'ar' ? 'tr' : 'ar'; put('bl_lang', l); to(l).then(function () { location.reload(); }); }; }
      a.parentNode.insertBefore(en, a.nextSibling); });
    if (!want) return;
    if (root.lang !== 'tr') { if (sessionStorage.getItem('bl_sw')) return; sessionStorage.setItem('bl_sw', '1'); to('tr').then(function () { location.reload(); }); return; }
    sessionStorage.removeItem('bl_sw'); window.blEnMine = o.w || {}; var j = document.createElement('script'); j.src = 'assets/app-en.js?v=2'; document.head.appendChild(j); };
  var c = null; try { c = JSON.parse(sessionStorage.getItem('bl_en') || 'null'); } catch (e) {} if (c && Date.now() - c.at < 6e5) return start(c);
  fetch('app-lang.php', {credentials: 'same-origin'}).then(function (r) { return r.json(); }).then(function (o) { if (!o.ok) return; try { sessionStorage.setItem('bl_en', JSON.stringify({at: Date.now(), on: o.on, w: o.w})); } catch (e) {} start(o); }).catch(function () {});
} catch (e) {} })();
/* شكل التطبيق للموقع، إن فعّله المدير */
(function () { if (!document.querySelector('link[href*="app-skin.css"]')) return; var s = document.createElement('script'); s.src = 'assets/app-skin.js?v=11'; document.head.appendChild(s); })();
/* عملة البائع في الأسعار */
(function () { var m = document.createElement('script'); m.src = 'assets/app-money.js?v=4'; document.head.appendChild(m); })();
/* عدّاد الزوار: رقم عشوائي للمتصفح لا يحمل أي معلومة عن صاحبه */
(function () { try {
  if (navigator.webdriver || /bot|crawl|spider|lighthouse|BaladnaApp/i.test(navigator.userAgent)) return;
  var v = localStorage.getItem('bl_vid') || ''; if (!/^[a-f0-9]{32}$/.test(v)) { v = Array.from(crypto.getRandomValues(new Uint8Array(16)), function (b) { return ('0' + b.toString(16)).slice(-2); }).join(''); localStorage.setItem('bl_vid', v); }
  var q = new URLSearchParams(location.search), g = q.get('p') || (/\/(index\.php)?$/.test(location.pathname) ? 'home' : ''), i = q.get('id') || q.get('cat') || '';
  function hit() { try { var now = g + i, last = parseInt(sessionStorage.getItem('bl_vt') || '0', 10); if (document.hidden || (sessionStorage.getItem('bl_vp') === now && Date.now() - last < 18e4)) return;
    sessionStorage.setItem('bl_vt', String(Date.now())); sessionStorage.setItem('bl_vp', now); fetch('app-stats.php', {method: 'POST', credentials: 'same-origin', keepalive: true, body: new URLSearchParams({v: v, s: 'web', g: g, i: i, t: document.title})}).catch(function () {}); } catch (e) {} }
  hit(); setInterval(hit, 24e4); document.addEventListener('visibilitychange', hit);
} catch (e) {} })();
/* التعليقات والإعجابات في صفحة الإعلان (ملف مستقل) */
if (new URLSearchParams(location.search).get('p') === 'ad') { var blSoc = document.createElement('script'); blSoc.src = 'assets/app-social.js?v=3'; document.head.appendChild(blSoc); }
(function () {
  var q = new URLSearchParams(location.search), test = q.get('app_popup') === '1', KEY = 'bl_app_card', DAY = 864e5;
  var ls = function (k, v) { try { if (v === undefined) return localStorage.getItem(k); localStorage.setItem(k, v); } catch (e) { return null; } };
  var ss = function (k, v) { try { if (v === undefined) return sessionStorage.getItem(k); sessionStorage.setItem(k, v); } catch (e) { return null; } };
  if (!test) {
    var ua = navigator.userAgent;
    if (!/Android/i.test(ua) || /bot|crawl|spider|lighthouse|BaladnaApp/i.test(ua) || navigator.webdriver) return;
    if (matchMedia('(display-mode: standalone)').matches || /^android-app:/.test(document.referrer)) return;
    if (['login', 'register', 'post', 'chat', 'messages', 'account', 'profile', 'google', 'contact', 'delete-account'].indexOf(q.get('p') || '') >= 0) return;
    if (parseInt(ls(KEY) || '0', 10) > Date.now()) return;
    // القادم من محرك بحث يقرأ صفحته الأولى دون مقاطعة
    var n = parseInt(ss('bl_app_n') || '0', 10) + 1; ss('bl_app_n', String(n));
    if (n === 1 && /\/\/([a-z0-9-]+\.)*(google|bing|yandex|yahoo|duckduckgo)\./i.test(document.referrer)) return;
  }
  var tr = document.documentElement.lang === 'tr';
  var T = tr ? {t: 'Baladna uygulamada daha güzel', s: 'Daha iyi bir deneyim için uygulamayı ücretsiz indirin', a: 'Daha hızlı', b: 'Mesaj bildirimi', c: 'Favorileriniz', go: 'Uygulamayı indir', no: 'Sitede devam et', d: 'İndirme başladı', ds: 'Üç adımda uygulama telefonunuzda', s1: 'İndirme bildiriminden <b dir="ltr">Baladna.apk</b> dosyasını açın', s2: 'Telefon sorarsa tarayıcıya izin verin: «Bu kaynağa izin ver»', s3: '«Yükle» ve ardından «Aç» düğmesine basın', re: 'Yeniden indir', bk: 'Siteye dön'}
    : {t: 'بلدنا أجمل في التطبيق', s: 'حمّل التطبيق مجاناً لمشاهدة أفضل', a: 'تصفح أسرع', b: 'تنبيه بالرسائل', c: 'مفضلتك معك', go: 'تحميل التطبيق', no: 'المتابعة على الموقع', d: 'بدأ التحميل', ds: 'ثلاث خطوات ويصبح التطبيق على هاتفك', s1: 'افتح الملف <b dir="ltr">Baladna.apk</b> من إشعار التحميل', s2: 'إن سألك الهاتف، اسمح للمتصفح بالتثبيت: «السماح من هذا المصدر»', s3: 'اضغط «تثبيت» ثم «فتح»', re: 'إعادة التحميل', bk: 'العودة إلى الموقع'};
  var CSS = '.blp{position:fixed;inset:0;z-index:2147483000;background:rgba(0,0,0,.62);display:flex;align-items:flex-end;justify-content:center;opacity:0;transition:opacity .25s}.blp.on{opacity:1}' +
    '.blp-c{width:100%;max-width:520px;max-height:94vh;overflow:auto;background:#fffdf9;color:#1c1214;border-top:4px solid #d0a043;border-radius:26px 26px 0 0;padding:20px 20px calc(20px + env(safe-area-inset-bottom));text-align:center;transform:translateY(60px);transition:transform .3s;box-sizing:border-box}.blp.on .blp-c{transform:none}.blp-c *{box-sizing:border-box}' +
    '.blp img{width:74px;height:74px;border-radius:18px;display:block;margin:0 auto 10px;box-shadow:0 4px 12px rgba(0,0,0,.2)}.blp h2{margin:0 0 4px;font-size:21px;line-height:1.5;color:#7a0c1a;font-weight:800}.blp p{margin:0;font-size:15px;line-height:1.7;color:#5f5452}' +
    '.blp-f{display:flex;gap:8px;margin:14px 0}.blp-f div{flex:1;background:#f6ece8;border-radius:14px;padding:9px 4px;font-size:12.5px;line-height:1.5;color:#1c1214}.blp-f i{display:block;font-style:normal;font-size:21px}' +
    '.blp a.blp-go{display:block;border:2px solid #d0a043;border-radius:16px;padding:13px;background:linear-gradient(#a01a2e,#6b0a17);color:#fff;font-size:18px;font-weight:800;text-decoration:none}.blp button{display:block;width:100%;margin-top:8px;padding:11px;background:none;border:0;color:#7a0c1a;font:inherit;font-size:15px;font-weight:700;cursor:pointer}' +
    '.blp-s{display:flex;gap:12px;align-items:center;text-align:start;background:#fff;border:1px solid #ece4dc;border-radius:16px;padding:12px;margin-top:10px;font-size:15px;line-height:1.6}.blp-s>b{flex:none;width:34px;height:34px;border-radius:50%;background:#7e1020;color:#f3cf7e;display:grid;place-items:center}.blp-h{margin-top:14px}';
  var DL = 'app-popup.php?dl=1', icon = '<img src="assets/baladna-app.png" alt="">', box;
  var hold = function (days) { ls(KEY, String(Date.now() + days * DAY)); };
  var close = function () { if (!box) return; var b = box; box = null; b.classList.remove('on'); setTimeout(function () { b.remove(); }, 300); document.removeEventListener('keydown', esc); };
  var esc = function (e) { if (e.key === 'Escape') { hold(3); close(); } };
  var steps = function () {
    hold(30);
    box.firstChild.innerHTML = icon + '<h2>' + T.d + ' ✅</h2><p>' + T.ds + '</p>' + [T.s1, T.s2, T.s3].map(function (s, i) { return '<div class="blp-s"><b>' + (i + 1) + '</b><div>' + s + '</div></div>'; }).join('') + '<a class="blp-go blp-h" rel="nofollow" href="' + DL + '">' + T.re + '</a><button type="button">' + T.bk + '</button>';
    box.querySelector('button').onclick = close;
  };
  var show = function () {
    if (box) return;
    if (!document.getElementById('blp-css')) { var st = document.createElement('style'); st.id = 'blp-css'; st.textContent = CSS; document.head.appendChild(st); }
    box = document.createElement('div'); box.className = 'blp'; box.setAttribute('role', 'dialog'); box.setAttribute('aria-modal', 'true'); box.setAttribute('aria-label', T.t);
    box.innerHTML = '<div class="blp-c">' + icon + '<h2>' + T.t + '</h2><p>' + T.s + '</p><div class="blp-f"><div><i>⚡</i>' + T.a + '</div><div><i>🔔</i>' + T.b + '</div><div><i>❤️</i>' + T.c + '</div></div><a class="blp-go" rel="nofollow" href="' + DL + '">📲 ' + T.go + '</a><button type="button">' + T.no + '</button></div>';
    document.body.appendChild(box); requestAnimationFrame(function () { requestAnimationFrame(function () { if (box) box.classList.add('on'); }); });
    box.querySelector('button').onclick = function () { hold(3); close(); };
    box.addEventListener('click', function (e) { if (e.target === box) { hold(3); close(); } });
    box.querySelector('.blp-go').addEventListener('click', function () { setTimeout(function () { if (box) steps(); }, 400); });
    document.addEventListener('keydown', esc);
  };
  // ننتظر إغلاق رسالة الكوكيز وأي نافذة مفتوحة، وألا يكون الزائر يكتب
  var ready = 0, wait = setInterval(function () {
    var a = document.activeElement, busy = document.body.classList.contains('ck-open') || document.body.classList.contains('sheet-open') || document.hidden || (a && /INPUT|TEXTAREA|SELECT/.test(a.tagName));
    ready = busy ? 0 : ready + 1; if (ready >= (test ? 1 : 5)) { clearInterval(wait); show(); }
  }, 1000);
})();
