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
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** Native home screen (fast): header, welcome, caption and 4x2 wide tiles. */
class HomeActivity : AppCompatActivity() {
    private val tiles = listOf(
        Triple("live", "${R.drawable.ic_tv}", "بث مباشر"), Triple("radio", "${R.drawable.ic_radio}", "راديو"), Triple("recent", "${R.drawable.ic_history}", "المشاهدة الأخيرة"), Triple("movies", "${R.drawable.ic_movies}", "أفلام"),
        Triple("series", "${R.drawable.ic_series}", "مسلسلات"), Triple("favorites", "${R.drawable.ic_star}", "المفضلة"), Triple("top", "${R.drawable.ic_bars}", "الأكثر"), Triple("settings", "${R.drawable.ic_settings}", "الإعدادات"), Triple("fb", "${R.drawable.ic_tv}", "فيسبوك"))
    private val caps = mapOf("live" to "القنوات المباشرة", "radio" to "محطات الراديو", "recent" to "شاهدت مؤخراً", "movies" to "أحدث الأفلام",
        "series" to "المسلسلات", "favorites" to "قنواتك المفضلة", "top" to "الأكثر مشاهدة", "settings" to "إعدادات التطبيق", "fb" to "فيديوهات فيسبوك من هاتفك")
    private lateinit var root: FrameLayout
    private lateinit var cap: TextView
    private lateinit var grid: LinearLayout
    private lateinit var welcome: TextView
    private lateinit var welcomeSub: TextView
    private var splash: View? = null
    /** Phone (small screen): compact layout + scrollable tiles so menus always show. */
    private val phone by lazy { resources.configuration.smallestScreenWidthDp < 600 }
    private fun z(v: Float) = if (phone) v * 0.62f else v

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.crashGuard(this)   // silent: an interrupted refresh only re-downloads the lists (no message, nothing deleted)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        root = FrameLayout(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF12284A.toInt(), 0xFF0A1830.toInt(), 0xFF081324.toInt())) }
        setContentView(root)
        build()
        showSplash()
        Presence.start(this)
        Thread {
            if (Repo.loadCache(this) || Repo.loadPlanted(this)) runOnUiThread { applyCfg() }
            val ok = Repo.refresh(this, false)
            Lic.verify(this)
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
        root.postDelayed({ iv.animate().alpha(0f).setDuration(300).withEndAction { root.removeView(iv); splash = null; focusFirst(); checkGate(); checkBroadcast(); root.postDelayed({ if (!isFinishing && !bcShowing) NetInfo.askOnce(this) }, 1500) } }, 1300)
    }

    private fun icon(res: Int, color: Int, size: Float) = ImageView(this).apply { setImageResource(res); setColorFilter(color); layoutParams = LinearLayout.LayoutParams(Ui.dp(context, size), Ui.dp(context, size)) }

