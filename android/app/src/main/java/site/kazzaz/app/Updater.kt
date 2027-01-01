package site.kazzaz.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** التحديث من داخل التطبيق: متوقف دائماً، يعمل عند الطلب فقط، ثم يعود متوقفاً */
object Updater {
    enum class Phase { OFF, CHECK, ASK, LOAD, READY }
    var phase by mutableStateOf(Phase.OFF); private set
    var progress by mutableStateOf(0f); private set
    var name = ""; private set
    var notes = ""; private set
    private var url = ""; private var sha = ""; private var code = 0; private var job: Job? = null
    private val http by lazy { OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build() }
    private fun file(c: Context) = File(File(c.cacheDir, "update").apply { mkdirs() }, "Baladna.apk")

    class Info(val code: Int, val name: String, val url: String, val sha: String, val notes: String)
    fun parse(s: String): Info? = runCatching { val j = JSONObject(s); Info(j.getInt("code"), j.getString("name"), j.getString("url"), j.getString("sha256").lowercase(), if (Lang.en) j.optString("notes_en").ifBlank { j.optString("notes_tr") } else if (Lang.tr) j.optString("notes_tr") else j.optString("notes")) }.getOrNull()?.takeIf { it.sha.matches(Regex("[a-f0-9]{64}")) && it.url.startsWith(BuildConfig.UPDATE_URL.substringBeforeLast("/") + "/") }

    fun stop(c: Context) { job?.cancel(); job = null; phase = Phase.OFF; progress = 0f; runCatching { file(c).delete() } }
    /** silent: طلب من لوحة التحكم، فلا نُزعج المستخدم إن لم يوجد جديد */
    fun start(c: Context, scope: CoroutineScope, silent: Boolean = false, say: (String, Boolean) -> Unit) {
        if (!BuildConfig.SELF_UPDATE || phase != Phase.OFF) return
        phase = Phase.CHECK
        job = scope.launch {
            try {
                val i = withContext(Dispatchers.IO) { http.newCall(Request.Builder().url(BuildConfig.UPDATE_URL).header("Cache-Control", "no-cache").build()).execute().use { r -> if (r.isSuccessful) parse(r.body?.string().orEmpty()) else null } }
                if (i == null) throw IOException()
                if (i.code <= BuildConfig.VERSION_CODE) { phase = Phase.OFF; if (!silent) say(L("لديك أحدث نسخة ✅ (%s)").format(BuildConfig.VERSION_NAME), false); return@launch }
                name = i.name; notes = i.notes; url = i.url; sha = i.sha; code = i.code; phase = Phase.ASK
            } catch (e: IOException) { phase = Phase.OFF; if (!silent) say(L("تعذّر البحث عن تحديث. تحقق من الإنترنت."), true) }
        }
    }
    fun load(c: Context, scope: CoroutineScope, say: (String, Boolean) -> Unit) {
        phase = Phase.LOAD; progress = 0f
        job = scope.launch {
            try {
                val f = file(c); withContext(Dispatchers.IO) {
                    http.newCall(Request.Builder().url(url).build()).execute().use { r ->
                        val b = r.body; if (!r.isSuccessful || b == null) throw IOException("HTTP ${r.code}")
                        val md = MessageDigest.getInstance("SHA-256"); val all = b.contentLength(); var got = 0L; val buf = ByteArray(64 * 1024)
                        f.outputStream().use { o -> b.byteStream().use { s -> while (true) { ensureActive(); val n = s.read(buf); if (n < 0) break; o.write(buf, 0, n); md.update(buf, 0, n); got += n; if (all > 0) progress = got.toFloat() / all } } }
                        if (md.digest().joinToString("") { "%02x".format(it) } != sha) throw IOException("sha")
                    } }
                val bad = withContext(Dispatchers.IO) { check(c, f) }
                if (bad != null) { stop(c); say(bad, true) } else { phase = Phase.READY; install(c, say) }
            } catch (e: CancellationException) { throw e } catch (e: IOException) { stop(c); say(if (e.message == "sha") L("الملف غير مكتمل، حاول مجدداً") else L("انقطع التنزيل، حاول مجدداً"), true) }
        }
    }
    @Suppress("DEPRECATION") private fun signs(p: PackageInfo?) = p?.signatures?.map { it.toCharsString() }?.toSet()?.ifEmpty { null }
    @Suppress("DEPRECATION") private fun check(c: Context, f: File): String? {
        val n = c.packageManager.getPackageArchiveInfo(f.path, PackageManager.GET_SIGNATURES) ?: return L("ملف التحديث غير صالح")
        if (n.packageName != c.packageName || n.versionCode < code) return L("ملف التحديث غير صالح")
        val a = signs(n); val b = signs(c.packageManager.getPackageInfo(c.packageName, PackageManager.GET_SIGNATURES))
        return if (a != null && b != null && a != b) L("هذه النسخة بتوقيع جديد: احذف التطبيق ثم ثبّتها من رابط التنزيل") else null
    }
    fun install(c: Context, say: (String, Boolean) -> Unit) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 26 && !c.packageManager.canRequestPackageInstalls()) {
                say(L("اسمح لبلدنا بتثبيت التحديث، ثم ارجع واضغط «تثبيت»"), false)
                c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return
            }
            if (Build.VERSION.SDK_INT < 24) { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return }
            c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(FileProvider.getUriForFile(c, c.packageName + ".files", file(c)), "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { say(L("تعذّر فتح المثبّت"), true) }
    }
}
