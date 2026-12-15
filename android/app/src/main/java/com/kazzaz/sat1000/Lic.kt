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
    fun active(c: Context) = isTest(c) || (code(c).isNotEmpty() && exp(c) * 1000 > System.currentTimeMillis())
    /** Device ID shown as a MAC-like value; the admin pastes it in the panel to make a test device. */
    fun mac(c: Context): String = dev(c).lowercase().filter { it in "0123456789abcdef" }.padEnd(12, '0').take(12).uppercase().chunked(2).joinToString(":")
    private fun test(): org.json.JSONObject? = Repo.cfg.optJSONObject("testDev")
    fun isTest(c: Context): Boolean { val t = test() ?: return false
        return t.optBoolean("on") && t.optString("mac").uppercase().filter { it.isLetterOrDigit() } == mac(c).filter { it.isLetterOrDigit() } }
    fun expText(c: Context): String = java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US).format(java.util.Date(exp(c) * 1000))
    private fun dev(c: Context) = android.provider.Settings.Secure.getString(c.contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: "x"

    fun userMode() = Repo.cfg.optString("loginMode", "code") == "user"
    private fun call(c: Context, code: String): JSONObject = try {
        val con = URL(API).openConnection() as HttpURLConnection
        con.connectTimeout = 10000; con.readTimeout = 10000; con.doOutput = true; con.requestMethod = "POST"
        val cred = if (code.startsWith("u:")) "user=" + URLEncoder.encode(code.substring(2), "UTF-8") + "&pass=" + URLEncoder.encode(Repo.getStr(c, "actPass"), "UTF-8") else "code=" + URLEncoder.encode(code, "UTF-8")
        val body = cred + "&dev=" + URLEncoder.encode(dev(c), "UTF-8") + "&model=" + URLEncoder.encode(android.os.Build.MODEL ?: "", "UTF-8")
        con.outputStream.use { it.write(body.toByteArray()) }
        JSONObject((if (con.responseCode < 400) con.inputStream else con.errorStream).bufferedReader().readText())
    } catch (e: Exception) { JSONObject().put("ok", false).put("net", true).put("msg", "تعذّر الاتصال بالسيرفر") }

    /** User's own external M3U link (typed in Settings) wins over the one from the panel. */
    fun extM3u(c: Context) = Repo.getStr(c, "extM3u")
    fun ownM3u(c: Context) = if (isTest(c)) testUrl() else extM3u(c).ifEmpty { Repo.getStr(c, "ownM3u") }
    /** Test server: a full M3U link, or Xtream login (host + port + username + password). */
    private fun testUrl(): String { val t = test() ?: return ""
        val host = t.optString("host").trim().trimEnd('/'); val u = t.optString("user").trim(); val pw = t.optString("pass").trim()
        if (host.isNotEmpty() && u.isNotEmpty() && pw.isNotEmpty()) {
            val base = (if (host.startsWith("http")) host else "http://$host").let { b -> val port = t.optString("port").trim(); if (port.isNotEmpty() && !b.substringAfter("://").contains(':')) "$b:$port" else b }
            return "$base/get.php?username=" + java.net.URLEncoder.encode(u, "UTF-8") + "&password=" + java.net.URLEncoder.encode(pw, "UTF-8") + "&type=m3u_plus&output=ts"
        }
        return t.optString("m3u").trim()
    }
    fun useOwn(c: Context) = ownM3u(c).isNotEmpty() && active(c) && Repo.sp(c).getString("useOwn", "true") != "false"
    private fun grant(c: Context, code: String, exp: Long, m3u: String) {
        Repo.putStr(c, "ownM3u", m3u)
        val e = Repo.sp(c).edit().putLong("actExp", exp)
        PAID.forEach { e.putString(it, "true") }
        e.putString("editOn", JSONObject.quote(Repo.cfg.optString("editCode", "9900").ifEmpty { "9900" }))
        e.apply(); Repo.putStr(c, "actCode", code)
    }
    fun revoke(c: Context) {
        val e = Repo.sp(c).edit().remove("actCode").remove("actExp").putString("liveTr", "false").putString("diag", "false").remove("editOn").remove("ownM3u").remove("actPass")
        PAID.forEach { e.putString(it, "false") }; e.apply()
    }

    /** Check a typed code; on success unlocks all paid features and runs [then] on the UI thread. */
    fun tryLogin(a: Activity, user: String, pass: String, then: () -> Unit) {
        if (user.isEmpty() || pass.isEmpty()) return
        val prevPass = Repo.getStr(a, "actPass"); Repo.putStr(a, "actPass", pass)
        tryCode(a, "u:" + user, then) { Repo.putStr(a, "actPass", prevPass) }
    }

    /** Ask for a code or username+password (chosen by the admin) in a dialog. */
    fun loginDialog(a: Activity, title: String, then: () -> Unit) {
        val box = android.widget.LinearLayout(a).apply { orientation = android.widget.LinearLayout.VERTICAL; setPadding(40, 10, 40, 0) }
        fun field(h: String, pw: Boolean, num: Boolean) = android.widget.EditText(a).apply { hint = h; gravity = android.view.Gravity.CENTER
            inputType = if (num) android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
                else if (pw) android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD else android.text.InputType.TYPE_CLASS_TEXT }.also { box.addView(it) }
        val u = if (userMode()) field("اسم المستخدم", false, false) else null
        val p = field(if (userMode()) "كلمة المرور" else "كود التفعيل", true, !userMode())
        android.app.AlertDialog.Builder(a).setTitle(title).setMessage(if (userMode()) "سجّل الدخول باشتراكك" else "أدخل كود التفعيل").setView(box)
            .setPositiveButton("دخول") { _, _ -> if (u != null) tryLogin(a, u.text.toString().trim(), p.text.toString(), then) else tryCode(a, p.text.toString().trim(), then) }
            .setNegativeButton("إلغاء", null).show()
    }

    fun tryCode(a: Activity, code: String, then: () -> Unit) = tryCode(a, code, then) {}
    private fun tryCode(a: Activity, code: String, then: () -> Unit, onFail: () -> Unit) {
        if (code.isEmpty()) return
        if (active(a) && code == code(a) && !code.startsWith("u:")) { then(); return }
        Toast.makeText(a, "⏳ جارِ التحقق من الكود…", Toast.LENGTH_SHORT).show()
        Thread {
            val r = call(a, code)
            a.runOnUiThread {
                if (r.optBoolean("ok")) {
                    grant(a, code, r.optLong("exp"), r.optString("m3u")); Toast.makeText(a, "✅ تم تفعيل الاشتراك حتى " + expText(a), Toast.LENGTH_LONG).show()
                    if (useOwn(a)) { Toast.makeText(a, "⏳ جارِ تحميل قائمتك الخاصة…", Toast.LENGTH_SHORT).show(); Thread { Repo.refresh(a); a.runOnUiThread { then() } }.start() } else then()
                }
                else { onFail(); Toast.makeText(a, "❌ " + r.optString("msg", "كود غير صالح"), Toast.LENGTH_LONG).show() }
            }
        }.start()
    }

    /** Background re-check (at most once a day). Never blocks the UI. */
    fun verify(c: Context) {
        val code = code(c); if (code.isEmpty() || isTest(c)) return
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
