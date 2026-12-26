package com.kazzaz.sat1000

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

/** مشغّل فيسبوك الرسمي (المضمّن) — احتياطي عندما لا يعطي فيسبوك رابطاً مباشراً. */
class FbWebActivity : AppCompatActivity(), FbHub.Screen {
    private var web: WebView? = null
    private var name = ""
    @Volatile private var st = JSONObject()
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        val url = intent.getStringExtra("url") ?: return finish(); name = intent.getStringExtra("title") ?: ""
        if (!Facebook.isFb(url)) return finish()
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }; setContentView(root)
        try { web = WebView(this).apply {
            setBackgroundColor(Color.BLACK); isFocusable = false
            settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.mediaPlaybackRequiresUserGesture = false; settings.useWideViewPort = true
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = !Facebook.isFb(r.url.toString())   // لا خروج من فيسبوك
                override fun onPageFinished(v: WebView, u: String) { v.evaluateJavascript("document.body.style.background='#000';(function(){var n=0,t=setInterval(function(){var x=document.querySelector('video');if(x){x.muted=false;x.style.objectFit='contain';x.play();clearInterval(t)}if(++n>20)clearInterval(t)},500)})()", null) }
            }
            loadUrl(Facebook.embed(url)) }
            root.addView(web, FrameLayout.LayoutParams(-1, -1))
        } catch (_: Throwable) { Toast.makeText(this, "هذا الجهاز لا يدعم مشغّل فيسبوك", Toast.LENGTH_LONG).show(); finish(); return }
        root.postDelayed(object : Runnable { override fun run() { val w = web ?: return
            w.evaluateJavascript("(function(){var x=document.querySelector('video');return x?JSON.stringify({play:!x.paused,pos:Math.round(x.currentTime*1000),dur:Math.round((isFinite(x.duration)?x.duration:0)*1000)}):'{}'})()") { r ->
                st = try { JSONObject(org.json.JSONTokener(r).nextValue().toString()) } catch (_: Exception) { JSONObject() } }
            w.postDelayed(this, 1500) } }, 2000)
    }
    private fun js(s: String) = web?.evaluateJavascript("(function(){var x=document.querySelector('video');if(!x)return;$s})()", null)
    override fun fbCmd(c: String) = runOnUiThread { when (c) {
        "toggle" -> js("x.paused?x.play():x.pause()"); "back" -> js("x.currentTime=Math.max(0,x.currentTime-10)"); "fwd" -> js("x.currentTime+=10")
        "volup", "voldown" -> PlayerActivity.vol(this, c == "volup"); "stop" -> finish() } }
    override fun fbState(): JSONObject = JSONObject().put("t", name).put("play", st.optBoolean("play")).put("pos", st.optLong("pos")).put("dur", st.optLong("dur"))
    override fun fbClose() = finish()
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val c = when (e.keyCode) { KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "toggle"
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> "fwd"; KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> "back"; else -> null } ?: return super.dispatchKeyEvent(e)
        if (e.action == KeyEvent.ACTION_DOWN && (c != "toggle" || e.repeatCount == 0)) fbCmd(c); return true }
    override fun onStart() { super.onStart(); FbHub.screen = this; web?.onResume() }
    override fun onStop() { super.onStop(); if (FbHub.screen === this) FbHub.screen = null; js("x.pause()"); web?.onPause() }
    override fun onDestroy() { web?.let { (it.parent as? FrameLayout)?.removeView(it); it.destroy() }; web = null; super.onDestroy() }
}
