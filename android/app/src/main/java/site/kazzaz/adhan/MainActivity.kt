package site.kazzaz.adhan

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.hardware.*
import android.location.*
import android.net.Uri
import android.os.*
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

class MainActivity : AppCompatActivity(), SensorEventListener {
    private val NAVY get() = Theme.bg; private val CARD get() = Theme.card; private val GOLD get() = Theme.gold
    private val GREEN get() = Theme.accent; private val MUTED get() = Theme.muted
    private lateinit var content: FrameLayout
    private val tabs = mutableListOf<TextView>()
    private val h = Handler(Looper.getMainLooper())
    private var tick: Runnable? = null
    private var day: Times.Day? = null
    private var compass: QiblaView? = null
    private var sm: SensorManager? = null
    private val ar = Locale("ar")
    private val en = Locale.US

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun bg(c: Int, r: Int = 18, stroke: Int = 0) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat(); if (stroke != 0) setStroke(dp(1), stroke) }
    private fun tv(s: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
        text = I18n.t(s); textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD }
    private fun card() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg(CARD, 20, Theme.stroke); setPadding(dp(16), dp(14), dp(16), dp(14)) }
    private fun lp(top: Int = 12) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        I18n.init(this); Theme.apply(this)
        window.decorView.layoutDirection = if (I18n.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        window.statusBarColor = NAVY
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(NAVY) }
        content = FrameLayout(this); root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        val bar = LinearLayout(this).apply { setBackgroundColor(Color.WHITE); setPadding(0, dp(6), 0, dp(6)) }
        listOf("🕌\nالمواقيت", "🤖\nالمساعد", "🧭\nالقبلة", "📿\nالأذكار", "⚙️\nالإعدادات").forEachIndexed { i, n ->
            val t = tv(n, 12f, Color.GRAY, true).apply { gravity = Gravity.CENTER; setOnClickListener { show(i) } }
            tabs += t; bar.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(bar); setContentView(root)
        AdhanService.channels(this)
        if (Build.VERSION.SDK_INT >= 33) ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        if (!Times.p(this).getBoolean("located", false) || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) locate()
        show(intent.getIntExtra("tab", 0).let { if (it == 2) 3 else it }); loadConfig()
    }

    override fun onResume() { super.onResume(); Sched.refresh(this) }
    override fun onPause() { super.onPause(); sm?.unregisterListener(this) }

    private fun show(i: Int) {
        tabs.forEachIndexed { j, t -> t.setTextColor(if (j == i) GREEN else Color.GRAY) }
        tick?.let { h.removeCallbacks(it) }; sm?.unregisterListener(this); compass = null
        content.removeAllViews()
        val sv = ScrollView(this); val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(20)) }
        sv.addView(col); content.addView(sv)
        when (i) { 0 -> times(col); 1 -> assistant(col, sv); 2 -> qibla(col); 3 -> tasbih(col); else -> settings(col) }
    }

    // ================= المواقيت =================
    private fun times(col: LinearLayout) {
        col.addView(tv(Times.city(this), 30f, GOLD, true).apply { gravity = Gravity.CENTER; setOnClickListener { locate() } })
        val date = tv("", 14f, MUTED).apply { gravity = Gravity.CENTER }; col.addView(date)
        // بطاقة الصلاة القادمة
        val nc = card().apply { gravity = Gravity.CENTER; background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Theme.accent, Theme.accent2)).apply { cornerRadius = dp(22).toFloat() } }
        val nTitle = tv("", 16f, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        val nCount = tv("--:--:--", 46f, Color.WHITE, true).apply { gravity = Gravity.CENTER; typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD) }
        val nAt = tv("", 14f, Color.parseColor("#D8F5EA")).apply { gravity = Gravity.CENTER }
        val prog = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 1000; progressTintList = android.content.res.ColorStateList.valueOf(GOLD); progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#33FFFFFF")) }
        nc.addView(nTitle); nc.addView(nCount); nc.addView(nAt); nc.addView(prog, LinearLayout.LayoutParams(-1, dp(8)).apply { topMargin = dp(10) }); col.addView(nc, lp(14))
        val daily = card().apply { visibility = View.GONE }; col.addView(daily, lp(14))
        Thread { val r = runCatching { JSONObject(URL("https://kazzaz.site/adhan-app/ai.php?a=daily&lang=" + I18n.lang).readText()) }.getOrNull()
            runOnUiThread { if (r?.optBoolean("ok") == true) { daily.visibility = View.VISIBLE; val lines = r.optString("text").trim().lines()
                daily.addView(tv("✨ خاطرة اليوم", 13f, GREEN, true)); daily.addView(tv(lines.first().replace("#", "").trim(), 18f, GOLD, true).apply { setPadding(0, dp(4), 0, dp(6)) })
                daily.addView(tv(lines.drop(1).joinToString("\n").trim(), 15f, Color.WHITE).apply { setLineSpacing(0f, 1.35f) })
                daily.addView(tv("🤖 اسأل المساعد ←", 14f, GREEN, true).apply { setPadding(0, dp(10), 0, 0); setOnClickListener { show(1) } }) } } }.start()
        // قائمة الصلوات
        val list = card(); col.addView(list, lp(14))
        // رمضان
        val rc = card(); val rTitle = tv("", 16f, GOLD, true); val rDays = tv("", 34f, Color.WHITE, true); rc.addView(rTitle); rc.addView(rDays); col.addView(rc, lp(14))
        val status = tv("", 13f, MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) }; col.addView(status)
        fun fill() {
            val d = day ?: return
            date.text = SimpleDateFormat(if (I18n.rtl) "EEEE، d MMMM yyyy" else "EEEE, d MMMM yyyy", I18n.locale).format(Date()) + " · " + d.hijri
            list.removeAllViews()
            val nx = Times.next(this, false, true)?.first
            d.times.forEachIndexed { i, t ->
                val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), dp(12), dp(10), dp(12)); if (i == nx) background = bg(Theme.hl, 12) }
                row.addView(tv(Times.NAMES[i], 18f, if (i == nx) GOLD else Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(tv(SimpleDateFormat("HH:mm", en).format(Date(t)), 20f, if (i == nx) GOLD else Color.WHITE, true))
                val bell = tv(if (Sched.enabled(this, i)) "  🔔" else "  🔕", 20f).apply { setOnClickListener {
                    Times.p(this@MainActivity).edit().putBoolean("on$i", !Sched.enabled(this@MainActivity, i)).apply(); Sched.schedule(this@MainActivity); fill() } }
                row.addView(bell); list.addView(row)
            }
            Thread { val r = Times.ramadan(this, d.hijriYear, d.hijriMonth); runOnUiThread {
                if (r == null) { rc.visibility = View.GONE; return@runOnUiThread }
                val left = ((r - System.currentTimeMillis()) / 86400000.0).let { ceil(it).toInt() }
                rTitle.text = if (d.hijriMonth == 9) "🌙 رمضان كريم" else "🌙 متبقي على رمضان ${if (d.hijriMonth >= 9) d.hijriYear + 1 else d.hijriYear}"
                rDays.text = if (d.hijriMonth == 9) "اليوم ${d.hijri.split(" ")[0]} من رمضان" else "$left يوم"
                rDays.append("\n"); rDays.append(SpannableHelper.small("التاريخ المتوقع ${SimpleDateFormat("d MMMM yyyy", I18n.locale).format(Date(r))}، وقد يختلف يوماً حسب رؤية الهلال"))
            } }.start()
        }
        val run = object : Runnable { override fun run() {
            val n = Times.next(this@MainActivity, false, true)
            if (n != null) {
                val ms = n.second - System.currentTimeMillis(); val s = ms / 1000
                nTitle.text = if (n.first == 1) "متبقي على الشروق" else "متبقي على أذان ${Times.NAMES[n.first]}"
                nCount.text = "%02d:%02d:%02d".format(en, s / 3600, s / 60 % 60, s % 60)
                nAt.text = "الساعة " + SimpleDateFormat("HH:mm", en).format(Date(n.second))
                day?.let { dd -> val prev = dd.times.filterIndexed { k, t -> t <= System.currentTimeMillis() && k != 1 }.maxOrNull() ?: (n.second - 6 * 3600000L)
                    prog.progress = (1000 * (System.currentTimeMillis() - prev) / maxOf(1L, n.second - prev)).toInt().coerceIn(0, 1000) }
                if (ms < 1500) fill()
            }
            h.postDelayed(this, 1000) } }
        tick = run
        status.text = "جاري تحميل المواقيت..."
        Thread {
            val d = Times.today(this); val t2 = Times.tomorrow(this)
            runOnUiThread {
                day = d
                if (d == null) status.text = "تعذّر جلب المواقيت — تأكد من الإنترنت ثم اضغط على اسم المدينة"
                else { status.text = "📍 ${Times.city(this)} · ${Times.METHODS[Times.method(this)]}"; fill(); h.post(run); Sched.schedule(this) }
            }
        }.start()
    }

    // ================= المساعد الذكي =================
    private val chat = mutableListOf<Pair<String, String>>()
    private fun assistant(col: LinearLayout, sv: ScrollView) {
        col.addView(tv("🤖 المساعد الذكي", 26f, GOLD, true).apply { gravity = Gravity.CENTER })
        col.addView(tv("اسألني عن الأذكار والصلاة والسيرة ومعاني الآيات", 14f, MUTED).apply { gravity = Gravity.CENTER })
        val msgs = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; col.addView(msgs, lp(10))
        fun bubble(role: String, t: String) { val me = role == "user"
            msgs.addView(tv(t, 16f, Color.WHITE).apply { setLineSpacing(0f, 1.3f); setTextIsSelectable(true); setPadding(dp(14), dp(10), dp(14), dp(10))
                background = if (me) GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Theme.accent, Theme.accent2)).apply { cornerRadius = dp(18).toFloat() } else bg(CARD, 18, Theme.stroke) },
                LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8); gravity = if (me) Gravity.START else Gravity.END; if (me) marginEnd = dp(40) else marginStart = dp(20) }) }
        if (chat.isEmpty()) bubble("assistant", "السلام عليكم 🌙 أنا مساعد أذان بلدنا. كيف أقدر أساعدك اليوم؟")
        chat.forEach { bubble(it.first, it.second) }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sugg = listOf("ما فضل صلاة الفجر؟", "علّمني أذكار الصباح", "كيف أخشع في الصلاة؟", "اشرح لي سورة الفاتحة باختصار", "ما الذي يُقال بعد الأذان؟")
        if (chat.isEmpty()) sugg.forEach { q -> chips.addView(tv("💬 $q", 14f, GOLD).apply { setPadding(dp(14), dp(9), dp(14), dp(9)); background = bg(Theme.hl, 16, Theme.stroke)
            setOnClickListener { ask(q, msgs, chips, sv, ::bubble) } }, lp(6)) }
        col.addView(chips)
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(14), 0, 0) }
        val input = EditText(this).apply { hint = "اكتب سؤالك..."; setTextColor(Color.WHITE); setHintTextColor(MUTED); background = bg(CARD, 24, Theme.stroke); setPadding(dp(16), dp(12), dp(16), dp(12)) }
        row.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(tv("➤", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER; rotation = 180f; background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(GREEN) }
            setOnClickListener { val q = input.text.toString().trim(); if (q.isNotEmpty()) { input.setText(""); ask(q, msgs, chips, sv, ::bubble) } } }, LinearLayout.LayoutParams(dp(50), dp(50)).apply { marginStart = dp(8) })
        col.addView(row)
        col.addView(tv("المساعد يعتمد على الذكاء الاصطناعي وقد يخطئ. للفتاوى الشخصية اسأل عالماً موثوقاً.", 11f, MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0) })
        sv.post { sv.fullScroll(View.FOCUS_DOWN) }
    }
    private fun ask(q: String, msgs: LinearLayout, chips: LinearLayout, sv: ScrollView, bubble: (String, String) -> Unit) {
        chips.removeAllViews(); bubble("user", q); chat += "user" to q; bubble("assistant", "⏳ ..."); sv.post { sv.fullScroll(View.FOCUS_DOWN) }
        val n = Times.next(this, false); val ctx = "المدينة ${Times.city(this)}، التاريخ ${day?.hijri ?: ""}" + (n?.let { "، الصلاة القادمة ${Times.NAMES[it.first]} الساعة ${SimpleDateFormat("HH:mm", en).format(Date(it.second))}" } ?: "")
        val hist = org.json.JSONArray().apply { chat.dropLast(1).takeLast(8).forEach { put(JSONObject().put("role", it.first).put("text", it.second)) } }
        val dev = android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.ANDROID_ID) ?: "x"
        Thread {
            val r = runCatching { val c = URL("https://kazzaz.site/adhan-app/ai.php").openConnection() as java.net.HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.readTimeout = 70000
                val body = mapOf("a" to "ask", "lang" to I18n.lang, "q" to q, "ctx" to ctx, "history" to hist.toString(), "device" to dev).entries.joinToString("&") { it.key + "=" + java.net.URLEncoder.encode(it.value, "UTF-8") }
                c.outputStream.use { it.write(body.toByteArray()) }; JSONObject(c.inputStream.bufferedReader().readText()) }.getOrNull()
            runOnUiThread {
                msgs.removeViewAt(msgs.childCount - 1)
                val t = if (r?.optBoolean("ok") == true) r.optString("text") else "⚠️ " + (r?.optString("error") ?: "تحقق من الإنترنت")
                if (r?.optBoolean("ok") == true) chat += "assistant" to t else chat.removeAt(chat.size - 1)
                bubble("assistant", t.replace("**", "")); sv.post { sv.fullScroll(View.FOCUS_DOWN) }
            }
        }.start()
    }

    // ================= القبلة =================
    private fun qibla(col: LinearLayout) {
        val la = Math.toRadians(Times.lat(this)); val lo = Math.toRadians(Times.lng(this))
        val kla = Math.toRadians(21.4225); val klo = Math.toRadians(39.8262)
        val bearing = (Math.toDegrees(atan2(sin(klo - lo), cos(la) * tan(kla) - sin(la) * cos(klo - lo))) + 360) % 360
        val dist = 6371 * acos(sin(la) * sin(kla) + cos(la) * cos(kla) * cos(klo - lo))
        col.addView(tv("اتجاه القبلة", 26f, GOLD, true).apply { gravity = Gravity.CENTER })
        col.addView(tv("من ${Times.city(this)}: ${bearing.roundToInt()}° من الشمال · ${dist.roundToInt()} كم عن مكة", 14f, MUTED).apply { gravity = Gravity.CENTER })
        val q = QiblaView(this, bearing.toFloat()); compass = q
        col.addView(q, LinearLayout.LayoutParams(-1, dp(330)).apply { topMargin = dp(20) })
        col.addView(tv("ضع الجوال بشكل مستوٍ وأبعده عن المعادن. عندما يصبح السهم أخضر فأنت باتجاه القبلة.", 13f, MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(16), 0, 0) })
        sm = getSystemService(SensorManager::class.java)
        sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let { sm?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
            ?: col.addView(tv("جهازك لا يحتوي على بوصلة", 15f, Color.RED).apply { gravity = Gravity.CENTER })
    }
    private val rot = FloatArray(9); private val ori = FloatArray(3)
    override fun onSensorChanged(e: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rot, e.values); SensorManager.getOrientation(rot, ori)
        compass?.setHeading(((Math.toDegrees(ori[0].toDouble()) + 360) % 360).toFloat())
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    // ================= المسبحة =================
    @SuppressLint("SetTextI18n")
    private fun tasbih(col: LinearLayout) {
        val p = Times.p(this); val dhikr = listOf("سبحان الله", "الحمد لله", "الله أكبر", "لا إله إلا الله", "أستغفر الله", "اللهم صل على محمد")
        var idx = p.getInt("tsi", 0); var n = p.getInt("tsn", 0)
        val title = tv(dhikr[idx], 26f, GOLD, true).apply { gravity = Gravity.CENTER }
        val count = tv("$n", 64f, Color.WHITE, true).apply { gravity = Gravity.CENTER }
        val total = tv("", 14f, MUTED).apply { gravity = Gravity.CENTER }
        fun upd() { title.text = dhikr[idx]; count.text = "$n"; total.text = "الدورة: ${n % 33}/33 · المجموع الكلي: ${p.getInt("tst", 0)}"; p.edit().putInt("tsi", idx).putInt("tsn", n).apply() }
        val btn = tv("اضغط\nللتسبيح", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; colors = intArrayOf(Theme.accent, Theme.accent2) }
            setOnClickListener { n++; p.edit().putInt("tst", p.getInt("tst", 0) + 1).apply()
                (getSystemService(VIBRATOR_SERVICE) as? Vibrator)?.vibrate(if (n % 33 == 0) 300L else 25L); upd() } }
        col.addView(title); col.addView(count)
        col.addView(btn, LinearLayout.LayoutParams(dp(220), dp(220)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(10) })
        col.addView(total)
        val r = LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(0, dp(18), 0, 0) }
        r.addView(Button(this).apply { isAllCaps = false; text = I18n.t("الذكر التالي"); setOnClickListener { idx = (idx + 1) % dhikr.size; n = 0; upd() } })
        r.addView(Button(this).apply { isAllCaps = false; text = I18n.t("تصفير"); setOnClickListener { n = 0; upd() } })
        col.addView(r); upd()
        col.addView(tv("📿 أذكار بعد الصلاة", 20f, GOLD, true).apply { setPadding(0, dp(24), 0, dp(8)) })
        val a = AdhanService.azkar(this)
        if (a.length() == 0) col.addView(tv("ستظهر هنا الأذكار التي تضيفها الإدارة", 14f, MUTED))
        var mp: android.media.MediaPlayer? = null
        for (k in 0 until a.length()) { val o = a.getJSONObject(k); val f = AdhanService.azkarFile(this, k)
            col.addView(card().apply {
                if (o.optString("title").isNotBlank()) addView(tv(o.optString("title"), 16f, GREEN, true))
                addView(tv(o.optString("text"), 18f, Color.WHITE).apply { setLineSpacing(0f, 1.3f) })
                if (o.optInt("repeat") > 1) addView(tv("يُكرّر ${o.optInt("repeat")} مرات", 13f, MUTED))
                if (f.exists() || o.optString("audio").isNotBlank()) addView(tv("▶ استماع", 16f, GOLD, true).apply { setPadding(0, dp(8), 0, 0); setOnClickListener {
                    mp?.release(); mp = android.media.MediaPlayer().apply { if (f.exists()) setDataSource(f.path) else setDataSource(o.optString("audio")); setOnPreparedListener { start() }; prepareAsync() } } })
            }, lp(10)) }
    }

    // ================= الإعدادات =================
    private fun settings(col: LinearLayout) {
        val p = Times.p(this)
        fun section(t: String) = col.addView(tv(t, 18f, GOLD, true).apply { setPadding(0, dp(18), 0, dp(6)) })
        section("🌐 اللغة")
        col.addView(card().apply { addView(Button(this@MainActivity).apply { isAllCaps = false; text = I18n.LANG_NAMES[I18n.LANGS.indexOf(p.getString("lang", "auto")).coerceAtLeast(0)]
            setOnClickListener { AlertDialog.Builder(this@MainActivity).setItems(I18n.LANG_NAMES.toTypedArray()) { _, w -> p.edit().putString("lang", I18n.LANGS[w]).apply(); recreate() }.show() } }) })
        section("🎨 الستايل")
        col.addView(card().apply { val row = LinearLayout(this@MainActivity); Theme.ALL.forEachIndexed { i, th ->
            row.addView(LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(6), dp(4), dp(6), dp(4))
                addView(View(this@MainActivity).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor(th[1]), Color.parseColor(th[4]))).apply { shape = GradientDrawable.OVAL; setStroke(dp(if (Theme.idx == i) 4 else 2), Color.parseColor(th[3])) } }, LinearLayout.LayoutParams(dp(46), dp(46)))
                addView(tv(th[0], 11f, if (Theme.idx == i) GOLD else MUTED, Theme.idx == i))
                setOnClickListener { p.edit().putInt("theme", i).apply(); recreate() } }) }
            addView(HorizontalScrollView(this@MainActivity).apply { isHorizontalScrollBarEnabled = false; addView(row) }) })
        section("📍 الموقع")
        col.addView(card().apply {
            addView(tv("${Times.city(this@MainActivity)}  (${"%.3f".format(en, Times.lat(this@MainActivity))}, ${"%.3f".format(en, Times.lng(this@MainActivity))})", 15f))
            addView(Button(this@MainActivity).apply { isAllCaps = false; text = I18n.t("تحديد موقعي تلقائياً"); setOnClickListener { locate() } })
            addView(Button(this@MainActivity).apply { isAllCaps = false; text = I18n.t("اختيار مدينة يدوياً"); setOnClickListener { pickCity() } })
        })
        section("🧮 طريقة الحساب")
        col.addView(card().apply {
            val names = Times.METHODS.values.toTypedArray(); val ids = Times.METHODS.keys.toList()
            addView(Button(this@MainActivity).apply { isAllCaps = false; text = I18n.t(Times.METHODS[Times.method(this@MainActivity)] ?: ""); setOnClickListener {
                AlertDialog.Builder(this@MainActivity).setItems(names.map { I18n.t(it) }.toTypedArray()) { _, w -> p.edit().putInt("method", ids[w]).apply(); Sched.refresh(this@MainActivity); show(4) }.show() } })
        })
        section("🔔 التنبيهات لكل صلاة")
        val modes = arrayOf("أذان كامل", "تنبيه قصير", "صامت (إشعار فقط)")
        col.addView(card().apply {
            Times.NAMES.forEachIndexed { i, n ->
                val row = LinearLayout(this@MainActivity).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(6)) }
                val sw = Switch(this@MainActivity).apply { isChecked = Sched.enabled(this@MainActivity, i)
                    setOnCheckedChangeListener { _, c -> p.edit().putBoolean("on$i", c).apply(); Sched.schedule(this@MainActivity) } }
                row.addView(tv(n, 16f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(tv(modes[p.getInt("mode$i", if (i == 1) 1 else 0)], 13f, GREEN).apply { setPadding(dp(8), 0, dp(8), 0); setOnClickListener {
                    AlertDialog.Builder(this@MainActivity).setItems(modes.map { I18n.t(it) }.toTypedArray()) { _, w -> p.edit().putInt("mode$i", w).apply(); show(4) }.show() } })
                row.addView(sw); addView(row)
            }
        })
        section("📿 الأذكار بعد الأذان")
        col.addView(card().apply {
            addView(Switch(this@MainActivity).apply { text = "تشغيل الأذكار صوتياً تلقائياً بعد الأذان"; setTextColor(Color.WHITE); isChecked = p.getBoolean("azkarOn", true)
                setOnCheckedChangeListener { _, c -> p.edit().putBoolean("azkarOn", c).apply() } })
            addView(tv("عدد الأذكار المحفوظة: ${AdhanService.azkar(this@MainActivity).length()}", 13f, MUTED))
        })
        section("⏰ تنبيه قبل الأذان")
        col.addView(card().apply {
            val opts = arrayOf(0, 5, 10, 15, 20, 30)
            addView(Button(this@MainActivity).apply { isAllCaps = false; text = I18n.t(if (Sched.before(this@MainActivity) == 0) "بدون" else "قبل ${Sched.before(this@MainActivity)} دقائق")
                setOnClickListener { AlertDialog.Builder(this@MainActivity).setItems(opts.map { if (it == 0) "بدون" else "قبل $it دقائق" }.toTypedArray()) { _, w ->
                    p.edit().putInt("before", opts[w]).apply(); Sched.schedule(this@MainActivity); show(4) }.show() } })
        })
        section("🔊 صوت الأذان")
        col.addView(card().apply {
            addView(tv("مستوى الصوت: ${p.getInt("vol", 100)}%", 14f, MUTED))
            addView(SeekBar(this@MainActivity).apply { max = 100; progress = p.getInt("vol", 100)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) { p.edit().putInt("vol", v).apply() }
                    override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {} }) })
            addView(tv(if (AdhanService.soundFile(this@MainActivity, false).exists()) "✔ صوت الأذان محفوظ على الجهاز" else "⏳ صوت الأذان لم يُنزّل بعد (يحتاج إنترنت)", 13f, MUTED))
            addView(Button(this@MainActivity).apply { isAllCaps = false; text = I18n.t("▶ تجربة الأذان"); setOnClickListener {
                androidx.core.content.ContextCompat.startForegroundService(this@MainActivity, Intent(this@MainActivity, AdhanService::class.java).putExtra("i", 2)) } })
        })
        val nxt = p.getLong("nextAlarm", 0)
        col.addView(tv(if (nxt > 0) "التنبيه القادم: ${Times.NAMES[p.getInt("nextIdx", 0)]} الساعة ${SimpleDateFormat("HH:mm", en).format(Date(nxt))}" else "", 13f, MUTED).apply { setPadding(0, dp(16), 0, 0) })
        col.addView(tv("أذان بلدنا ${BuildConfig.VERSION_NAME} · kazzaz.site", 12f, MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, 0) })
    }

    // ================= الموقع =================
    @SuppressLint("MissingPermission")
    private fun locate() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION), 5); return }
        val lm = getSystemService(LocationManager::class.java)
        val last = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (last != null) setLoc(last.latitude, last.longitude, null)
        else {
            Toast.makeText(this, I18n.t("جاري تحديد موقعك..."), Toast.LENGTH_SHORT).show()
            val prov = if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) LocationManager.NETWORK_PROVIDER else LocationManager.GPS_PROVIDER
            runCatching { @Suppress("DEPRECATION") lm.requestSingleUpdate(prov, { l -> setLoc(l.latitude, l.longitude, null) }, Looper.getMainLooper()) }
                .onFailure { pickCity() }
        }
    }
    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, g: IntArray) {
        super.onRequestPermissionsResult(rc, p, g)
        if (rc == 5) { if (g.any { it == PackageManager.PERMISSION_GRANTED }) locate() else pickCity() }
    }
    private fun setLoc(la: Double, lo: Double, name: String?) = Thread {
        val city = name ?: runCatching { @Suppress("DEPRECATION") Geocoder(this, I18n.locale).getFromLocation(la, lo, 1)?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea } }.getOrNull() ?: "موقعي"
        Times.p(this).edit().putFloat("lat", la.toFloat()).putFloat("lng", lo.toFloat()).putString("city", city).putBoolean("located", true).apply()
        Sched.refresh(this)
        runOnUiThread { Toast.makeText(this, "📍 $city", Toast.LENGTH_SHORT).show(); show(0) }
    }.start()
    private val CITIES = linkedMapOf("أنقرة" to (39.93 to 32.86), "إسطنبول" to (41.01 to 28.98), "غازي عنتاب" to (37.07 to 37.38), "أورفا" to (37.16 to 38.79),
        "هاتاي" to (36.20 to 36.16), "مرسين" to (36.80 to 34.63), "أضنة" to (37.00 to 35.32), "بورصة" to (40.19 to 29.06), "إزمير" to (38.42 to 27.14), "قونيا" to (37.87 to 32.48), "كيليس" to (36.72 to 37.12),
        "دمشق" to (33.51 to 36.29), "حلب" to (36.20 to 37.13), "حمص" to (34.73 to 36.71), "حماة" to (35.13 to 36.75), "إدلب" to (35.93 to 36.63), "اللاذقية" to (35.52 to 35.79), "دير الزور" to (35.33 to 40.14), "درعا" to (32.62 to 36.10),
        "برلين" to (52.52 to 13.40), "مكة المكرمة" to (21.42 to 39.83), "المدينة المنورة" to (24.47 to 39.61), "عمّان" to (31.95 to 35.93), "بيروت" to (33.89 to 35.50), "القاهرة" to (30.04 to 31.24), "دبي" to (25.20 to 55.27))
    private fun pickCity() { val n = CITIES.keys.toTypedArray()
        AlertDialog.Builder(this).setTitle(I18n.t("اختر مدينة")).setItems(n) { _, w -> val (a, b) = CITIES[n[w]]!!; setLoc(a, b, n[w]) }.show() }

    // ================= إعدادات من لوحة التحكم =================
    private fun loadConfig() = Thread {
        val c = runCatching { JSONObject(URL(Times.CONFIG + "?t=" + System.currentTimeMillis()).readText()) }.getOrNull() ?: return@Thread
        AdhanService.downloadSounds(this, c.optString("adhan_url"), c.optString("fajr_url")); AdhanService.saveAzkar(this, c.optJSONArray("azkar"))
        runOnUiThread {
            val p = Times.p(this)
            val notice = c.optJSONObject("notice")
            if (notice != null && notice.optString("text").isNotBlank() && p.getString("nid", "") != notice.optString("id")) {
                p.edit().putString("nid", notice.optString("id")).apply()
                AlertDialog.Builder(this).setTitle(notice.optString("title", "أذان بلدنا")).setMessage(notice.optString("text")).setPositiveButton(I18n.t("حسناً"), null).show()
            }
            val u = c.optJSONObject("update")
            if (u != null && u.optInt("versionCode") > BuildConfig.VERSION_CODE) {
                val b = AlertDialog.Builder(this).setTitle(I18n.t("تحديث جديد") + " " + u.optString("versionName")).setMessage(u.optString("changelog").ifBlank { I18n.t("يتوفر إصدار جديد") })
                    .setPositiveButton(I18n.t("تحديث")) { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u.optString("apk")))) }
                if (u.optBoolean("force")) b.setCancelable(false) else b.setNegativeButton(I18n.t("لاحقاً"), null); b.show()
            }
        }
    }.start()
}

