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
    private data class Ch(val url: String, val name: String, val logo: String, val q: String = "", val g: String = "")
    private val list = mutableListOf<Ch>()
    private var idx = 0
    private lateinit var osd: LinearLayout
    private lateinit var osdLogo: ImageView
    private lateinit var osdName: TextView
    private lateinit var osdNum: TextView
    private lateinit var osdTags: LinearLayout
    private lateinit var osdNow: TextView
    private lateinit var osdNav: TextView
    private lateinit var osdIni: TextView
    private lateinit var hint: TextView
    private lateinit var recBtn: TextView
    private var subView: TextView? = null
    private var ccShownFor = -1
    private var translator: com.google.mlkit.nl.translate.Translator? = null
    private var trSrc = ""
    private val langId by lazy { com.google.mlkit.nl.languageid.LanguageIdentification.getClient() }
    private fun transOn() = getSharedPreferences("sat", MODE_PRIVATE).getString("trans", "false") == "true"
    private fun ensureSub() {
        if (subView != null) return
        val d = resources.displayMetrics.density
        subView = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 20f; gravity = Gravity.CENTER; visibility = View.GONE
            setShadowLayer(4f, 0f, 0f, Color.BLACK); setPadding((14 * d).toInt(), (6 * d).toInt(), (14 * d).toInt(), (6 * d).toInt())
            background = GradientDrawable().apply { cornerRadius = 10 * d; setColor(0xAA000000.toInt()) }
        }
        (window.decorView.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) as FrameLayout)
            .addView(subView, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { setMargins((40 * d).toInt(), 0, (40 * d).toInt(), (60 * d).toInt()) })
    }
    private val subHide = Runnable { subView?.visibility = View.GONE }
    private fun showSub(t: String) { ensureSub(); subView!!.text = t; subView!!.visibility = View.VISIBLE; h.removeCallbacks(subHide); h.postDelayed(subHide, 6000) }
    private fun onCaption(txt: String) {
        if (!transOn() || !transPaidOk()) { pv?.subtitleView?.visibility = View.VISIBLE; return }
        pv?.subtitleView?.visibility = View.GONE
        if (txt.isEmpty()) return
        langId.identifyLanguage(txt).addOnSuccessListener { code ->
            val src = com.google.mlkit.nl.translate.TranslateLanguage.fromLanguageTag(if (code == "und") "en" else code) ?: com.google.mlkit.nl.translate.TranslateLanguage.ENGLISH
            if (src == com.google.mlkit.nl.translate.TranslateLanguage.ARABIC) { showSub(txt); return@addOnSuccessListener }
            if (translator == null || trSrc != src) {
                translator?.close(); trSrc = src
                translator = com.google.mlkit.nl.translate.Translation.getClient(com.google.mlkit.nl.translate.TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(com.google.mlkit.nl.translate.TranslateLanguage.ARABIC).build())
                showSub("⏳ جارِ تجهيز الترجمة...")
                translator!!.downloadModelIfNeeded(com.google.mlkit.common.model.DownloadConditions.Builder().build())
            }
            val tr = translator!!
            tr.downloadModelIfNeeded().continueWithTask { tr.translate(txt) }.addOnSuccessListener { showSub(it) }.addOnFailureListener { showSub(txt) }
        }
    }
    private fun transPaidOk(): Boolean = getSharedPreferences("sat", MODE_PRIVATE).getString("transPaid", "") == "true"
    private fun toggleTrans() {
        if (!transPaidOk()) {
            val et = android.widget.EditText(this).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD; hint = "رمز الاشتراك"; gravity = Gravity.CENTER }
            android.app.AlertDialog.Builder(this).setTitle("👑 الترجمة الفورية خدمة مدفوعة").setMessage("أدخل رمز الاشتراك لتفعيلها").setView(et)
                .setPositiveButton("تفعيل") { _, _ ->
                    val code = getSharedPreferences("sat", MODE_PRIVATE).getString("transCode", "\"9900\"")!!.trim('"')
                    if (et.text.toString().trim() == code) { getSharedPreferences("sat", MODE_PRIVATE).edit().putString("transPaid", "true").apply(); toggleTrans() }
                    else Toast.makeText(this, "❌ رمز خاطئ", Toast.LENGTH_SHORT).show()
                }.setNegativeButton("إلغاء", null).show()
            return
        }
        val on = !transOn(); getSharedPreferences("sat", MODE_PRIVATE).edit().putString("trans", if (on) "true" else "false").apply()
        val hasText = player?.currentTracks?.groups?.any { it.type == androidx.media3.common.C.TRACK_TYPE_TEXT } == true
        Toast.makeText(this, if (on) (if (hasText) "💬 الترجمة الفورية إلى العربية: مفعّلة" else "💬 الترجمة مفعّلة — هذه القناة لا ترسل نصاً مرافقاً") else "💬 الترجمة: متوقفة", Toast.LENGTH_LONG).show()
        if (!on) { subView?.visibility = View.GONE; pv?.subtitleView?.visibility = View.VISIBLE }
    }
    private lateinit var recRow: TextView
    private var leftDown = 0L; private var leftFired = false
    private fun recRowText() { if (::recRow.isInitialized) recRow.text = when { !recOn() -> "👑 تسجيل (ميزة مدفوعة)"; !Recorder.active -> "⏺ تسجيل هذه القناة"; Recorder.paused -> "▶ استكمال التسجيل  (مطوّلة: إنهاء)"; else -> "⏸ إيقاف مؤقت للتسجيل  (مطوّلة: إنهاء)" } }
    private var diagView: TextView? = null
    private fun diagOn() = getSharedPreferences("sat", MODE_PRIVATE).getString("diag", "false") == "true"
    private fun diagReport(e: PlaybackException) {
        val c = list[idx]
        var http = 0; var cause: Throwable? = e.cause
        while (cause != null) { if (cause is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) http = cause.responseCode; cause = cause.cause }
        val n = e.errorCodeName
        val (who, why) = when {
            http in 400..499 -> "🌐 السيرفر" to "الرابط مرفوض أو غير موجود (HTTP $http)"
            http >= 500 -> "🌐 السيرفر" to "خطأ داخلي في سيرفر البث (HTTP $http)"
            n.contains("NETWORK_CONNECTION_FAILED") -> "🌐 السيرفر/الشبكة" to "لا يمكن الاتصال بالسيرفر (متوقف أو محجوب)"
            n.contains("TIMEOUT") -> "🌐 السيرفر/الشبكة" to "انتهت مهلة الاتصال (سيرفر بطيء أو نت ضعيف)"
            n.contains("FILE_NOT_FOUND") || n.contains("BAD_HTTP") -> "🌐 السيرفر" to "الملف غير موجود على السيرفر"
            n.contains("PARSING") -> "🌐 السيرفر" to "قائمة البث تالفة أو بصيغة خاطئة"
            n.contains("CLEARTEXT") -> "📱 التطبيق" to "رابط http غير مسموح"
            n.contains("DECOD") || n.contains("AUDIO_TRACK") || n.contains("FORMAT") -> "📱 التطبيق/الجهاز" to "صيغة الفيديو أو الصوت غير مدعومة على هذا الجهاز"
            n.contains("DRM") -> "🌐 السيرفر" to "القناة مشفرة (DRM)"
            else -> "❓ غير معروف" to (e.message ?: n)
        }
        val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        val msg = "🛠 تشخيص الخطأ\nالقناة: ${c.name}\nالمصدر: $who\nالسبب: $why\nالكود: $n (${e.errorCode})${if (http > 0) "  HTTP $http" else ""}\nالرابط: ${c.url.take(90)}\n(اضغط رجوع للإغلاق)"
        val d = resources.displayMetrics.density
        if (diagView == null) {
            diagView = TextView(this).apply {
                setTextColor(Color.WHITE); textSize = 14f; setPadding((18 * d).toInt(), (14 * d).toInt(), (18 * d).toInt(), (14 * d).toInt())
                background = GradientDrawable().apply { cornerRadius = 14 * d; setColor(0xEE200A0A.toInt()); setStroke((2 * d).toInt(), 0xFFFF5252.toInt()) }
            }
            (window.decorView.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) as FrameLayout)
                .addView(diagView, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        }
        diagView!!.text = msg; diagView!!.visibility = View.VISIBLE
        val sp = getSharedPreferences("sat", MODE_PRIVATE)
        val log = try { org.json.JSONArray(sp.getString("diagLog", "[]")) } catch (_: Exception) { org.json.JSONArray() }
        log.put(org.json.JSONObject().put("t", time).put("d", java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())).put("ch", c.name).put("who", who).put("why", why).put("code", n).put("http", http).put("url", c.url))
        val trimmed = org.json.JSONArray(); val start = maxOf(0, log.length() - 100); for (i in start until log.length()) trimmed.put(log.get(i))
        sp.edit().putString("diagLog", trimmed.toString()).apply()
    }
    private val recTick = object : Runnable { override fun run() { updateRec(); h.postDelayed(this, 1000) } }
    private fun updateRec() {
        if (!::recBtn.isInitialized) return
        recBtn.text = when {
            !Recorder.active -> "⏺ تسجيل"
            Recorder.paused -> "⏸ متوقف • ${Recorder.bytes / 1048576} MB"
            else -> "🔴 REC ${(System.currentTimeMillis() - Recorder.startedAt) / 60000}:${String.format(java.util.Locale.US, "%02d", (System.currentTimeMillis() - Recorder.startedAt) / 1000 % 60)} • ${Recorder.bytes / 1048576} MB"
        }
    }
    private fun recOn() = getSharedPreferences("sat", MODE_PRIVATE).getString("recOn", "false") == "true"
    private fun askRecCode(then: () -> Unit) {
        val et = android.widget.EditText(this).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD; hint = "رمز الاشتراك"; gravity = Gravity.CENTER }
        android.app.AlertDialog.Builder(this).setTitle("👑 التسجيل ميزة مدفوعة").setMessage("أدخل رمز الاشتراك لتفعيل التسجيل")
            .setView(et).setPositiveButton("تفعيل") { _, _ ->
                if (et.text.toString() == "9900") { getSharedPreferences("sat", MODE_PRIVATE).edit().putString("recOn", "true").apply(); recBtn.visibility = View.VISIBLE; Toast.makeText(this, "✅ تم تفعيل التسجيل", Toast.LENGTH_SHORT).show(); then() }
                else Toast.makeText(this, "❌ رقم خاطئ", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("إلغاء", null).show()
    }
    private fun recToggle() {
        if (!recOn()) { askRecCode { recToggle() }; return }
        when {
            !Recorder.active -> { val c = list[idx]; val f = Recorder.start(this, c.url, c.name); Toast.makeText(this, "⏺ بدأ التسجيل: ${f.name}", Toast.LENGTH_SHORT).show() }
            Recorder.paused -> { Recorder.paused = false; Toast.makeText(this, "▶ استكمال التسجيل", Toast.LENGTH_SHORT).show() }
            else -> { Recorder.paused = true; Toast.makeText(this, "⏸ إيقاف مؤقت للتسجيل", Toast.LENGTH_SHORT).show() }
        }
        updateRec()
    }
    private fun recStop() {
        if (!Recorder.active) return
        Recorder.stop(); Toast.makeText(this, "⏹ حُفظ التسجيل في: التسجيلات", Toast.LENGTH_LONG).show(); updateRec()
    }
    private var pv: PlayerView? = null
    private fun maybeHint() {
        val sp = getSharedPreferences("sat_hint", MODE_PRIVATE)
        val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
        val n = if (sp.getString("day", "") == today) sp.getInt("n", 0) else 0
        if (n >= 3) return
        sp.edit().putString("day", today).putInt("n", n + 1).apply()
        h.postDelayed({ hint.alpha = 0f; hint.visibility = View.VISIBLE; hint.animate().alpha(1f).setDuration(400) }, 3600)
        h.postDelayed({ hint.animate().alpha(0f).setDuration(400).withEndAction { hint.visibility = View.GONE } }, 11600)
    }
    private lateinit var chPanel: LinearLayout
    private lateinit var chList: android.widget.ListView
    private val h = Handler(Looper.getMainLooper())
    private val hide = Runnable { osd.animate().alpha(0f).setDuration(300).withEndAction { osd.visibility = View.GONE } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val root = FrameLayout(this)
        val view = PlayerView(this)
        root.addView(view)
        pv = view; view.controllerShowTimeoutMs = 1500; view.controllerHideOnTouch = true
        val d = resources.displayMetrics.density
        osd = buildOsd(d)
        root.addView(osd, FrameLayout.LayoutParams((resources.displayMetrics.widthPixels * 0.9).toInt(), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { setMargins(0, 0, 0, (20 * d).toInt()) })
        chPanel = buildList(d)
        root.addView(chPanel, FrameLayout.LayoutParams((360 * d).toInt(), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END))
        hint = TextView(this).apply {
            text = "🎮  OK: قائمة القنوات   •   ▲▼: تغيير القناة   •   ◀▶ مرتين: تأخير/تقديم   •   ▶ مطوّلة: المجموعات   •   ◀▶ مرة: مسار الصوت"
            setTextColor(Color.WHITE); textSize = 13f; gravity = Gravity.CENTER; visibility = View.GONE
            setPadding((18 * d).toInt(), (10 * d).toInt(), (18 * d).toInt(), (10 * d).toInt())
            background = GradientDrawable().apply { cornerRadius = 14 * d; setColor(0xDD0B1030.toInt()); setStroke((1 * d).toInt(), 0xFFD9B44A.toInt()) }
        }
        root.addView(hint, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { setMargins((20 * d).toInt(), 0, (20 * d).toInt(), (24 * d).toInt()) })
        maybeHint()
        recBtn = TextView(this).apply {
            textSize = 15f; setTextColor(Color.WHITE); setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
            background = GradientDrawable().apply { cornerRadius = 20 * d; setColor(0xCC000000.toInt()); setStroke((2 * d).toInt(), 0xFFD32F2F.toInt()) }
            setOnClickListener { recToggle() }; setOnLongClickListener { recStop(); true }
        }
        if (!recOn()) recBtn.visibility = View.GONE
        root.addView(recBtn, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply { setMargins(0, (18 * d).toInt(), (18 * d).toInt(), 0) })
        recTick.run()
        setContentView(root)
        view.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        intent.getStringExtra("list")?.let {
            val a = JSONArray(it)
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); list.add(Ch(o.getString("u"), o.optString("n"), o.optString("l"), o.optString("q"), o.optString("g"))) }
            idx = intent.getIntExtra("idx", 0)
        }
        intent.getStringExtra("file")?.let { list.add(Ch(android.net.Uri.fromFile(java.io.File(it)).toString(), java.io.File(it).nameWithoutExtension, "")) }
        if (list.isEmpty()) { val u = intent.getStringExtra("url") ?: return finish(); list.add(Ch(u, intent.getStringExtra("title") ?: "", "")) }

        val rf = androidx.media3.exoplayer.DefaultRenderersFactory(this)
            .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)
        val ts = androidx.media3.exoplayer.trackselection.DefaultTrackSelector(this).apply {
            val q = getSharedPreferences("sat", MODE_PRIVATE).getString("quality", "\"auto\"")?.trim('"') ?: "auto"
            parameters = buildUponParameters().apply {
                when (q) { "low" -> setMaxVideoSize(854, 480).setMaxVideoBitrate(1_200_000); "mid" -> setMaxVideoSize(1280, 720).setMaxVideoBitrate(3_000_000); "high" -> setForceHighestSupportedBitrate(true) }
            }.setPreferredAudioLanguages("ar", "en").setPreferredTextLanguages("en", "fr", "ar", "tr", "de", "es").setSelectUndeterminedTextLanguage(true).setTunnelingEnabled(false)
                .setExceedAudioConstraintsIfNecessary(true).setAllowAudioMixedMimeTypeAdaptiveness(true).build()
        }
        val ex = androidx.media3.extractor.DefaultExtractorsFactory().setTsExtractorFlags(
            androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS)
        val audioAttrs = androidx.media3.common.AudioAttributes.Builder().setUsage(androidx.media3.common.C.USAGE_MEDIA).setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE).build()
        player = ExoPlayer.Builder(this, rf).setTrackSelector(ts)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(this, ex))
            .setAudioAttributes(audioAttrs, true).setHandleAudioBecomingNoisy(true).setWakeMode(androidx.media3.common.C.WAKE_MODE_NETWORK).build().also { p ->
            view.player = p
            p.addListener(object : Player.Listener {
                var retried = false
                override fun onPlayerError(error: PlaybackException) {
                    if (!retried) { retried = true; p.prepare(); p.play(); return }
                    if (diagOn()) diagReport(error) else Toast.makeText(this@PlayerActivity, "تعذّر تشغيل البث", Toast.LENGTH_LONG).show()
                }
                override fun onCues(cueGroup: androidx.media3.common.text.CueGroup) {
                    val txt = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString(" ").replace(Regex("\\s+"), " ").trim()
                    onCaption(txt)
                }
                override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                    val hasCC = tracks.groups.any { it.type == androidx.media3.common.C.TRACK_TYPE_TEXT }
                    if (hasCC && ccShownFor != idx) { ccShownFor = idx
                        if (::osdTags.isInitialized) osdTags.addView(tag("💬 قابلة للترجمة", 0x330EA5E9, 0xFF0EA5E9.toInt(), Color.WHITE))
                        Toast.makeText(this@PlayerActivity, if (transOn() && transPaidOk()) "💬 الترجمة الفورية تعمل على هذه القناة" else "💬 هذه القناة قابلة للترجمة — اضغط OK ثم «ترجمة فورية» أو الزر الأخضر", Toast.LENGTH_LONG).show() }
                    retried = false
                    val hasAudio = tracks.groups.any { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }
                    val audioOk = tracks.groups.any { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO && it.isSelected }
                    if (hasAudio && !audioOk) Toast.makeText(this@PlayerActivity, "صيغة الصوت غير مدعومة، اضغط زر الصوت لتغيير المسار", Toast.LENGTH_SHORT).show()
                }
            })
        }
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                val w = resources.displayMetrics.widthPixels
                when { e.x < w * 0.3f -> { stepIdx = if (System.currentTimeMillis() - lastSeek < 2500) minOf(stepIdx + 1, 4) else 0; lastSeek = System.currentTimeMillis(); seekBy(-steps[stepIdx]) }
                       e.x > w * 0.7f -> { stepIdx = if (System.currentTimeMillis() - lastSeek < 2500) minOf(stepIdx + 1, 4) else 0; lastSeek = System.currentTimeMillis(); seekBy(steps[stepIdx]) }
                       else -> showList() }
                return true
            }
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
        Presence.channel = c.name
        Thread { Presence.ping(getSharedPreferences("sat", MODE_PRIVATE).getString("devId", "") ?: "") }.start()
        val side = if (c.url.startsWith("file:")) java.io.File(android.net.Uri.parse(c.url).path!!).let { java.io.File(it.parentFile, it.nameWithoutExtension + ".audio.ts") } else null
        player?.apply {
            if (side != null && side.exists() && side.length() > 0) {
                val f = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(this@PlayerActivity)
                setMediaSource(androidx.media3.exoplayer.source.MergingMediaSource(true, f.createMediaSource(MediaItem.fromUri(c.url)), f.createMediaSource(MediaItem.fromUri(android.net.Uri.fromFile(side)))))
            } else setMediaItem(MediaItem.fromUri(c.url))
            prepare(); playWhenReady = true
        }
        showOsd(c)
    }

    private fun change(step: Int) {
        if (list.size < 2) return
        idx = (idx + step + list.size) % list.size
        pv?.hideController(); hint.visibility = View.GONE; diagView?.visibility = View.GONE
        playCurrent()
    }

    private fun tag(text: String, bg: Int, stroke: Int, fg: Int): TextView {
        val d = resources.displayMetrics.density
        return TextView(this).apply {
            this.text = text; setTextColor(fg); textSize = 10f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding((8 * d).toInt(), (3 * d).toInt(), (12 * d).toInt(), (3 * d).toInt())
            background = GradientDrawable().apply { cornerRadius = 8 * d; setColor(bg); if (stroke != 0) setStroke((2 * d).toInt(), stroke) }
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginStart = (10 * d).toInt() }
        }
    }

    private fun buildOsd(d: Float): LinearLayout {
        val gold = 0xFFD9B44A.toInt()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xEE1A2A4A.toInt(), 0xEE0B1428.toInt())).apply { cornerRadius = 16 * d; setStroke((2 * d).toInt(), 0x8855AAFF.toInt()) }
            visibility = View.GONE
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        // brand + logo column
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val inf = ImageView(this).apply { try { setImageBitmap(BitmapFactory.decodeStream(assets.open("logo_inf.jpg"))) } catch (_: Exception) {}; scaleType = ImageView.ScaleType.FIT_CENTER }
        brand.addView(inf, LinearLayout.LayoutParams((70 * d).toInt(), (30 * d).toInt()))
        brand.addView(TextView(this).apply { text = "SAT 1000 TV"; setTextColor(0xFFDDE3EE.toInt()); textSize = 9f; setTypeface(typeface, android.graphics.Typeface.BOLD) })
        val lbox = FrameLayout(this).apply { background = GradientDrawable().apply { cornerRadius = 14 * d; setColor(0x55000000); setStroke((2 * d).toInt(), gold) } }
        osdLogo = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setPadding((8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt()) }
        osdIni = TextView(this).apply { setTextColor(gold); textSize = 18f; gravity = Gravity.CENTER; setTypeface(typeface, android.graphics.Typeface.BOLD) }
        lbox.addView(osdIni, FrameLayout.LayoutParams(-1, -1)); lbox.addView(osdLogo, FrameLayout.LayoutParams(-1, -1))
        brand.addView(lbox, LinearLayout.LayoutParams((70 * d).toInt(), (46 * d).toInt()).apply { topMargin = (8 * d).toInt() })
        top.addView(brand)
        // number circle
        osdNum = TextView(this).apply {
            setTextColor(gold); textSize = 20f; gravity = Gravity.CENTER; setTypeface(typeface, android.graphics.Typeface.BOLD)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF1B2233.toInt()); setStroke((3 * d).toInt(), gold) }
        }
        top.addView(osdNum, LinearLayout.LayoutParams((56 * d).toInt(), (56 * d).toInt()).apply { marginStart = (10 * d).toInt(); marginEnd = (12 * d).toInt() })
        // info column
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        osdName = TextView(this).apply { setTextColor(Color.WHITE); textSize = 16f; setTypeface(typeface, android.graphics.Typeface.BOLD); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        osdTags = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, (6 * d).toInt(), 0, (6 * d).toInt()) }
        osdNow = TextView(this).apply { setTextColor(0xFFE8ECF5.toInt()); textSize = 12f }
        val bar = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT, intArrayOf(gold, 0xFF6B5B2E.toInt())).apply { cornerRadius = 4 * d } }
        info.addView(osdName); info.addView(osdTags); info.addView(osdNow)
        info.addView(bar, LinearLayout.LayoutParams(-1, (5 * d).toInt()).apply { topMargin = (8 * d).toInt() })
        top.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        box.addView(top)
        box.addView(View(this).apply { setBackgroundColor(0x33FFFFFF) }, LinearLayout.LayoutParams(-1, (1 * d).toInt()).apply { topMargin = (12 * d).toInt(); bottomMargin = (8 * d).toInt() })
        osdNav = TextView(this).apply { setTextColor(0xFFDDE3EE.toInt()); textSize = 11f; gravity = Gravity.CENTER }
        box.addView(osdNav, LinearLayout.LayoutParams(-1, -2))
        return box
    }

    private fun buildList(d: Float): LinearLayout {
        val gold = 0xFFD9B44A.toInt()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL; visibility = View.GONE
            setPadding((12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt())
            background = GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT, intArrayOf(0xF20B1030.toInt(), 0xE6050814.toInt()))
        }
        panel.addView(TextView(this).apply { text = "📺 قائمة القنوات"; setTextColor(gold); textSize = 20f; setTypeface(typeface, android.graphics.Typeface.BOLD); setPadding((6 * d).toInt(), 0, 0, (10 * d).toInt()) })
        chList = android.widget.ListView(this).apply {
            divider = null; dividerHeight = (6 * d).toInt(); isFocusable = true; itemsCanFocus = false; choiceMode = android.widget.ListView.CHOICE_MODE_SINGLE
            selector = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0x44D9B44A); setStroke((2 * d).toInt(), gold) }
            adapter = object : android.widget.BaseAdapter() {
                override fun getCount() = list.size
                override fun getItem(p: Int) = list[p]
                override fun getItemId(p: Int) = p.toLong()
                override fun getView(p: Int, cv: View?, parent: android.view.ViewGroup?): View {
                    val t = (cv as? TextView) ?: TextView(this@PlayerActivity).apply {
                        textSize = 17f; setTextColor(Color.WHITE); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                        setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
                        background = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0x14FFFFFF) }
                    }
                    t.text = String.format(java.util.Locale.US, "%02d   %s%s", p + 1, list[p].name, if (list[p].q.isNotEmpty()) "   ·  " + list[p].q else "")
                    t.setTextColor(if (p == idx) gold else Color.WHITE)
                    return t
                }
            }
            setOnItemClickListener { _, _, p, _ -> idx = p; hideList(); playCurrent() }
        }
        recRow = TextView(this).apply {
            textSize = 17f; setTextColor(Color.WHITE); isFocusable = true; gravity = Gravity.CENTER
            setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
            val normal = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0x33D32F2F); setStroke((2 * d).toInt(), 0xFFD32F2F.toInt()) }
            val focus = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0xAAD32F2F.toInt()); setStroke((3 * d).toInt(), Color.WHITE) }
            background = normal; setOnFocusChangeListener { _, f -> background = if (f) focus else normal }
            setOnClickListener { recToggle(); recRowText() }
            setOnLongClickListener { recStop(); recRowText(); true }
            nextFocusDownId = View.generateViewId().also { chList.id = it }
        }
        panel.addView(recRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (10 * d).toInt() })
        val trRow = TextView(this).apply {
            textSize = 17f; setTextColor(Color.WHITE); isFocusable = true; gravity = Gravity.CENTER
            setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
            val normal = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0x332F9BFF); setStroke((2 * d).toInt(), 0xFF2F9BFF.toInt()) }
            val focus = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0xAA2F9BFF.toInt()); setStroke((3 * d).toInt(), Color.WHITE) }
            background = normal; setOnFocusChangeListener { _, f -> background = if (f) focus else normal }
            text = "💬 ترجمة فورية للعربية (تشغيل/إيقاف)"
            setOnClickListener { toggleTrans() }
        }
        panel.addView(trRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (10 * d).toInt() })
        panel.addView(chList, LinearLayout.LayoutParams(-1, 0, 1f))
        return panel
    }

    private fun showList() {
        h.removeCallbacks(hide); osd.visibility = View.GONE
        chPanel.visibility = View.VISIBLE; recRowText()
        (chList.adapter as android.widget.BaseAdapter).notifyDataSetChanged()
        chList.requestFocus(); chList.setSelection(idx); chList.setItemChecked(idx, true)
    }

    // Timeshift: double press left/right = seek; repeated double presses grow 3→5→10→20→40 s
    private val steps = intArrayOf(3, 5, 10, 20, 40)
    private var lastDir = 0; private var lastTap = 0L; private var stepIdx = 0; private var lastSeek = 0L
    private val single = Runnable { nextAudio() }
    private var taps = 0
    private fun arrow(dir: Int) {
        val now = System.currentTimeMillis()
        if (dir == lastDir && now - lastTap < 450) taps++ else taps = 1
        lastDir = dir; lastTap = now; h.removeCallbacks(single)
        when {
            taps == 2 -> {
                stepIdx = if (now - lastSeek < 2500) minOf(stepIdx + 1, steps.size - 1) else 0
                lastSeek = now; seekBy(dir * steps[stepIdx])
            }
            taps == 1 -> h.postDelayed(single, 450)
        }
    }

    private fun openGroups() {
        MainActivity.openGroups = true
        finish()
    }

    private fun seekBy(sec: Int) {
        val p = player ?: return
        val dur = p.duration
        var target = p.currentPosition + sec * 1000L
        if (target < 0) target = 0
        val atLive = p.isCurrentMediaItemLive && dur != androidx.media3.common.C.TIME_UNSET && target >= dur - 3000
        if (atLive) p.seekToDefaultPosition() else p.seekTo(target)
        val behind = if (p.isCurrentMediaItemLive && dur != androidx.media3.common.C.TIME_UNSET) ((dur - target) / 1000).coerceAtLeast(0) else 0
        Toast.makeText(this, (if (sec < 0) "⏪ " else "⏩ ") + "${kotlin.math.abs(sec)} ث" + if (atLive) "  •  🔴 مباشر" else if (behind > 0) "  •  متأخر $behind ث" else "", Toast.LENGTH_SHORT).show()
    }

    private fun nextAudio() {
        val p = player ?: return
        val groups = p.currentTracks.groups.filter { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }
        if (groups.size < 2) { Toast.makeText(this, "مسار صوت واحد فقط", Toast.LENGTH_SHORT).show(); return }
        val cur = groups.indexOfFirst { it.isSelected }
        val g = groups[(cur + 1) % groups.size]
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setOverrideForType(androidx.media3.common.TrackSelectionOverride(g.mediaTrackGroup, 0)).build()
        val f = g.getTrackFormat(0)
        Toast.makeText(this, "🔊 مسار الصوت ${(cur + 1) % groups.size + 1}/${groups.size} ${f.language ?: ""} ${f.sampleMimeType?.substringAfter("/") ?: ""}", Toast.LENGTH_SHORT).show()
    }

    private fun hideList() { chPanel.visibility = View.GONE }

    private fun initials(n: String): String = n.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase().ifEmpty { "TV" }

    private fun showOsd(c: Ch) {
        h.removeCallbacks(hide)
        val n = list.size
        osdNum.text = String.format(java.util.Locale.US, "%02d", idx + 1)
        osdName.text = String.format(java.util.Locale.US, "%02d | %s", idx + 1, c.name)
        osdTags.removeAllViews()
        if (c.q.isNotEmpty()) osdTags.addView(tag(c.q, 0x33000000, 0xFFD9B44A.toInt(), 0xFFD9B44A.toInt()))
        osdTags.addView(tag("● بث مباشر", 0xFFD32F2F.toInt(), 0, Color.WHITE))
        if (c.g.isNotEmpty()) osdTags.addView(tag(c.g, 0x33000000, 0x66FFFFFF, Color.WHITE))
        val now = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())
        osdNow.text = "الآن: بث مباشر • الساعة $now"
        val prev = list[(idx - 1 + n) % n]; val next = list[(idx + 1) % n]
        osdNav.text = if (n > 1) String.format(java.util.Locale.US, "◀ %02d | %s   •   %s | %02d ▶", (idx - 1 + n) % n + 1, prev.name, next.name, (idx + 1) % n + 1) else ""
        osdIni.text = initials(c.name)
        osdLogo.setImageDrawable(null)
        if (c.logo.startsWith("http")) Thread {
            try {
                val f = java.io.File(cacheDir, "logo_" + c.logo.hashCode().toString(16))
                if (!f.exists()) URL(c.logo).openStream().use { inp -> f.outputStream().use { inp.copyTo(it) } }
                val bmp = BitmapFactory.decodeFile(f.path)
                runOnUiThread { if (list[idx] == c && bmp != null) { osdLogo.setImageBitmap(bmp); osdIni.text = "" } }
            } catch (_: Exception) {}
        }.start()
        osd.alpha = 1f; osd.visibility = View.VISIBLE
        h.postDelayed(hide, 1500)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (diagView?.visibility == View.VISIBLE && event.keyCode == KeyEvent.KEYCODE_BACK) { if (event.action == KeyEvent.ACTION_UP) diagView?.visibility = View.GONE; return true }
        if (chPanel.visibility == View.VISIBLE) {
            if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT && false) { if (event.action == KeyEvent.ACTION_UP) hideList(); return true }
            return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN) when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> { change(-1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> { change(1); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { showList(); return true }
            KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK -> { nextAudio(); return true }
            KeyEvent.KEYCODE_CAPTIONS, KeyEvent.KEYCODE_PROG_GREEN, KeyEvent.KEYCODE_PROG_YELLOW -> { toggleTrans(); return true }
            KeyEvent.KEYCODE_MEDIA_RECORD, KeyEvent.KEYCODE_PROG_RED, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_SEARCH, KeyEvent.KEYCODE_VOICE_ASSIST, KeyEvent.KEYCODE_ASSIST -> { recToggle(); return true }
            KeyEvent.KEYCODE_MEDIA_STOP, KeyEvent.KEYCODE_PROG_BLUE -> { recStop(); return true }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                if (event.repeatCount == 0) arrow(1)
                else if (event.repeatCount == 3 && event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) { h.removeCallbacks(single); taps = 0; openGroups() }
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (event.repeatCount == 0) { leftDown = event.downTime; leftFired = false; arrow(-1) }
                else if (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT && !leftFired) {
                    h.removeCallbacks(single); taps = 0
                    val held = event.eventTime - leftDown
                    if (held >= 8000) { leftFired = true; if (Recorder.active) recStop() else { recToggle() } }
                    else if (!recOn()) { }
                    else if (held >= 1000 && recOn()) recBtn.text = (if (Recorder.active) "⏹ إنهاء التسجيل بعد " else "⏺ يبدأ التسجيل بعد ") + "${(8000 - held + 999) / 1000} ث"
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun bgEnabled() = getSharedPreferences("sat", MODE_PRIVATE).getString("bg", "false") == "true"
    override fun onStop() { super.onStop(); if (!bgEnabled() || isFinishing) player?.pause() }
    override fun onStart() { super.onStart(); player?.play() }
    override fun onDestroy() { translator?.close(); h.removeCallbacksAndMessages(null); h.removeCallbacks(hide); h.removeCallbacks(single); player?.release(); player = null; super.onDestroy() }
}
