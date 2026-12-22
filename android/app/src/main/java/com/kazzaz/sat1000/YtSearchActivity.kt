package com.kazzaz.sat1000

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout

/**
 * 🔴 YouTube search — a private section for the manager's device only.
 * Shows the official YouTube site inside the app (search, play, full screen), so it follows YouTube's own rules.
 */
class YtSearchActivity : Activity() {
    private lateinit var web: WebView
    private var full: View? = null
    private var fullCb: WebChromeClient.CustomViewCallback? = null
    private lateinit var root: FrameLayout

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (!Repo.isManager(this) && !Repo.sp(this).getBoolean("ytPriv", false)) { finish(); return }
        root = FrameLayout(this).apply { setBackgroundColor(0xFF0B0F1E.toInt()) }
        val col = Ui.row(this, true)
        val bar = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(context, 12f), Ui.dp(context, 8f), Ui.dp(context, 12f), Ui.dp(context, 8f)); setBackgroundColor(0xFF111827.toInt()) }
        bar.addView(Ui.text(this, "🔴 يوتيوب", 20f, Color.WHITE, true))
        val q = EditText(this).apply { hint = "ابحث في يوتيوب…"; isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(Color.WHITE); setHintTextColor(0x88FFFFFF.toInt()); textSize = 17f
            background = Ui.round(0x22FFFFFF, Ui.dp(context, 20f).toFloat()); setPadding(Ui.dp(context, 16f), Ui.dp(context, 8f), Ui.dp(context, 16f), Ui.dp(context, 8f)) }
        bar.addView(q, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = Ui.dp(this@YtSearchActivity, 12f) })
        col.addView(bar)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, u: String) = !(u.startsWith("https://m.youtube.com") || u.startsWith("https://www.youtube.com") || u.startsWith("https://accounts.google") || u.startsWith("https://consent."))
            }
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(v: View, cb: CustomViewCallback) { full = v; fullCb = cb; root.addView(v, FrameLayout.LayoutParams(-1, -1)) }
                override fun onHideCustomView() { full?.let { root.removeView(it) }; full = null; fullCb?.onCustomViewHidden() }
            }
            loadUrl("https://m.youtube.com/")
        }
        col.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        q.setOnEditorActionListener { _, _, _ ->
            val s = q.text.toString().trim(); if (s.isNotEmpty()) web.loadUrl("https://m.youtube.com/results?search_query=" + java.net.URLEncoder.encode(s, "UTF-8"))
            web.requestFocus(); true }
    }
    override fun onKeyDown(k: Int, e: KeyEvent): Boolean {
        if (k == KeyEvent.KEYCODE_BACK) { if (full != null) { web.webChromeClient?.onHideCustomView(); return true }; if (web.canGoBack()) { web.goBack(); return true } }
        return super.onKeyDown(k, e)
    }
    override fun onPause() { super.onPause(); if (::web.isInitialized) web.onPause() }
    override fun onResume() { super.onResume(); if (::web.isInitialized) web.onResume() }
    override fun onDestroy() { if (::web.isInitialized) web.destroy(); super.onDestroy() }
}
