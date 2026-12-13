package com.kazzaz.sat1000

import android.app.Activity
import android.content.Context
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Activation codes (one code unlocks every paid feature). The code is checked with the server
 * only when the user types it and once a day in the background, so the app never waits for it.
 */
object Lic {
    private const val API = "https://kazzaz.site/sapro/activate.php"
    private val PAID = listOf("recOn", "liveTrPaid")
    fun code(c: Context) = Repo.getStr(c, "actCode")
    fun exp(c: Context) = Repo.sp(c).getLong("actExp", 0L)
    fun active(c: Context) = code(c).isNotEmpty() && exp(c) * 1000 > System.currentTimeMillis()
    fun expText(c: Context): String = java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US).format(java.util.Date(exp(c) * 1000))
    private fun dev(c: Context) = android.provider.Settings.Secure.getString(c.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: "x"

    private fun call(c: Context, code: String): JSONObject = try {
        val con = URL(API).openConnection() as HttpURLConnection
        con.connectTimeout = 10000; con.readTimeout = 10000; con.doOutput = true; con.requestMethod = "POST"
        val body = "code=" + URLEncoder.encode(code, "UTF-8") + "&dev=" + URLEncoder.encode(dev(c), "UTF-8") + "&model=" + URLEncoder.encode(android.os.Build.MODEL ?: "", "UTF-8")
        con.outputStream.use { it.write(body.toByteArray()) }
        JSONObject((if (con.responseCode < 400) con.inputStream else con.errorStream).bufferedReader().readText())
    } catch (e: Exception) { JSONObject().put("ok", false).put("net", true).put("msg", "تعذّر الاتصال بالسيرفر") }

    fun ownM3u(c: Context) = Repo.getStr(c, "ownM3u")
    fun useOwn(c: Context) = ownM3u(c).isNotEmpty() && active(c) && Repo.sp(c).getString("useOwn", "true") != "false"
    private fun grant(c: Context, code: String, exp: Long, m3u: String) {
        Repo.putStr(c, "ownM3u", m3u)
        val e = Repo.sp(c).edit().putLong("actExp", exp)
        PAID.forEach { e.putString(it, "true") }
        e.putString("editOn", JSONObject.quote(Repo.cfg.optString("editCode", "9900").ifEmpty { "9900" }))
        e.apply(); Repo.putStr(c, "actCode", code)
    }
    fun revoke(c: Context) {
        val e = Repo.sp(c).edit().remove("actCode").remove("actExp").putString("liveTr", "false").putString("diag", "false").remove("editOn").remove("ownM3u")
        PAID.forEach { e.putString(it, "false") }; e.apply()
    }

    /** Check a typed code; on success unlocks all paid features and runs [then] on the UI thread. */
    fun tryCode(a: Activity, code: String, then: () -> Unit) {
        if (code.isEmpty()) return
        if (active(a) && code == code(a)) { then(); return }
        Toast.makeText(a, "⏳ جارِ التحقق من الكود…", Toast.LENGTH_SHORT).show()
        Thread {
            val r = call(a, code)
            a.runOnUiThread {
                if (r.optBoolean("ok")) {
                    grant(a, code, r.optLong("exp"), r.optString("m3u")); Toast.makeText(a, "✅ تم تفعيل الاشتراك حتى " + expText(a), Toast.LENGTH_LONG).show()
                    if (useOwn(a)) { Toast.makeText(a, "⏳ جارِ تحميل قائمتك الخاصة…", Toast.LENGTH_SHORT).show(); Thread { Repo.refresh(a); a.runOnUiThread { then() } }.start() } else then()
                }
                else Toast.makeText(a, "❌ " + r.optString("msg", "كود غير صالح"), Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    /** Background re-check (at most once a day). Never blocks the UI. */
    fun verify(c: Context) {
        val code = code(c); if (code.isEmpty()) return
        if (exp(c) * 1000 < System.currentTimeMillis()) { revoke(c); return }
        val last = Repo.sp(c).getLong("actChk", 0L)
        if (System.currentTimeMillis() - last < 24 * 3600 * 1000L) return
        val r = call(c, code)
        if (r.optBoolean("net")) return
        val before = ownM3u(c)            // offline: keep working until expiry
        Repo.sp(c).edit().putLong("actChk", System.currentTimeMillis()).apply()
        if (r.optBoolean("ok")) grant(c, code, r.optLong("exp"), r.optString("m3u")) else revoke(c)
        if (before != ownM3u(c)) Repo.refresh(c)
    }
}
