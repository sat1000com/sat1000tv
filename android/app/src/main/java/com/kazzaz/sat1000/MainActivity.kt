package com.kazzaz.sat1000

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity() {
    companion object { @JvmStatic var openGroups = false }

    override fun onResume() {
        super.onResume()
        Presence.channel = ""
        if (openGroups && ::web.isInitialized) { openGroups = false; web.evaluateJavascript("showGroups()", null) }
    }

    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)
        web.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.cacheMode = android.webkit.WebSettings.LOAD_CACHE_ELSE_NETWORK
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.setBackgroundColor(0xFF07051A.toInt())
        web.webViewClient = WebViewClient()
        web.webChromeClient = android.webkit.WebChromeClient()
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html" + if (intent.getBooleanExtra("settings", false)) "#settings" else "")
        Presence.start(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { web.evaluateJavascript("onBack()", null) }
        })
    }

    inner class Bridge {
        private val prefs get() = getSharedPreferences("sat", MODE_PRIVATE)

        @JavascriptInterface
        fun httpGet(url: String): String = try {
            var conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10000; conn.readTimeout = 20000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) SAT1000TV")
            conn.instanceFollowRedirects = true
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location"); conn.disconnect()
                conn = URL(loc).openConnection() as HttpURLConnection
            }
            if (conn.responseCode == 200) {
                var b = conn.inputStream.use { it.readBytes() }
                if (b.size > 2 && b[0] == 0x1f.toByte() && b[1] == 0x8b.toByte()) b = java.util.zip.GZIPInputStream(b.inputStream()).use { it.readBytes() }
                String(b, Charsets.UTF_8).removePrefix("\uFEFF")
            } else ""
        } catch (e: Exception) { "" }

        @JavascriptInterface
        fun play(url: String, title: String) {
            startActivity(Intent(this@MainActivity, PlayerActivity::class.java).putExtra("url", url).putExtra("title", title))
        }

        @JavascriptInterface
        fun playList(json: String, idx: Int) {
            startActivity(Intent(this@MainActivity, PlayerActivity::class.java).putExtra("list", json).putExtra("idx", idx))
        }

        @JavascriptInterface
        fun speedTest(url: String): String = try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000; conn.readTimeout = 15000; conn.useCaches = false
            val t0 = System.nanoTime(); var bytes = 0L; val buf = ByteArray(64 * 1024)
            conn.inputStream.use { inp -> while (true) { val n = inp.read(buf); if (n < 0) break; bytes += n; if (System.nanoTime() - t0 > 8_000_000_000L) break } }
            val sec = (System.nanoTime() - t0) / 1e9
            String.format(java.util.Locale.US, "%.1f", bytes * 8 / sec / 1_000_000)
        } catch (e: Exception) { "" }

        private val pool = java.util.concurrent.Executors.newFixedThreadPool(4)
        @JavascriptInterface fun prefetchLogos(json: String) {
            try {
                val a = org.json.JSONArray(json)
                for (i in 0 until a.length()) {
                    val u = a.getString(i)
                    if (!u.startsWith("http")) continue
                    val f = java.io.File(cacheDir, "logo_" + u.hashCode().toString(16))
                    if (f.exists()) continue
                    pool.execute { try { val t = java.io.File(f.path + ".tmp"); URL(u).openStream().use { inp -> t.outputStream().use { inp.copyTo(it) } }; t.renameTo(f) } catch (_: Exception) {} }
                }
            } catch (_: Exception) {}
        }

        @JavascriptInterface fun listRecordings(): String {
            val a = org.json.JSONArray()
            Recorder.dir(this@MainActivity).listFiles()?.filter { !it.name.endsWith(".audio.ts") }?.sortedByDescending { it.lastModified() }?.forEach {
                a.put(org.json.JSONObject().put("n", it.name).put("s", it.length() + java.io.File(it.parentFile, it.nameWithoutExtension + ".audio.ts").length()).put("t", it.lastModified()).put("rec", Recorder.active && Recorder.file == it))
            }
            return a.toString()
        }
        @JavascriptInterface fun deleteRecording(n: String) { val f = java.io.File(Recorder.dir(this@MainActivity), n); if (Recorder.file == f) Recorder.stop(); f.delete(); java.io.File(f.parentFile, f.nameWithoutExtension + ".audio.ts").delete() }
        @JavascriptInterface fun playRecording(n: String) {
            startActivity(Intent(this@MainActivity, PlayerActivity::class.java).putExtra("file", java.io.File(Recorder.dir(this@MainActivity), n).path))
        }
        @JavascriptInterface fun recStatus(): String = if (Recorder.active) (if (Recorder.paused) "paused" else "rec") + "|" + Recorder.channel + "|" + Recorder.bytes else ""
        @JavascriptInterface fun recPause(p: Boolean) { Recorder.paused = p }
        @JavascriptInterface fun recStop() { Recorder.stop() }

        @JavascriptInterface fun writeCache(name: String, text: String) { try { java.io.File(filesDir, "c_$name.json").writeText(text) } catch (_: Exception) {} }
        @JavascriptInterface fun readCache(name: String): String = try { java.io.File(filesDir, "c_$name.json").let { if (it.exists()) it.readText() else "" } } catch (_: Exception) { "" }

        @JavascriptInterface fun getPref(k: String): String? = prefs.getString(k, null)
        @JavascriptInterface fun setPref(k: String, v: String) { prefs.edit().putString(k, v).apply() }
        @JavascriptInterface fun versionName(): String = BuildConfig.VERSION_NAME
        @JavascriptInterface fun openUrl(u: String) {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (_: Exception) {}
        }
        @JavascriptInterface
        fun installUpdate(url: String) {
            Thread {
                try {
                    val f = java.io.File(cacheDir, "update.apk")
                    var conn = URL(url).openConnection() as HttpURLConnection
                    conn.instanceFollowRedirects = true
                    if (conn.responseCode in 300..399) conn = URL(conn.getHeaderField("Location")).openConnection() as HttpURLConnection
                    val total = conn.contentLength.toLong()
                    var done = 0L; var last = -1
                    conn.inputStream.use { inp -> f.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) { val n = inp.read(buf); if (n < 0) break; out.write(buf, 0, n); done += n
                            val pct = if (total > 0) (done * 100 / total).toInt() else -1
                            if (pct != last) { last = pct; runOnUiThread { web.evaluateJavascript("updProgress($pct)", null) } } }
                    } }
                    runOnUiThread {
                        if (android.os.Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
                            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                            web.evaluateJavascript("updProgress(-2)", null); return@runOnUiThread
                        }
                        val uri = androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.files", f)
                        startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                } catch (e: Exception) { runOnUiThread { web.evaluateJavascript("updProgress(-3)", null) } }
            }.start()
        }

        @JavascriptInterface fun exit() { runOnUiThread { finish() } }
    }
}
