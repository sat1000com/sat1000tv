package com.kazzaz.sat1000

import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Native settings: sidebar + sections of cards. */
class SettingsActivity : AppCompatActivity() {
    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var nav: LinearLayout
    private lateinit var hTitle: TextView
    private lateinit var hSub: TextView
    private var tab = "gen"
    private val startTab by lazy { intent.getStringExtra("tab") }
    private var admTaps = 0; private var admT = 0L
    private val tabs = listOf(
        listOf("gen", "⚙️", "الإعدادات العامة", "تخصيص وإعدادات التطبيق"), listOf("view", "🖥", "خيارات العرض", "جودة الصورة والتشغيل"),
        listOf("net", "📶", "الشبكة والاتصال", "السرعة والسيرفر"), listOf("look", "🎨", "المظهر والألوان", "ألوان الواجهة"),
        listOf("data", "🗂️", "إدارة البيانات", "المفضلة والسجل والتسجيلات"), listOf("acc", "🔐", "الحساب والسيرفر", "المميزات المدفوعة والتحديثات"))
    private fun d(f: Float) = Ui.dp(this, f)

    // ---- prefs helpers (compatible with old web UI) ----
    private fun flag(k: String) = Repo.sp(this).getString(k, "false") == "true"
    private fun setFlag(k: String, v: Boolean) { Repo.sp(this).edit().putString(k, if (v) "true" else "false").apply() }