object SpannableHelper {
    fun small(s: String): CharSequence = android.text.SpannableString(s).apply {
        setSpan(android.text.style.RelativeSizeSpan(0.38f), 0, length, 0)
        setSpan(android.text.style.ForegroundColorSpan(Color.parseColor("#A9B4CC")), 0, length, 0) }
}

/** بوصلة القبلة */
class QiblaView(c: android.content.Context, private val qibla: Float) : View(c) {
    private var heading = 0f
    private val pr = Paint(Paint.ANTI_ALIAS_FLAG)
    fun setHeading(hd: Float) { heading = hd; invalidate() }
    override fun onDraw(cv: Canvas) {
        val cx = width / 2f; val cy = height / 2f; val r = min(cx, cy) * 0.9f
        cv.save(); cv.rotate(-heading, cx, cy)
        pr.style = Paint.Style.FILL; pr.color = Color.parseColor("#1B2A4A"); cv.drawCircle(cx, cy, r, pr)
        pr.style = Paint.Style.STROKE; pr.strokeWidth = 4f; pr.color = Theme.stroke; cv.drawCircle(cx, cy, r, pr)
        pr.style = Paint.Style.FILL; pr.textAlign = Paint.Align.CENTER; pr.textSize = r * 0.13f
        listOf("N" to 0f, "E" to 90f, "S" to 180f, "W" to 270f).forEach { (t, a) ->
            pr.color = if (t == "N") Color.parseColor("#E74C3C") else Color.WHITE
            cv.save(); cv.rotate(a, cx, cy); cv.drawText(t, cx, cy - r * 0.78f, pr); cv.restore() }
        cv.rotate(qibla, cx, cy)
        val diff = abs(((heading - qibla + 540) % 360) - 180)
        pr.color = if (diff < 5) Color.parseColor("#1FA37A") else Color.parseColor("#E8C26A")
        val path = Path().apply { moveTo(cx, cy - r * 0.68f); lineTo(cx - r * 0.09f, cy); lineTo(cx + r * 0.09f, cy); close() }
        cv.drawPath(path, pr); pr.textSize = r * 0.2f; cv.drawText("🕋", cx, cy - r * 0.62f, pr)
        cv.restore()
        pr.color = Color.WHITE; cv.drawCircle(cx, cy, r * 0.05f, pr)
    }
}
