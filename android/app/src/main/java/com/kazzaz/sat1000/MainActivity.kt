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
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)
        web.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.setBackgroundColor(0xFF07051A.toInt())
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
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

        @JavascriptInterface fun getPref(k: String): String? = prefs.getString(k, null)
        @JavascriptInterface fun setPref(k: String, v: String) { prefs.edit().putString(k, v).apply() }
        @JavascriptInterface fun versionName(): String = BuildConfig.VERSION_NAME
        @JavascriptInterface fun openUrl(u: String) {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (_: Exception) {}
        }
        @JavascriptInterface fun exit() { runOnUiThread { finish() } }
    }
}
