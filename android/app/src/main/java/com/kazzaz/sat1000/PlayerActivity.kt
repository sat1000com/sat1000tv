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

class PlayerActivity : AppCompatActivity(), FbHub.Screen {
    companion object { fun vol(c: android.content.Context, up: Boolean) { try { (c.getSystemService(AUDIO_SERVICE) as android.media.AudioManager)
        .adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, if (up) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI) } catch (_: Exception) {} } }
    // ---------- phone remote for videos sent to this screen (FbHub) ----------
    override fun fbCmd(c: String) = runOnUiThread { val p = player ?: return@runOnUiThread
        when (c) { "toggle" -> if (p.isPlaying) p.pause() else { if (p.playbackState == Player.STATE_IDLE) p.prepare(); p.play() }
            "back" -> seekBy(-10); "fwd" -> seekBy(10); "volup", "voldown" -> vol(this, c == "volup"); "stop" -> finish() } }
    @Volatile private var fbSt = Triple(false, 0L, 0L)
    override fun fbState(): org.json.JSONObject = org.json.JSONObject().put("t", list.getOrNull(idx)?.name ?: "").put("play", fbSt.first).put("pos", fbSt.second).put("dur", fbSt.third)
    override fun fbClose() = finish()
    private var fbTry = ""
    /** Facebook gave no direct file: open its own official player instead */
    private fun fbWeb(c: Ch, page: String) { startActivity(android.content.Intent(this, FbWebActivity::class.java).putExtra("url", page).putExtra("title", c.name)); finish() }
    private var player: ExoPlayer? = null
    private var lock: LockControls? = null
    private var dmT = 0
    // ---------- volume boost (weak headphones): 0 / +5 / +10 / +15 / +20 dB ----------
    private var boost: android.media.audiofx.LoudnessEnhancer? = null
    private var boostSid = 0
    private val boostSteps = intArrayOf(0, 500, 1000, 1500, 2000)
    private fun boostLevel() = getSharedPreferences("sat", MODE_PRIVATE).getInt("boostLvl", 0).coerceIn(0, boostSteps.size - 1)
    private fun boostText() = if (boostLevel() == 0) "🔊 تعلية الصوت: مطفأة" else "🔊 تعلية الصوت: +${boostSteps[boostLevel()] / 100} dB"
    // ---------- frequency (Hz) control: normal / soften high Hz (sharp, hiss) / soften low Hz (boom) ----------
    private var eq: android.media.audiofx.Equalizer? = null
    private val eqNames = arrayOf("عادي", "تخفيض الترددات العالية (الحدّة)", "تخفيض قوي للترددات العالية", "تخفيض الترددات المنخفضة (الطنين)")
    private fun eqLevel() = getSharedPreferences("sat", MODE_PRIVATE).getInt("eqLvl", 0).coerceIn(0, eqNames.size - 1)
    private fun eqText() = "🎚 الترددات (هرتز): " + eqNames[eqLevel()]
    private fun applyEq(sid: Int) {
        if (BuildConfig.FLAVOR != "lite") return
        try {
            if (eq == null) eq = android.media.audiofx.Equalizer(0, sid)
            val e = eq ?: return; val lvl = eqLevel(); val min = e.bandLevelRange[0].toInt()
            for (b in 0 until e.numberOfBands) {
                val hz = e.getCenterFreq(b.toShort()) / 1000   // milliHz -> Hz
                val cut = when (lvl) {
                    1 -> if (hz >= 6000) -900 else if (hz >= 3000) -500 else 0
                    2 -> if (hz >= 6000) -1500 else if (hz >= 2500) -900 else if (hz >= 1500) -400 else 0
                    3 -> if (hz <= 120) -1000 else if (hz <= 300) -500 else 0
                    else -> 0 }
                e.setBandLevel(b.toShort(), maxOf(cut, min).toShort())
            }
            e.enabled = lvl > 0
        } catch (_: Exception) {}
    }
    private fun applyBoost(sid: Int = boostSid) {
        if (sid == 0) return
        if (sid != boostSid) { try { eq?.release() } catch (_: Exception) {}; eq = null }
        applyEq(sid)
        try {
            if (boost == null || boostSid != sid) { boost?.release(); boost = android.media.audiofx.LoudnessEnhancer(sid); boostSid = sid }
            boost?.setTargetGain(boostSteps[boostLevel()]); boost?.enabled = boostLevel() > 0
        } catch (_: Exception) {}
    }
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
    private var capView: TextView? = null
    private val capHide = Runnable { capView?.visibility = View.GONE }
    private fun showCap(t: String) {
        val d = resources.displayMetrics.density
        if (capView == null) {
            capView = TextView(this).apply { setTextColor(Color.WHITE); textSize = 20f; gravity = Gravity.CENTER; setShadowLayer(4f, 0f, 0f, Color.BLACK)
                setPadding((14 * d).toInt(), (6 * d).toInt(), (14 * d).toInt(), (6 * d).toInt()); background = GradientDrawable().apply { cornerRadius = 10 * d; setColor(0xAA000000.toInt()) } }
            (window.decorView.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) as FrameLayout)
                .addView(capView, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { setMargins((40 * d).toInt(), 0, (40 * d).toInt(), (56 * d).toInt()) })
        }
        capView!!.text = t; capView!!.visibility = View.VISIBLE; h.removeCallbacks(capHide); h.postDelayed(capHide, 7000)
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
    private val recTick = object : Runnable { override fun run() { player?.let { fbSt = Triple(it.isPlaying, it.currentPosition, it.duration.coerceAtLeast(0L)) }; updateRec(); updSkip(); updMarquee(); DataMeter.sample(this@PlayerActivity); if (++dmT % 3 == 0) lock?.update(); h.postDelayed(this, 1000) } }
    private fun updateRec() {
        if (!::recBtn.isInitialized) return
        // main screen: no record button; only a small REC badge while recording
        recBtn.visibility = View.GONE
        recBtn.text = when {
            !Recorder.active -> "⏺ تسجيل"
            Recorder.paused -> "⏸ متوقف • ${Recorder.bytes / 1048576} MB"
            else -> "🔴 REC ${(System.currentTimeMillis() - Recorder.startedAt) / 60000}:${String.format(java.util.Locale.US, "%02d", (System.currentTimeMillis() - Recorder.startedAt) / 1000 % 60)} • ${Recorder.bytes / 1048576} MB"
        }
    }
    private fun recOn() = getSharedPreferences("sat", MODE_PRIVATE).getString("recOn", "false") == "true"
    private fun askRecCode(then: () -> Unit) = Lic.loginDialog(this, "👑 التسجيل ميزة مدفوعة") { then() }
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
        Epg.load(this)
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val root = FrameLayout(this)
        val view = PlayerView(this).apply { tag = "pv" }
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
        skipBtn = TextView(this).apply {
            textSize = 17f; setTextColor(Color.BLACK); setTypeface(typeface, android.graphics.Typeface.BOLD); visibility = View.GONE; isFocusable = true
            setPadding((22 * d).toInt(), (12 * d).toInt(), (22 * d).toInt(), (12 * d).toInt())
            background = GradientDrawable().apply { cornerRadius = 10 * d; setColor(0xF2FFFFFF.toInt()) }
            setOnClickListener { doSkip() }
        }
        // shaded logo at the bottom (films / series)
        wmark = android.widget.ImageView(this).apply { setImageResource(R.mipmap.ic_launcher); alpha = 0.35f; visibility = View.GONE }
        root.addView(wmark, FrameLayout.LayoutParams((54 * d).toInt(), (54 * d).toInt(), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, (22 * d).toInt(), (22 * d).toInt()) })
        adminBar = LinearLayout(this).apply { visibility = View.GONE
            fun b(t: String, f: () -> Unit) = TextView(this@PlayerActivity).apply { text = t; textSize = 14f; setTextColor(Color.WHITE); isFocusable = true
                setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
                background = GradientDrawable().apply { cornerRadius = 10 * d; setColor(0xCC1A1150.toInt()); setStroke((2 * d).toInt(), 0xFFD9B44A.toInt()) }
                setOnClickListener { f() } }
            addView(b("🎬 بداية الشارة") { adminMark() }); addView(View(this@PlayerActivity), LinearLayout.LayoutParams((8 * d).toInt(), 1)); addView(b("🗑 إلغاء التوقيت") { adminClear() }) }
        root.addView(adminBar, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply { setMargins((18 * d).toInt(), (18 * d).toInt(), 0, 0) })
        marq = TextView(this).apply { textSize = 26f; setTextColor(0xFFFFE7A3.toInt()); typeface = Ui.HEAVY; maxLines = 1; isSingleLine = true; visibility = View.GONE
            setShadowLayer(10f, 0f, 3f, 0xFF000000.toInt()); setPadding((26 * d).toInt(), (10 * d).toInt(), (26 * d).toInt(), (10 * d).toInt())
            background = GradientDrawable().apply { cornerRadius = 30 * d; setColor(0xB3120C3A.toInt()); setStroke((2 * d).toInt(), 0xFFD9B44A.toInt()) } }
        root.addView(marq, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.LEFT).apply { bottomMargin = (70 * d).toInt() })
        root.addView(skipBtn, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { setMargins((28 * d).toInt(), 0, (28 * d).toInt(), (120 * d).toInt()) })
        recTick.run()
        setContentView(root)
        view.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY

        intent.getStringExtra("list")?.let {
            val a = JSONArray(it)
            for (i in 0 until a.length()) { val o = a.getJSONObject(i); list.add(Ch(o.getString("u"), o.optString("n"), o.optString("l"), o.optString("q"), o.optString("g")))
                if (o.optString("s") == "radio") tarab[o.getString("u")] = o.optString("t").ifEmpty { o.optString("n") } }
            idx = intent.getIntExtra("idx", 0)
        }
        intent.getStringExtra("file")?.let { list.add(Ch(android.net.Uri.fromFile(java.io.File(it)).toString(), java.io.File(it).nameWithoutExtension, "")) }
        if (list.isEmpty()) { val u = intent.getStringExtra("url") ?: return finish(); list.add(Ch(u, intent.getStringExtra("title") ?: "", "")) }

        val liveTr = LiveCaptions.enabled(this) && LiveCaptions.modelReady(this)
        val rf = object : androidx.media3.exoplayer.DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: android.content.Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): androidx.media3.exoplayer.audio.AudioSink? =
                if (!liveTr) super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)
                else androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(androidx.media3.exoplayer.audio.TeeAudioProcessor(LiveCaptions.sink))).build()
        }
            .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)
        val ts = androidx.media3.exoplayer.trackselection.DefaultTrackSelector(this).apply {
            val q = getSharedPreferences("sat", MODE_PRIVATE).getString("quality", "\"auto\"")?.trim('"') ?: "auto"
            parameters = buildUponParameters().apply {
                when (q) { "low" -> setMaxVideoSize(256, 144).setMaxVideoBitrate(300_000).setForceLowestBitrate(true); "mid" -> setMaxVideoSize(1280, 720).setMaxVideoBitrate(3_000_000); "high" -> setForceHighestSupportedBitrate(true) }
            }.setPreferredAudioLanguages("ar", "en").setTunnelingEnabled(false)
                .setExceedAudioConstraintsIfNecessary(true).setAllowAudioMixedMimeTypeAdaptiveness(true).build()
        }
        val ex = androidx.media3.extractor.DefaultExtractorsFactory().setTsExtractorFlags(
            androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS)
        val audioAttrs = androidx.media3.common.AudioAttributes.Builder().setUsage(androidx.media3.common.C.USAGE_MEDIA).setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE).build()
        // big cache: up to 2 minutes of video kept ahead, so short network drops do not cut the picture
        val lc = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(30_000, 120_000, 2_500, 5_000)
            .setTargetBufferBytes(96 * 1024 * 1024).setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(30_000, true).build()
        player = ExoPlayer.Builder(this, rf).setTrackSelector(ts).setLoadControl(lc)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(httpDs(), ex))
            .setAudioAttributes(audioAttrs, true).setHandleAudioBecomingNoisy(true).setWakeMode(androidx.media3.common.C.WAKE_MODE_NETWORK).build().also { p ->
            view.player = p
            p.addListener(object : Player.Listener {
                override fun onPositionDiscontinuity(o: Player.PositionInfo, n: Player.PositionInfo, reason: Int) {
                    if (reason == Player.DISCONTINUITY_REASON_SEEK) learnSkip(o.positionMs, n.positionMs) }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY) tryResume()
                    // a video / song finished: go on to the next one by itself, like a live channel
                    val cq = list.getOrNull(idx)
                    if (state == Player.STATE_ENDED && cq != null && YouTube.isList(cq.url) && ytqUrl == cq.url && ytq.isNotEmpty()) {
                        ytqPos = (ytqPos + 1) % ytq.size; posPrefs().edit().putInt("q_" + cq.url, ytqPos).apply()
                        val my = idx; val vid = ytq[ytqPos]
                        Thread { val r = runCatching { YouTube.resolve(vid) }; runOnUiThread { if (idx == my) r.onSuccess { u -> player?.apply { setMediaItem(MediaItem.fromUri(u)); prepare(); playWhenReady = true } } .onFailure { player?.let { _ -> ytqPos = (ytqPos + 1) % ytq.size } } } }.start()
                        return
                    }
                    if (state == Player.STATE_ENDED && list.size > 1) { list.getOrNull(idx)?.let { posPrefs().edit().remove(it.url).apply() }; change(1) }
                }
            })
            p.addListener(object : Player.Listener {
                var retried = false
                override fun onAudioSessionIdChanged(audioSessionId: Int) { applyBoost(audioSessionId) }
                override fun onIsPlayingChanged(isPlaying: Boolean) { lock?.update(isPlaying = isPlaying || p.playWhenReady) }
                override fun onPlayerError(error: PlaybackException) {
                    if (radio) { radio = false; playCurrent(); lowData(true, true); return }
                    val fbC = list.getOrNull(idx)   // Facebook file links expire: fetch a new one once, then use the official player
                    if (fbC != null && Facebook.isFb(fbC.url)) { if (fbTry != fbC.url) { fbTry = fbC.url; savePos(); Facebook.forget(fbC.url); playCurrent() } else fbWeb(fbC, fbC.url); return }
                    if (!retried) { retried = true; p.prepare(); p.play(); return }
                    // http <-> https automatically, once per channel
                    val cu = list.getOrNull(idx)?.url ?: ""
                    if (YouTube.isYt(cu) && !schemeSwapped) { schemeSwapped = true; YouTube.forget(cu); playCurrent(); schemeSwapped = true; return }
                    if (!schemeSwapped && (cu.startsWith("http://") || cu.startsWith("https://"))) {
                        schemeSwapped = true; val alt = Repo.swapScheme(cu)
                        p.setMediaItem(MediaItem.fromUri(alt)); p.prepare(); p.play(); return }
                    // keep the connection: in the background / floating window, reconnect every 5 s instead of stopping
                    if (phone && (!hasWindowFocus() || inPip())) { h.postDelayed({ player?.let { it.prepare(); it.play() } }, 5000); return }
                    // any glitch: reconnect quietly (up to 10 tries, every 3 s) before telling the user
                    if (errTries < 10) { errTries++; h.postDelayed({ player?.let { it.prepare(); it.play() } }, 3000); return }
                    if (diagOn()) diagReport(error) else Toast.makeText(this@PlayerActivity, "تعذّر تشغيل البث", Toast.LENGTH_LONG).show()
                }
                override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                    retried = false; schemeSwapped = false; errTries = 0
                    val hasAudio = tracks.groups.any { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }
                    val audioOk = tracks.groups.any { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO && it.isSelected }
                    if (hasAudio && !audioOk) Toast.makeText(this@PlayerActivity, "صيغة الصوت غير مدعومة، اضغط زر الصوت لتغيير المسار", Toast.LENGTH_SHORT).show()
                }
            })
        }
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onLongPress(e: MotionEvent) { if (isVod()) adminEntry() }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                val w = resources.displayMetrics.widthPixels
                when { e.x < w * 0.3f -> { stepIdx = if (System.currentTimeMillis() - lastSeek < 2500) minOf(stepIdx + 1, 4) else 0; lastSeek = System.currentTimeMillis(); seekBy(-steps[stepIdx]) }
                       e.x > w * 0.7f -> { stepIdx = if (System.currentTimeMillis() - lastSeek < 2500) minOf(stepIdx + 1, 4) else 0; lastSeek = System.currentTimeMillis(); seekBy(steps[stepIdx]) }
                       else -> showList() }
                return true
            }
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (isVod()) return false   // no accidental episode change while watching
                if (abs(vy) > abs(vx) && abs(vy) > 800) { change(if (vy < 0) 1 else -1); return true }
                return false
            }
        })
        view.setOnTouchListener { _, ev -> gd.onTouchEvent(ev); false }
        if (liveTr) { LiveCaptions.start(this) { t -> runOnUiThread { showCap(t) } }; Toast.makeText(this, "💬 الترجمة الفورية (" + (LiveCaptions.LANGS[LiveCaptions.lang(this)] ?: "") + " → العربية) تعمل", Toast.LENGTH_SHORT).show() }
        playCurrent()
    }

    /** IPTV / Xtream servers redirect between http and https and some only answer a player User-Agent. */
    private fun httpDs() = androidx.media3.datasource.DefaultDataSource.Factory(this,
        androidx.media3.datasource.DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
            .setUserAgent("VLC/3.0.20 LibVLC/3.0.20").setConnectTimeoutMs(15000).setReadTimeoutMs(30000))
    private var schemeSwapped = false
    private var errTries = 0
    private fun playCurrent() {
        resumeDone = false
        schemeSwapped = false; errTries = 0; DataMeter.chanStart()
        val c = list[idx]
        Presence.channel = c.name
        VInfo.hide()   // one info box only (the channel card below) — the extra strip is removed   // no info strip for tarab (the song title already scrolls)   // ℹ info (EPG) for 10 seconds on every channel change
        Thread { Presence.ping(getSharedPreferences("sat", MODE_PRIVATE).getString("devId", "") ?: "") }.start()
        val side = if (c.url.startsWith("file:")) java.io.File(android.net.Uri.parse(c.url).path!!).let { java.io.File(it.parentFile, it.nameWithoutExtension + ".audio.ts") } else null
        player?.apply {
            if (side != null && side.exists() && side.length() > 0) {
                val f = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(httpDs())
                setMediaSource(androidx.media3.exoplayer.source.MergingMediaSource(true, f.createMediaSource(MediaItem.fromUri(c.url)), f.createMediaSource(MediaItem.fromUri(android.net.Uri.fromFile(side)))))
            } else if (YouTube.isList(c.url)) {
                val my = idx
                Thread {
                    val r = runCatching { val ids = YouTube.listIds(c.url); if (ytqUrl != c.url) { ytq = if (YouTube.listShuffle(c.url)) ids.shuffled() else ids; ytqUrl = c.url; ytqPos = if (YouTube.listShuffle(c.url)) 0 else posPrefs().getInt("q_" + c.url, 0).coerceIn(0, ids.size - 1) }; YouTube.resolve(ytq[ytqPos]) }
                    runOnUiThread {
                        if (idx != my || isFinishing) return@runOnUiThread
                        r.onSuccess { u -> player?.apply { setMediaItem(MediaItem.fromUri(u)); prepare(); playWhenReady = true } }
                         .onFailure { Toast.makeText(this@PlayerActivity, "يوتيوب: " + (it.message ?: "تعذّر جلب القائمة"), Toast.LENGTH_LONG).show() }
                    }
                }.start()
                return@apply
            } else if (YouTube.isYt(c.url)) {
                val my = idx
                Thread {
                    val r = runCatching { YouTube.resolve(c.url) }
                    runOnUiThread {
                        if (idx != my || isFinishing) return@runOnUiThread
                        r.onSuccess { u -> ytSkip = 0; player?.apply { setMediaItem(MediaItem.fromUri(u)); prepare(); playWhenReady = true } }
                         .onFailure { Toast.makeText(this@PlayerActivity, "⏭ فيديو غير متاح — تم الانتقال للتالي", Toast.LENGTH_SHORT).show(); if (ytSkip++ < 5) change(1) }
                    }
                }.start()
                return@apply
            } else if (Facebook.isFb(c.url)) {
                val my = idx; stop()
                Thread {
                    val i = Facebook.info(c.url)
                    runOnUiThread {
                        if (idx != my || isFinishing || isDestroyed) return@runOnUiThread
                        if (i.direct.isEmpty()) fbWeb(c, i.page) else player?.apply { setMediaItem(MediaItem.fromUri(i.direct)); prepare(); playWhenReady = true }
                    }
                }.start()
                return@apply
            } else setMediaItem(MediaItem.fromUri(c.url))
            prepare(); playWhenReady = true
        }
        showOsd(c)
        if (phone && lock == null) lock = LockControls(this, { change(-1) }, { change(1) },
            { player?.let { if (it.isPlaying) it.pause() else { if (it.playbackState == Player.STATE_IDLE) it.prepare(); it.play() } } },
            { player?.let { if (it.playbackState == Player.STATE_IDLE || it.playerError != null || !it.isPlaying) { it.prepare(); it.play() } } })
        lock?.update(c.name, true)
        player?.audioSessionId?.let { applyBoost(it) }
    }

    private var ytSkip = 0
    private fun change(step: Int) {
        savePos()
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
            setOnTouchListener { _, _ -> bumpPanel(); false }
        }
        recRow = TextView(this).apply {
            textSize = 17f; setTextColor(Color.WHITE); isFocusable = true; gravity = Gravity.CENTER
            setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
            val normal = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0x33D32F2F); setStroke((2 * d).toInt(), 0xFFD32F2F.toInt()) }
            val focus = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0xAAD32F2F.toInt()); setStroke((3 * d).toInt(), Color.WHITE) }
            background = normal; setOnFocusChangeListener { _, f -> background = if (f) focus else normal }
            // phone: hold 3 s -> confirm dialog with a recording number; tap while recording = pause/resume
            var downAt = 0L
            val hold = object : Runnable { override fun run() {
                val left = 3000 - (System.currentTimeMillis() - downAt)
                if (left <= 0) { downAt = 0L; recRowText(); if (Recorder.active) confirmRec(true) else confirmRec(false) }
                else { text = (if (Recorder.active) "⏹ إنهاء بعد " else "⏺ يبدأ بعد ") + "${(left + 999) / 1000} ث"; postDelayed(this, 200) } } }
            setOnTouchListener { v, e ->
                bumpPanel()
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { downAt = System.currentTimeMillis(); post(hold) }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { removeCallbacks(hold)
                        if (downAt != 0L && e.action == MotionEvent.ACTION_UP) {
                            if (Recorder.active) recToggle() else Toast.makeText(this@PlayerActivity, "اضغط مطوّلاً 3 ثوانٍ للتسجيل", Toast.LENGTH_SHORT).show()
                            v.performClick() }
                        downAt = 0L; recRowText() } }
                true }
            setOnClickListener { if (!phone) { recToggle(); recRowText() } }
            setOnLongClickListener { if (!phone) { recStop(); recRowText() }; true }
            nextFocusDownId = View.generateViewId().also { chList.id = it }
        }
        val boostRow = TextView(this).apply {
            textSize = 17f; setTextColor(Color.WHITE); isFocusable = true; gravity = Gravity.CENTER; text = boostText()
            setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
            val normal = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0x332F9BFF); setStroke((2 * d).toInt(), 0xFF2F9BFF.toInt()) }
            val focus = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0xAA2F9BFF.toInt()); setStroke((3 * d).toInt(), Color.WHITE) }
            background = normal; setOnFocusChangeListener { _, f -> background = if (f) focus else normal }
            setOnClickListener { bumpPanel()
                getSharedPreferences("sat", MODE_PRIVATE).edit().putInt("boostLvl", (boostLevel() + 1) % boostSteps.size).apply()
                applyBoost(player?.audioSessionId ?: 0); text = boostText() }
        }
        panel.addView(boostRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (8 * d).toInt() })
        val eqRow = TextView(this).apply {
            textSize = 15f; setTextColor(Color.WHITE); isFocusable = true; gravity = Gravity.CENTER; text = eqText()
            setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
            val normal = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0x3322C55E); setStroke((2 * d).toInt(), 0xFF22C55E.toInt()) }
            val focus = GradientDrawable().apply { cornerRadius = 12 * d; setColor(0xAA22C55E.toInt()); setStroke((3 * d).toInt(), Color.WHITE) }
            background = normal; setOnFocusChangeListener { _, f -> background = if (f) focus else normal }
            setOnClickListener { bumpPanel()
                getSharedPreferences("sat", MODE_PRIVATE).edit().putInt("eqLvl", (eqLevel() + 1) % eqNames.size).apply()
                applyEq(player?.audioSessionId ?: 0); text = eqText() }
        }
        if (BuildConfig.FLAVOR == "lite") panel.addView(eqRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (8 * d).toInt() })  // Hz control: Lite only
        panel.addView(recRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (10 * d).toInt() })
        panel.addView(chList, LinearLayout.LayoutParams(-1, 0, 1f))
        return panel
    }

    /** Recording confirmation with a number for this recording: نعم / لا */
    private fun confirmRec(stop: Boolean) {
        if (!recOn()) { askRecCode { confirmRec(stop) }; return }
        val num = (1000..9999).random()
        val msg = if (stop) "هل تريد إنهاء التسجيل وحفظه؟" else "رقم التسجيل: $num\nالقناة: ${list.getOrNull(idx)?.name ?: ""}\n\nهل أنت موافق على التسجيل؟"
        android.app.AlertDialog.Builder(this).setTitle(if (stop) "⏹ إنهاء التسجيل" else "⏺ تسجيل").setMessage(msg)
            .setPositiveButton("نعم") { _, _ -> if (stop) recStop() else { recToggle(); Toast.makeText(this, "⏺ التسجيل رقم $num", Toast.LENGTH_SHORT).show() }; recRowText() }
            .setNegativeButton("لا", null).show()
    }
    /** Channel menu hides itself after 10 s without touching it. */
    private val autoHide = Runnable { if (::chPanel.isInitialized) hideList() }
    private fun bumpPanel() { h.removeCallbacks(autoHide); if (::chPanel.isInitialized && chPanel.visibility == View.VISIBLE) h.postDelayed(autoHide, 10000) }
    private fun showList() {
        h.removeCallbacks(hide); osd.visibility = View.GONE
        chPanel.visibility = View.VISIBLE; recRowText(); bumpPanel()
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
        seekToast?.cancel(); seekToast = Toast.makeText(this, (if (sec < 0) "⏪ " else "⏩ ") + "${kotlin.math.abs(sec)} ث" + if (atLive) "  •  🔴 مباشر" else if (behind > 0) "  •  متأخر $behind ث" else "", Toast.LENGTH_SHORT).also { it.show() }
    }
    private var seekToast: Toast? = null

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
        val vod = c.url.contains("/movie/") || c.url.contains("/series/") || Facebook.isFb(c.url)   // film / episode, not a live channel
        osdTags.addView(if (vod) tag(if (Facebook.isFb(c.url)) "فيسبوك" else if (c.url.contains("/series/")) "🎞 حلقة" else "🎬 فيلم", 0x553B82F6, 0, Color.WHITE) else tag("● بث مباشر", 0xFFD32F2F.toInt(), 0, Color.WHITE))
        if (c.g.isNotEmpty()) osdTags.addView(tag(c.g, 0x33000000, 0x66FFFFFF, Color.WHITE))
        osdTags.addView(tag("📶 " + DataMeter.fmt(DataMeter.lastHour(this)) + " /ساعة", 0x33000000, 0xFFD9B44A.toInt(), 0xFFF0CF74.toInt()))   // data used in the last hour
        val now = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date())
        val mi = Epg.item(c.url)
        val film = mi?.let { m -> listOfNotNull(m.optString("year").takeIf { it.isNotBlank() }?.let { "📅 $it" }, m.optString("plot").takeIf { it.isNotBlank() }?.let { if (it.length > 140) it.take(140) + "…" else it }).joinToString(" • ") }?.takeIf { it.isNotEmpty() }
        osdNow.text = film ?: (if (vod) "▶ يمكنك التقديم والتأخير • الساعة $now" else Epg.nowNext(c.url, c.name) ?: "الآن: بث مباشر • الساعة $now")
        val prev = list[(idx - 1 + n) % n]; val next = list[(idx + 1) % n]
        osdNav.text = if (n > 1) String.format(java.util.Locale.US, "◀ %02d | %s   •   %s | %02d ▶", (idx - 1 + n) % n + 1, prev.name, next.name, (idx + 1) % n + 1) else ""
        osdIni.text = initials(c.name)
        osdLogo.setImageDrawable(null)
        val lg = c.logo.ifEmpty { mi?.optString("poster") ?: "" }.ifEmpty { YouTube.thumb(c.url) }
        if (lg.startsWith("http")) Thread {
            try {
                val f = java.io.File(cacheDir, "logo_" + lg.hashCode().toString(16))
                if (!f.exists()) URL(lg).openStream().use { inp -> f.outputStream().use { inp.copyTo(it) } }
                val bmp = BitmapFactory.decodeFile(f.path)
                runOnUiThread { if (list[idx] == c && bmp != null) { osdLogo.setImageBitmap(bmp); osdIni.text = "" } }
            } catch (_: Exception) {}
        }.start()
        // a little smaller, same features, shown for 6 seconds
        osd.post { osd.pivotX = osd.width / 2f; osd.pivotY = osd.height.toFloat() }; osd.scaleX = 0.82f; osd.scaleY = 0.82f
        osd.alpha = 1f; osd.visibility = View.VISIBLE
        h.postDelayed(hide, 6000)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (diagView?.visibility == View.VISIBLE && event.keyCode == KeyEvent.KEYCODE_BACK) { if (event.action == KeyEvent.ACTION_UP) diagView?.visibility = View.GONE; return true }
        if (chPanel.visibility == View.VISIBLE) {
            if (event.keyCode == KeyEvent.KEYCODE_BACK || event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT && false) { if (event.action == KeyEvent.ACTION_UP) hideList(); return true }
            return super.dispatchKeyEvent(event)
        }
        if (isVod() && (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER) && event.action == KeyEvent.ACTION_DOWN && event.repeatCount > 0) {
            okHeld = true; if (event.repeatCount == 6) adminEntry(); return true }   // hold OK ≈ 1.5 s → intro controls
        // intro mode (remote): OK = mark start then end • arrows still seek to find it • BACK = leave intro mode
        if (adminShown && isVod()) {
            if ((event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER)) { if (event.action == KeyEvent.ACTION_UP && !okHeld) adminMark(); if (event.action == KeyEvent.ACTION_UP) okHeld = false; return true }
            if (event.keyCode == KeyEvent.KEYCODE_BACK) { if (event.action == KeyEvent.ACTION_UP) { adminShown = false; markFrom = -1; updSkip(); Toast.makeText(this, "خرجت من وضع الشارة", Toast.LENGTH_SHORT).show() }; return true }
        }
        // viewer: press OK twice quickly = skip the intro (to its saved end, or +90 s)
        if (isVod() && !adminShown && (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER) && event.action == KeyEvent.ACTION_UP) {
            if (okHeld) { okHeld = false; return true }
            val now = System.currentTimeMillis()
            if (now - lastOk < 600) { lastOk = 0; h.removeCallbacks(okSingle); quickSkip(); return true }
            lastOk = now; h.removeCallbacks(okSingle); h.postDelayed(okSingle, 600); return true }
        if (isVod() && !adminShown && (event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER) && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) return true
        if (isVod()) when (event.keyCode) {   // films / episodes: arrows only seek — never leave the episode
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    val dir = if (event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT || event.keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD) 1 else -1
                    val r = event.repeatCount; val step = when { r == 0 -> 10; r < 10 -> 10; r < 25 -> 30; else -> 60 }   // hold = faster
                    if (r == 0 || r % 2 == 0) seekBy(dir * step) }
                return true }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (event.action == KeyEvent.ACTION_DOWN) player?.let { it.playWhenReady = !it.playWhenReady }; return true }
        }
        if (event.action == KeyEvent.ACTION_DOWN) when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_PAGE_UP -> { change(-1); return true }
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_PAGE_DOWN -> { change(1); return true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { showList(); return true }
            KeyEvent.KEYCODE_MEDIA_AUDIO_TRACK -> { nextAudio(); return true }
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
                    if (held >= 3000) { leftFired = true; confirmRec(Recorder.active) }
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /** Phone: keep playing with the screen off by default; TV keeps the old setting (off). */
    private val phone by lazy { resources.configuration.smallestScreenWidthDp < 600 }
    private fun bgEnabled() = getSharedPreferences("sat", MODE_PRIVATE).getString("bg", if (phone) "true" else "false") == "true"
    private fun pipOk() = phone && android.os.Build.VERSION.SDK_INT >= 26 && packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)
    private fun enterPip() {
        if (!pipOk() || player?.isPlaying != true) return
        try { enterPictureInPictureMode(android.app.PictureInPictureParams.Builder().setAspectRatio(android.util.Rational(16, 9)).build()) } catch (_: Exception) {}
    }
    /** Home button on a phone: the channel keeps playing in a small floating window over the home screen. */
    override fun onUserLeaveHint() { super.onUserLeaveHint(); enterPip() }
    override fun onPictureInPictureModeChanged(inPip: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(inPip, newConfig)
        (window.decorView.findViewWithTag<View>("pv") as? PlayerView)?.useController = !inPip
        lowData(inPip)
    }
    private fun inPip() = android.os.Build.VERSION.SDK_INT >= 24 && isInPictureInPictureMode
    // ---------- background / floating window: drop to the lowest quality (~144p) to save data; restore when back ----------
    private var fgParams: androidx.media3.common.TrackSelectionParameters? = null
    /** on = background: lowest bitrate; audio = screen off / app hidden (not the floating window): video track off, sound only ("radio"). */
    private fun lowData(on: Boolean, audio: Boolean = false) {
        val p = player ?: return
        if (on) { if (fgParams == null) fgParams = p.trackSelectionParameters
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setMaxVideoSize(256, 144).setForceLowestBitrate(true)
                .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, audio).build() }
        else fgParams?.let { p.trackSelectionParameters = it; fgParams = null }
    }
    override fun onStop() { super.onStop(); if (FbHub.screen === this) FbHub.screen = null; AutoSync.paused = false; savePos()
        if (isFinishing || (!bgEnabled() && !inPip())) player?.pause()
        else if (player?.playWhenReady == true) { lowData(true, !inPip()); if (!inPip()) radioOn(); KeepAlive.start(this, list.getOrNull(idx)?.name ?: "") }  // keep the stream alive in the background (lowest quality)
    }
    override fun onStart() { super.onStart(); FbHub.screen = this; AutoSync.paused = true; LinkCheck.cancelAll(); KeepAlive.stop(this); if (!inPip()) lowData(false); if (radio) { radio = false; playCurrent() } else player?.play() }

    // ---------- radio via own server (panel: radioUrl + radioKey): the server strips the video, phone gets ~24 kbps audio ----------
    private var radio = false
    private fun radioOn() {
        val base = Repo.cfg.optString("radioUrl").trim(); val key = Repo.cfg.optString("radioKey")
        val c = list.getOrNull(idx) ?: return
        if (base.isEmpty() || key.isEmpty() || !c.url.startsWith("http")) return
        val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(key.toByteArray(), "HmacSHA256")) }
        val tok = mac.doFinal(c.url.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)
        val u = android.util.Base64.encodeToString(c.url.toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
        val r = "$base${if ('?' in base) '&' else '?'}u=$u&k=$tok"
        player?.apply { setMediaItem(MediaItem.Builder().setUri(r).setMimeType(androidx.media3.common.MimeTypes.AUDIO_AAC).build()); prepare(); playWhenReady = true }
        radio = true
    }
    override fun onDestroy() { VInfo.detach(); savePos(); KeepAlive.stop(this); try { eq?.release() } catch (_: Exception) {}; eq = null; try { boost?.release() } catch (_: Exception) {}; boost = null; lock?.release(); lock = null; LiveCaptions.stop(); h.removeCallbacksAndMessages(null); h.removeCallbacks(hide); h.removeCallbacks(single); player?.release(); player = null; super.onDestroy() }

    // ---------- Netflix-style: «skip intro» at the start, «next episode» at the end ----------
    private lateinit var skipBtn: TextView
    private var skipMode = 0; private var introSkippedUrl = ""
    // ---------- طرب: moving title (left → right), twice, at the start, 22 s, the middle and near the end ----------
    private val tarab = HashMap<String, String>()
    private lateinit var marq: TextView; private val shownAt = HashSet<String>(); private var marqUrl = ""
    private fun updMarquee() {
        if (!::marq.isInitialized) return
        val p = player ?: return; val c = list.getOrNull(idx) ?: return; val t = tarab[c.url] ?: return
        if (c.url != marqUrl) { marqUrl = c.url; shownAt.clear() }
        val pos = p.currentPosition / 1000; val dur = if (p.duration > 0) p.duration / 1000 else 0
        val marks = mutableListOf("a" to 1L, "b" to 22L); if (dur > 90) { marks += "c" to dur / 2; marks += "d" to dur - 40 }
        val hit = marks.firstOrNull { (k, s) -> k !in shownAt && pos >= s && pos < s + 6 } ?: return
        shownAt.add(hit.first); runMarquee("🎵  $t  •  ${c.g.replace(Regex("\\s*(طرب|أغاني|اغاني)\\s*"), " ").trim()}  🎵")
    }
    private fun runMarquee(text: String) {
        marq.text = text; marq.visibility = View.VISIBLE; marq.measure(0, 0)
        val w = resources.displayMetrics.widthPixels.toFloat(); val tw = marq.measuredWidth.toFloat()
        fun pass(n: Int) {
            if (n >= 2) { marq.animate().alpha(0f).setDuration(400).withEndAction { marq.visibility = View.GONE; marq.alpha = 1f }.start(); return }
            marq.translationX = -tw; marq.animate().translationX(w).setDuration(((w + tw) * 7).toLong().coerceIn(6000, 16000)).setInterpolator(android.view.animation.LinearInterpolator())
                .withEndAction { pass(n + 1) }.start()
        }
        pass(0)
    }
    private fun isVod(): Boolean { val p = player ?: return false; val d = p.duration
        return !p.isCurrentMediaItemLive && d != androidx.media3.common.C.TIME_UNSET && d > 120_000 }

    // ---------- admin: mark the intro of this series with two presses ----------
    private lateinit var wmark: android.widget.ImageView
    private lateinit var adminBar: LinearLayout; private var markFrom = -1L
    private var adminShown = false; private var okHeld = false; private var lastOk = 0L
    private val okSingle = Runnable { showList() }
    private fun quickSkip() {
        val p = player ?: return; val c = list.getOrNull(idx) ?: return; introFetch(c.g)
        val pos = p.currentPosition; selfSeek = true; introSkippedUrl = c.url
        val to = if (introTo > 0 && pos < introTo) introTo else minOf(pos + 90_000, maxOf(0L, p.duration - 60_000))
        p.seekTo(to); skipMode = 0; if (::skipBtn.isInitialized) skipBtn.visibility = View.GONE
        Toast.makeText(this, "⏭ تخطي الشارة", Toast.LENGTH_SHORT).show()
    }
    /** Hold OK (TV) or long-press the screen (phone) on a film / episode → admin password once → intro buttons. */
    private fun adminEntry() {
        if (Repo.isManager(this)) { adminShown = !adminShown; updSkip(); if (adminShown) adminBar.getChildAt(0)?.requestFocus()
            Toast.makeText(this, if (adminShown) "⚙ وضع الشارة: OK عند البداية ثم OK عند النهاية • رجوع للخروج" else "خرجت من وضع الشارة", Toast.LENGTH_LONG).show(); return }
        val ed = android.widget.EditText(this).apply { hint = "كلمة مرور المدير"; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }
        android.app.AlertDialog.Builder(this).setTitle("⚙ تحكم الشارة (للمدير)").setView(ed)
            .setPositiveButton("دخول") { _, _ -> val pw = ed.text.toString().trim(); if (pw.isEmpty()) return@setPositiveButton
                Thread { val ok = Repo.managerPush(this, true, pw)
                    runOnUiThread { if (ok) { Repo.putStr(this, "mgrPass", pw); adminShown = true; updSkip(); adminBar.getChildAt(0)?.requestFocus(); Toast.makeText(this, "✅ وضع الشارة: اضغط OK عند بداية الشارة ثم OK عند نهايتها • الأسهم للتقديم • رجوع للخروج", Toast.LENGTH_LONG).show() }
                        else Toast.makeText(this, "❌ كلمة المرور غير صحيحة", Toast.LENGTH_SHORT).show() } }.start() }
            .setNegativeButton("إلغاء", null).show()
    }
    private fun adminMark() {
        val p = player ?: return; val c = list.getOrNull(idx) ?: return
        if (c.g.isEmpty()) { Toast.makeText(this, "هذه الحلقة بلا مجلد", Toast.LENGTH_SHORT).show(); return }
        if (markFrom < 0) { markFrom = p.currentPosition; (adminBar.getChildAt(0) as TextView).text = "🏁 نهاية الشارة"; Toast.makeText(this, "✔ بداية الشارة سُجّلت — اضغط عند نهايتها", Toast.LENGTH_SHORT).show(); return }
        val f = markFrom / 1000; val t = p.currentPosition / 1000; markFrom = -1; (adminBar.getChildAt(0) as TextView).text = "🎬 بداية الشارة"
        if (t <= f) { Toast.makeText(this, "النهاية قبل البداية — أعد المحاولة", Toast.LENGTH_SHORT).show(); return }
        introFrom = f * 1000; introTo = t * 1000; Repo.putStr(this, "intro_" + c.g, "$f,$t")   // works at once on this device
        introPost(c.g, "act=fix&from=$f&to=$t") { ok ->
            Toast.makeText(this, if (ok) "✅ ثبتت شارة «${c.g}» من ${f}ث إلى ${t}ث لكل الحلقات ولكل المشاهدين" else "⚠ حُفظت على هذا الجهاز فقط — لم تصل للموقع (ثبّت تحديث الموقع الأخير وتأكد من كلمة المرور)", Toast.LENGTH_LONG).show() }
    }
    private fun adminClear() { val c = list.getOrNull(idx) ?: return
        Repo.putStr(this, "intro_" + c.g, ""); introFrom = -1; introTo = -1
        introPost(c.g, "act=clear") { ok -> if (ok) { introG = "" }; Toast.makeText(this, if (ok) "🗑 أُلغي توقيت الشارة" else "❌ لم يُلغَ", Toast.LENGTH_SHORT).show() } }
    private fun introPost(g: String, body: String, done: (Boolean) -> Unit) {
        Thread { val ok = try { val con = java.net.URL("https://kazzaz.site/sapro/intro.php").openConnection() as java.net.HttpURLConnection
            con.connectTimeout = 8000; con.readTimeout = 15000; con.doOutput = true; con.requestMethod = "POST"; con.setRequestProperty("X-Pass", Repo.getStr(this, "mgrPass"))
            con.outputStream.use { it.write(("g=" + java.net.URLEncoder.encode(g, "UTF-8") + "&" + body).toByteArray()) }
            con.responseCode == 200 && con.inputStream.bufferedReader().readText().contains("\"ok\":true") } catch (_: Exception) { false }
            runOnUiThread { done(ok) } }.start()
    }

    // intro times learned from viewers (kazzaz.site/sapro/intro.php): same jump 3+ times → fixed automatically
    private var introG = ""; private var introFrom = -1L; private var introTo = -1L; private var selfSeek = false
    private fun introFetch(g: String) {
        if (g == introG) return; introG = g; introFrom = -1; introTo = -1
        if (g.isEmpty()) return
        Repo.getStr(this, "intro_$g").split(",").takeIf { it.size == 2 }?.let { val a = it[0].toLongOrNull(); val b = it[1].toLongOrNull(); if (a != null && b != null && b > a) { introFrom = a * 1000; introTo = b * 1000 } }
        Thread { try { val j = org.json.JSONObject(Repo.httpGet("https://kazzaz.site/sapro/intro.php?g=" + java.net.URLEncoder.encode(g, "UTF-8"))).optJSONObject("intro")
            if (j != null && introG == g && j.optLong("to") > j.optLong("from")) { introFrom = j.optLong("from") * 1000; introTo = j.optLong("to") * 1000 } } catch (_: Exception) {} }.start()
    }
    private fun learnSkip(from: Long, to: Long) {
        if (selfSeek) { selfSeek = false; return }
        val c = list.getOrNull(idx) ?: return; val p = player ?: return
        if (c.g.isEmpty() || p.isCurrentMediaItemLive || from > 300_000 || to - from !in 15_000..240_000) return
        val g = c.g; val f = from / 1000; val t = to / 1000
        Thread { try { val con = java.net.URL("https://kazzaz.site/sapro/intro.php").openConnection() as java.net.HttpURLConnection
            con.connectTimeout = 8000; con.readTimeout = 8000; con.doOutput = true; con.requestMethod = "POST"
            con.outputStream.use { it.write(("g=" + java.net.URLEncoder.encode(g, "UTF-8") + "&from=$f&to=$t").toByteArray()) }; con.responseCode; con.disconnect() } catch (_: Exception) {} }.start()
    }
    private fun updSkip() {
        if (!::skipBtn.isInitialized) return
        val p = player; val c = list.getOrNull(idx)
        if (c != null) introFetch(c.g)
        val dur = p?.duration ?: 0L; val pos = p?.currentPosition ?: 0L
        val vod = p != null && c != null && !p.isCurrentMediaItemLive && dur != androidx.media3.common.C.TIME_UNSET && dur > 300_000
        if (::adminBar.isInitialized) adminBar.visibility = if (vod && Repo.isManager(this) && (adminShown || pos < 600_000)) View.VISIBLE else View.GONE
        if (::wmark.isInitialized) wmark.visibility = if (vod && pos % 3_600_000L < 60_000L) View.VISIBLE else View.GONE   // shows 1 minute, hides 1 hour
        val known = introTo > 0
        val mode = when {
            !vod -> 0
            known && pos in (introFrom - 2_000).coerceAtLeast(0)..(introTo - 3_000) -> 1
            !known && pos in 3_000..180_000 && introSkippedUrl != c!!.url -> 1
            list.size > 1 && idx < list.size - 1 && dur - pos in 1..45_000 -> 2
            else -> 0 }
        if (mode != skipMode) { skipMode = mode
            skipBtn.text = if (mode == 1) "⏭  تخطي الشارة" else "▶  الحلقة التالية"
            skipBtn.visibility = if (mode == 0) View.GONE else View.VISIBLE
            if (mode != 0 && !phone) skipBtn.requestFocus() }
    }
    private fun doSkip() {
        val p = player ?: return; val c = list.getOrNull(idx) ?: return
        if (skipMode == 1) { introSkippedUrl = c.url; selfSeek = true
            p.seekTo(if (introTo > 0) introTo else minOf(p.currentPosition + 90_000, maxOf(0L, p.duration - 60_000))) }
        else if (skipMode == 2) change(1)
        skipMode = 0; skipBtn.visibility = View.GONE
    }

    // ---------- resume films / episodes where the viewer left off ----------
    private var ytq: List<String> = emptyList(); private var ytqUrl = ""; private var ytqPos = 0
    private var resumeDone = false
    private fun posPrefs() = getSharedPreferences("resume", MODE_PRIVATE)
    private fun savePos() {
        val p = player ?: return; val c = list.getOrNull(idx) ?: return
        if (p.isCurrentMediaItemLive || YouTube.isList(c.url)) return
        val dur = p.duration; val pos = p.currentPosition
        if (dur == androidx.media3.common.C.TIME_UNSET || dur < 120_000) return
        val e = posPrefs().edit()
        if (pos < 10_000 || pos > dur - 60_000) e.remove(c.url).remove(c.url + "#d") else e.putLong(c.url, pos).putLong(c.url + "#d", dur)   // finished or barely started → forget
        e.apply()
    }
    private fun tryResume() {
        if (resumeDone) return; resumeDone = true
        val p = player ?: return; val c = list.getOrNull(idx) ?: return
        if (p.isCurrentMediaItemLive || YouTube.isList(c.url)) return
        val pos = posPrefs().getLong(c.url, 0L)
        if (pos > 10_000 && (p.duration == androidx.media3.common.C.TIME_UNSET || pos < p.duration - 30_000)) {
            selfSeek = true; p.seekTo(pos)
            val t = pos / 1000; val txt = if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
            Toast.makeText(this, "▶ متابعة من $txt", Toast.LENGTH_SHORT).show()
        }
    }
}
