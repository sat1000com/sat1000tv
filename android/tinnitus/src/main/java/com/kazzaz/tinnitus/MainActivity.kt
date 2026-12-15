package com.kazzaz.tinnitus

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * Guided flow: 1) headphones check  2) hearing test per ear  3) find the ringing pitch
 * 4) personal sound-therapy plan (built from the results)  5) daily sessions, program of 30 days.
 */
class MainActivity : Activity() {
    private val BG = 0xFF0B1A22.toInt(); private val CARD = 0xFF12262F.toInt(); private val LINE = 0xFF21414D.toInt()
    private val ACC = 0xFF19B3A6.toInt(); private val ACC2 = 0xFFFFB454.toInt(); private val MUT = 0xFF9BB3BD.toInt()
    private val HF = intArrayOf(250, 500, 1000, 2000, 3000, 4000, 6000, 8000, 10000, 12000)
    private val h = Handler(Looper.getMainLooper())
    private lateinit var sp: SharedPreferences
    private lateinit var body: LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        sp = getSharedPreferences("t", MODE_PRIVATE)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val sc = ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true }
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(20), dp(16), dp(28)) }
        sc.addView(body); setContentView(sc)
        if (Build.VERSION.SDK_INT >= 33) try { requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1) } catch (_: Exception) {}
        if (sp.contains("f")) home() else welcome()
    }

    // ---------- small UI helpers ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()
    private fun clear() { stopTest(); body.removeAllViews() }
    private fun title(s: String) = add(TextView(this).apply { text = s; textSize = 28f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD); setPadding(0, 0, 0, dp(6)) })
    private fun txt(s: String, mut: Boolean = false, size: Float = 16f) = add(TextView(this).apply { text = s; textSize = size; setTextColor(if (mut) MUT else Color.WHITE); setLineSpacing(0f, 1.25f); setPadding(0, dp(4), 0, dp(4)) }) as TextView
    private fun add(v: View, parent: LinearLayout = body): View { parent.addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }); return v }
    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(14))
        background = GradientDrawable().apply { setColor(CARD); cornerRadius = dp(20).toFloat(); setStroke(dp(1), LINE) }
    }.also { body.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }) }
    private fun btn(s: String, filled: Boolean = false, parent: LinearLayout = body, on: () -> Unit) = TextView(this).apply {
        text = s; textSize = 17f; gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD); minHeight = dp(52)
        setTextColor(if (filled) 0xFF04201D.toInt() else Color.WHITE); setPadding(dp(14), dp(10), dp(14), dp(10))
        background = GradientDrawable().apply { cornerRadius = dp(16).toFloat(); setColor(if (filled) ACC else 0); setStroke(dp(2), ACC) }
        setOnClickListener { on() }
    }.also { parent.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) }) }
    private fun row(parent: LinearLayout = body) = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }.also { parent.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }) }
    private fun rowBtn(r: LinearLayout, s: String, on: Boolean, f: () -> Unit) = TextView(this).apply {
        text = s; textSize = 15f; gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD); minHeight = dp(48)
        setTextColor(if (on) 0xFF04201D.toInt() else Color.WHITE)
        background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(if (on) ACC else 0); setStroke(dp(2), ACC) }
        setOnClickListener { f() }
    }.also { r.addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(4); marginEnd = dp(4) }) }

    private fun headphones(): Boolean {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT < 23) return true
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in intArrayOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_USB_HEADSET) || (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) }
    }

    // ---------- 0. welcome ----------
    private fun welcome() {
        clear(); title("علاج الطنين بالصوت")
        txt("البرنامج بيمشي معك خطوة بخطوة: بيفحص سمع كل أذن، بيلاقي نغمة الطنين عندك، وبعدين بيعمل لك خطة علاج صوتي يومية تدرّب الدماغ يخفف الانتباه للطنين مع الوقت.")
        txt("يحتاج سماعات (سلكية أو بلوتوث) ومكان هادي. ضبّط صوت الجوال على النص تقريباً، وما تغيّره خلال الفحص.", true)
        txt("هذا تدريب مساعد ونتائجه بتختلف من شخص لشخص، وما في صوت مثبت إنه بيزيل الطنين نهائياً. ما يغني عن طبيب أنف وأذن، وروح لطبيب بسرعة إذا الطنين بأذن وحدة، أو نبض مع القلب، أو صار فجأة مع ضعف سمع أو دوخة.", true, 14f)
        btn("ابدأ الفحص", true) { checkEars() }
    }

    // ---------- 1. headphones + left/right check ----------
    private fun checkEars() {
        clear(); title("١. تأكد من السماعات")
        if (!headphones()) { txt("⚠️ ما في سماعات موصولة. وصّل السماعات وارجع اضغط."); btn("جرّب مرة ثانية", true) { checkEars() }; return }
        val side = if (Math.random() < .5) -1.0 else 1.0
        Engine.mode = "tone"; Engine.freq = 1000.0; Engine.pan = side; Engine.pulse = false; Engine.toneDb = -30.0; Engine.refresh(); Engine.start()
        txt("بأي أذن عم تسمع النغمة؟")
        val r = row()
        fun answer(a: Double) {
            Engine.mode = "off"
            if (a == side) hearingTest() else { clear(); title("١. تأكد من السماعات"); txt("⚠️ الأذنين مش مفصولين صح. تأكد إن R على اليمين، وإن «صوت أحادي / Mono» مطفي بإعدادات الجوال (إمكانية الوصول)."); btn("جرّب مرة ثانية", true) { checkEars() } }
        }
        rowBtn(r, "اليسار", false) { answer(-1.0) }; rowBtn(r, "اليمين", false) { answer(1.0) }; rowBtn(r, "مش متأكد", false) { answer(0.0) }
    }

    // ---------- 2. hearing test ----------
    private var tEar = 1.0; private var tIdx = 0; private var tLvl = -80.0
    private val res = HashMap<Double, DoubleArray>()
    private val step = object : Runnable { override fun run() {
        tLvl += 2.0; Engine.toneDb = tLvl
        if (tLvl > -6) { saveLevel(0.0) } else h.postDelayed(this, 400)
    } }
    private fun stopTest() { h.removeCallbacks(step) }
    private fun hearingTest() {
        res[1.0] = DoubleArray(HF.size); res[-1.0] = DoubleArray(HF.size); tEar = 1.0; tIdx = 0; nextTone()
    }
    private fun nextTone() {
        if (tIdx >= HF.size) { if (tEar == 1.0) { tEar = -1.0; tIdx = 0 } else { Engine.mode = "off"; saveTest(); match(); return } }
        clear(); title("٢. فحص السمع")
        txt("الأذن ${if (tEar == 1.0) "اليمين" else "اليسار"} · ${HF[tIdx]} هرتز · ${tIdx + 1 + if (tEar == 1.0) 0 else 10} من 20")
        txt("النغمة بتبدأ ما بتنسمع وبتعلى شوي شوي. أول ما تسمعها، حتى لو خفيفة، اضغط سمعت.", true)
        val b = btn("سمعت", true) { saveLevel(tLvl) }; b.minHeight = dp(110); b.textSize = 26f
        tLvl = -80.0; Engine.freq = HF[tIdx].toDouble(); Engine.pan = tEar; Engine.pulse = true; Engine.toneDb = tLvl; Engine.mode = "tone"; Engine.refresh(); Engine.start()
        h.removeCallbacks(step); h.postDelayed(step, 400)
    }
    private fun saveLevel(v: Double) { h.removeCallbacks(step); Engine.mode = "off"; res[tEar]!![tIdx] = v; tIdx++; h.postDelayed({ nextTone() }, 700) }
    private fun saveTest() { sp.edit().putString("hr", res[1.0]!!.joinToString(",")).putString("hl", res[-1.0]!!.joinToString(",")).putLong("ht", System.currentTimeMillis()).apply() }
    private fun levels(k: String) = sp.getString(k, null)?.split(",")?.mapNotNull { it.toDoubleOrNull() }?.toDoubleArray()

    // ---------- 3. tinnitus pitch ----------
    private fun match() {
        clear(); title("٣. لاقي نغمة الطنين")
        val hr = levels("hr"); val hl = levels("hl")
        // start near the weakest frequency of the worse ear (tinnitus usually sits there)
        var startF = sp.getFloat("f", 0f).toDouble()
        if (startF == 0.0 && hr != null && hl != null) { val worst = HF.indices.maxByOrNull { maxOf(hr[it], hl[it]) } ?: 5; startF = HF[worst].toDouble() }
        if (startF == 0.0) startF = 4000.0
        var ear = sp.getFloat("ear", if (hr != null && hl != null && hr.sum() < hl.sum()) -1f else 1f).toDouble()
        txt("حرّك الشريط لحد ما تصير النغمة شبه الصوت اللي بأذنك. بلّشنا من التردد اللي سمعك فيه أضعف.", true)
        val hz = txt("", false, 34f).apply { setTextColor(ACC); setTypeface(typeface, Typeface.BOLD) }
        Engine.freq = startF; Engine.pan = ear; Engine.pulse = false; Engine.toneDb = -35.0; Engine.mode = "tone"; Engine.refresh(); Engine.start()
        fun show() { hz.text = "${Engine.freq.roundToInt()} هرتز" }; show()
        val sb = SeekBar(this).apply { max = 11750; progress = (startF - 250).roundToInt(); layoutDirection = View.LAYOUT_DIRECTION_LTR
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { Engine.freq = 250.0 + p; Engine.refresh(); show() }
                override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {} }) }
        add(sb)
        val r1 = row(); listOf(-100, -10, 10, 100).forEach { d -> rowBtn(r1, if (d > 0) "+$d" else "$d", false) { sb.progress = (sb.progress + d).coerceIn(0, 11750) } }
        val r2 = row(); rowBtn(r2, "÷2 (تأكد من الأوكتاف)", false) { sb.progress = ((Engine.freq / 2) - 250).roundToInt().coerceIn(0, 11750) }
        txt("الطنين بأي أذن؟", true)
        val r3 = row()
        fun ears() { r3.removeAllViews(); listOf(1.0 to "اليمين", -1.0 to "اليسار", 0.0 to "الاثنتين").forEach { (v, n) -> rowBtn(r3, n, v == ear) { ear = v; Engine.pan = v; ears() } } }; ears()
        txt("مستوى النغمة", true)
        add(SeekBar(this).apply { max = 50; progress = 25; layoutDirection = View.LAYOUT_DIRECTION_LTR
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { Engine.toneDb = -60.0 + p }
                override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {} }) })
        btn("هذه هي نغمة الطنين ✓", true) {
            Engine.mode = "off"
            sp.edit().putFloat("f", Engine.freq.toFloat()).putFloat("ear", ear.toFloat()).putLong("ft", System.currentTimeMillis()).apply()
            plan()
        }
    }

    // ---------- 4. personal plan ----------
    private fun recommendation(): Triple<String, String, Double> {
        val f = sp.getFloat("f", 4000f); val ear = sp.getFloat("ear", 1f).toDouble()
        val hr = levels("hr"); val hl = levels("hl")
        val i = HF.indices.minByOrNull { abs(HF[it] - f) } ?: 0
        val weakAtF = hr != null && hl != null && maxOf(hr[i], hl[i]) > -40   // needed loud sound near the ringing pitch
        // main sound: notched noise (removes the ringing pitch). If hearing near the pitch is weak, residual-inhibition days are added.
        val mode = "notch"
        val why = buildString {
            append("نغمة الطنين عندك حوالي ${f.roundToInt()} هرتز")
            append(if (ear > 0) " بالأذن اليمين" else if (ear < 0) " بالأذن اليسار" else " بالأذنين")
            append(". الصوت الرئيسي: ضجيج ناعم محذوف منه هالتردد، وهو بيدرّب الدماغ يهدّي هالمنطقة.")
            if (weakAtF) append(" الفحص بيبين إن سمعك أضعف قريب من نغمة الطنين، فضفنا أيام «تثبيط متبقّي» لإعطاء الدماغ إشارة بهالمنطقة.")
        }
        // aim most of the sound to the ringing ear, keep some on the other side
        val bal = if (ear > 0) 0.6 else if (ear < 0) -0.6 else 0.0
        return Triple(mode + if (weakAtF) "+ri" else "", why, bal)
    }
    private fun dayMode(day: Int, rec: String): String = when {
        rec.endsWith("+ri") && day % 3 == 2 -> "ri"     // every 3rd day
        day % 7 == 6 -> "cr"                              // one day a week: coordinated tones
        else -> "notch"
    }
    private val names = mapOf("notch" to "ضجيج محذوف النغمة", "ri" to "تثبيط متبقّي (دقيقة صوت + 30 ث صمت)", "cr" to "نغمات متناوبة حول نغمة الطنين", "rain" to "مطر (للراحة)", "sea" to "موج البحر (للراحة)")

    private fun plan() { home() }

    private lateinit var clock: TextView
    private lateinit var playBtn: TextView
    private fun home() {
        clear(); title("خطتك العلاجية")
        val (rec, why, bal) = recommendation()
        val day = sp.getInt("day", 0)
        val today = sp.getString("todayMode", null)?.takeIf { sp.getInt("todayDay", -1) == day } ?: dayMode(day, rec)
        val mins = minOf(60, 15 + day * 3)
        val c1 = card()
        add(TextView(this).apply { text = why; textSize = 16f; setTextColor(Color.WHITE); setLineSpacing(0f, 1.25f) }, c1)
        add(TextView(this).apply { text = "اليوم ${day + 1} من 30 · جلسة اليوم $mins دقيقة"; textSize = 18f; setTextColor(ACC2); setTypeface(typeface, Typeface.BOLD) }, c1)
        add(android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 30; progress = minOf(30, day + 1)
            progressTintList = android.content.res.ColorStateList.valueOf(ACC2) }, c1)

        val c2 = card()
        add(TextView(this).apply { text = "صوت اليوم: ${names[today]}"; textSize = 17f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD) }, c2)
        clock = TextView(this).apply { textSize = 40f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD) }
        add(clock, c2)
        playBtn = btn("", true, c2) {
            if (SoundService.running) SoundService.stop(this) else {
                if (!headphones()) { clock.text = "وصّل السماعات"; return@btn }
                Engine.freq = sp.getFloat("f", 4000f).toDouble(); Engine.pan = bal; Engine.mode = today; Engine.refresh()
                SoundService.start(this, mins)
            }
        }
        val riHint = TextView(this).apply { textSize = 14f; setTextColor(MUT) }; add(riHint, c2)
        txt("مستوى الصوت: خليه أوطى شوي من الطنين، ولا مرة أعلى منه.", true).also { body.removeView(it); add(it, c2) }
        add(SeekBar(this).apply { max = 100; progress = (sp.getFloat("vol", .3f) * 100).roundToInt(); layoutDirection = View.LAYOUT_DIRECTION_LTR
            Engine.volume = progress / 100.0
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { Engine.volume = p / 100.0; sp.edit().putFloat("vol", p / 100f).apply() }
                override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {} }) }, c2)
        add(TextView(this).apply { text = "غيّر صوت اليوم:"; textSize = 14f; setTextColor(MUT) }, c2)
        val r = row(c2); val r2 = row(c2)
        listOf("notch", "ri", "cr").forEach { k -> rowBtn(r, names[k]!!.substringBefore(" ("), k == today) { pick(k, day) } }
        listOf("rain", "sea").forEach { k -> rowBtn(r2, names[k]!!.substringBefore(" ("), k == today) { pick(k, day) } }

        SoundService.onTick = { runOnUiThread {
            val l = if (SoundService.running) SoundService.left else mins * 60
            clock.text = String.format(java.util.Locale.US, "%02d:%02d", l / 60, l % 60)
            playBtn.text = if (SoundService.running) "⏸ إيقاف الجلسة" else "▶ ابدأ جلسة اليوم"
            riHint.text = if (SoundService.running && Engine.mode == "ri") (if (Engine.riOn) "صوت التثبيط…" else "صمت: لاحظ إذا الطنين خفّ") else ""
            if (!SoundService.running && sp.getInt("day", 0) != day) home()
        } }
        SoundService.onTick?.invoke()

        val c3 = card()
        add(TextView(this).apply { text = "نتيجة فحص السمع"; textSize = 17f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD) }, c3)
        results(c3)
        btn("أعد قياس نغمة الطنين (كل أسبوع)", false) { match() }
        btn("أعد فحص السمع", false) { checkEars() }
        txt("الجلسة بتكمل والشاشة مقفلة. كل جلسة كاملة بتنحسب يوم. النتائج بتحتاج أسابيع. إذا زاد الطنين وقّف البرنامج. وورّي نتيجة الفحص لطبيب أنف وأذن.", true, 14f)
    }
    private fun pick(k: String, day: Int) {
        sp.edit().putString("todayMode", k).putInt("todayDay", day).apply()
        if (SoundService.running) { Engine.mode = k; Engine.refresh() }
        home()
    }

    private fun results(c: LinearLayout) {
        val hr = levels("hr"); val hl = levels("hl")
        if (hr == null || hl == null) { add(TextView(this).apply { text = "ما في فحص محفوظ."; setTextColor(MUT) }, c); return }
        val full = resources.displayMetrics.widthPixels - dp(64)
        val head = row(c)
        listOf("هرتز", "يمين", "يسار").forEach { s -> head.addView(TextView(this).apply { text = s; setTextColor(MUT); textSize = 13f }, LinearLayout.LayoutParams(0, -2, if (s == "هرتز") 0.8f else 1f)) }
        for (i in HF.indices) {
            val r = row(c)
            r.addView(TextView(this).apply { text = "${HF[i]}"; setTextColor(Color.WHITE); textSize = 13f }, LinearLayout.LayoutParams(0, -2, 0.8f))
            for ((v, col) in listOf(hr[i] to ACC, hl[i] to ACC2)) {
                val holder = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), 0, dp(4), 0) }
                val w = ((v + 80) / 74.0).coerceIn(.04, 1.0)
                holder.addView(View(this).apply { background = GradientDrawable().apply { setColor(col); cornerRadius = dp(5).toFloat() } }, LinearLayout.LayoutParams((full * 0.36 * w).roundToInt(), dp(10)))
                r.addView(holder, LinearLayout.LayoutParams(0, dp(18), 1f))
            }
        }
        val diffs = HF.indices.filter { abs(hr[it] - hl[it]) >= 10 }
        add(TextView(this).apply { textSize = 14f; setTextColor(Color.WHITE); setLineSpacing(0f, 1.2f)
            text = "الشريط الأطول = احتجت صوت أعلى = سمع أضعف.\n" + if (diffs.isEmpty()) "ما في فرق كبير بين الأذنين بهالفحص التقريبي."
            else "فرق واضح عند: " + diffs.joinToString("، ") { "${HF[it]} هرتز (${if (hr[it] > hl[it]) "اليمين" else "اليسار"} أضعف)" } + ". اعرضها على الطبيب." }, c)
        add(TextView(this).apply { text = "سماعات الجوال مش معايرة: النتيجة تقريبية وللمقارنة بين الأذنين بس."; textSize = 12f; setTextColor(MUT) }, c)
    }

    override fun onPause() { super.onPause(); if (!SoundService.running) { stopTest(); Engine.mode = "off" } }
    override fun onDestroy() { SoundService.onTick = null; if (!SoundService.running) Engine.stop(); super.onDestroy() }
}
