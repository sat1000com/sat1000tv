(function () {
  var d = document.getElementById('dl'), st = document.getElementById('st'), b = document.getElementById('sh'), file = null;
  // بعد الضغط على التحميل نُظهر الخطوة التالية
  if (d && st) d.addEventListener('click', function () { st.className = 'on'; setTimeout(function () { st.scrollIntoView({ behavior: 'smooth', block: 'center' }); }, 500); });
  if (!b) return;
  var c = b.dataset;
  // نجهّز الصورة مسبقاً لأن المشاركة يجب أن تبدأ لحظة الضغط
  if (window.File && navigator.canShare) fetch(c.img).then(function (r) { if (!r.ok) throw 0; return r.blob(); }).then(function (x) { var f = new File([x], 'baladna.jpg', { type: 'image/jpeg' }); if (navigator.canShare({ files: [f] })) file = f; }).catch(function () {});
  b.addEventListener('click', function () {
    if (!file) { location.href = c.wa; return; }
    if (navigator.clipboard) navigator.clipboard.writeText(c.cap).then(function () { document.getElementById('ok').textContent = c.ok; }, function () {});
    navigator.share({ files: [file], text: c.cap }).catch(function (e) { if (e && e.name !== 'AbortError') location.href = c.wa; });
  });
})();
