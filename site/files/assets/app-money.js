/* عملات الأسعار في الموقع: سوري (جديدة أو قديمة)، تركي، دولار
   1) يعرض السعر بعملة البائع  2) زر يحوّل أسعار القائمة  3) اختيار العملة في نموذج الإعلان
   أي خطأ هنا يترك صفحة الموقع كما هي */
(function () {
  var tr = document.documentElement.lang === 'tr', here = new URLSearchParams(location.search), P = here.get('p') || '', API = 'app-money.php';
  var SYM = {SYP: tr ? 'Yeni SYP' : 'ل.س جديدة', TRY: tr ? 'TL' : 'ل.ت', USD: '$'}, NAME = tr ? {SYP: 'Suriye', TRY: 'Türk', USD: 'Dolar'} : {SYP: 'سوري', TRY: 'تركي', USD: 'دولار'}, SIGN = {SYP: 'ل.س', TRY: tr ? 'TL' : 'ل.ت', USD: '$'}, R = {SYP: 142, TRY: 51.6, USD: 1};
  var T = tr ? {neu: 'Yeni lira', old: 'Eski lira', hint: 'Tüm fiyatları görmek için bir para birimine dokunun', hint2: 'Yaklaşık çeviri. Asıl fiyat için tekrar dokunun'} : {neu: 'ليرة جديدة', old: 'ليرة قديمة', hint: 'المس عملة لترى كل الأسعار بها', hint2: 'تحويل تقريبي. المس العملة ثانية لعرض السعر الأصلي'};
  var code = function (u) { u = (u || '').trim(); return /^(\$|USD)$/i.test(u) ? 'USD' : /^(₺|ل\.ت|TL|TRY)$/i.test(u) ? 'TRY' : /^ل\.س|SYP$/i.test(u) ? 'SYP' : ''; };
  var conv = function (a, f, t) { return f === t ? a : a / R[f] * R[t]; };
  var fmt = function (a, c) { return (a < 10 && a % 1 ? a.toFixed(2) : Math.round(a).toLocaleString('en-US')) + ' ' + SYM[c]; };
  var digits = function (s) { return String(s).replace(/[٠-٩]/g, function (d) { return d.charCodeAt(0) - 1632; }).replace(/[۰-۹]/g, function (d) { return d.charCodeAt(0) - 1776; }).replace(/\D/g, '').slice(0, 13); };
  var ls = function (st, k, v) { try { if (v === undefined) return st.getItem(k); if (v === null) st.removeItem(k); else st.setItem(k, v); } catch (e) {} return null; };
  var get = function (q) { return fetch(API + q, {credentials: 'same-origin'}).then(function (r) { return r.json(); }).then(function (j) { if (!j.ok) throw 0; R.SYP = j.rates.SYP; R.TRY = j.rates.TRY; return j; }); };
  var css = function () { if (document.getElementById('bm-css')) return; var s = document.createElement('style'); s.id = 'bm-css'; s.textContent = '.bm-b{display:flex;gap:5px;background:#f3e8e1;border-radius:16px;padding:5px;margin:8px 0}.bm-b button{flex:1;display:flex;align-items:center;justify-content:center;gap:7px;border:0;border-radius:12px;padding:9px 4px;background:none;color:#4a3a36;font:inherit;font-weight:700;cursor:pointer}.bm-b b{background:#fff;color:#7e1020;border-radius:8px;padding:1px 8px}.bm-b .on{background:#7e1020;color:#fff}.bm-b .on b{background:#f6dc93}' +
    '.bm-o{display:flex;gap:8px;margin:0 0 8px}.bm-o button{border:1.5px solid #d9b25c;border-radius:20px;background:#fff;color:#4a3a36;padding:6px 16px;font:inherit;font-weight:700;cursor:pointer}.bm-o .on{background:#7e1020;color:#fff;border-color:#7e1020}.bm-i{display:flex;align-items:center;border:2px solid #d9b25c;border-radius:16px;background:#fff;overflow:hidden}.bm-i input{flex:1;min-width:0;border:0!important;background:none!important;color:#1c1214!important;font:inherit;font-size:24px!important;font-weight:800;padding:12px 16px!important;outline:0;box-shadow:none!important;margin:0!important}.bm-i span{color:#7e1020;font-weight:800;padding:0 16px;white-space:nowrap}.bm-s{font-size:14px;color:#7e1020;font-weight:700;margin:7px 2px;min-height:1.4em}.bm-s small{color:#756a69;font-weight:500;display:block;font-size:13px}.bm-h{font-size:13px;color:#756a69;margin:0 2px 10px}.bm-w{max-width:560px}'; document.head.appendChild(s); };
  var bar = function (on, pick) { var d = document.createElement('div'); d.className = 'bm-b'; ['SYP', 'TRY', 'USD'].forEach(function (c) { var b = document.createElement('button'), i = document.createElement('b'); b.type = 'button'; i.textContent = SIGN[c]; b.appendChild(i); b.appendChild(document.createTextNode(NAME[c])); b.setAttribute('aria-pressed', c === on); if (c === on) b.className = 'on'; b.onclick = function () { pick(c); }; d.appendChild(b); }); return d; };

  // رمز ₺ يظهر في خط الموقع كحرف t، فنكتب اسم العملة
  document.querySelectorAll('.pr,.cur,.muted').forEach(function (e) { Array.from(e.childNodes).forEach(function (n) { if (n.nodeType === 3 && n.nodeValue.indexOf('₺') >= 0) n.nodeValue = n.nodeValue.replace(/₺/g, SYM.TRY); }); });

  // ---------- ما كتبه البائع ينتظر حفظ الموقع للإعلان ثم يُسجَّل ----------
  var wait = null; try { wait = JSON.parse(ls(sessionStorage, 'bm_wait') || 'null'); } catch (e) {}
  var settle = !wait || P === 'post' ? Promise.resolve() : get('?form=1').then(function (j) { ls(sessionStorage, 'bm_wait', null); ls(sessionStorage, 'bm_draft', null); if (!j.tok || Date.now() - wait.at > 6e5) return; return fetch(API, {method: 'POST', credentials: 'same-origin', body: new URLSearchParams({_csrf: j.tok, do: 'save', ad: wait.ad, title: wait.title, cur: wait.cur, amount: wait.amount, base: wait.base})}); }).catch(function () {});

  // ---------- الأسعار المعروضة ----------
  var at = {}, add = function (id, e) { if (id > 0 && e) { at[id] = at[id] || []; if (at[id].indexOf(e) < 0) at[id].push(e); } };
  document.querySelectorAll('a[href*="p=ad"]').forEach(function (a) { var m = /[?&]p=ad&(?:.*&)?id=(\d+)/.exec(a.getAttribute('href') || ''); if (m) add(+m[1], a.querySelector('.pr') || (a.closest('.ad') || a).querySelector('.pr')); });
  if (P === 'ad') add(parseInt(here.get('id') || '0', 10), document.querySelector('.ad-head .pr'));
  var ids = Object.keys(at), text = function (e) { return Array.from(e.childNodes).filter(function (n) { return !(n.nodeType === 1 && n.classList.contains('nego')); }).map(function (n) { return n.textContent; }).join(' ').trim(); };
  var view = ls(sessionStorage, 'bm_view') || ''; if (!R[view]) view = '';
  if (ids.length) settle.then(function () { return get('?ids=' + ids.slice(0, 80).join(',')); }).then(function (j) {
    var all = []; ids.forEach(function (id) { at[id].forEach(function (e) { var o = j.ads[id], raw = text(e), n = /\d[\d,.]*/.exec(raw), c = n ? code(raw.replace(n[0], '')) : ''; var a = o ? Number(o[1]) : n ? parseFloat(n[0].replace(/,/g, '')) : 0; if (o) c = o[0]; if (a > 0 && c) all.push({e: e, a: a, c: c, raw: o ? fmt(a, c) : raw}); }); });
    var show = function (v) { all.forEach(function (x) { var t = v && v !== x.c ? '≈ ' + fmt(conv(x.a, x.c, v), v) : x.raw; if (text(x.e) === t) return; Array.from(x.e.childNodes).forEach(function (n) { if (!(n.nodeType === 1 && n.classList.contains('nego'))) n.remove(); }); x.e.insertBefore(document.createTextNode(t + ' '), x.e.firstChild); }); };
    if (P === 'search' && all.length) { css(); var first = all[0].e.closest('a[href*="p=ad"]') || all[0].e.closest('.ad') || all[0].e, host = first.parentNode, w = document.createElement('div'); w.className = 'bm-w'; host.parentNode.insertBefore(w, host);
      var draw = function () { w.textContent = ''; w.appendChild(bar(view, function (c) { view = view === c ? '' : c; ls(sessionStorage, 'bm_view', view); draw(); })); var h = document.createElement('div'); h.className = 'bm-h'; h.textContent = view ? T.hint2 : T.hint; w.appendChild(h); show(view); }; draw(); }
    else show(P === 'search' ? view : '');
    if (P === 'ad' && at[here.get('id')]) { var m = all.filter(function (x) { return x.e === document.querySelector('.ad-head .pr'); })[0]; if (m) { css(); var d = document.createElement('div'); d.className = 'bm-h'; d.textContent = ['SYP', 'TRY', 'USD'].filter(function (c) { return c !== m.c; }).map(function (c) { return '≈ ' + fmt(conv(m.a, m.c, c), c); }).join('   ·   '); m.e.parentNode.insertBefore(d, m.e.nextSibling); } }
  }).catch(function () {});

  // ---------- نموذج إضافة الإعلان وتعديله ----------
  var src = P === 'post' ? document.querySelector('form input[name="price"]') : null; if (!src) return;
  var form = src.form, box = src.closest('.price-in') || src.parentNode, lab = box.querySelector('.cur,[data-cur-label]'), city = form.querySelector('select[name="city"]'), hintEl = (box.parentNode || form).querySelector('.price-hint'), need = src.required, ad = parseInt(here.get('id') || '0', 10) || 0;
  var site = function () { var o = city && city.selectedOptions[0], g = o && o.value && o.parentNode; return (g && g.dataset && g.dataset.cur) || (lab ? lab.textContent : ''); };
  get('?form=1' + (ad ? '&ids=' + ad : '')).then(function (j) { if (!j.tok) return; css();
    var cur = '', old = false, amt = src.value ? digits(src.value) : '', d = null; try { d = JSON.parse(ls(sessionStorage, 'bm_draft') || 'null'); } catch (e) {}
    ls(sessionStorage, 'bm_wait', null);
    // رجع النموذج بعد تغيير القسم أو خطأ: نُعيد ما كتبه البائع لا المبلغ المحوّل
    if (d && d.ad === ad && String(d.base) === digits(src.value)) { cur = d.cur; old = d.old; amt = d.amt; } else if (ad && j.ads[ad]) { cur = j.ads[ad][0]; amt = String(j.ads[ad][1]); }
    var ui = document.createElement('div'), top = document.createElement('div'), ln = document.createElement('div'), inp = document.createElement('input'), sg = document.createElement('span'), sum = document.createElement('div'); ln.className = 'bm-i'; sum.className = 'bm-s'; inp.type = 'text'; inp.inputMode = 'numeric'; inp.setAttribute('aria-label', tr ? 'Fiyat' : 'السعر'); inp.placeholder = '0'; inp.value = amt ? Number(amt).toLocaleString('en-US') : ''; ln.appendChild(inp); ln.appendChild(sg); ui.appendChild(top); ui.appendChild(ln); ui.appendChild(sum); box.parentNode.insertBefore(ui, box);
    var real = function (c) { var a = Number(amt || 0); return c === 'SYP' && old ? Math.floor(a / 100) : a; }, base = 0, eff = '';
    var draw = function () { var u = site(), sc = code(u), ok = !!sc; eff = cur || sc; ui.style.display = ok ? '' : 'none'; box.style.display = ok ? 'none' : ''; if (hintEl) hintEl.style.display = ok ? 'none' : ''; src.required = ok ? false : need; inp.required = ok && need; if (!ok) { cur = ''; return; }
      top.textContent = ''; top.appendChild(bar(eff, function (c) { cur = c; if (c !== 'SYP') old = false; draw(); }));
      if (eff === 'SYP') { var o = document.createElement('div'); o.className = 'bm-o'; [[false, T.neu], [true, T.old]].forEach(function (x) { var b = document.createElement('button'); b.type = 'button'; b.textContent = x[1]; if (x[0] === old) b.className = 'on'; b.onclick = function () { cur = 'SYP'; old = x[0]; draw(); }; o.appendChild(b); }); top.appendChild(o); }
      sg.textContent = eff === 'SYP' ? (old ? T.old : T.neu) : SIGN[eff]; var a = real(eff); base = a > 0 ? Math.max(1, Math.round(conv(a, eff, sc))) : 0; src.value = base ? String(base) : ''; src.dispatchEvent(new Event('input', {bubbles: true}));
      sum.textContent = ''; if (a > 0) { sum.appendChild(document.createTextNode('= ' + fmt(a, eff))); var s = document.createElement('small'); s.textContent = ['SYP', 'TRY', 'USD'].filter(function (c) { return c !== eff; }).map(function (c) { return '≈ ' + fmt(conv(a, eff, c), c); }).join('   ·   '); sum.appendChild(s); }
      ls(sessionStorage, 'bm_draft', JSON.stringify({ad: ad, cur: cur, old: old, amt: amt, base: base || ''})); };
    inp.oninput = function () { amt = digits(inp.value); inp.value = amt ? Number(amt).toLocaleString('en-US') : ''; draw(); };
    if (city) city.addEventListener('change', function () { setTimeout(draw, 0); });
    form.addEventListener('submit', function () { draw(); var a = real(eff), t = form.querySelector('[name="title"]'); if (ui.style.display !== 'none' && cur && a > 0) ls(sessionStorage, 'bm_wait', JSON.stringify({ad: ad, title: t ? t.value : '', cur: cur, amount: a, base: base, at: Date.now()})); });
    draw(); }).catch(function () {});
})();
