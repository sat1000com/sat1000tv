package com.kazzaz.sat1000

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.ProgressBar
import android.widget.Toast
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Native auto-update: checks config.latestVersion, downloads the APK and opens the installer. */
object Updater {
    /** 🔒 updates are closed by default: the user opens them with «تفعيل التحديث»; after the new version is installed they close again by themselves */
    fun isOpen(c: android.content.Context): Boolean {
        val from = Repo.getStr(c, "updFrom")
        if (from.isNotEmpty() && from != BuildConfig.VERSION_NAME) { Repo.putStr(c, "updFrom", ""); return false }   // updated → closed again
        return from.isNotEmpty()
    }
    fun open(c: android.content.Context) = Repo.putStr(c, "updFrom", BuildConfig.VERSION_NAME)
    fun close(c: android.content.Context) = Repo.putStr(c, "updFrom", "")
    @Volatile private var lastFresh: org.json.JSONObject? = null
    fun check(a: Activity, manual: Boolean = false, fresh: Boolean = false) {
        if (BuildConfig.FLAVOR == "lite") { checkLite(a, manual); return }
        // always ask the site for the newest version (the saved settings can be up to 30 min old)
        if (!fresh) { Thread { val j = try { org.json.JSONObject(Repo.httpGet(Repo.getStr(a, "cfgUrl").ifEmpty { Repo.DEF_CFG } + "?v=" + System.currentTimeMillis())) } catch (_: Exception) { null }
            a.runOnUiThread { if (!a.isFinishing) { if (j != null) { lastFresh = j }; check(a, manual, true) } } }.start(); return }
        val cfg = lastFresh ?: Repo.cfg
        val lite = false
        val latest = cfg.optString("latestVersion"); val url = cfg.optString("updateUrl")
        if (latest.isEmpty() || url.isEmpty() || Repo.verNum(BuildConfig.VERSION_NAME) >= Repo.verNum(latest)) {
            if (manual) Toast.makeText(a, "لديك أحدث إصدار ✔", Toast.LENGTH_SHORT).show(); return
        }
        // ⬇ direct: a new version starts downloading at once (visible progress), then Android's install screen
        if (busy) return
        Toast.makeText(a, "⬇ تحديث جديد $latest — جارِ التحميل…", Toast.LENGTH_LONG).show()
        download(a, url)
    }

    /** Lite app: its own update channel — lite.json + APK published by the build on GitHub (release "lite"). */
    private const val LITE_JSON = "https://github.com/sat1000com/sat1000tv/releases/download/lite/lite.json"
    private fun checkLite(a: Activity, manual: Boolean) {
        Thread {
            val j = try { org.json.JSONObject(Repo.httpGet(LITE_JSON)) } catch (_: Exception) { null }
            a.runOnUiThread {
                if (a.isFinishing) return@runOnUiThread
                val latest = j?.optString("version").orEmpty(); val url = j?.optString("url").orEmpty()
                if (latest.isEmpty() || url.isEmpty() || Repo.verNum(BuildConfig.VERSION_NAME) >= Repo.verNum(latest)) {
                    if (manual) Toast.makeText(a, "لديك أحدث إصدار ✔", Toast.LENGTH_SHORT).show(); return@runOnUiThread
                }
                if (!manual && Repo.getStr(a, "skipVer") == latest) return@runOnUiThread
                AlertDialog.Builder(a).setTitle("تحديث جديد $latest")
                    .setMessage(j!!.optString("changelog").ifEmpty { "يتوفر إصدار جديد من SAT 1000 Lite" })
                    .setPositiveButton("⬇ تحديث الآن") { _, _ -> download(a, url) }
                    .setNegativeButton("لاحقاً") { _, _ -> Repo.putStr(a, "skipVer", latest) }.show()
            }
        }.start()
    }