    private fun glowBg(acc: Int, r: Float): android.graphics.drawable.StateListDrawable {
        val d = Ui.dp(this, 1f)
        fun fill(c1: Int, c2: Int) = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(c1, c2)).apply { cornerRadius = r }
        val a = acc and 0x00FFFFFF
        val normal = android.graphics.drawable.LayerDrawable(arrayOf(
            fill(0xFF0E1B3D.toInt(), 0xFF081226.toInt()),
            GradientDrawable().apply { cornerRadius = r; setColor(0); setStroke(2 * d, a or 0xCC000000.toInt()) }))
        val focus = android.graphics.drawable.LayerDrawable(arrayOf(
            GradientDrawable().apply { cornerRadius = r + 6 * d; setColor(0); setStroke(8 * d, a or 0x22000000) },
            GradientDrawable().apply { cornerRadius = r + 3 * d; setColor(0); setStroke(5 * d, a or 0x55000000) },
            fill(0xFF1A3A7A.toInt(), 0xFF0E2350.toInt()),
            GradientDrawable().apply { cornerRadius = r; setColor(0); setStroke(3 * d, lighten(acc)) }))
        focus.setLayerInset(2, 3 * d, 3 * d, 3 * d, 3 * d); focus.setLayerInset(3, 3 * d, 3 * d, 3 * d, 3 * d); focus.setLayerInset(1, 1 * d, 1 * d, 1 * d, 1 * d)
        normal.setLayerInset(0, 3 * d, 3 * d, 3 * d, 3 * d); normal.setLayerInset(1, 3 * d, 3 * d, 3 * d, 3 * d)
        return android.graphics.drawable.StateListDrawable().apply { addState(intArrayOf(android.R.attr.state_focused), focus); addState(intArrayOf(android.R.attr.state_pressed), focus); addState(intArrayOf(), normal) }
    }
    private fun lighten(c: Int): Int { val r = (Color.red(c) + 255) / 2; val g = (Color.green(c) + 255) / 2; val b = (Color.blue(c) + 255) / 2; return Color.rgb(r, g, b) }

    private fun goldBtn(t: String, filled: Boolean, on: () -> Unit) = Ui.text(this, t, z(17f), if (filled) 0xFF1A1405.toInt() else Ui.GOLD, true).apply {
        gravity = Gravity.CENTER; isFocusable = true; isClickable = true
        setPadding(Ui.dp(context, z(30f)), Ui.dp(context, z(10f)), Ui.dp(context, z(30f)), Ui.dp(context, z(10f)))
        val r = Ui.dp(context, 26f).toFloat()
        background = android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), Ui.round(if (filled) 0xFFF2CF62.toInt() else 0x33D9B44A, r, Color.WHITE, Ui.dp(context, 3f)))
            addState(intArrayOf(), Ui.round(if (filled) Ui.GOLD else 0x22000000, r, Ui.GOLD, Ui.dp(context, 2f)))
        }
        setOnClickListener { on() }
    }

    private fun build() {
        val acc = Repo.accent(this)
        val col = Ui.row(this, true).apply { setPadding(0, 0, 0, Ui.dp(context, 16f)); gravity = Gravity.TOP }
        if (phone) {
            col.setPadding(Ui.dp(this, 12f), Ui.dp(this, 6f), Ui.dp(this, 12f), Ui.dp(this, 6f))
            val sc = android.widget.ScrollView(this).apply { isFillViewport = true }
            sc.addView(col, FrameLayout.LayoutParams(-1, -2)); root.addView(sc, FrameLayout.LayoutParams(-1, -1))
        } else root.addView(col, FrameLayout.LayoutParams(-1, -1))
        // ===== header in the «SAT 1000 premium» style: gold frame, logo in the middle, weather right, tools left =====
        val headF = FrameLayout(this)
        headF.addView(HeadFrame(this), FrameLayout.LayoutParams(-1, -1))
        val head = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER_VERTICAL }
        // left: subscribe + tools
        val tools = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; gravity = Gravity.CENTER_VERTICAL; setPadding(Ui.dp(context, z(18f)), 0, 0, Ui.dp(context, z(34f))) }
        tools.addView(goldBtn("👑 طريقة إشتراك رسمي", true) {
            val u = Repo.cfg.optString("subscribeUrl").ifEmpty { "https://kazzaz.site/sapro/" }
            try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(u))) } catch (_: Exception) {}
        }.apply { textSize = z(15f); setPadding(Ui.dp(context, z(20f)), Ui.dp(context, z(8f)), Ui.dp(context, z(20f)), Ui.dp(context, z(8f))) })
        listOf(Triple(R.drawable.ic_power, 0xFF38BDF8.toInt()) { exitApp(true) }, Triple(R.drawable.ic_sun, 0xFFE6ECF5.toInt()) { startActivity(Intent(this, SettingsActivity::class.java).putExtra("tab", "look")) },
            Triple(R.drawable.ic_search, 0xFFE6ECF5.toInt()) { openList("live", true) }).forEach { (r, c, f) ->
            tools.addView(icon(r, c, z(30f)).apply {
                isFocusable = true; isClickable = true; setPadding(Ui.dp(context, 7f), Ui.dp(context, 7f), Ui.dp(context, 7f), Ui.dp(context, 7f))
                background = android.graphics.drawable.StateListDrawable().apply { addState(intArrayOf(android.R.attr.state_focused), Ui.round(0x332F9BFF.toInt(), Ui.dp(context, 22f).toFloat(), Ui.GOLD, Ui.dp(context, 2f))); addState(intArrayOf(), Ui.round(0, 1f)) }
                setOnClickListener { f() }
            }, LinearLayout.LayoutParams(Ui.dp(this, z(46f)), Ui.dp(this, z(46f))).apply { marginStart = Ui.dp(this@HomeActivity, z(12f)) })
        }
        head.addView(tools, LinearLayout.LayoutParams(0, -2, 1f))
        // center: infinity logo + gold title
        val mid = Ui.row(this, true).apply { gravity = Gravity.CENTER_HORIZONTAL }
        mid.addView(ImageView(this).apply { setImageBitmap(homeImg("logo")); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }, LinearLayout.LayoutParams(-2, Ui.dp(this, if (phone) 58f else 86f)))
        val title = Ui.text(this, Repo.cfg.optString("appName", "SAT 1000 TV"), if (phone) 24f else 36f, Ui.GOLD, true).apply { tag = "appName"; maxLines = 1; isSingleLine = true; typeface = Ui.HEAVY; letterSpacing = 0.03f; gravity = Gravity.CENTER; setShadowLayer(16f, 0f, 2f, 0x99000000.toInt()) }
        title.post { title.paint.shader = android.graphics.LinearGradient(0f, 0f, 0f, title.textSize, intArrayOf(0xFFFFF1C1.toInt(), 0xFFE8C565.toInt(), 0xFFB8892E.toInt()), null, android.graphics.Shader.TileMode.CLAMP); title.invalidate() }
        mid.addView(title, LinearLayout.LayoutParams(-2, -2))
        mid.addView(Ui.text(this, "PREMIUM 4K UHD • BROADCAST • STREAMING", if (phone) 8f else 11f, 0xFFE0C477.toInt(), true).apply { letterSpacing = 0.06f; gravity = Gravity.CENTER; maxLines = 1; isSingleLine = true })
        head.addView(mid, LinearLayout.LayoutParams(0, -2, 1.15f).apply { setMargins(0, Ui.dp(this@HomeActivity, 4f), 0, Ui.dp(this@HomeActivity, 10f)) })
        // right: weather + data used
        val right = Ui.row(this, true).apply { gravity = Gravity.END; setPadding(0, 0, Ui.dp(context, z(22f)), Ui.dp(context, z(30f))) }
        wxView = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE }
        right.addView(wxView)
        val dataTv = Ui.text(this, "", z(13f), 0xFFF0CF74.toInt()).apply { gravity = Gravity.END; setPadding(0, Ui.dp(context, z(10f)), 0, 0) }
        right.addView(dataTv)
        head.addView(right, LinearLayout.LayoutParams(0, -2, 1f))
        headF.addView(head, FrameLayout.LayoutParams(-1, -1))
        col.addView(headF, LinearLayout.LayoutParams(-1, Ui.dp(this, if (phone) 150f else 190f)))   // fixed height: the gold frame never grows
        welcome = Ui.text(this, "", 1f); welcomeSub = Ui.text(this, "", 1f)   // kept for applyCfg (not shown in this style)
        Weather.cached(this)?.let { showWx(it) }
        Thread { val w = Weather.load(this); runOnUiThread { if (w != null && !isFinishing) showWx(w) } }.start()
        // 🌤 weather on the lock screen (asks for notification permission once on Android 13+)
        if (WxNote.on(this)) { if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED && Repo.getStr(this, "wxAsk").isEmpty()) {
            Repo.putStr(this, "wxAsk", "1"); requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 73) }; WxNote.start(this) }
        val dataTick = object : Runnable { override fun run() {
            dataTv.text = "📶 استهلاك البيانات آخر ساعة: " + DataMeter.fmt(DataMeter.lastHour(this@HomeActivity)); dataTv.postDelayed(this, 30_000) } }
        dataTv.post(dataTick)
        // ===== gold ribbon caption with sound waves on both sides =====
        val capRow = Ui.row(this).apply { gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        cap = Ui.text(this, "القنوات المباشرة", z(24f), 0xFF2A1E05.toInt(), true).apply {
            gravity = Gravity.CENTER; typeface = Ui.HEAVY; setPadding(Ui.dp(context, z(46f)), Ui.dp(context, z(8f)), Ui.dp(context, z(46f)), Ui.dp(context, z(8f)))
            background = android.graphics.drawable.LayerDrawable(arrayOf(
                GradientDrawable().apply { cornerRadius = Ui.dp(context, 14f).toFloat(); setColor(0); setStroke(Ui.dp(context, 3f), 0x5538BDF8) },
                GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFFF6DD8C.toInt(), 0xFFD9B04A.toInt(), 0xFFB98A2C.toInt())).apply { cornerRadius = Ui.dp(context, 12f).toFloat(); setStroke(Ui.dp(context, 1f), 0xFFFFF0B8.toInt()) })).apply {
                val d = Ui.dp(context, 2f); setLayerInset(1, d, d, d, d) } }
        capRow.addView(WaveLine(this, false), LinearLayout.LayoutParams(0, Ui.dp(this, z(60f)), 1f))
        capRow.addView(cap)
        capRow.addView(WaveLine(this, true), LinearLayout.LayoutParams(0, Ui.dp(this, z(60f)), 1f))
        col.addView(capRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = Ui.dp(this@HomeActivity, z(6f)); bottomMargin = Ui.dp(this@HomeActivity, z(10f)) })
        grid = Ui.row(this, true).apply { setPadding(Ui.dp(context, z(40f)), 0, Ui.dp(context, z(40f)), 0) }
        col.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))   // tiles fill the rest of the screen (phone too)
        buildTiles(acc)
        applyCfg()
    }

    private fun openList(k: String, search: Boolean) = startActivity(Intent(this, ListActivity::class.java).putExtra("section", k).putExtra("search", search))

    /** section colours of the premium style */
    private val tint = mapOf("live" to 0xFF2BA7D9.toInt(), "movies" to 0xFF9C7C93.toInt(), "series" to 0xFF7C6BE0.toInt(), "radio" to 0xFFD8A23E.toInt(),
        "favorites" to 0xFFE3C35A.toInt(), "settings" to 0xFF8FA3B8.toInt(), "recent" to 0xFF38BDF8.toInt(), "top" to 0xFFF59E0B.toInt(), "fb" to 0xFF1877F2.toInt())
    private val imgKey = mapOf("live" to "live", "movies" to "movies", "series" to "series", "radio" to "radio", "favorites" to "fav", "settings" to "set")
    private val imgCache = HashMap<String, android.graphics.Bitmap?>()
    private fun homeImg(k: String) = imgCache.getOrPut(k) { try { assets.open("home_$k.png").use { BitmapFactory.decodeStream(it) } } catch (_: Exception) { null } }
    private fun mix(c: Int, f: Float, base: Int = 0xFF0B1730.toInt()) = Color.rgb((Color.red(c) * f + Color.red(base) * (1 - f)).toInt(), (Color.green(c) * f + Color.green(base) * (1 - f)).toInt(), (Color.blue(c) * f + Color.blue(base) * (1 - f)).toInt())
    private fun tileBg(t: Int, gold: Boolean): android.graphics.drawable.StateListDrawable {
        val d = Ui.dp(this, 1f); val r = Ui.dp(this, 18f).toFloat(); val f1 = if (gold) 0.50f else 0.34f; val f2 = if (gold) 0.30f else 0.16f
        fun body(k: Float) = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(mix(t, f1 * k), mix(t, f2 * k), mix(t, f1 * 0.8f * k))).apply { cornerRadius = r }
        val normal = android.graphics.drawable.LayerDrawable(arrayOf(body(1f), GradientDrawable().apply { cornerRadius = r; setColor(0); setStroke(2 * d, (t and 0x00FFFFFF) or 0x99000000.toInt()) }))
        val focus = android.graphics.drawable.LayerDrawable(arrayOf(
            GradientDrawable().apply { cornerRadius = r + 6 * d; setColor(0); setStroke(8 * d, (t and 0x00FFFFFF) or 0x33000000) },
            body(1.35f), GradientDrawable().apply { cornerRadius = r; setColor(0); setStroke(3 * d, lighten(t)) }))
        focus.setLayerInset(1, 4 * d, 4 * d, 4 * d, 4 * d); focus.setLayerInset(2, 4 * d, 4 * d, 4 * d, 4 * d)
        normal.setLayerInset(0, 4 * d, 4 * d, 4 * d, 4 * d); normal.setLayerInset(1, 4 * d, 4 * d, 4 * d, 4 * d)
        return android.graphics.drawable.StateListDrawable().apply { addState(intArrayOf(android.R.attr.state_focused), focus); addState(intArrayOf(android.R.attr.state_pressed), focus); addState(intArrayOf(), normal) }
    }
    private fun buildTiles(acc: Int) {
        grid.removeAllViews()
        val hid = Design.list(this, "hideTiles"); val ord = Design.list(this, "tileOrder")
        val vis = tiles.filter { Repo.cfg.optJSONObject("sections")?.optJSONObject(it.first)?.optBoolean("on", true) != false && it.first !in hid }
            .sortedBy { ord.indexOf(it.first).let { i -> if (i < 0) 99 + tiles.indexOf(it) else i } }
        val per = Design.int(this, "homeCols", if (phone) 2 else 3).coerceIn(1, 6)
        val ts = Design.dbl(this, "tileScale", 1.0).toFloat()
        vis.chunked(per).forEach { rowItems ->
            val r = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
            rowItems.forEach { (k, ic, def) ->
                val t = tint[k] ?: acc; val gold = k == "radio" || k == "favorites"
                val tile = Ui.row(this, true).apply {
                    isFocusable = true; isClickable = true; gravity = Gravity.CENTER
                    setPadding(Ui.dp(context, 8f), Ui.dp(context, z(8f)), Ui.dp(context, 8f), Ui.dp(context, z(10f)))
                    background = tileBg(t, gold)
                    val bm = imgKey[k]?.let { homeImg(it) }
                    if (bm != null) addView(ImageView(context).apply { setImageBitmap(bm); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER },
                        LinearLayout.LayoutParams(-2, Ui.dp(context, (if (phone) 46f else 74f) * ts)))
                    else addView(icon(ic.toInt(), lighten(t), (if (phone) 40f else 62f) * ts))
                    addView(Ui.text(context, Repo.sectionTitle(k, def), (if (phone) 20f else 30f) * ts, Color.WHITE, true).apply {
                        maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; gravity = Gravity.CENTER; typeface = Ui.HEAVY; setShadowLayer(8f, 0f, 2f, 0xAA000000.toInt()) },
                        LinearLayout.LayoutParams(-2, -2).apply { topMargin = Ui.dp(context, z(6f)) })
                    setOnClickListener { open(k) }
                    setOnFocusChangeListener { v, f -> if (f) { cap.text = caps[k]; v.animate().scaleX(1.04f).scaleY(1.04f).setDuration(90).start() } else v.animate().scaleX(1f).scaleY(1f).setDuration(90).start() }
                }
                r.addView(tile, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(Ui.dp(this@HomeActivity, z(12f)), Ui.dp(this@HomeActivity, z(9f)), Ui.dp(this@HomeActivity, z(12f)), Ui.dp(this@HomeActivity, z(9f))) })
            }
            repeat(per - rowItems.size) { r.addView(View(this), LinearLayout.LayoutParams(0, -1, 1f)) }
            if (phone) r.minimumHeight = Ui.dp(this, 110f * ts)
            grid.addView(r, LinearLayout.LayoutParams(-1, 0, 1f))
        }
    }

    private fun applyCfg() {
        val c = Repo.cfg
        welcome.text = c.optString("welcomeTitle").ifEmpty { "مرحباً بك في عالم SAT 1000 TV" }
        welcomeSub.text = c.optString("welcomeText").ifEmpty { "اختر من القائمة بالأسفل لمشاهدة القنوات المجانية." }
        root.findViewWithTag<TextView>("appName")?.text = c.optString("appName", "SAT 1000 TV")
        buildTiles(Repo.accent(this)); if (splash == null) checkBroadcast(); if (splash == null) { focusFirst(); if (needLogin() && (gateView == null || gateUser != Lic.userMode())) showGate() else if (!needLogin()) checkGate() }
    }

    // ---------- mandatory login (off until the admin enables forceLogin) ----------
    private var gateView: View? = null
    private var gateUser = false
    private fun needLogin() = !Repo.cfg.optBoolean("freeAccess", false) && !Lic.active(this)
    private var lastOwn = ""
    private lateinit var wxView: LinearLayout
    private fun showWx(w: Weather.W) {
        val (ic, tx) = Weather.look(w); wxView.removeAllViews()
        wxView.addView(Ui.text(this, ic, z(40f), Color.WHITE))
        wxView.addView(Ui.text(this, "${w.temp}°", z(46f), Color.WHITE, true).apply { typeface = Ui.HEAVY; setShadowLayer(12f, 0f, 0f, 0x8838BDF8.toInt()) }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = Ui.dp(this@HomeActivity, 10f) })
        val col = Ui.row(this, true).apply { setPadding(Ui.dp(context, 12f), 0, 0, 0) }
        col.addView(Ui.text(this, w.city + (if (tx.isNotEmpty()) " • $tx" else ""), z(18f), Color.WHITE, true))
        col.addView(Ui.text(this, "↑${w.hi}°  ↓${w.lo}°   💧${w.hum}%   ${w.wind} كم/س", z(13f), 0xFFC9D1E3.toInt()))
        wxView.addView(col); wxView.visibility = View.VISIBLE
    }
    // ---------- broadcast message from the panel: stays until the user presses OK ----------
    private var bcShowing = false
    private var bcView: View? = null
    private fun checkBroadcast() {
        val b = Repo.cfg.optJSONObject("broadcast") ?: return
        val id = b.optString("id"); val txt = b.optString("text").trim()
        if (!b.optBoolean("on") || id.isEmpty() || txt.isEmpty() || bcShowing || isFinishing) return
        if (Repo.sp(this).getString("bcSeen", "") == id) return
        bcShowing = true
        val d = { v: Float -> Ui.dp(this, v) }
        val ov = FrameLayout(this).apply { isClickable = true; setBackgroundColor(0xCC000000.toInt()); alpha = 0f }
        val box = Ui.row(this, true).apply {
            gravity = Gravity.CENTER_HORIZONTAL; setPadding(d(34f), d(22f), d(34f), d(22f))
            background = android.graphics.drawable.LayerDrawable(arrayOf(
                GradientDrawable().apply { cornerRadius = d(30f).toFloat(); setColor(0); setStroke(d(10f), 0x33D9B44A) },
                GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF16306E.toInt(), 0xFF0A1230.toInt(), 0xFF2A1450.toInt())).apply { cornerRadius = d(24f).toFloat(); setStroke(d(3f), Ui.GOLD) }
            )).apply { setLayerInset(1, d(5f), d(5f), d(5f), d(5f)) }
        }
        box.addView(ImageView(this).apply { try { setImageBitmap(BitmapFactory.decodeStream(assets.open("logo_sat.jpg"))) } catch (_: Exception) {} }, LinearLayout.LayoutParams(d(86f), d(86f)))
        box.addView(Ui.text(this, "📢  " + b.optString("title").ifBlank { "رسالة من الإدارة" }, 26f, Ui.GOLD, true).apply { gravity = Gravity.CENTER; setPadding(0, d(10f), 0, d(6f)); setShadowLayer(12f, 0f, 0f, 0x88D9B44A.toInt()) })
        box.addView(View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0x00D9B44A, Ui.GOLD, 0x00D9B44A)) }, LinearLayout.LayoutParams(d(300f), d(2f)).apply { bottomMargin = d(12f) })
        val sc = android.widget.ScrollView(this)
        sc.addView(Ui.text(this, txt, 20f, Color.WHITE).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) })
        box.addView(sc, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(16f) })
        val ok = goldBtn("✔  موافق", true) {
            Repo.sp(this).edit().putString("bcSeen", id).apply()
            ov.animate().alpha(0f).setDuration(200).withEndAction { root.removeView(ov); bcShowing = false; focusFirst() }.start()
        }.apply { textSize = 20f }
        box.addView(ok, LinearLayout.LayoutParams(d(260f), -2))
        val w = (resources.displayMetrics.widthPixels * 0.62f).toInt().coerceAtMost(d(760f))
        ov.addView(box, FrameLayout.LayoutParams(w, -2, Gravity.CENTER))
        root.addView(ov, FrameLayout.LayoutParams(-1, -1)); bcView = ov
        box.scaleX = 0.85f; box.scaleY = 0.85f
        ov.animate().alpha(1f).setDuration(250).start(); box.animate().scaleX(1f).scaleY(1f).setDuration(300).setInterpolator(android.view.animation.OvershootInterpolator()).start()
        ok.post { ok.requestFocus() }
    }
    private fun checkGate() { if (needLogin()) showGate() else if (gateView != null) { root.removeView(gateView); gateView = null; focusFirst() } }
    private fun showGate() {
        gateView?.let { root.removeView(it) }
        val d = { v: Float -> Ui.dp(this, v) }
        val user = Lic.userMode(); gateUser = user
        val g = FrameLayout(this).apply { isClickable = true; isFocusable = false
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF16357A.toInt(), 0xFF0A1636.toInt(), 0xFF2A1450.toInt())) }
        val box = Ui.row(this, true).apply { gravity = Gravity.CENTER_HORIZONTAL; setPadding(d(34f), d(24f), d(34f), d(24f))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xEE03050C.toInt(), 0xEE070B18.toInt())).apply { cornerRadius = d(22f).toFloat(); setStroke(d(2f), Ui.GOLD) } }
        box.addView(ImageView(this).apply { try { setImageBitmap(BitmapFactory.decodeStream(assets.open("logo_sat.jpg"))) } catch (_: Exception) {} }, LinearLayout.LayoutParams(d(130f), d(130f)))
        box.addView(Ui.text(this, Repo.cfg.optString("appName", "SAT 1000 TV"), 30f, Color.WHITE, true))
        box.addView(Ui.text(this, if (user) "سجّل الدخول باسم المستخدم وكلمة المرور" else "أدخل كود التفعيل للدخول", 16f, Ui.GOLD, true).apply { setPadding(0, d(6f), 0, d(12f)) })
        fun field(h: String, type: Int) = android.widget.EditText(this).apply {
            hint = h; inputType = type; gravity = Gravity.CENTER; textSize = 18f; setTextColor(Color.WHITE); setHintTextColor(0x88FFFFFF.toInt()); isSingleLine = true
            background = Ui.focusBg(context, 0x55000000, 0x88000000.toInt(), Ui.GOLD, d(12f).toFloat()); setPadding(d(14f), d(10f), d(14f), d(10f))
        }.also { box.addView(it, LinearLayout.LayoutParams(d(320f), -2).apply { bottomMargin = d(10f) }) }
        val u = if (user) field("اسم المستخدم", android.text.InputType.TYPE_CLASS_TEXT) else null
        val p = field(if (user) "كلمة المرور" else "كود التفعيل", if (user) android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD else android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val ok = { _: Any? -> checkGate(); if (gateView == null) applyCfg() }
        val go = { if (u != null) Lic.tryLogin(this, u.text.toString().trim(), p.text.toString()) { ok(null) } else Lic.tryCode(this, p.text.toString().trim()) { ok(null) } }
        p.setOnEditorActionListener { _, _, _ -> go(); true }
        box.addView(goldBtn("🔓  دخول", true) { go() }, LinearLayout.LayoutParams(d(320f), -2))
        box.addView(goldBtn("طريقة إشتراك رسمي", false) {
            val url = Repo.cfg.optString("subscribeUrl").ifEmpty { Repo.cfg.optString("contactUrl").ifEmpty { "https://kazzaz.site/sapro/" } }
            try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) } catch (_: Exception) {}
        }.apply { textSize = 14f }, LinearLayout.LayoutParams(d(320f), -2).apply { topMargin = d(10f) })
        box.addView(Ui.text(this, "معرّف الجهاز (MAC): " + Lic.mac(this), 14f, 0xFF7CFFB2.toInt(), true).apply { gravity = Gravity.CENTER; setPadding(0, d(12f), 0, 0); textDirection = View.TEXT_DIRECTION_LTR })
        Repo.cfg.optString("paymentInfo").takeIf { it.isNotBlank() }?.let { box.addView(Ui.text(this, it, 13f, 0xFFC9D1E3.toInt()).apply { gravity = Gravity.CENTER; setPadding(0, d(10f), 0, 0); maxLines = 4 }) }
        val sc = android.widget.ScrollView(this).apply { isFillViewport = true }
        val wrap = FrameLayout(this); wrap.addView(box, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); sc.addView(wrap)
        g.addView(sc, FrameLayout.LayoutParams(-1, -1))
        root.addView(g, FrameLayout.LayoutParams(-1, -1)); gateView = g
        (u ?: p).requestFocus()
    }

    private fun focusFirst() { if (gateView != null || bcShowing) return; (grid.getChildAt(0) as? LinearLayout)?.getChildAt(0)?.requestFocus() }

    // ---------- exit ad (set from the admin panel: exitAdOn / exitAdTitle / exitAdText / exitAdVideo / exitAdUrl / exitAdSec) ----------
    private var exitView: View? = null
    private var exitAll = false
    private fun closeNow(all: Boolean) { if (all) finishAffinity() else finish() }
    private fun exitApp(all: Boolean) {
        val c = Repo.cfg
        if (!c.optBoolean("exitAdOn", false) || exitView != null) { closeNow(all); return }
        exitAll = all
        val d = { v: Float -> Ui.dp(this, v) }
        val g = FrameLayout(this).apply { isClickable = true; setBackgroundColor(0xEE000000.toInt()) }
        val box = Ui.row(this, true).apply { gravity = Gravity.CENTER_HORIZONTAL; setPadding(d(16f), d(14f), d(16f), d(14f))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF0E1B3D.toInt(), 0xFF070B18.toInt())).apply { cornerRadius = d(18f).toFloat(); setStroke(d(2f), Ui.GOLD) } }
        c.optString("exitAdTitle").takeIf { it.isNotBlank() }?.let { box.addView(Ui.text(this, it, z(24f), Ui.GOLD, true).apply { gravity = Gravity.CENTER }) }
        val vid = c.optString("exitAdVideo").trim()
        var pl: androidx.media3.exoplayer.ExoPlayer? = null
        if (vid.isNotEmpty()) {
            val pv = androidx.media3.ui.PlayerView(this).apply { useController = false; setBackgroundColor(Color.BLACK) }
            pl = androidx.media3.exoplayer.ExoPlayer.Builder(this).build().also { p ->
                pv.player = p; p.setMediaItem(androidx.media3.common.MediaItem.fromUri(vid)); p.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE; p.prepare(); p.play() }
            val w = (resources.displayMetrics.widthPixels * if (phone) 0.8f else 0.5f).toInt()
            box.addView(pv, LinearLayout.LayoutParams(w, w * 9 / 16).apply { topMargin = d(8f) })
        }
        c.optString("exitAdText").takeIf { it.isNotBlank() }?.let { box.addView(Ui.text(this, it, z(17f), Color.WHITE).apply { gravity = Gravity.CENTER; setPadding(0, d(8f), 0, 0) }) }
        val btns = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER; setPadding(0, d(10f), 0, 0) }
        val url = c.optString("exitAdUrl").trim()
        if (url.isNotEmpty()) btns.addView(goldBtn(c.optString("exitAdBtn").ifBlank { "التفاصيل" }, true) {
            try { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) } catch (_: Exception) {} })
        val sec = c.optInt("exitAdSec", 0).coerceIn(0, 30)
        val exitB = goldBtn("خروج", false) { pl?.release(); closeNow(all) }
        btns.addView(exitB, LinearLayout.LayoutParams(-2, -2).apply { marginStart = d(12f) })
        val stay = goldBtn("رجوع", false) { pl?.release(); root.removeView(g); exitView = null; focusFirst() }
        btns.addView(stay, LinearLayout.LayoutParams(-2, -2).apply { marginStart = d(12f) })
        box.addView(btns)
        if (sec > 0) { exitB.isEnabled = false; exitB.alpha = 0.5f
            var left = sec; exitB.text = "خروج ($left)"
            val tick = object : Runnable { override fun run() { left--; if (left <= 0) { exitB.text = "خروج"; exitB.isEnabled = true; exitB.alpha = 1f } else { exitB.text = "خروج ($left)"; exitB.postDelayed(this, 1000) } } }
            exitB.postDelayed(tick, 1000) }
        val sc = android.widget.ScrollView(this).apply { isFillViewport = true }
        val wrap = FrameLayout(this); wrap.addView(box, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); sc.addView(wrap)
        g.addView(sc, FrameLayout.LayoutParams(-1, -1))
        root.addView(g, FrameLayout.LayoutParams(-1, -1)); exitView = g
        exitB.requestFocus()
    }

    private fun maintenance() {
        root.removeAllViews()
        root.addView(Ui.text(this, Repo.cfg.optString("maintenanceMsg", "التطبيق تحت الصيانة"), 26f, Color.WHITE, true).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(-1, -1))
        // when the admin turns maintenance off, the app opens by itself (checks every 15 s while this screen shows)
        root.postDelayed(object : Runnable { override fun run() {
            if (isFinishing) return
            Thread { try { Repo.refresh(this@HomeActivity, true) } catch (_: Throwable) {}
                runOnUiThread { if (!Repo.cfg.optBoolean("maintenance")) recreate() else root.postDelayed(this, 15_000) } }.start()
        } }, 15_000)
    }

    private fun open(k: String) {
        if (k == "settings") { startActivity(Intent(this, SettingsActivity::class.java)); return }
        if (k == "fb") { startActivity(Intent(this, FbActivity::class.java)); return }
        openList(k, false)
    }

    override fun onPause() { super.onPause(); Dev.backup(this); if (isFinishing) AutoSync.stop() }
    private var seenVer = -1
    override fun onResume() { super.onResume(); AutoSync.start(this); Presence.channel = ""; if (::grid.isInitialized && splash == null) { checkGate(); checkBroadcast(); Thread { if (Repo.refresh(this, false)) runOnUiThread { checkBroadcast() } }.start() }; if (::grid.isInitialized && Repo.accent(this) != lastAcc) { lastAcc = Repo.accent(this); buildTiles(lastAcc); focusFirst() } }
    private var lastAcc = 0

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && bcShowing) return true
        if (keyCode == KeyEvent.KEYCODE_BACK && exitView != null) { closeNow(exitAll); return true }
        if (keyCode == KeyEvent.KEYCODE_BACK) { exitApp(false); return true }
        return super.onKeyDown(keyCode, event)
    }
}