    /** Phone (small screen): narrow scrollable side menu, one column of cards, smaller titles. */
    private val phone by lazy { resources.configuration.smallestScreenWidthDp < 600 }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startTab?.let { tab = it }
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        val root = Ui.row(this).apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.TOP
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF0E1E52.toInt(), Ui.BG2, 0xFF1C1040.toInt()))
        }
        setContentView(root)
        // sidebar
        val side = Ui.row(this, true).apply {
            gravity = Gravity.TOP; if (phone) setPadding(d(8f), d(8f), d(8f), d(8f)) else setPadding(d(16f), d(18f), d(16f), d(14f))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xEE142046.toInt(), 0xEE0A0E20.toInt()))
        }
        if (phone) { val ss = ScrollView(this).apply { isFillViewport = true; background = side.background }; side.background = null
            ss.addView(side, android.widget.FrameLayout.LayoutParams(-1, -2)); root.addView(ss, LinearLayout.LayoutParams(d(175f), -1))
        } else root.addView(side, LinearLayout.LayoutParams(d(250f), -1))
        val brand = Ui.row(this, true).apply { gravity = Gravity.CENTER; isClickable = true; setOnClickListener { admTap() } }
        brand.addView(ImageView(this).apply { try { setImageBitmap(BitmapFactory.decodeStream(assets.open("logo_sat.jpg"))) } catch (_: Exception) {} }, LinearLayout.LayoutParams(d(if (phone) 48f else 90f), d(if (phone) 48f else 90f)))
        brand.addView(Ui.text(this, Repo.cfg.optString("appName", "SAT 1000 TV"), if (phone) 14f else 20f, Ui.GOLD, true))
        if (!phone) brand.addView(Ui.text(this, "4K UHD • BROADCAST", 11f, Ui.GOLD))
        brand.addView(Ui.text(this, "الإصدار ${BuildConfig.VERSION_NAME} | ${Repo.data.values.sumOf { it.size }} قناة", 11f, 0xFFAAB4C8.toInt()))
        side.addView(brand)
        side.addView(View(this).apply { setBackgroundColor(0x22FFFFFF) }, LinearLayout.LayoutParams(-1, d(1f)).apply { setMargins(0, d(12f), 0, d(10f)) })
        nav = Ui.row(this, true)
        side.addView(nav, if (phone) LinearLayout.LayoutParams(-1, -2) else LinearLayout.LayoutParams(-1, 0, 1f))
        side.addView(btn("↩ رجوع", Ui.GOLD, false) { finish() }, LinearLayout.LayoutParams(-1, -2))
        // main
        scroll = ScrollView(this).apply { isFillViewport = true }
        root.addView(scroll, LinearLayout.LayoutParams(0, -1, 1f))
        val main = Ui.row(this, true).apply { gravity = Gravity.TOP; if (phone) setPadding(d(10f), d(8f), d(10f), d(12f)) else setPadding(d(26f), d(20f), d(26f), d(20f)) }
        scroll.addView(main, android.widget.FrameLayout.LayoutParams(-1, -2))
        hTitle = Ui.text(this, "", if (phone) 20f else 28f, Color.WHITE, true); hSub = Ui.text(this, "", if (phone) 12f else 14f, 0xFFAAB4C8.toInt())
        main.addView(hTitle); main.addView(hSub)
        content = Ui.row(this, true).apply { gravity = Gravity.TOP }
        main.addView(content, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(14f) })
        render()
    }

    private fun render() {
        nav.removeAllViews()
        tabs.forEach { (k, ic, t) ->
            val on = k == tab
            val b = Button(this).apply {
                text = "$ic   $t"; isAllCaps = false; textSize = if (phone) 13f else 15f; gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setTextColor(if (on) 0xFF1B1300.toInt() else Color.WHITE); setTypeface(typeface, android.graphics.Typeface.BOLD)
                background = Ui.focusBg(context, if (on) Ui.GOLD else 0x00000000, if (on) 0xFFF0CF74.toInt() else 0x33D9B44A, Color.WHITE, d(12f).toFloat())
                stateListAnimator = null; if (phone) setPadding(d(8f), d(6f), d(8f), d(6f)) else setPadding(d(14f), d(10f), d(14f), d(10f))
                setOnClickListener { tab = k; render(); scroll.scrollTo(0, 0) }
            }
            nav.addView(b, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(6f) })
        }
        val t = tabs.first { it[0] == tab }; hTitle.text = t[2]; hSub.text = t[3]
        content.removeAllViews()
        when (tab) {
            "gen" -> cols(listOf(::cQuality, ::cSpeed, ::cBg), listOf(::cStyle, ::cData, ::cServer), "خيارات المشاهدة والبث", "المظهر والبيانات")
            "view" -> cols(listOf(::cQuality, ::cLiveTr), listOf(::cBg), "الصورة", "التشغيل")
            "net" -> cols(listOf(::cSpeed), listOf(::cServer), "الاتصال", "السيرفر")
            "look" -> cols(listOf(::cStyle), listOf(), "الألوان", "")
            "data" -> cols(listOf(::cData, ::cNew, ::cIcons, ::cWxNote), listOf(::cRec), "البيانات", "التسجيل")
            "acc" -> cols(listOf(::cDevice, ::cLic, ::cLiveTr, ::cRec, ::cDiag), listOf(::cUpdate) + (if (isAdmin()) listOf(::cManager, ::cCleanup, ::cMembers, ::cDesign, ::cPush) else listOf()) + (if (flag("adm")) listOf(::cOnline) else listOf()), "👑 المميزات المدفوعة", "النظام")
        }
        nav.getChildAt(tabs.indexOfFirst { it[0] == tab }).requestFocus()
    }

    /** Cards the manager can hide or move to another tab (the manager's own cards are never hidden). */
    private val CARDS by lazy { linkedMapOf<String, Pair<String, kotlin.reflect.KFunction0<View>>>(
        "cQuality" to ("📶 جودة البث" to ::cQuality), "cSpeed" to ("⚡ فحص السرعة" to ::cSpeed), "cBg" to ("🖼 الخلفية" to ::cBg),
        "cStyle" to ("🎨 الستايل" to ::cStyle), "cData" to ("🗂 البيانات" to ::cData), "cServer" to ("🔗 السيرفر" to ::cServer),
        "cLiveTr" to ("💬 الترجمة" to ::cLiveTr), "cRec" to ("⏺ التسجيل" to ::cRec), "cDiag" to ("🛠 التشخيص" to ::cDiag),
        "cLic" to ("🔑 الاشتراك" to ::cLic), "cUpdate" to ("🔄 التحديثات" to ::cUpdate)) }
    private fun cols(a0: List<kotlin.reflect.KFunction0<View>>, b0: List<kotlin.reflect.KFunction0<View>>, ta: String, tb: String) {
        val hid = Design.list(this, "hideCards"); val mv = Design.moved(this)
        fun keep(f: kotlin.reflect.KFunction0<View>) = f.name !in hid && (mv[f.name] ?: tab) == tab || f.name !in CARDS.keys
        val a = a0.filter { keep(it) }
        val b = b0.filter { keep(it) } + mv.filter { it.value == tab && it.key !in hid }.mapNotNull { CARDS[it.key]?.second }.filter { f -> (a0 + b0).none { it.name == f.name } }
        val r = Ui.row(this, phone).apply { gravity = Gravity.TOP; layoutDirection = View.LAYOUT_DIRECTION_RTL }   // phone: columns stacked
        listOf(a to ta, b to tb.ifEmpty { "أخرى" }).forEach { (list, title) ->
            val c = Ui.row(this, true).apply { gravity = Gravity.TOP; setPadding(d(12f), d(12f), d(12f), d(12f)); background = Ui.round(0x0AFFFFFF, d(18f).toFloat(), 0x14FFFFFF, d(1f)) }
            if (list.isEmpty()) return@forEach
            c.addView(Ui.text(this, title, 18f, Color.WHITE, true), LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = d(8f) })
            list.forEach { f -> c.addView(f(), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(10f) }) }
            r.addView(c, if (phone) LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(10f) } else LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(d(6f), 0, d(6f), 0) })
        }
        content.addView(r, LinearLayout.LayoutParams(-1, -2))
    }

    // ---- building blocks ----
    /** One unified accent colour for every settings card and button (gold, the app's own colour). */
    private val ONE = Ui.GOLD
    private fun card(icon: String, title: String, sub: String, colorIgnored: Int, vip: Boolean = false): LinearLayout {
        val color = ONE
        val c = Ui.row(this, true).apply {
            gravity = Gravity.START; setPadding(d(14f), d(12f), d(14f), d(12f))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x16FFFFFF, 0x06FFFFFF)).apply { cornerRadius = d(14f).toFloat(); setStroke(d(1f), (color and 0x00FFFFFF) or 0x66000000) }
        }
        val h = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        h.addView(Ui.text(this, icon, 20f).apply { gravity = Gravity.CENTER; background = Ui.round((color and 0x00FFFFFF) or 0x33000000, d(10f).toFloat(), color, d(1f)) }, LinearLayout.LayoutParams(d(40f), d(40f)))
        val tc = Ui.row(this, true).apply { gravity = Gravity.START }
        val tt = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        tt.addView(Ui.text(this, title, 16f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        if (vip) tt.addView(Ui.pill(this, "👑 مدفوع", 0xFFF7D774.toInt()).apply { maxLines = 1 }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = d(8f) })
        tc.addView(tt); if (sub.isNotEmpty()) tc.addView(Ui.text(this, sub, 12f, 0xFFAAB4C8.toInt()))
        h.addView(tc, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = d(10f) })
        c.addView(h, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(10f) })
        return c
    }
    /** 📲 جهازي: MAC + code + QR → kazzaz.site/sapro/device.php adds the user's own playlists; backup of favourites & edits */
    private fun cDevice(): View {
        val c = card("📲", "جهازي — قوائمي الخاصة", "باقاتك وسيرفراتك تصلك تلقائياً من الإدارة", 0)
        val row = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.CENTER_VERTICAL }
        val info = Ui.row(this, true)
        info.addView(Ui.text(this, "رقم الجهاز (MAC)", 12f, 0xFFAAB4C8.toInt()))
        info.addView(Ui.text(this, Dev.id(this), 22f, 0xFFF7D774.toInt(), true).apply { typeface = Ui.HEAVY; textDirection = View.TEXT_DIRECTION_LTR })
        info.addView(Ui.text(this, "الرمز", 12f, 0xFFAAB4C8.toInt()).apply { setPadding(0, d(6f), 0, 0) })
        info.addView(Ui.text(this, Dev.key(this), 26f, Color.WHITE, true).apply { typeface = Ui.HEAVY; letterSpacing = 0.2f })
        info.addView(Ui.text(this, "kazzaz.site/sapro/device.php", 13f, 0xFF7DD3FC.toInt()).apply { setPadding(0, d(6f), 0, 0); textDirection = View.TEXT_DIRECTION_LTR })
        row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        Dev.qr(Dev.link(this), 360)?.let { bm -> row.addView(android.widget.ImageView(this).apply { setImageBitmap(bm); background = Ui.round(Color.WHITE, d(10f).toFloat()); setPadding(d(6f), d(6f), d(6f), d(6f)) }, LinearLayout.LayoutParams(d(150f), d(150f))) }
        c.addView(row)
        val n = try { org.json.JSONArray(Repo.getStr(this, "devLists").ifEmpty { "[]" }).length() } catch (_: Exception) { 0 }
        val pk = try { org.json.JSONArray(Repo.getStr(this, "devPkN").ifEmpty { "[]" }).let { a -> (0 until a.length()).map { a.optString(it) } } } catch (_: Exception) { emptyList() }
        val cnt = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(0, d(10f), 0, 0) }
        fun box(num: String, t: String) = Ui.row(this, true).apply { gravity = Gravity.CENTER; setPadding(d(8f), d(8f), d(8f), d(8f)); background = Ui.round(0x22FFFFFF, d(12f).toFloat())
            addView(Ui.text(this@SettingsActivity, num, 26f, 0xFFF7D774.toInt(), true).apply { typeface = Ui.HEAVY; gravity = Gravity.CENTER })
            addView(Ui.text(this@SettingsActivity, t, 12f, 0xFFAAB4C8.toInt()).apply { gravity = Gravity.CENTER }) }
        cnt.addView(box(pk.size.toString(), "📦 باقاتك"), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = d(8f) })
        cnt.addView(box(n.toString(), "📡 سيرفراتك وقوائمك"), LinearLayout.LayoutParams(0, -2, 1f))
        c.addView(cnt)
        if (pk.isNotEmpty()) c.addView(Ui.text(this, pk.joinToString("  •  ") { "📦 $it" }, 13f, Color.WHITE).apply { setPadding(0, d(8f), 0, 0) })
        c.addView(Ui.text(this, "يتحدّث تلقائياً عند فتح التطبيق", 12f, 0xFFAAB4C8.toInt()).apply { setPadding(0, d(6f), 0, 0) })
        return c
    }
    private fun btn(t: String, colorIgnored: Int, filled: Boolean, onClick: () -> Unit) = Button(this).apply {
        val color = ONE
        text = t; isAllCaps = false; textSize = 13f; setTypeface(typeface, android.graphics.Typeface.BOLD); stateListAnimator = null
        setTextColor(if (filled) 0xFF1B1300.toInt() else color); setPadding(d(14f), d(6f), d(14f), d(6f)); minHeight = d(40f); minimumHeight = d(40f)
        background = Ui.focusBg(context, if (filled) color else 0x22000000, if (filled) color else (color and 0x00FFFFFF) or 0x55000000, Color.WHITE, d(20f).toFloat())
        setOnClickListener { onClick() }
    }
    /** Buttons in tidy rows of equal width (max 3 per row) so they never squeeze or overflow. */
    private fun btnRow(vararg b: View) = Ui.row(this, true).apply {
        val per = if (b.size >= 3 && b.all { ((it as? TextView)?.text?.length ?: 0) <= 8 }) 3 else 2   // short labels 3 per row, others 2
        b.toList().chunked(per).forEach { part ->
            val r = Ui.row(this@SettingsActivity).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
            part.forEach { v -> (v as? TextView)?.apply { maxLines = 2; ellipsize = null; gravity = Gravity.CENTER }
                r.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(d(4f), d(4f), d(4f), d(4f)) }) }
            addView(r, LinearLayout.LayoutParams(-1, -2))
        }
    }
    private fun codeBox(hint: String, colorIgnored: Int, ok: (String) -> Unit): View {
        val color = ONE
        if (Lic.userMode()) return btnRow(btn("🔑 تسجيل الدخول", color, true) { Lic.loginDialog(this, "🔑 تسجيل الدخول") { render() } })
        val et = EditText(this).apply { this.hint = hint; inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD; setTextColor(Color.WHITE); setHintTextColor(0x88FFFFFF.toInt()); textSize = 14f
            background = Ui.focusBg(context, 0x55000000, 0x88000000.toInt(), Ui.GOLD, d(10f).toFloat()); setPadding(d(12f), d(6f), d(12f), d(6f)) }
        return Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL
            addView(et, LinearLayout.LayoutParams(d(150f), -2)); addView(btn("🔓 تفعيل", color, false) { ok(et.text.toString().trim()) }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = d(8f) }) }
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    // ---- cards ----
    private fun cQuality(): View {
        val q = Repo.getStr(this, "quality").ifEmpty { Repo.cfg.optString("defaultQuality", "auto") }
        val names = mapOf("auto" to "تلقائي", "low" to "منخفضة 144p", "mid" to "متوسطة 720p", "high" to "عالية")
        return card("📶", "جودة البث", "الحالية: ${names[q] ?: "تلقائي"}", 0xFF2F9BFF.toInt()).apply {
            addView(btnRow(*listOf("auto" to "تلقائي", "low" to "منخفضة", "mid" to "متوسطة", "high" to "عالية").map { (k, t) -> btn(t, 0xFF2F9BFF.toInt(), q == k) { Repo.putStr(this@SettingsActivity, "quality", k); toast("الجودة: $t"); render() } }.toTypedArray()))
        }
    }
    private fun cSpeed(): View {
        val c = card("🚀", "فحص سرعة الإنترنت", "اضغط لقياس سرعة التحميل", 0xFF22C55E.toInt())
        val res = Ui.text(this, "", 14f, 0xFFF0CF74.toInt())
        c.addView(btnRow(btn("⚡ فحص السرعة", 0xFF22C55E.toInt(), true) {
            res.text = "⏳ جارِ الفحص..."
            Thread {
                val v = try {
                    val conn = URL(Repo.cfg.optString("speedTestUrl").ifEmpty { "https://speed.cloudflare.com/__down?bytes=25000000" }).openConnection() as HttpURLConnection
                    conn.connectTimeout = 8000; conn.readTimeout = 15000
                    val t0 = System.nanoTime(); var b = 0L; val buf = ByteArray(65536)
                    conn.inputStream.use { while (true) { val n = it.read(buf); if (n < 0) break; b += n; if (System.nanoTime() - t0 > 8_000_000_000L) break } }
                    b * 8 / ((System.nanoTime() - t0) / 1e9) / 1_000_000
                } catch (_: Exception) { -1.0 }
                runOnUiThread {
                    if (v < 0) { res.text = "تعذّر الفحص"; return@runOnUiThread }
                    val rec = when { v < 3 -> "low" to "منخفضة"; v < 8 -> "mid" to "متوسطة"; else -> "high" to "عالية" }
                    res.text = String.format(java.util.Locale.US, "السرعة: %.1f Mbps • المقترح: %s", v, rec.second)
                    Repo.putStr(this, "quality", rec.first)
                }
            }.start()
        }, res))
        return c
    }
    private fun cBg(): View = card("🎧", "التشغيل في الخلفية", "استمرار الصوت عند الخروج من التطبيق أو إطفاء الشاشة", 0xFFA855F7.toInt()).apply {
        val on = flag("bg")
        addView(btnRow(btn("✅ تشغيل", 0xFFA855F7.toInt(), on) { setFlag("bg", true); render() }, btn("⛔ إيقاف", 0xFFA855F7.toInt(), !on) { setFlag("bg", false); render() }))
    }
    private fun cStyle(): View {
        val cur = Repo.getStr(this, "style").ifEmpty { Repo.cfg.optString("style", "blue") }
        val st = listOf(Triple("blue", "أزرق", 0xFF2F9BFF), Triple("gold", "ذهبي", 0xFFD9B44A), Triple("purple", "بنفسجي", 0xFFA855F7), Triple("green", "أخضر", 0xFF22C55E),
            Triple("red", "أحمر", 0xFFEF4444), Triple("cyan", "سماوي", 0xFF06B6D4), Triple("pink", "وردي", 0xFFEC4899))
        val c = card("🎨", "ستايل الواجهة", "7 ألوان للواجهة الرئيسية", 0xFFF59E0B.toInt())
        st.chunked(3).forEach { row -> c.addView(btnRow(*row.map { (k, t, col) -> btn("● $t", col.toInt(), cur == k) { Repo.putStr(this, "style", k); toast("الستايل: $t"); render() } }.toTypedArray()), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(6f) }) }
        return c
    }
    /** ⤓ download every channel / movie / series icon once into the disk cache → lists open fast, icons show offline */
    private fun cWxNote(): View { val on = WxNote.on(this)
        return card("🌤", "الطقس على شاشة القفل", if (on) "✅ مفعّل — يظهر مع شعار SAT 1000 بدون فتح الهاتف" else "معطّل", 0).apply {
            addView(btnRow(btn(if (on) "إيقاف" else "تفعيل", 0, !on) {
                if (!on && android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 73)
                WxNote.set(this@SettingsActivity, !on); recreate() })) } }
    private fun cNew(): View {
        val c = card("🆕", "القنوات الجديدة", "ما أضافته اللوحة منذ آخر مرة، مع اسمها ومجلدها", 0)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val st = Ui.text(this, "⏳ جارٍ الفحص...", 13f, 0xFFAAB4C8.toInt())
        c.addView(st); c.addView(box)
        fun key(ch: Ch) = (ch.url + "|" + ch.group + "|" + ch.section).hashCode().toString()
        Thread {
            if (Repo.data.isEmpty()) try { Repo.loadCache(this) } catch (_: Throwable) {}
            val now = Repo.data.values.flatten().filter { !it.virt && it.url.isNotEmpty() }.distinctBy { key(it) }
            val oldSet = Repo.getStr(this, "seen_cfg").split(',').toHashSet()
            val first = oldSet.isEmpty() || oldSet == setOf("")
            val fresh = if (first) emptyList() else now.filter { key(it) !in oldSet }
            runOnUiThread {
                st.text = if (first) "أول مرة: سيُعتبر كل شيء حالياً مُطّلعاً عليه" else if (fresh.isEmpty()) "لا توجد قنوات جديدة 🎉" else "🆕 ${fresh.size} جديدة — اضغط القناة لفتح مجلدها"
                fresh.take(60).forEach { ch ->
                    box.addView(TextView(this).apply {
                        text = "${ch.clean.ifEmpty { ch.name }}\n📁 ${Repo.groupLabel(this@SettingsActivity, ch.group)} • ${ch.section}"
                        setTextColor(0xFFFFFFFF.toInt()); textSize = 14f; setPadding(Ui.dp(context, 8f), Ui.dp(context, 8f), Ui.dp(context, 8f), Ui.dp(context, 8f))
                        setOnClickListener { startActivity(Intent(context, ListActivity::class.java).putExtra("section", ch.section).putExtra("group", ch.group)) }
                    })
                }
                if (!first) box.addView(btn("✔ تم الاطلاع على الكل", 0, true) {
                    Thread { Repo.putStr(this, "seen_cfg", now.map { key(it) }.joinToString(",")) }.start()
                    box.removeAllViews(); st.text = "تم تعليم الكل كمُطّلع عليه ✔"
                })
                if (first) Thread { Repo.putStr(this, "seen_cfg", now.map { key(it) }.joinToString(",")) }.start()
            }
        }.start()
        return c
    }

    private fun cIcons(): View {
        val c = card("🖼", "تحميل كل الأيقونات", "تُحفظ على الجهاز فتظهر القوائم أسرع وبدون انتظار", 0)
        val st = Ui.text(this, "", 13f, 0xFFAAB4C8.toInt())
        c.addView(btnRow(btn("⤓ تحميل كل الأيقونات الآن", 0, true) {
            Thread {
                if (Repo.data.isEmpty()) try { Repo.loadCache(this) } catch (_: Throwable) {}
                val cu = try { Repo.custom(this).logo.values } catch (_: Throwable) { emptyList<String>() }
                val urls = (Repo.data.values.flatten().map { it.logo } + cu).filter { it.startsWith("http") }.distinct()
                runOnUiThread {
                    if (urls.isEmpty()) { st.text = "لا توجد أيقونات — افتح القوائم أولاً"; return@runOnUiThread }
                    val il = coil.Coil.imageLoader(this); val done = java.util.concurrent.atomic.AtomicInteger(); val bad = java.util.concurrent.atomic.AtomicInteger()
                    st.text = "⏳ 0 / ${urls.size}"
                    fun step(ok: Boolean) { if (!ok) bad.incrementAndGet(); val n = done.incrementAndGet()
                        if (n % 10 == 0 || n == urls.size) runOnUiThread { st.text = if (n < urls.size) "⏳ $n / ${urls.size}" else "✅ تم تحميل ${n - bad.get()} أيقونة" + (if (bad.get() > 0) " • ${bad.get()} لا تعمل" else "") } }
                    urls.forEach { u -> il.enqueue(coil.request.ImageRequest.Builder(this).data(u).size(256)
                        .memoryCachePolicy(coil.request.CachePolicy.DISABLED).diskCachePolicy(coil.request.CachePolicy.ENABLED)
                        .listener(onSuccess = { _, _ -> step(true) }, onError = { _, _ -> step(false) }).build()) }
                }
            }.start()
        }))
        c.addView(st); return c
    }
    private fun cData(): View = card("🗂️", "إدارة البيانات", "المفضلة: ${Repo.getArr(this, "favs").length()} • السجل: ${Repo.getArr(this, "recent").length()}", 0xFF14B8A6.toInt()).apply {
        addView(btnRow(
            btn("🕘 مسح السجل", 0xFF14B8A6.toInt(), false) { Repo.sp(this@SettingsActivity).edit().putString("recent", "[]").apply(); toast("تم مسح السجل"); render() },
            btn("⭐ مسح المفضلة", 0xFFEF4444.toInt(), false) { Repo.sp(this@SettingsActivity).edit().putString("favs", "[]").apply(); toast("تم مسح المفضلة"); render() },
            btn("♻ استعادة الأصل", 0xFF2F9BFF.toInt(), false) { AlertDialog.Builder(this@SettingsActivity).setMessage("استعادة كل القنوات والمجموعات المحذوفة والأسماء والترتيب الأصلي؟").setPositiveButton("نعم") { _, _ -> Repo.sp(this@SettingsActivity).edit().putString("custom", "{}").apply(); Repo.invalidateCustom(); toast("تمت الاستعادة") }.setNegativeButton("لا", null).show() }))
    }
    private fun cServer(): View {
        val c = card("🌐", "إعدادات السيرفر", "رابط ملف الإعدادات والمصادر", 0xFF3B82F6.toInt())
        val et = EditText(this).apply { setText(Repo.getStr(this@SettingsActivity, "cfgUrl").ifEmpty { Repo.DEF_CFG }); setTextColor(Color.WHITE); textSize = 13f; isSingleLine = true; textDirection = View.TEXT_DIRECTION_LTR
            background = Ui.focusBg(context, 0x55000000, 0x88000000.toInt(), Ui.GOLD, d(10f).toFloat()); setPadding(d(12f), d(8f), d(12f), d(8f)) }
        c.addView(et, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(8f) })
        c.addView(btnRow(btn("🔄 حفظ وتحديث السيرفر", Ui.GOLD, true) {
            Repo.putStr(this, "cfgUrl", et.text.toString().trim()); toast("جارِ التحديث...")
            Thread { val ok = Repo.refresh(this); runOnUiThread { toast(if (ok) "تم تحميل ${Repo.data.values.sumOf { it.size }} قناة" else "تعذّر الاتصال"); render() } }.start()
        }))
        return c
    }
    private fun cRec(): View {
        val on = flag("recOn")
        val c = card("⏺", "التسجيل", if (on) "مفعّل — التسجيلات محفوظة على هذا الجهاز فقط" else "🔒 ميزة مدفوعة — أدخل رمز الاشتراك", 0xFFEF4444.toInt(), vip = true)
        if (on) c.addView(btnRow(btn("📁 عرض التسجيلات", 0xFFEF4444.toInt(), true) { showRecs() }, btn("⛔ إيقاف الميزة", 0xFFEF4444.toInt(), false) { Recorder.stop(); setFlag("recOn", false); render() }))
        else c.addView(codeBox("كود التفعيل", 0xFFEF4444.toInt()) { Lic.tryCode(this, it) { render() } })
        return c
    }
    private fun cDiag(): View {
        val on = flag("diag")
        val c = card("🛠", "وضع تشخيص الأخطاء", if (on) "مفعّل: يظهر سبب أي خطأ في القناة (سيرفر أم تطبيق)" else "🔒 ميزة مدفوعة — أدخل رمز الاشتراك", 0xFFF97316.toInt(), vip = true)
        if (on) c.addView(btnRow(btn("📋 سجل الأخطاء", 0xFFF97316.toInt(), true) { showDiag() }, btn("⛔ إيقاف", 0xFFF97316.toInt(), false) { setFlag("diag", false); render() }))
        else c.addView(codeBox("كود التفعيل", 0xFFF97316.toInt()) { Lic.tryCode(this, it) { setFlag("diag", true); render() } })
        return c
    }
    private fun cLic(): View {
        val on = Lic.active(this)
        val c = card("🔑", "الاشتراك", if (on) (if (Lic.isTest(this)) "🧪 جهاز التجربة مفعّل من لوحة التحكم" else "✅ مفعّل حتى ${Lic.expText(this)} — كل المميزات المدفوعة مفتوحة") else (if (Lic.userMode()) "سجّل الدخول باسم المستخدم وكلمة المرور" else "أدخل كود التفعيل") + " لفتح كل المميزات المدفوعة: التسجيل، الترجمة الفورية، التشخيص، التعديل", 0xFFD9B44A.toInt(), vip = true)
        c.addView(Ui.text(this, (if (Lic.isTest(this)) "🧪 جهاز تجربة — " else "") + "معرّف الجهاز (MAC): " + Lic.mac(this), 13f, 0xFFF0CF74.toInt()).apply { textDirection = View.TEXT_DIRECTION_LTR })
        if (Lic.isTest(this)) {
            val u = Lic.ownM3u(this)
            c.addView(Ui.text(this, if (u.isEmpty()) "🧪 لا يوجد سيرفر تجربة — تظهر قنواتنا المجانية" else "🧪 سيرفر التجربة: " + u.substringAfter("://").substringBefore("/") + " — القنوات المحمّلة: " + Repo.data.values.sumOf { it.size }, 13f, 0xFFAAB4C8.toInt()))
            c.addView(btnRow(btn("🔄 إعادة تحميل سيرفر التجربة", 0xFFF0CF74.toInt(), true) { reload() }))
        }
        if (!on) c.addView(codeBox("كود التفعيل", 0xFFD9B44A.toInt()) { Lic.tryCode(this, it) { render() } })
        if (on && !Lic.isTest(this)) {
            // external M3U link: the subscriber pastes any M3U / IPTV panel link (get.php?…type=m3u_plus)
            c.addView(Ui.text(this, "🔗 رابط M3U خارجي" + if (Lic.extM3u(this).isNotEmpty()) " ✅" else "", 14f, Color.WHITE, true))
            val et = EditText(this).apply { hint = "http://…/get.php?username=…&password=…&type=m3u_plus"; setText(Lic.extM3u(this@SettingsActivity))
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI; setTextColor(Color.WHITE); setHintTextColor(0x66FFFFFF); textSize = 13f
                textDirection = View.TEXT_DIRECTION_LTR; isSingleLine = true
                background = Ui.focusBg(context, 0x55000000, 0x88000000.toInt(), Ui.GOLD, d(10f).toFloat()); setPadding(d(12f), d(8f), d(12f), d(8f)) }
            c.addView(et, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(6f) })
            c.addView(btnRow(
                btn("💾 حفظ وتحميل", ONE, true) {
                    var u = et.text.toString().trim()
                    if (u.startsWith("/") || u.startsWith("get.php") || u.startsWith("player_api")) { toast("❌ ينقص عنوان السيرفر قبل /get.php — مثال: http://server.com:8080/get.php?…"); return@btn }
                    u = Repo.normUrl(u)   // no http:// typed -> added automatically; http/https switch happens by itself
                    Repo.putStr(this, "extM3u", u); setFlag("useOwn", true); toast("⏳ جارِ تحميل القائمة…"); reload() },
                btn("🗑 حذف الرابط", ONE, false) { Repo.putStr(this, "extM3u", ""); toast("تم حذف الرابط"); reload() }))
        }
        if (on && Lic.ownM3u(this).isNotEmpty()) {
            val own = Lic.useOwn(this)
            c.addView(Ui.text(this, "📺 القنوات المعروضة:", 13f, 0xFFAAB4C8.toInt()))
            c.addView(btnRow(
                btn("قائمتي الخاصة", 0xFFD9B44A.toInt(), own) { if (!own) { setFlag("useOwn", true); reload() } },
                btn("قنوات SAT المجانية", 0xFFD9B44A.toInt(), !own) { if (own) { setFlag("useOwn", false); reload() } }))
        }
        if (on && !Lic.isTest(this)) c.addView(Ui.text(this, if (Lic.code(this).startsWith("u:")) "المستخدم: " + Lic.code(this).substring(2) else "الكود: " + Lic.code(this).replace(Regex("(?<=.{2}).(?=.{2})"), "•"), 13f, 0xFFAAB4C8.toInt()))
        if (on && !Lic.isTest(this)) c.addView(btnRow(btn("🚪 تسجيل الخروج", 0xFFD9B44A.toInt(), false) { Lic.revoke(this); reload() }))
        return c
    }
    private fun reload() { toast("⏳ جارِ تحميل القنوات…"); Thread { val ok = Repo.refresh(this); runOnUiThread { toast(if (ok) "✅ تم تحميل ${Repo.data.values.sumOf { it.size }} قناة" else "تعذّر تحميل القائمة"); render() } }.start() }
    private fun cLiveTr(): View {
        val paid = flag("liveTrPaid"); val on = flag("liveTr"); val l = LiveCaptions.lang(this)
        val c = card("💬", "الترجمة الفورية للعربية", "تحويل كلام المذيع إلى ترجمة عربية على الشاشة (الإنجليزية والألمانية) — تُنزَّل كإضافة داخل التطبيق فلا يكبر حجمه", 0xFF0EA5E9.toInt(), vip = true)
        if (!paid) { c.addView(codeBox("كود التفعيل", 0xFF0EA5E9.toInt()) { Lic.tryCode(this, it) { render() } }); return c }
        c.addView(Ui.text(this, "لغة القناة:", 13f, 0xFFAAB4C8.toInt()))
        c.addView(btnRow(*LiveCaptions.LANGS.map { (k, t) -> btn(t, 0xFF0EA5E9.toInt(), l == k) { Repo.putStr(this, "liveTrLang", k); render() } }.toTypedArray()), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(6f) })
        val st = Ui.text(this, if (LiveCaptions.modelReady(this)) "✅ نموذج ${LiveCaptions.LANGS[l]} جاهز" else (if (LiveCaptions.addonReady(this)) "⬇ يحتاج تنزيل لغة ${LiveCaptions.LANGS[l]} مرة واحدة (~40 MB)" else "⬇ إضافة مدفوعة تُنزَّل داخل التطبيق مرة واحدة (المحرك ~8 MB + اللغة ~40 MB)"), 12f, 0xFFF0CF74.toInt())
        c.addView(st)
        c.addView(btnRow(
            btn("✅ تشغيل", 0xFF0EA5E9.toInt(), on) {
                if (LiveCaptions.modelReady(this)) { setFlag("liveTr", true); toast("💬 الترجمة مفعّلة — تعمل عند فتح القناة"); render(); return@btn }
                st.text = "⏳ جارِ التنزيل 0%"
                Thread { val ok = LiveCaptions.install(this) { pr -> runOnUiThread { st.text = "⏳ جارِ التنزيل $pr%" } }
                    runOnUiThread { if (ok) { setFlag("liveTr", true); toast("✅ جاهزة — افتح قناة ${LiveCaptions.LANGS[l]}") } else toast("فشل التنزيل، حاول مرة أخرى"); render() } }.start()
            },
            btn("⛔ إيقاف", 0xFF0EA5E9.toInt(), !on) { setFlag("liveTr", false); render() }))
        return c
    }
    /** Send my in-app edits (hide / rename / move / merge / order) to the admin panel, which applies them for everyone. */
    private fun cManager(): View {
        val on = Repo.isManager(this)
        val c = card("🛠", "نسخة المدير", if (on) "✅ مفعّلة — أي تعديل تعمله في التطبيق (حذف، عزل، نقل، دمج، أسماء، ترتيب) يُحفظ فوراً عند جميع المستخدمين بدون لوحة التحكم" else "أدخل كلمة مرور لوحة التحكم لتصبح تعديلاتك داخل التطبيق تُحفظ عند الجميع مباشرة", 0xFFEF4444.toInt())
        if (!on) {
            val et = android.widget.EditText(this).apply { hint = "كلمة مرور لوحة التحكم"; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD; setTextColor(Color.WHITE); setHintTextColor(0x88FFFFFF.toInt()); gravity = Gravity.CENTER }
            c.addView(et, LinearLayout.LayoutParams(-1, -2))
            c.addView(btnRow(btn("🔓 تفعيل نسخة المدير", 0xFFEF4444.toInt(), true) {
                val p = et.text.toString(); if (p.isEmpty()) return@btn; toast("⏳ جارِ التحقق…")
                Thread { val ok = Repo.managerPush(this, check = true, pass = p)
                    runOnUiThread { if (ok) { Repo.putStr(this, "mgrPass", p); toast("✅ نسخة المدير مفعّلة"); render() } else toast("❌ كلمة المرور خاطئة أو لا يوجد اتصال") } }.start()
            }))
        } else c.addView(btnRow(
            btn("📤 نشر تعديلاتي الحالية للجميع", 0xFFEF4444.toInt(), true) { toast("⏳ جارِ النشر…"); Thread { val ok = Repo.managerPush(this); runOnUiThread { toast(if (ok) "✅ نُشر عند الجميع" else "❌ تعذّر النشر"); render() } }.start() },
            btn("🚪 إيقاف نسخة المدير", 0xFFEF4444.toInt(), false) { Repo.sp(this).edit().remove("mgrPass").apply(); render() }))
        return c
    }
    /** Manager: design the app for everyone — sizes, columns, home tiles, settings cards — then publish. */
    /** Manager cards show after: the admin code (long-press a channel), manager mode, or 5 taps on the logo + 3300. */
    private fun isAdmin() = Repo.isManager(this) || flag("adm") || Repo.getStr(this, "admEdit").let { it.isNotEmpty() && it == Repo.cfg.optString("adminEditCode", "3300").ifEmpty { "3300" } }
    // ---------- members (activation codes) managed from inside the app ----------
    private fun codesApi(body: JSONObject): JSONObject? = try {
        val con = java.net.URL("https://kazzaz.site/sapro/admin/codes.php").openConnection() as java.net.HttpURLConnection
        con.connectTimeout = 10000; con.readTimeout = 20000; con.doOutput = true; con.requestMethod = "POST"
        con.setRequestProperty("X-Pass", Repo.getStr(this, "mgrPass")); con.setRequestProperty("Content-Type", "application/json")
        con.outputStream.use { it.write(body.toString().toByteArray()) }
        if (con.responseCode == 200) JSONObject(con.inputStream.bufferedReader().readText()) else null
    } catch (_: Throwable) { null }
    private fun membersCall(body: JSONObject, msg: String, then: (JSONObject) -> Unit) {
        toast("⏳ …"); Thread { val r = codesApi(body); runOnUiThread { if (r == null) toast("❌ تعذّر الاتصال — تأكد من نسخة المدير") else { if (msg.isNotEmpty()) toast(msg); then(r) } } }.start()
    }
    private fun cMembers(): View {
        val c = card("👥", "إدارة الأعضاء", if (Repo.isManager(this)) "إضافة سيرفر لعضو معيّن، فك الحساب عن جهازه، إيقاف، تمديد، إنشاء أكواد" else "فعّل «نسخة المدير» أولاً", ONE)
        if (!Repo.isManager(this)) return c
        c.addView(btnRow(btn("👥 فتح قائمة الأعضاء", ONE, true) { membersCall(JSONObject().put("action", "list"), "") { showMembers(it) } },
            btn("➕ عضو جديد", ONE, false) { newMember() }))
        return c
    }
    private fun showMembers(r: JSONObject) {
        val all = r.optJSONObject("codes") ?: JSONObject(); val now = System.currentTimeMillis() / 1000
        val keys = all.keys().asSequence().toList().sortedByDescending { all.optJSONObject(it)?.optLong("created") ?: 0 }
        if (keys.isEmpty()) { toast("لا يوجد أعضاء بعد"); return }
        val et = android.widget.EditText(this).apply { hint = "🔍 بحث بالكود أو الاسم"; isSingleLine = true }
        val labels = keys.map { k -> val m = all.getJSONObject(k)
            val st = when { m.optBoolean("off") -> "⛔"; m.optLong("exp") == 0L -> "🆕"; m.optLong("exp") < now -> "⌛"; else -> "✅" }
            st + " " + (if (k.startsWith("u:")) "👤 " + k.substring(2) else k) + (m.optString("note").takeIf { it.isNotBlank() }?.let { " — $it" } ?: "") +
                (if (m.optString("m3u").isNotBlank()) "  📺" else "") + "  📱" + (m.optJSONObject("dev")?.length() ?: 0) + "/" + m.optInt("max", 1) }
        val box = Ui.row(this, true); box.addView(et)
        val lv = android.widget.ListView(this); box.addView(lv, LinearLayout.LayoutParams(-1, d(360f)))
        var shown = keys.indices.toList()
        fun fill() { lv.adapter = android.widget.ArrayAdapter(this, android.R.layout.simple_list_item_1, shown.map { labels[it] }) }
        et.addTextChangedListener(object : android.text.TextWatcher { override fun afterTextChanged(e: android.text.Editable?) { val q = e.toString().trim().lowercase(); shown = keys.indices.filter { q.isEmpty() || labels[it].lowercase().contains(q) }; fill() }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}; override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {} })
        fill()
        val dlg = AlertDialog.Builder(this).setTitle("👥 الأعضاء (" + keys.size + ")").setView(box).setNegativeButton("إغلاق", null).show()
        lv.setOnItemClickListener { _, _, pos, _ -> dlg.dismiss(); memberMenu(keys[shown[pos]], all.getJSONObject(keys[shown[pos]])) }
    }
    private fun memberMenu(k: String, m: JSONObject) {
        val name = if (k.startsWith("u:")) "👤 " + k.substring(2) else "🔑 $k"
        val exp = if (m.optLong("exp") == 0L) "لم يُفعَّل بعد (" + m.optInt("days") + " يوم)" else java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US).format(java.util.Date(m.optLong("exp") * 1000))
        val devs = m.optJSONObject("dev")?.let { d -> d.keys().asSequence().joinToString("، ") { d.optJSONObject(it)?.optString("model").orEmpty() } }.orEmpty()
        val info = "ينتهي: $exp\nالأجهزة: ${m.optJSONObject("dev")?.length() ?: 0}/${m.optInt("max", 1)} $devs\nالسيرفر: " + (m.optString("m3u").ifBlank { "قنواتنا المجانية" }.substringAfter("://").substringBefore("?").take(40)) + (m.optString("note").takeIf { it.isNotBlank() }?.let { "\nالزبون: $it" } ?: "")
        val acts = arrayOf("📺 إضافة / تغيير سيرفر لهذا العضو", "🔓 فك الحساب (تحريره من جهازه)", if (m.optBoolean("off")) "▶ تشغيل الحساب" else "⏸ إيقاف الحساب", "➕ تمديد شهر", "🗑 حذف العضو")
        AlertDialog.Builder(this).setTitle(name).setMessage(info).setNegativeButton("إغلاق", null)
            .setPositiveButton("⚙ إجراء") { _, _ -> AlertDialog.Builder(this).setTitle(name).setItems(acts) { _, w ->
                when (w) {
                    0 -> editMemberServer(k, m.optString("m3u"))
                    1 -> membersCall(JSONObject().put("action", "reset").put("code", k), "✅ فُكّ الحساب — يمكن تفعيله على جهاز جديد") {}
                    2 -> membersCall(JSONObject().put("action", "toggle").put("code", k), "✅ تم") {}
                    3 -> membersCall(JSONObject().put("action", "extend").put("code", k).put("days", 30), "✅ مُدّد شهراً") {}
                    4 -> AlertDialog.Builder(this).setMessage("حذف $name نهائياً؟").setPositiveButton("حذف") { _, _ -> membersCall(JSONObject().put("action", "del").put("code", k), "🗑 حُذف") {} }.setNegativeButton("إلغاء", null).show()
                } }.show() }.show()
    }
    /** Member's server: Xtream fields (server, port, username, password) or a full M3U link. */
    private fun editMemberServer(k: String, cur: String) {
        val x = Xtream.parse(cur); val hostUri = x?.let { android.net.Uri.parse(it.base) }
        val box = Ui.row(this, true).apply { setPadding(d(16f), d(8f), d(16f), 0) }
        fun f(h: String, v: String, num: Boolean = false) = android.widget.EditText(this).apply { hint = h; setText(v); isSingleLine = true
            if (num) inputType = android.text.InputType.TYPE_CLASS_NUMBER }.also { box.addView(it) }
        box.addView(Ui.text(this, "Xtream:", 13f, Ui.GOLD, true))
        val host = f("السيرفر (مثل http://server.com)", hostUri?.let { it.scheme + "://" + it.host }.orEmpty())
        val port = f("البورت (مثل 8080)", hostUri?.port?.takeIf { it > 0 }?.toString().orEmpty(), true)
        val user = f("اسم المستخدم", x?.user.orEmpty()); val pass = f("كلمة المرور", x?.pass.orEmpty())
        box.addView(Ui.text(this, "أو رابط M3U كامل:", 13f, Ui.GOLD, true).apply { setPadding(0, d(10f), 0, 0) })
        val full = f("رابط M3U (فارغ = قنواتنا المجانية)", if (x == null) cur else "")
        val res = Ui.text(this, "", 13f, 0xFF7CFFB2.toInt()).apply { setPadding(0, d(10f), 0, 0) }; box.addView(res)
        fun build(): String { val h = host.text.toString().trim(); val u = user.text.toString().trim(); val p = pass.text.toString().trim()
            return if (h.isNotEmpty() && u.isNotEmpty() && p.isNotEmpty()) {
                val b = Repo.normUrl(h).trimEnd('/').let { b -> val pt = port.text.toString().trim(); if (pt.isNotEmpty() && !b.substringAfter("://").contains(':')) "$b:$pt" else b }
                "$b/get.php?username=" + java.net.URLEncoder.encode(u, "UTF-8") + "&password=" + java.net.URLEncoder.encode(p, "UTF-8") + "&type=m3u_plus&output=ts"
            } else full.text.toString().trim().let { if (it.isEmpty()) "" else Repo.normUrl(it) } }
        if (cur.isNotBlank()) res.text = "📺 السيرفر الحالي: " + cur.substringAfter("://").substringBefore("/") + " — اضغط «🔍 فحص» لمعرفة عدد قنواته وهل يعمل"
        val dlg = AlertDialog.Builder(this).setTitle("📺 سيرفر المشترك").setView(android.widget.ScrollView(this).apply { addView(box) })
            .setNeutralButton("🔍 فحص", null).setPositiveButton("حفظ") { _, _ ->
            val url = build()
            membersCall(JSONObject().put("action", "setm3u").put("code", k).put("m3u", url), if (url.isEmpty()) "✅ رجع المشترك لقنواتنا المجانية" else "✅ حُفظ سيرفر المشترك — يصله خلال يوم أو عند إعادة الدخول") {}
        }.setNegativeButton("إلغاء", null).show()
        // check the server: is it working, how many channels / films / series, account status
        dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            val url = build(); if (url.isEmpty()) { res.text = "اكتب بيانات السيرفر أولاً"; return@setOnClickListener }
            res.text = "⏳ جارِ الفحص… (حتى دقيقة)"
            Thread { val r = try {
                    val con = java.net.URL("https://kazzaz.site/sapro/admin/checksrv.php").openConnection() as java.net.HttpURLConnection
                    con.connectTimeout = 15000; con.readTimeout = 90000; con.doOutput = true; con.requestMethod = "POST"
                    con.setRequestProperty("X-Pass", Repo.getStr(this, "mgrPass")); con.setRequestProperty("Content-Type", "application/json")
                    val xa = Xtream.parse(url); val body = JSONObject().put("m3u", url)
                    if (xa != null) body.put("host", xa.base).put("user", xa.user).put("pass", xa.pass)   // Xtream: also account status
                    con.outputStream.use { it.write(body.toString().toByteArray()) }
                    JSONObject((if (con.responseCode < 400) con.inputStream else con.errorStream).bufferedReader().readText())
                } catch (e: Throwable) { JSONObject().put("ok", false).put("msg", "تعذّر الاتصال بالموقع") }
                runOnUiThread {
                    val a = r.optJSONObject("account")
                    val acc = a?.let { "👤 الحساب: " + it.optString("status") + " — ينتهي " + it.optString("exp") + " — اتصالات " + it.optString("active") + "/" + it.optString("max") + "\n" } ?: ""
                    res.setTextColor(if (r.optBoolean("ok")) 0xFF7CFFB2.toInt() else 0xFFFF8A80.toInt())
                    res.text = acc + if (!r.optBoolean("ok")) "❌ لا يعمل: " + r.optString("msg")
                        else if (r.optBoolean("single")) "✅ فعّال — رابط قناة واحدة"
                        else "✅ فعّال — ${r.optInt("total")} عنصر (مباشر ${r.optInt("live")}، أفلام ومسلسلات ${r.optInt("vod")})\n✔ العاملة في العيّنة: ${r.optInt("working")} من ${r.optInt("tested")} — تقدير القنوات العاملة ≈ ${r.optInt("estimate")}"
                } }.start()
        }
    }
    private fun newMember() {
        val box = Ui.row(this, true).apply { setPadding(d(16f), d(8f), d(16f), 0) }
        fun f(h: String) = android.widget.EditText(this).apply { hint = h; isSingleLine = true }.also { box.addView(it) }
        val note = f("اسم الزبون"); val days = f("المدة بالأيام (30)"); val m3u = f("رابط سيرفر خاص (اختياري)")
        val user = Lic.userMode()
        val un = if (user) f("اسم المستخدم (اختياري)") else null; val pw = if (user) f("كلمة المرور (اختياري)") else null
        AlertDialog.Builder(this).setTitle("➕ عضو جديد").setView(box).setPositiveButton("إنشاء") { _, _ ->
            val b = JSONObject().put("action", "create").put("n", 1).put("days", days.text.toString().toIntOrNull() ?: 30).put("max", 1)
                .put("note", note.text.toString()).put("m3u", m3u.text.toString().trim().let { if (it.isEmpty()) "" else Repo.normUrl(it) })
                .put("mode", if (user) "user" else "code").put("len", 6).put("plen", 6).put("user", un?.text?.toString().orEmpty()).put("pass", pw?.text?.toString().orEmpty())
            membersCall(b, "") { r -> val n = r.optJSONArray("new")?.optString(0).orEmpty()
                AlertDialog.Builder(this).setTitle("✅ تم إنشاء العضو").setMessage(if (user) "المستخدم / كلمة المرور:\n$n" else "الكود:\n$n").setPositiveButton("نسخ") { _, _ ->
                    (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("code", n)); toast("نُسخ") }.setNegativeButton("إغلاق", null).show() }
        }.setNegativeButton("إلغاء", null).show()
    }

    // ---------- 🧹 edits & deletion: check every channel, delete the dead ones, restore deleted ----------
    private var scanning = false
    private fun cCleanup(): View {
        val c = card("🧹", "تعديلات وحذف القنوات", if (Repo.isManager(this)) "فحص كل القنوات، حذف التي لا تعمل نهائياً، واسترجاع ما حُذف — يُحفظ عند الجميع" else "فعّل «نسخة المدير» أولاً", ONE)
        if (!Repo.isManager(this)) return c
        val st = Ui.text(this, "", 13f, 0xFF7CFFB2.toInt()); c.addView(st)
        val hidden = Repo.getObj(this, "custom").optJSONArray("hidden")?.length() ?: 0
        val srvHidden = Repo.cfg.optJSONObject("custom")?.optJSONArray("hidden")?.length() ?: 0
        c.addView(btnRow(
            btn("🔍 فحص كل القنوات وحذف التي لا تعمل", ONE, true) { if (!scanning) scanDead(st) },
            btn("📋 المحذوفات (${hidden + srvHidden})", ONE, false) { showDeleted() }))
        return c
    }
    private fun scanDead(st: TextView) {
        scanning = true
        Thread {
            if (Repo.data.isEmpty()) Repo.loadCache(this)
            val items = (Repo.items(this, "live") + Repo.items(this, "radio")).filter { !it.virt && it.url.startsWith("http") && !Facebook.isFb(it.url) }.distinctBy { it.url }
            val urls = items.map { it.url }
            LinkCheck.check(urls) {}
            while (true) {
                val done = urls.count { LinkCheck.state(it) != null }; val dead = urls.count { LinkCheck.state(it) == false }
                runOnUiThread { st.text = "⏳ فحص $done من ${urls.size} — لا يعمل: $dead" }
                if (done >= urls.size || isFinishing) break
                Thread.sleep(1000)
            }
            val dead = items.filter { LinkCheck.state(it.url) == false }
            runOnUiThread {
                scanning = false
                st.text = "✅ انتهى الفحص: ${urls.size} قناة — تعمل ${urls.size - dead.size} — لا تعمل ${dead.size}"
                if (dead.isEmpty()) return@runOnUiThread
                AlertDialog.Builder(this).setTitle("🔴 ${dead.size} قناة لا تعمل")
                    .setItems(dead.take(300).map { "🔴 " + it.clean + "  —  " + it.group }.toTypedArray(), null)
                    .setPositiveButton("🗑 حذف الكل عند الجميع") { _, _ ->
                        val o = Repo.getObj(this, "custom"); val h = o.optJSONArray("hidden") ?: org.json.JSONArray()
                        dead.forEach { h.put("c:" + it.url) }; o.put("hidden", h)
                        Repo.sp(this).edit().putString("custom", o.toString()).apply(); Repo.invalidateCustom()
                        toast("⏳ جارِ الحفظ عند الجميع…")
                        Thread { val ok = Repo.managerPush(this); runOnUiThread { toast(if (ok) "✅ حُذفت ${dead.size} قناة عند جميع المستخدمين" else "⚠ حُذفت على جهازك — اضغط «📤 نشر تعديلاتي» لاحقاً"); render() } }.start()
                    }.setNegativeButton("إلغاء", null).show()
            }
        }.start()
    }
    /** Deleted (hidden) channels and groups — tap to bring one back. */
    private fun showDeleted() {
        val full = Repo.mergedCustom(this); val h = full.optJSONArray("hidden") ?: org.json.JSONArray()
        val keys = (0 until h.length()).map { h.optString(it) }
        if (keys.isEmpty()) { toast("لا توجد محذوفات"); return }
        val byUrl = HashMap<String, Ch>(); Repo.data.values.forEach { l -> l.forEach { byUrl[it.url] = it } }
        val labels = keys.map { k -> if (k.startsWith("g:")) "📁 مجموعة: " + k.substring(2) else byUrl[k.removePrefix("c:")]?.let { "📺 " + it.clean + "  —  " + it.group } ?: ("📺 " + k.removePrefix("c:").substringAfter("://").take(40)) }
        AlertDialog.Builder(this).setTitle("📋 المحذوفات (${keys.size}) — اضغط للاسترجاع").setItems(labels.toTypedArray()) { _, w ->
            val rest = org.json.JSONArray(keys.filterIndexed { i, _ -> i != w }); full.put("hidden", rest)
            Repo.sp(this).edit().putString("custom", full.toString()).apply(); Repo.cfg.put("custom", JSONObject(full.toString())); Repo.invalidateCustom()
            Thread { val ok = Repo.managerPush(this); runOnUiThread { toast(if (ok) "↩ استُرجع: " + labels[w] else "⚠ استُرجع على جهازك فقط"); render() } }.start()
        }.setNegativeButton("إغلاق", null).show()
    }

    private fun cDesign(): View {
        val c = card("🎨", "تصميم التطبيق للجميع", if (Repo.isManager(this)) "كل تغيير يظهر فوراً على جهازك، وعند «نشر» يصل لكل الأعضاء" else "فعّل «نسخة المدير» أولاً", ONE)
        if (!Repo.isManager(this)) return c
        val o = Design.draft(this)
        fun set(k: String, v: Any) { o.put(k, v); Design.saveDraft(this, o); render() }
        fun line(t: String) = c.addView(Ui.text(this, t, 14f, Ui.GOLD, true), LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(10f) })
        fun pick(t: String, k: String, def: Double, opts: List<Pair<String, Double>>) { line(t)
            c.addView(btnRow(*opts.map { (n, v) -> btn(n, ONE, o.optDouble(k, def) == v) { set(k, v) } }.toTypedArray())) }
        pick("🏠 بطاقات الرئيسية في الصف", "homeCols", if (phone) 2.0 else 4.0, listOf("2" to 2.0, "3" to 3.0, "4" to 4.0, "5" to 5.0))
        pick("🏠 حجم بطاقات الرئيسية", "tileScale", 1.0, listOf("صغير" to 0.85, "عادي" to 1.0, "كبير" to 1.2, "كبير جداً" to 1.4))
        pick("📺 بطاقات القنوات في الصف", "gridCols", 3.0, listOf("2" to 2.0, "3" to 3.0, "4" to 4.0, "5" to 5.0))
        pick("📺 حجم بطاقات القنوات والأفلام", "cardScale", 1.0, listOf("صغير" to 0.8, "عادي" to 1.0, "كبير" to 1.2, "كبير جداً" to 1.4))
        pick("🎬 بطاقات الأفلام والمسلسلات في الصف", "posterCols", 3.0, listOf("2" to 2.0, "3" to 3.0, "4" to 4.0, "5" to 5.0))
        pick("🔤 حجم أسماء القنوات", "nameSize", 17.0, listOf("صغير" to 14.0, "عادي" to 17.0, "كبير" to 20.0, "كبير جداً" to 23.0))
        pick("📁 عرض قائمة المجموعات", "groupsW", 0.36, listOf("ضيقة" to 0.26, "عادية" to 0.36, "عريضة" to 0.46))
        line("🏠 أقسام الرئيسية (اضغط للإخفاء/الإظهار، ⬆ للتقديم)")
        val tl = listOf("live" to "بث مباشر", "radio" to "راديو", "recent" to "المشاهدة الأخيرة", "movies" to "أفلام", "series" to "مسلسلات", "favorites" to "المفضلة", "top" to "الأكثر", "settings" to "الإعدادات")
        val ordA = o.optJSONArray("tileOrder"); val ord = (ordA?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()).let { it + tl.map { p -> p.first }.filter { k -> k !in it } }
        val hidT = o.optJSONArray("hideTiles")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        ord.forEachIndexed { i, k -> val n = tl.firstOrNull { it.first == k }?.second ?: return@forEachIndexed
            c.addView(btnRow(btn((if (k in hidT) "🚫 " else "✅ ") + n, ONE, k !in hidT) { if (k == "settings") { toast("الإعدادات لا تُخفى"); return@btn }; Design.toggleIn(o, "hideTiles", k); Design.saveDraft(this, o); render() },
                btn("⬆ تقديم", ONE, false) { if (i > 0) { val l = ord.toMutableList(); l.add(i - 1, l.removeAt(i)); set("tileOrder", org.json.JSONArray(l)) } })) }
        line("⚙ بطاقات الإعدادات (إخفاء أو نقل لتبويب آخر)")
        val hidC = Design.list(this, "hideCards"); val mv = Design.moved(this)
        CARDS.forEach { (id, p) ->
            val cur = mv[id]; val tn = tabs.firstOrNull { it[0] == cur }?.get(2) ?: "مكانها الأصلي"
            c.addView(btnRow(btn((if (id in hidC) "🚫 " else "✅ ") + p.first, ONE, id !in hidC) { if (id == "cLic" || id == "cUpdate") { toast("هذه البطاقة لا تُخفى"); return@btn }; Design.toggleIn(o, "hideCards", id); Design.saveDraft(this, o); render() },
                btn("📂 " + tn, ONE, cur != null) {
                    val opts = listOf<String?>(null) + tabs.map { it[0] }; val nxt = opts[(opts.indexOf(cur) + 1) % opts.size]
                    val m = o.optJSONObject("moveCards") ?: JSONObject(); if (nxt == null) m.remove(id) else m.put(id, nxt); set("moveCards", m) })) }
        c.addView(btnRow(
            btn("📤 نشر التصميم للجميع", ONE, true) { toast("⏳ جارِ النشر…"); Thread { val ok = Design.publish(this); runOnUiThread { toast(if (ok) "✅ وصل التصميم لكل الأعضاء" else "❌ تعذّر النشر — تأكد من الإنترنت"); render() } }.start() },
            btn("↩ التصميم الافتراضي", ONE, false) { Design.saveDraft(this, JSONObject()); render() }), LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(12f) })
        return c
    }
    private fun cPush(): View {
        val o = Repo.getObj(this, "custom"); val n = listOf("ren", "logo", "gmap", "cmove", "corder").sumOf { o.optJSONObject(it)?.length() ?: 0 } + (o.optJSONArray("hidden")?.length() ?: 0) + (if (o.has("gorder")) 1 else 0)
        val c = card("📤", "رفع تعديلاتي إلى لوحة التحكم", "الحذف والعزل والنقل والدمج وتغيير الأسماء التي عملتها داخل التطبيق تُرسل إلى اللوحة، ومن هناك تعطي أمر تطبيقها على كل المستخدمين", 0xFF22C55E.toInt())
        c.addView(Ui.text(this, "عدد تعديلاتك المحلية: $n", 13f, 0xFFAAB4C8.toInt()))
        c.addView(btnRow(
            btn("📤 رفع إلى اللوحة", 0xFF22C55E.toInt(), true) {
                if (n == 0) { toast("لا توجد تعديلات"); return@btn }
                toast("⏳ جارِ الرفع…")
                Thread {
                    val ok = try {
                        val con = java.net.URL("https://kazzaz.site/sapro/custom_inbox.php").openConnection() as java.net.HttpURLConnection
                        con.connectTimeout = 10000; con.readTimeout = 15000; con.doOutput = true; con.requestMethod = "POST"; con.setRequestProperty("Content-Type", "application/json")
                        // send the FULL final organisation (panel's current + my edits) — the panel replaces everything with it
                        val full = JSONObject(); val srv = Repo.cfg.optJSONObject("custom") ?: JSONObject()
                        listOf("ren", "logo", "gmap", "cmove", "corder").forEach { k -> val m = JSONObject(); listOf(srv, o).forEach { src -> src.optJSONObject(k)?.let { x -> x.keys().forEach { m.put(it, x.get(it)) } } }; full.put(k, m) }
                        val hid = LinkedHashSet<String>(); listOf(srv, o).forEach { src -> src.optJSONArray("hidden")?.let { a -> for (i in 0 until a.length()) hid.add(a.optString(i)) } }; full.put("hidden", JSONArray(hid.toList()))
                        full.put("gorder", o.optJSONArray("gorder") ?: srv.optJSONArray("gorder") ?: JSONArray())
                        con.outputStream.use { it.write(JSONObject().put("mac", Lic.mac(this)).put("model", android.os.Build.MODEL).put("ver", BuildConfig.VERSION_NAME).put("full", true).put("custom", full).toString().toByteArray()) }
                        con.responseCode == 200
                    } catch (_: Exception) { false }
                    runOnUiThread { toast(if (ok) "✅ وصلت التعديلات إلى لوحة التحكم — اضغط «تطبيق ونشر» هناك، وبعدها «مسح تعديلاتي المحلية»" else "❌ تعذّر الرفع") }
                }.start()
            },
            btn("♻ مسح تعديلاتي المحلية", 0xFF22C55E.toInt(), false) { Repo.sp(this).edit().remove("custom").apply(); Repo.invalidateCustom(); toast("تم المسح"); render() }))
        return c
    }
    private fun cUpdate(): View =
        card("🔄", "التحديثات", "الإصدار الحالي ${BuildConfig.VERSION_NAME} • التحديث الجديد ينزل مباشرة عند فتح التطبيق", Ui.GOLD).apply {
            addView(btnRow(btn("🔄 التحقق من التحديثات الآن", Ui.GOLD, true) { toast("جارِ التحقق..."); Thread { Repo.refresh(this@SettingsActivity); runOnUiThread { Updater.check(this@SettingsActivity, true) } }.start() }))
        }
    private fun cOnline(): View = card("📡", "المتصلون والسيرفرات", "عدد المتصلين والـIP والدولة والسيرفرات العاملة", 0xFF06B6D4.toInt()).apply {
        addView(btnRow(btn("📡 عرض", 0xFF06B6D4.toInt(), true) { showOnline() }))
    }

    // ---- sub pages ----
    private fun page(title: String, build: (LinearLayout) -> Unit) {
        content.removeAllViews(); hTitle.text = title; hSub.text = ""
        val back = btn("→ رجوع للإعدادات", Ui.GOLD, false) { render() }
        content.addView(btnRow(back), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(10f) })
        build(content); back.requestFocus(); scroll.scrollTo(0, 0)
    }
    private fun line(p: LinearLayout, t: String, sub: String, vararg actions: View) {
        val r = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(d(12f), d(10f), d(12f), d(10f)); background = Ui.round(0x10FFFFFF, d(12f).toFloat(), 0x14FFFFFF, d(1f)) }
        val tc = Ui.row(this, true).apply { gravity = Gravity.START }; tc.addView(Ui.text(this, t, 14f, Color.WHITE, true)); if (sub.isNotEmpty()) tc.addView(Ui.text(this, sub, 11f, 0xFFAAB4C8.toInt()))
        r.addView(tc, LinearLayout.LayoutParams(0, -2, 1f)); actions.forEach { r.addView(it, LinearLayout.LayoutParams(-2, -2).apply { marginStart = d(6f) }) }
        p.addView(r, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(6f) })
    }
    private fun showRecs(): Unit = page("⏺ التسجيلات") { p ->
        if (Recorder.active) line(p, (if (Recorder.paused) "⏸ متوقف مؤقتاً: " else "🔴 جارِ التسجيل: ") + Recorder.channel, "${Recorder.bytes / 1048576} MB",
            btn(if (Recorder.paused) "▶ استكمال" else "⏸ إيقاف مؤقت", Ui.GOLD, false) { Recorder.paused = !Recorder.paused; showRecs() },
            btn("⏹ إنهاء وحفظ", 0xFFEF4444.toInt(), false) { Recorder.stop(); p.postDelayed({ showRecs() }, 300) })
        val files = Recorder.dir(this).listFiles()?.filter { !it.name.endsWith(".audio.ts") }?.sortedByDescending { it.lastModified() } ?: emptyList()
        if (files.isEmpty()) p.addView(Ui.text(this, "لا توجد تسجيلات بعد.", 14f, 0xFFAAB4C8.toInt()))
        files.forEach { f ->
            val side = File(f.parentFile, f.nameWithoutExtension + ".audio.ts")
            line(p, f.nameWithoutExtension, String.format(java.util.Locale.US, "%.1f MB", (f.length() + side.length()) / 1048576.0),
                btn("▶ تشغيل", Ui.GOLD, true) { startActivity(Intent(this, PlayerActivity::class.java).putExtra("file", f.path)) },
                btn("🗑 حذف", 0xFFEF4444.toInt(), false) { AlertDialog.Builder(this).setMessage("حذف التسجيل؟").setPositiveButton("حذف") { _, _ -> if (Recorder.file == f) Recorder.stop(); f.delete(); side.delete(); showRecs() }.setNegativeButton("إلغاء", null).show() })
        }
    }
    private fun showDiag(): Unit = page("📋 سجل الأخطاء") { p ->
        val a = try { JSONArray(Repo.sp(this).getString("diagLog", "[]")) } catch (_: Exception) { JSONArray() }
        val l = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.reversed()
        line(p, "المجموع ${l.size} • 🌐 سيرفر ${l.count { it.optString("who").contains("السيرفر") }} • 📱 تطبيق ${l.count { it.optString("who").contains("التطبيق") }}", "",
            btn("🗑 مسح السجل", 0xFFEF4444.toInt(), false) { Repo.sp(this).edit().putString("diagLog", "[]").apply(); showDiag() })
        l.take(100).forEach { x -> line(p, "${x.optString("who")} — ${x.optString("ch")}", "${x.optString("why")}\n${x.optString("d")} ${x.optString("t")} • ${x.optString("code")}${if (x.optInt("http") > 0) " • HTTP " + x.optInt("http") else ""}") }
    }
    private fun showOnline(): Unit = page("📡 المتصلون الآن") { p ->
        val st = Ui.text(this, "⏳ جارِ التحميل...", 14f, 0xFFAAB4C8.toInt()); p.addView(st)
        Thread {
            val t = Repo.httpGet(Presence.BASE + "stats.php?code=3300&_=" + System.currentTimeMillis())
            runOnUiThread {
                val j = try { JSONObject(t) } catch (_: Exception) { null }
                if (j == null || !j.optBoolean("ok")) { st.text = "تعذّر الاتصال بالسيرفر"; return@runOnUiThread }
                st.text = "🟢 متصل الآن: ${j.optInt("online")}   •   سيرفرات تعمل: ${Repo.srvOk}/${Repo.srvTotal}" + if (Repo.srvBad.isNotEmpty()) "\n⚠️ متوقفة: " + Repo.srvBad.joinToString("، ") else ""
                st.setTextColor(Color.WHITE); st.textSize = 16f
                fun sec(title: String, o: JSONObject?) { p.addView(Ui.text(this, title, 16f, Ui.GOLD, true).apply { setPadding(0, d(10f), 0, d(4f)) }); o?.keys()?.forEach { k -> line(p, k, "", Ui.pill(this, o.optInt(k).toString(), Ui.GOLD)) } }
                sec("📺 حسب القناة", j.optJSONObject("channels")); sec("🌍 حسب الدولة", j.optJSONObject("countries"))
                p.addView(Ui.text(this, "🖥 الأجهزة", 16f, Ui.GOLD, true).apply { setPadding(0, d(10f), 0, d(4f)) })
                val l = j.optJSONArray("list") ?: JSONArray()
                for (i in 0 until l.length()) { val r = l.optJSONObject(i) ?: continue; line(p, "${r.optString("ip")} — ${r.optString("cn").ifEmpty { r.optString("cc") }}" + (r.optString("isp").takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                    "${r.optString("ch")} • v${r.optString("v")} • منذ ${r.optInt("mins")} د" + listOf("net" to "📶 ", "wifi" to "📡 ", "spd" to "⚡ ", "lip" to "🏠 ").mapNotNull { (k, e) -> r.optString(k).takeIf { it.isNotBlank() }?.let { e + it } }.joinToString("") { "  " + it }) }
            }
        }.start()
    }

    private fun admTap() {
        val n = System.currentTimeMillis(); admTaps = if (n - admT < 800) admTaps + 1 else 1; admT = n
        if (admTaps < 5) return; admTaps = 0
        if (flag("adm")) { setFlag("adm", false); toast("تم إخفاء أدوات الإدارة"); render(); return }
        val et = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD; gravity = Gravity.CENTER }
        AlertDialog.Builder(this).setTitle("🔐 رمز الإدارة").setView(et).setPositiveButton("دخول") { _, _ -> val code = Repo.cfg.optString("adminEditCode", "3300").ifEmpty { "3300" }
            if (et.text.toString() == "3300" || et.text.toString() == code) { setFlag("adm", true); Repo.putStr(this, "admEdit", code); tab = "acc"; render() } else toast("❌ رمز خاطئ") }.setNegativeButton("إلغاء", null).show()
    }
}
