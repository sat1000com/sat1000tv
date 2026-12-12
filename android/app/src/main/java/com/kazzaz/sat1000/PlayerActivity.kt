package com.kazzaz.sat1000

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import org.json.JSONArray
import java.net.URL
import kotlin.math.abs

class PlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null
    private data class Ch(val url: String, val name: String, val logo: String)
    private val list = mutableListOf<Ch>()
    private var idx = 0
    private lateinit var osd: LinearLayout
    private lateinit var osdLogo: ImageView
    private lateinit var osdName: TextView
    private lateinit var osdNum: TextView
    private val h = Handler(Looper.getMainLooper())
    private val hide = Runnable { osd.animate().alpha(0f).setDuration(300).withEndAction { osd.visibility = View.GONE } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val root = FrameLayout(this)
        val view = PlayerView(this)
        root.addView(view)
        val d = resources.displayMetrics.density
        osd = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding((18 * d).toInt(), (12 * d).toInt(), (24 * d).toInt(), (12 * d).toInt())
            background = GradientDrawable().apply { cornerRadius = 18 * d; setColor(0xCC0B1030.toInt()); setStroke((2 * d).toInt(), 0xFFD9B44A.toInt()) }
            visibility = View.GONE
        }
        osdNum = TextView(this).apply { setTextColor(0xFFD9B44A.toInt()); textSize = 26f; setPadding(0, 0, (14 * d).toInt(), 0) }
        osdLogo = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        osdName = TextView(this).apply { setTextColor(Color.WHITE); textSize = 24f; setPadding((14 * d).toInt(), 0, 0, 0) }
        osd.addView(osdNum)
        osd.addView(osdLogo, LinearLayout.LayoutParams((64 * d).toInt(), (64 * d).toInt()))
        osd.addView(osdName)
        root.addView(osd, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START).apply { setMargins((24 * d).toInt(), (24 * d).toInt(), 0, 0) })
        setContentView(root)
        view.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        intent.getStringExtra("list")?.let {
            val a = JSONArray(it)
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); list.add(Ch(o.getString("u"), o.optString("n"), o.optString("l"))) }
            idx = intent.getIntExtra("idx", 0)
        }
        if (list.isEmpty()) { val u = intent.getStringExtra("url") ?: return finish(); list.add(Ch(u, intent.getStringExtra("title") ?: "", "")) }

        player = ExoPlayer.Builder(this).build().also { p ->
            view.player = p
            p.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    Toast.makeText(this@PlayerActivity, "تعذّر تشغيل البث", Toast.LENGTH_LONG).show()
                }
            })
        }
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (abs(vy) > abs(vx) && abs(vy) > 800) { change(if (vy < 0) 1 else -1); return true }
                return false
            }
        })
        view.setOnTouchListener { _, ev -> gd.onTouchEvent(ev); false }
        playCurrent()
    }

    private fun playCurrent() {
        val c = list[idx]
        player?.apply { setMediaItem(MediaItem.fromUri(c.url)); prepare(); playWhenReady = true }
        showOsd(c)
    }

    private fun change(step: Int) {
        if (list.size < 2) return
        idx = (idx + step + list.size) % list.size
        playCurrent()
    }

    private fun showOsd(c: Ch) {
        h.removeCallbacks(hide)
        osdNum.text = String.format("%02d", idx + 1)
        osdName.text = c.name
        osdLogo.setImageDrawable(null)
        osdLogo.visibility = if (c.logo.isEmpty()) View.GONE else View.VISIBLE
        if (c.logo.startsWith("http")) Thread {
            try {
                val bmp = URL(c.logo).openStream().use { BitmapFactory.decodeStream(it) }
                runOnUiThread { if (list[idx] == c) osdLogo.setImageBitmap(bmp) }
            } catch (_: Exception) { runOnUiThread { osdLogo.visibility = View.GONE } }
        }.start()
        osd.alpha = 1f; osd.visibility = View.VISIBLE
        h.postDelayed(hide, 3000)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> { change(-1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> { change(1); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { showOsd(list[idx]) }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onStop() { super.onStop(); player?.pause() }
    override fun onStart() { super.onStart(); player?.play() }
    override fun onDestroy() { h.removeCallbacks(hide); player?.release(); player = null; super.onDestroy() }
}