    // ---------- background update: download silently, then install (silent on Android 12+) ----------
    @Volatile private var busy = false
    private fun fetch(url: String, f: File, progress: ((Int) -> Unit)? = null) {
        val tmp = File(f.path + ".part")
        var cur = URL(url); var c = cur.openConnection() as HttpURLConnection; c.instanceFollowRedirects = false; c.connectTimeout = 15000; c.readTimeout = 30000
        var hops = 0
        while (c.responseCode in 300..399 && hops++ < 6) { cur = URL(cur, c.getHeaderField("Location")); c.disconnect(); c = cur.openConnection() as HttpURLConnection; c.instanceFollowRedirects = false }
        val total = c.contentLength.toLong(); var done = 0L
        c.inputStream.use { inp -> tmp.outputStream().use { out -> val buf = ByteArray(64 * 1024)
            while (true) { val n = inp.read(buf); if (n < 0) break; out.write(buf, 0, n); done += n; if (total > 0) progress?.invoke((done * 100 / total).toInt()) } } }
        if (total > 0 && done != total) throw Exception("incomplete")
        f.delete(); tmp.renameTo(f)
    }
    private fun background(a: Activity, url: String, ver: String) {
        if (busy) return; busy = true
        val app = a.applicationContext
        Thread {
            try {
                val f = File(app.cacheDir, "update_$ver.apk")
                app.cacheDir.listFiles()?.forEach { if (it.name.startsWith("update") && it.name != f.name) it.delete() }
                if (!f.exists() || f.length() < 1_000_000) fetch(url, f)
                a.runOnUiThread { if (!a.isFinishing) install(a, f) }
            } catch (_: Exception) { } finally { busy = false }
        }.start()
    }
    /** PackageInstaller session: Android 12+ updates itself without asking (after the first time); older asks once with OK. */
    fun install(a: Activity, f: File) {
        if (Build.VERSION.SDK_INT >= 26 && !a.packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(a).setTitle("⬇ التحديث جاهز").setMessage("اسمح للتطبيق بتثبيت التحديثات مرة واحدة فقط، وبعدها تتم تلقائياً.")
                .setPositiveButton("السماح") { _, _ -> a.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${a.packageName}"))) }
                .setNegativeButton("لاحقاً", null).show(); return
        }
        try {
            val pi = a.packageManager.packageInstaller
            val params = android.content.pm.PackageInstaller.SessionParams(android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(android.content.pm.PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            params.setAppPackageName(a.packageName)
            val id = pi.createSession(params)
            pi.openSession(id).use { s ->
                f.inputStream().use { inp -> s.openWrite("app.apk", 0, f.length()).use { out -> inp.copyTo(out); s.fsync(out) } }
                val flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) android.app.PendingIntent.FLAG_MUTABLE else 0)
                val cb = android.app.PendingIntent.getBroadcast(a, id, Intent(a, InstallReceiver::class.java), flags)
                s.commit(cb.intentSender)
            }
        } catch (_: Exception) {   // fallback: classic installer screen
            val uri = androidx.core.content.FileProvider.getUriForFile(a, "${a.packageName}.files", f)
            a.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun download(a: Activity, url: String) {
        if (busy) return; busy = true
        val bar = ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val dlg = AlertDialog.Builder(a).setTitle("جارِ تحميل التحديث...").setView(bar).setCancelable(false).show()
        Thread {
            try {
                val f = File(a.cacheDir, "update.apk")
                var cur = URL(url); var c = cur.openConnection() as HttpURLConnection; c.instanceFollowRedirects = false
                var hops = 0
                while (c.responseCode in 300..399 && hops++ < 6) { cur = URL(cur, c.getHeaderField("Location")); c.disconnect(); c = cur.openConnection() as HttpURLConnection; c.instanceFollowRedirects = false }
                val total = c.contentLength.toLong(); var done = 0L
                c.inputStream.use { inp -> f.outputStream().use { out -> val buf = ByteArray(64 * 1024)
                    while (true) { val n = inp.read(buf); if (n < 0) break; out.write(buf, 0, n); done += n
                        if (total > 0) a.runOnUiThread { bar.progress = (done * 100 / total).toInt() } } } }
                a.runOnUiThread {
                    dlg.dismiss()
                    if (Build.VERSION.SDK_INT >= 26 && !a.packageManager.canRequestPackageInstalls()) {
                        Toast.makeText(a, "فعّل «السماح بالتثبيت» ثم اضغط تحديث مرة أخرى", Toast.LENGTH_LONG).show()
                        a.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${a.packageName}"))); return@runOnUiThread
                    }
                    val uri = androidx.core.content.FileProvider.getUriForFile(a, "${a.packageName}.files", f)
                    a.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            } catch (e: Exception) { a.runOnUiThread { dlg.dismiss(); Toast.makeText(a, "فشل التحميل، حاول مرة أخرى", Toast.LENGTH_LONG).show() } }
            finally { busy = false }
        }.start()
    }
}
