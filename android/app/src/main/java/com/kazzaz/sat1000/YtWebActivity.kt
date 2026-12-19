package com.kazzaz.sat1000

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.appcompat.app.AppCompatActivity

/** Fallback when YouTube blocks direct extraction: the official YouTube embedded player. */
class YtWebActivity : AppCompatActivity() {
    private lateinit var web: WebView
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_FULLSCREEN)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        val ids = (intent.getStringExtra("ids") ?: "").split(",").map { it.trim() }.filter { Regex("^[A-Za-z0-9_-]{11}$").matches(it) }
        if (ids.isEmpty()) { finish(); return }
        val start = intent.getIntExtra("start", 0).coerceAtLeast(0)
        val rest = if (ids.size > 1) "&playlist=" + ids.drop(1).joinToString(",") else ""
        val src = "https://www.youtube.com/embed/${ids[0]}?autoplay=1&playsinline=1&rel=0&modestbranding=1&fs=1&start=$start$rest"
        web = WebView(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
        }
        setContentView(web)
        val html = """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><style>html,body{margin:0;height:100%;background:#000;overflow:hidden}iframe{position:fixed;inset:0;width:100%;height:100%;border:0}</style></head>
<body><iframe src="$src" allow="autoplay; encrypted-media; fullscreen; picture-in-picture" allowfullscreen></iframe></body></html>"""
        web.loadDataWithBaseURL("https://kazzaz.site/", html, "text/html", "utf-8", null)
    }
    override fun onPause() { super.onPause(); if (::web.isInitialized) web.onPause() }
    override fun onResume() { super.onResume(); if (::web.isInitialized) web.onResume() }
    override fun onDestroy() { if (::web.isInitialized) { web.loadUrl("about:blank"); web.destroy() }; super.onDestroy() }
}