/** gold-framed header band of the premium style (glass side wings + plaque in the middle) */
class HeadFrame(c: android.content.Context) : View(c) {
    private val dp = c.resources.displayMetrics.density
    private val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val gold = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 2.6f * dp }
    private val glow = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 7f * dp; maskFilter = android.graphics.BlurMaskFilter(6f * dp, android.graphics.BlurMaskFilter.Blur.NORMAL) }
    private val blue = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 1.6f * dp; color = 0x8838BDF8.toInt() }
    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }
    private fun frame(w: Float, h: Float, side: Float, low: Float) = android.graphics.Path().apply {
        moveTo(0f, side); cubicTo(w * 0.18f, side, w * 0.27f, side * 1.05f, w * 0.31f, side + (low - side) * 0.2f)
        cubicTo(w * 0.345f, low * 0.98f, w * 0.355f, low, w * 0.39f, low); lineTo(w * 0.61f, low)
        cubicTo(w * 0.645f, low, w * 0.655f, low * 0.98f, w * 0.69f, side + (low - side) * 0.2f)
        cubicTo(w * 0.73f, side * 1.05f, w * 0.82f, side, w, side) }
    override fun onDraw(cv: android.graphics.Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f) return
        val p = frame(w, h, h * 0.70f, h * 0.95f)
        val area = android.graphics.Path(p).apply { lineTo(w, 0f); lineTo(0f, 0f); close() }
        fill.shader = android.graphics.LinearGradient(0f, 0f, 0f, h, intArrayOf(0xFF1C3558.toInt(), 0xFF112443.toInt(), 0xFF0C1C36.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
        cv.drawPath(area, fill)
        val g = android.graphics.LinearGradient(0f, 0f, w, 0f, intArrayOf(0x00D9B44A, 0xFFE9C766.toInt(), 0xFFFFF0B8.toInt(), 0xFFE9C766.toInt(), 0x00D9B44A), floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), android.graphics.Shader.TileMode.CLAMP)
        glow.shader = g; glow.alpha = 120; gold.shader = g
        cv.drawPath(p, glow); cv.drawPath(p, gold)
        cv.drawPath(frame(w, h, h * 0.80f, h * 1.02f), blue)
        cv.drawLine(0f, h * 0.40f, w * 0.24f, h * 0.44f, blue); cv.drawLine(w, h * 0.40f, w * 0.76f, h * 0.44f, blue)
    }
}

/** fading gold sound-wave lines beside the caption ribbon */
class WaveLine(c: android.content.Context, private val toRight: Boolean) : View(c) {
    private val dp = c.resources.displayMetrics.density
    private val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = 1.2f * dp }
    override fun onDraw(cv: android.graphics.Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f) return; val m = h / 2
        p.shader = android.graphics.LinearGradient(0f, 0f, w, 0f, if (toRight) intArrayOf(0xFFE9C766.toInt(), 0x00D9B44A) else intArrayOf(0x00D9B44A, 0xFFE9C766.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
        for (k in 0 until 4) { val path = android.graphics.Path(); var x = 0f
            while (x <= w) { val t = if (toRight) x / w else 1 - x / w; val amp = (1 - t) * (1 - t) * h * 0.42f * (1f - k * 0.2f)
                val y = m + amp * kotlin.math.sin(x / (w * 0.035f) + k * 1.3f).toFloat(); if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y); x += 2f }
            cv.drawPath(path, p) }
        p.shader = null; p.color = 0x66E9C766; cv.drawLine(0f, m, w, m, p)
    }
}
