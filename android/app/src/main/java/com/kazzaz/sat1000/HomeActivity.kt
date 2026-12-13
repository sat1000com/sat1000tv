package com.kazzaz.sat1000

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Native home screen (fast): header, welcome, caption and 4x2 wide tiles. */
class HomeActivity : AppCompatActivity() {
    private val tiles = listOf(
        Triple("live", "📺", "بث مباشر"), Triple("radio", "📻", "راديو"), Triple("recent", "🕘", "المشاهدة الأخيرة"), Triple("movies", "🎬", "أفلام"),
        Triple("series", "🎞️", "مسلسلات"), Triple("favorites", "⭐", "المفضلة"), Triple("top", "📊", "الأكثر"), Triple("settings", "⚙️", "الإعدادات"))
    private val caps = mapOf("live" to "القنوات المباشرة", "radio" to "محطات الراديو", "recent" to "شاهدت مؤخراً", "movies" to "أحدث الأفلام",
        "series" to "المسلسلات", "favorites" to "قنواتك المفضلة", "top" to "الأكثر مشاهدة", "settings" to "إعدادات التطبيق")
    private lateinit var root: FrameLayout
    private lateinit var cap: TextView
    private lateinit var grid: LinearLayout
    private lateinit var welcome: TextView
    private lateinit var welcomeSub: TextView
    private var splash: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        root = FrameLayout(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF0E1E52.toInt(), Ui.BG2, 0xFF1C1040.toInt())) }
        setContentView(root)
        build()
        showSplash()
        Presence.start(this)
        Thread {
            if (Repo.loadCache(this)) runOnUiThread { applyCfg() }
            val ok = Repo.refresh(this)
            runOnUiThread {
                if (ok) applyCfg()
                if (Repo.cfg.optBoolean("maintenance")) { maintenance(); return@runOnUiThread }
                Updater.check(this)
            }
        }.start()
    }

    private fun showSplash() {
        val wide = resources.displayMetrics.widthPixels > resources.displayMetrics.heightPixels
        val iv = ImageView(this).apply {
            setBackgroundColor(Color.BLACK); scaleType = if (wide) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
            try { setImageBitmap(BitmapFactory.decodeStream(assets.open(if (wide) "splash_wide.jpg" else "splash.jpg"))) } catch (_: Exception) {}
        }
        root.addView(iv, FrameLayout.LayoutParams(-1, -1)); splash = iv
        root.postDelayed({ iv.animate().alpha(0f).setDuration(300).withEndAction { root.removeView(iv); splash = null; focusFirst() } }, 1300)
    }

    private fun build() {
        val acc = Repo.accent(this)
        val col = Ui.row(this, true).apply { setPadding(Ui.dp(context, 28f), Ui.dp(context, 18f), Ui.dp(context, 28f), Ui.dp(context, 18f)); gravity = Gravity.TOP }
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        // header
        val head = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val logo = ImageView(this).apply { try { setImageBitmap(BitmapFactory.decodeStream(assets.open("logo_inf.jpg"))) } catch (_: Exception) {}; scaleType = ImageView.ScaleType.FIT_CENTER }
        head.addView(logo, LinearLayout.LayoutParams(Ui.dp(this, 110f), Ui.dp(this, 56f)))
        val tcol = Ui.row(this, true).apply { gravity = Gravity.START }
        tcol.addView(Ui.text(this, Repo.cfg.optString("appName", "SAT 1000 TV"), 30f, 0xFFE8EDF7.toInt(), true).apply { tag = "appName" })
        tcol.addView(Ui.text(this, "4K UHD • BROADCAST • STREAMING", 13f, Ui.GOLD, true).apply { letterSpacing = 0.12f })
        head.addView(tcol, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = Ui.dp(this@HomeActivity, 14f) })
        col.addView(head)
        col.addView(View(this).apply { setBackgroundColor(0x332F9BFF) }, LinearLayout.LayoutParams(-1, Ui.dp(this, 1f)).apply { topMargin = Ui.dp(this@HomeActivity, 10f) })
        // welcome
        val hero = Ui.row(this, true).apply { gravity = Gravity.CENTER; background = Ui.round(0x66000000, Ui.dp(context, 18f).toFloat(), 0x22FFFFFF, Ui.dp(context, 1f)); setPadding(0, Ui.dp(context, 14f), 0, Ui.dp(context, 14f)) }
        welcome = Ui.text(this, "", 26f, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        welcomeSub = Ui.text(this, "", 14f, 0xFFC9D1E3.toInt()).apply { gravity = Gravity.CENTER }
        hero.addView(welcome); hero.addView(welcomeSub)
        col.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@HomeActivity, 14f) })
        // caption
        cap = Ui.text(this, "القنوات المباشرة", 20f, Ui.GOLD, true).apply {
            gravity = Gravity.CENTER; setPadding(Ui.dp(context, 28f), Ui.dp(context, 6f), Ui.dp(context, 28f), Ui.dp(context, 6f))
            background = Ui.round(0xFF0A0A14.toInt(), Ui.dp(context, 12f).toFloat(), Ui.GOLD, Ui.dp(context, 2f)) }
        col.addView(cap, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = Ui.dp(this@HomeActivity, 14f); bottomMargin = Ui.dp(this@HomeActivity, 10f) })
        // tiles 4x2
        grid = Ui.row(this, true)
        col.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        buildTiles(acc)
        applyCfg()
    }

    private fun buildTiles(acc: Int) {
        grid.removeAllViews()
        val vis = tiles.filter { Repo.cfg.optJSONObject("sections")?.optJSONObject(it.first)?.optBoolean("on", true) != false }
        vis.chunked(4).forEach { rowItems ->
            val r = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
            rowItems.forEach { (k, ic, def) ->
                val t = Ui.row(this).apply {
                    isFocusable = true; isClickable = true; layoutDirection = View.LAYOUT_DIRECTION_RTL
                    setPadding(Ui.dp(context, 18f), 0, Ui.dp(context, 18f), 0)
                    background = Ui.focusBg(context, 0xFF0D1730.toInt(), (acc and 0x00FFFFFF) or 0x66000000, acc)
                    addView(Ui.text(context, ic, 30f), LinearLayout.LayoutParams(-2, -2))
                    addView(Ui.text(context, Repo.sectionTitle(k, def), 19f, Color.WHITE, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
                        LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = Ui.dp(context, 14f) })
                    setOnClickListener { open(k) }
                    setOnFocusChangeListener { v, f -> if (f) { cap.text = caps[k]; v.animate().scaleX(1.03f).scaleY(1.03f).setDuration(80).start() } else v.animate().scaleX(1f).scaleY(1f).setDuration(80).start() }
                }
                r.addView(t, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(Ui.dp(this@HomeActivity, 6f), Ui.dp(this@HomeActivity, 6f), Ui.dp(this@HomeActivity, 6f), Ui.dp(this@HomeActivity, 6f)) })
            }
            repeat(4 - rowItems.size) { r.addView(View(this), LinearLayout.LayoutParams(0, -1, 1f)) }
            grid.addView(r, LinearLayout.LayoutParams(-1, 0, 1f))
        }
    }

    private fun applyCfg() {
        val c = Repo.cfg
        welcome.text = c.optString("welcomeTitle").ifEmpty { "مرحباً بك في عالم SAT 1000 TV" }
        welcomeSub.text = c.optString("welcomeText").ifEmpty { "اختر من القائمة بالأسفل لمشاهدة القنوات المجانية." }
        root.findViewWithTag<TextView>("appName")?.text = c.optString("appName", "SAT 1000 TV")
        buildTiles(Repo.accent(this)); if (splash == null) focusFirst()
    }

    private fun focusFirst() { (grid.getChildAt(0) as? LinearLayout)?.getChildAt(0)?.requestFocus() }

    private fun maintenance() {
        root.removeAllViews()
        root.addView(Ui.text(this, Repo.cfg.optString("maintenanceMsg", "التطبيق تحت الصيانة"), 26f, Color.WHITE, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -1))
    }

    private fun open(k: String) {
        if (k == "settings") { startActivity(Intent(this, SettingsActivity::class.java)); return }
        startActivity(Intent(this, ListActivity::class.java).putExtra("section", k))
    }

    override fun onResume() { super.onResume(); Presence.channel = ""; if (::grid.isInitialized && Repo.accent(this) != lastAcc) { lastAcc = Repo.accent(this); buildTiles(lastAcc); focusFirst() } }
    private var lastAcc = 0

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) { finish(); return true }
        return super.onKeyDown(keyCode, event)
    }
}
