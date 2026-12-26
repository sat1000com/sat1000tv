package com.kazzaz.sat1000

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * ربط الهاتف بالشاشة لفيديوهات فيسبوك — عبر واي فاي البيت مباشرة، بلا سيرفر.
 * الشاشة تفتح صفحة صغيرة (http://IP:8877) ما دام قسم فيسبوك مفتوحاً فقط، ومحمية برمز من 6 أرقام.
 */
object FbHub {
    const val PORT = 8877
    interface Screen { fun fbCmd(c: String); fun fbState(): JSONObject; fun fbClose() }
    /** المشغّل الظاهر الآن (يُضبط في onStart ويُمسح في onStop) */
    @Volatile var screen: Screen? = null
    /** شاشة القسم وهي ظاهرة */
    @Volatile var front = false
    @Volatile var onVideo: ((String) -> Unit)? = null
    private var srv: ServerSocket? = null
    private val pool = Executors.newFixedThreadPool(4)

    fun code(c: Context): String { val s = Repo.getStr(c, "fbCode"); if (Regex("\\d{6}").matches(s)) return s
        return (100000 + java.security.SecureRandom().nextInt(900000)).toString().also { Repo.putStr(c, "fbCode", it) } }
    fun newCode(c: Context) { Repo.putStr(c, "fbCode", "") ; code(c) }

    /** عنوان الجهاز في الشبكة المحلية (واي فاي أو كابل) */
    fun ip(): String? = try {
        NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback && !it.isPointToPoint }
            .sortedBy { val n = it.name; if (n.startsWith("wlan")) 0 else if (n.startsWith("eth")) 1 else if (n.startsWith("ap") || n.startsWith("swlan")) 2 else 5 }
            .filter { !it.name.startsWith("rmnet") && !it.name.startsWith("ccmni") }
            .flatMap { it.inetAddresses.toList() }.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
    } catch (_: Exception) { null }

    // ---------- سجل الفيديوهات على هذه الشاشة ----------
    @Synchronized fun hist(c: Context): JSONArray = Repo.getArr(c, "fbHist")
    @Synchronized fun remember(c: Context, u: String, i: Facebook.Info) {
        val out = JSONArray().put(JSONObject().put("u", u).put("n", i.title.ifEmpty { "فيديو فيسبوك" }).put("l", i.thumb))
        val old = Repo.getArr(c, "fbHist")
        for (k in 0 until old.length()) { val o = old.optJSONObject(k) ?: continue; if (o.optString("u") != u && out.length() < 40) out.put(o) }
        Repo.putArr(c, "fbHist", out)
    }
    @Synchronized fun forget(c: Context, u: String) { val out = JSONArray(); val old = Repo.getArr(c, "fbHist")
        for (k in 0 until old.length()) { val o = old.optJSONObject(k) ?: continue; if (o.optString("u") != u) out.put(o) }; Repo.putArr(c, "fbHist", out) }

    // ---------- الخادم الصغير ----------
    @Synchronized fun start(ctx: Context): Boolean {
        if (srv != null) return true
        val app = ctx.applicationContext
        return try {
            val s = ServerSocket(); s.reuseAddress = true; s.bind(InetSocketAddress(PORT), 16); srv = s
            Thread({ while (!s.isClosed) { val k = try { s.accept() } catch (_: Exception) { break }
                try { pool.execute { serve(app, k) } } catch (_: Exception) { runCatching { k.close() } } } }, "fb-link").start()
            true
        } catch (_: Exception) { false }
    }
    @Synchronized fun stop() { runCatching { srv?.close() }; srv = null; onVideo = null; front = false }

    private var bad = 0; private var badAt = 0L
    /** حماية من تخمين الرمز: 10 محاولات خاطئة = توقف دقيقة */
    @Synchronized private fun auth(c: Context, k: String): Int {
        if (bad >= 10) { if (System.currentTimeMillis() - badAt < 60_000) return 429; bad = 0 }
        if (java.security.MessageDigest.isEqual(k.toByteArray(), code(c).toByteArray())) { bad = 0; return 200 }
        bad++; badAt = System.currentTimeMillis(); return 403
    }
    private fun line(i: java.io.InputStream): String { val b = StringBuilder(); while (b.length < 4096) { val x = i.read(); if (x < 0 || x == 10) break; if (x != 13) b.append(x.toChar()) }; return b.toString() }
    private fun serve(c: Context, k: Socket) { try { k.use {
        val a = k.inetAddress; if (!a.isSiteLocalAddress && !a.isLoopbackAddress && !a.isLinkLocalAddress) return
        k.soTimeout = 6000; val ins = k.getInputStream().buffered()
        val req = line(ins).split(" "); if (req.size < 2) return
        var len = 0; var n = 0
        while (n++ < 60) { val l = line(ins); if (l.isEmpty()) break; if (l.startsWith("content-length:", true)) len = l.substringAfter(":").trim().toIntOrNull() ?: 0 }
        if (len > 8192) { send(k, 413, "{}"); return }
        val body = ByteArray(maxOf(0, len)); var r = 0; while (r < body.size) { val x = ins.read(body, r, body.size - r); if (x < 0) break; r += x }
        if (req[0] == "GET") { if (req[1] == "/" || req[1].startsWith("/?")) send(k, 200, PAGE, "text/html") else send(k, 404, "{}"); return }
        if (req[0] != "POST") { send(k, 405, "{}"); return }
        val f = HashMap<String, String>()
        String(body, 0, r, Charsets.UTF_8).split("&").forEach { val p = it.split("=", limit = 2); if (p.size == 2) f[p[0]] = runCatching { URLDecoder.decode(p[1], "UTF-8") }.getOrDefault("") }
        val st = auth(c, f["k"] ?: ""); if (st != 200) { send(k, st, JSONObject().put("ok", false).put("err", if (st == 429) "محاولات كثيرة — انتظر دقيقة" else "الرمز غير صحيح").toString()); return }
        when (req[1]) {
            "/ping" -> send(k, 200, "{\"ok\":true,\"sat\":1}")
            "/play" -> { val u = Facebook.find(f["u"] ?: ""); val cb = onVideo
                when { u == null -> send(k, 200, JSONObject().put("ok", false).put("err", "هذا ليس رابط فيسبوك").toString())
                    cb == null || (!front && screen == null) -> send(k, 200, JSONObject().put("ok", false).put("err", "افتح قسم «فيسبوك» على الشاشة أولاً").toString())
                    else -> { send(k, 200, "{\"ok\":true}"); cb(u) } } }
            "/cmd" -> { screen?.fbCmd(f["c"] ?: ""); send(k, 200, "{\"ok\":true}") }
            "/state" -> send(k, 200, (screen?.let { runCatching { it.fbState() }.getOrNull() } ?: JSONObject()).put("ok", true).toString())
            else -> send(k, 404, "{}")
        }
    } } catch (_: Exception) {} }
    private fun send(k: Socket, code: Int, body: String, type: String = "application/json") { val b = body.toByteArray()
        k.getOutputStream().apply { write("HTTP/1.1 $code OK\r\nContent-Type: $type; charset=utf-8\r\nContent-Length: ${b.size}\r\nCache-Control: no-store\r\nX-Frame-Options: DENY\r\nConnection: close\r\n\r\n".toByteArray()); write(b); flush() } }

    // ---------- جهة الهاتف: إيجاد الشاشة بالرمز وإرسال الرابط ----------
    private fun post(ip: String, path: String, form: String, ms: Int): JSONObject? = try {
        val con = java.net.URL("http://$ip:$PORT$path").openConnection() as java.net.HttpURLConnection
        con.connectTimeout = ms; con.readTimeout = 5000; con.doOutput = true; con.requestMethod = "POST"
        con.outputStream.use { it.write(form.toByteArray()) }
        JSONObject((if (con.responseCode >= 400) con.errorStream else con.inputStream).bufferedReader().readText()).also { con.disconnect() }
    } catch (_: Exception) { null }
    /** خيط خلفي. يعيد نص الخطأ، أو "" عند النجاح. */
    fun sendTo(c: Context, url: String, code: String): String {
        val me = ip() ?: return "اتصل بنفس واي فاي الشاشة أولاً"
        val saved = Repo.getStr(c, "fbTv")
        var tv = saved.takeIf { it.isNotEmpty() && post(it, "/ping", "k=$code", 1500)?.optBoolean("ok") == true }
        var wrong = false
        if (tv == null) {   // بحث سريع في الشبكة عن الشاشة التي تحمل هذا الرمز
            val pre = me.substringBeforeLast("."); val ex = Executors.newFixedThreadPool(48)
            try { (1..254).map { "$pre.$it" }.map { h -> ex.submit<String?> {
                val open = try { Socket().use { s -> s.connect(InetSocketAddress(h, PORT), 700); true } } catch (_: Exception) { false }
                if (!open) null else post(h, "/ping", "k=$code", 1500)?.let { if (it.optBoolean("ok")) h else { wrong = true; null } } } }
                .forEach { f -> f.get()?.let { if (tv == null) tv = it } } } catch (_: Exception) {} finally { ex.shutdownNow() }
        }
        val t = tv ?: return if (wrong) "الرمز غير صحيح" else "لم أجد الشاشة — افتح قسم «فيسبوك» عليها، وتأكد أن الجهازين على نفس الواي فاي"
        Repo.putStr(c, "fbTv", t); Repo.putStr(c, "fbTvCode", code)
        val j = post(t, "/play", "k=$code&u=" + URLEncoder.encode(url, "UTF-8"), 3000) ?: return "انقطع الاتصال بالشاشة"
        return if (j.optBoolean("ok")) "" else j.optString("err").ifEmpty { "لم يُرسل" }
    }

    private const val PAGE = """<!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>شاشة SAT 1000</title><style>
*{box-sizing:border-box;font-family:Tahoma,sans-serif}body{margin:0;min-height:100vh;background:linear-gradient(#12284a,#081324);color:#fff;padding:20px 16px}
main{max-width:460px;margin:auto}h1{color:#e8c565;font-size:24px;margin:4px 0 6px}p{color:#c9d1e3;line-height:1.7;margin:0 0 14px;font-size:15px}
input,textarea{width:100%;padding:14px;border-radius:12px;border:1px solid #2c4a70;background:#081324;color:#fff;font-size:17px}textarea{height:92px;direction:ltr}
button{border:0;border-radius:12px;padding:15px;font-size:18px;font-weight:700;background:#d9b44a;color:#2a1e05;width:100%;margin-top:10px}
.r{display:flex;gap:8px;margin-top:8px}.r button{background:#1c3558;color:#fff;margin:0;padding:15px 4px;font-size:16px}#m{min-height:28px;margin-top:12px;font-size:16px;color:#f0cf74}
#n{background:#0f1f3a;border:1px solid #d9b44a66;border-radius:14px;padding:14px;margin-top:16px;display:none}#t{font-weight:700;line-height:1.5}#b{height:6px;background:#1c3558;border-radius:4px;margin:12px 0 4px;overflow:hidden}#b i{display:block;height:100%;width:0;background:#d9b44a}</style></head><body><main>
<h1>فيسبوك على الشاشة</h1><p>في تطبيق فيسبوك اضغط «مشاركة» ثم «نسخ الرابط»، والصقه هنا.</p>
<div id="c" style="display:none"><p>اكتب الرمز الظاهر على الشاشة:</p><input id="k" inputmode="numeric" maxlength="6" style="text-align:center;letter-spacing:8px;margin-bottom:12px"></div>
<textarea id="u" placeholder="https://www.facebook.com/..."></textarea><button id="g">تشغيل على الشاشة</button><div id="m"></div>
<div id="n"><div id="t"></div><div id="b"><i id="i"></i></div><div class="r"><button data-c="back">10 ث للخلف</button><button data-c="toggle" id="pp">إيقاف مؤقت</button><button data-c="fwd">10 ث للأمام</button></div>
<div class="r"><button data-c="voldown">خفض الصوت</button><button data-c="volup">رفع الصوت</button><button data-c="stop">إغلاق</button></div></div></main><script>
var q=function(i){return document.getElementById(i)},K=location.hash.slice(1);try{if(/^\d{6}$/.test(K))localStorage.setItem("k",K);else K=localStorage.getItem("k")||""}catch(e){}
function need(){q("c").style.display="block";K=""}if(!/^\d{6}$/.test(K))need();
function api(p,o){o=o||{};o.k=K||q("k").value.trim();return fetch(p,{method:"POST",body:new URLSearchParams(o)}).then(function(r){return r.json().then(function(j){if(r.status==403)need();else if(j.ok&&!K){K=o.k;q("c").style.display="none";try{localStorage.setItem("k",K)}catch(e){}}return j})})}
q("g").onclick=function(){var u=q("u").value.trim();if(!u){q("m").textContent="الصق رابط الفيديو أولاً";return}q("m").textContent="جارِ الإرسال...";api("/play",{u:u}).then(function(j){q("m").textContent=j.ok?"وصل للشاشة، سيبدأ خلال ثوانٍ":j.err;if(j.ok)q("u").value=""}).catch(function(){q("m").textContent="لا يوجد اتصال بالشاشة"})};
document.querySelectorAll("[data-c]").forEach(function(b){b.onclick=function(){api("/cmd",{c:b.getAttribute("data-c")}).then(st).catch(function(){})}});
function st(){if(!K||document.hidden)return;api("/state").then(function(j){q("n").style.display=j.t?"block":"none";if(j.t){q("t").textContent=j.t;q("pp").textContent=j.play?"إيقاف مؤقت":"تشغيل";q("i").style.width=(j.dur>0?100*j.pos/j.dur:0)+"%"}}).catch(function(){})}
setInterval(st,2500);st();</script></body></html>"""
}
