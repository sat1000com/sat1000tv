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
    fun check(a: Activity, manual: Boolean = false) {
        val cfg = Repo.cfg
        val lite = BuildConfig.FLAVOR == "lite"   // lite app: its own update keys from the panel
        val latest = cfg.optString(if (lite) "liteLatestVersion" else "latestVersion"); val url = cfg.optString(if (lite) "liteUpdateUrl" else "updateUrl")
        if (latest.isEmpty() || url.isEmpty() || Repo.verNum(BuildConfig.VERSION_NAME) >= Repo.verNum(latest)) {
            if (manual) Toast.makeText(a, "لديك أحدث إصدار ✔", Toast.LENGTH_SHORT).show(); return
        }
        if (!manual && Repo.getStr(a, "skipVer") == latest && Repo.verNum(BuildConfig.VERSION_NAME) >= Repo.verNum(cfg.optString(if (lite) "liteMinVersion" else "minVersion", "0"))) return
        AlertDialog.Builder(a).setTitle("تحديث جديد $latest")
            .setMessage(cfg.optString("changelog").ifEmpty { "يتوفر إصدار جديد من التطبيق" })
            .setPositiveButton("⬇ تحديث الآن") { _, _ -> download(a, url) }
            .setNegativeButton("لاحقاً") { _, _ -> Repo.putStr(a, "skipVer", latest) }.show()
    }

    fun download(a: Activity, url: String) {
        val bar = ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val dlg = AlertDialog.Builder(a).setTitle("جارِ تحميل التحديث...").setView(bar).setCancelable(false).show()
        Thread {
            try {
                val f = File(a.cacheDir, "update.apk")
                var c = URL(url).openConnection() as HttpURLConnection
                c.instanceFollowRedirects = true
                if (c.responseCode in 300..399) c = URL(c.getHeaderField("Location")).openConnection() as HttpURLConnection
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
        }.start()
    }
}
