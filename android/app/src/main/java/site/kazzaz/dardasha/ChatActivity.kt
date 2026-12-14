package site.kazzaz.dardasha

import android.content.Intent
import android.graphics.*
import android.os.*
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.*
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.provider.MediaStore
import androidx.core.app.ActivityCompat
import androidx.core.content.FileProvider

class ChatActivity : AppCompatActivity() {
    private var to = 0; private var room = 0; private var last = 0
    private val msgs = mutableListOf<JSONObject>()
    private lateinit var list: RecyclerView
    private val h = Handler(Looper.getMainLooper())
    private var busy = false
    private val poll = object : Runnable { override fun run() { load(); h.postDelayed(this, (Api.cfg.optString("poll").toLongOrNull() ?: 3) * 1000) } }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        to = intent.getIntExtra("to", 0); room = intent.getIntExtra("room", 0)
        val d = { v: Int -> Ui.dp(this, v) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#ECE5DD")) }
        col.addView(Ui.bar(this, intent.getStringExtra("name") ?: "", if (room > 0) "غرفة عامة" else "محادثة خاصة") { finish() })
        list = RecyclerView(this).apply { layoutManager = LinearLayoutManager(this@ChatActivity).apply { stackFromEnd = true }; adapter = Ad(); setPadding(d(6), d(6), d(6), d(6)); clipToPadding = false }
        col.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        val emojiGrid = GridLayout(this).apply { columnCount = 8; visibility = View.GONE; setBackgroundColor(Color.WHITE); setPadding(d(4), d(4), d(4), d(4)) }
        val emojiScroll = ScrollView(this).apply { addView(emojiGrid); visibility = View.GONE }
        val bottom = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(d(6), d(6), d(6), d(6)) }
        val input = EditText(this).apply { hint = "اكتب رسالة"; maxLines = 5; setPadding(d(12), d(10), d(12), d(10)); background = null }
        val field = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = Ui.round(Color.WHITE, d(24).toFloat()); setPadding(d(6), 0, d(6), 0) }
        fun icon(t: String, f: () -> Unit) = Ui.text(this, t, 22f).apply { setPadding(d(6), d(6), d(6), d(6)); setOnClickListener { f() } }
        field.addView(icon("😊") { val v = if (emojiScroll.visibility == View.VISIBLE) View.GONE else View.VISIBLE; emojiScroll.visibility = v; emojiGrid.visibility = v })
        field.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        field.addView(icon("📎") { startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 5) })
        field.addView(icon("📷") { camera() })
        val send = Ui.text(this, "🎤", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = Ui.round(Ui.green, d(24).toFloat()) }
        bottom.addView(field, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = d(6) }); bottom.addView(send, LinearLayout.LayoutParams(d(48), d(48)))
        val recBar = Ui.text(this, "", 15f, Color.parseColor("#C62828"), true).apply { gravity = Gravity.CENTER; visibility = View.GONE; setBackgroundColor(Color.WHITE); setPadding(0, d(8), 0, d(8)) }
        col.addView(recBar); col.addView(bottom); col.addView(emojiScroll, LinearLayout.LayoutParams(-1, d(220)))
        EMOJI.split(" ").forEach { e -> emojiGrid.addView(Ui.text(this, e, 26f).apply { gravity = Gravity.CENTER
            setOnClickListener { input.text.insert(input.selectionStart.coerceAtLeast(0), e) } }, GridLayout.LayoutParams().apply { width = d(44); height = d(48) }) }
        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) { send.text = if (e.isNullOrBlank()) "🎤" else "➤"; send.rotation = if (e.isNullOrBlank()) 0f else 180f }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {} })
        // ضغط مطوّل على المايك للتسجيل، والإفلات للإرسال، والسحب لليمين للإلغاء
        send.setOnTouchListener { v, ev ->
            if (input.text.isNotBlank()) return@setOnTouchListener false
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> { startRec(recBar); v.scaleX = 1.3f; v.scaleY = 1.3f }
                MotionEvent.ACTION_MOVE -> if (ev.x > v.width * 2 || ev.x < -v.width * 2) recBar.text = "↔ أفلت للإلغاء"
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.scaleX = 1f; v.scaleY = 1f; stopRec(recBar, cancel = recBar.text.startsWith("↔") || ev.action == MotionEvent.ACTION_CANCEL) }
            }
            true
        }
        setContentView(col)
        send.setOnClickListener {
            val t = input.text.toString().trim(); if (t.isEmpty()) { toast("اضغط مطولاً على المايك للتسجيل"); return@setOnClickListener }
            input.setText("")
            Api.pool.execute { val r = Api.call("send", mapOf("to" to to, "room" to room, "body" to t))
                runOnUiThread { if (!r.optBoolean("ok")) { input.setText(t); toast(r.optString("error")) } else load() } }
        }
    }

    companion object { const val EMOJI = "😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 😉 😍 🥰 😘 😋 😎 🤩 🥳 😏 😒 😔 😢 😭 😤 😡 🤬 😱 😳 🤔 🤗 🤭 🤫 😴 🤤 😷 🤒 🤕 👍 👎 👌 ✌️ 🤞 🙏 👏 💪 🤝 👋 ❤️ 🧡 💛 💚 💙 💜 🖤 💔 💯 🔥 ⭐ 🌹 🌸 🎉 🎁 ☕ 🍰 🌙 ☀️ 🇸🇾 🇹🇷 ✅ ❌ ⚠️ 📍 📞 💰 🏠 🚗 ⚽" }
    private var rec: MediaRecorder? = null; private var recFile: File? = null; private var recStart = 0L
    private var camFile: File? = null; private var player: MediaPlayer? = null; private var playing = ""
    private val recTick = object : Runnable { override fun run() { recBarRef?.let { if (!it.text.startsWith("↔")) it.text = "🔴 جاري التسجيل  " + fmt((System.currentTimeMillis() - recStart) / 1000) + "  — اسحب للإلغاء" }; h.postDelayed(this, 500) } }
    private var recBarRef: TextView? = null
    private fun fmt(s: Long) = "%d:%02d".format(s / 60, s % 60)

    private fun startRec(bar: TextView) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 7); return }
        runCatching {
            recFile = File(cacheDir, "rec.m4a")
            rec = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else @Suppress("DEPRECATION") MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC); setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC); setAudioEncodingBitRate(32000); setAudioSamplingRate(22050)
                setMaxDuration(300000); setOutputFile(recFile!!.absolutePath); prepare(); start() }
            recStart = System.currentTimeMillis(); recBarRef = bar; bar.text = ""; bar.visibility = View.VISIBLE; h.post(recTick)
            (getSystemService(VIBRATOR_SERVICE) as? Vibrator)?.vibrate(40)
        }.onFailure { toast("تعذّر بدء التسجيل"); rec = null }
    }
    private fun stopRec(bar: TextView, cancel: Boolean) {
        h.removeCallbacks(recTick); bar.visibility = View.GONE; bar.text = ""
        val r = rec ?: return; rec = null
        val ok = runCatching { r.stop() }.isSuccess; r.release()
        val dur = System.currentTimeMillis() - recStart
        if (cancel || !ok || dur < 800) { if (!cancel) toast("اضغط مطولاً للتسجيل"); return }
        val bytes = recFile!!.readBytes(); toast("جاري إرسال الصوت...")
        Api.pool.execute { val res = Api.sendFile(to, room, "aud", "v.m4a", "audio/mp4", bytes)
            runOnUiThread { if (res.optBoolean("ok")) load() else toast(res.optString("error")) } }
    }
    private fun camera() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 8); return }
        camFile = File(cacheDir, "cam.jpg")
        val uri = FileProvider.getUriForFile(this, "site.kazzaz.dardasha.files", camFile!!)
        runCatching { startActivityForResult(Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, uri)
            .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION), 6) }.onFailure { toast("لا يوجد تطبيق كاميرا") }
    }
    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, g: IntArray) {
        super.onRequestPermissionsResult(rc, p, g)
        if (rc == 8 && g.firstOrNull() == PackageManager.PERMISSION_GRANTED) camera()
        if (rc == 7 && g.firstOrNull() == PackageManager.PERMISSION_GRANTED) toast("الآن اضغط مطولاً على المايك للتسجيل")
    }
    private fun play(url: String, btn: TextView) {
        player?.release(); player = null
        if (playing == url) { playing = ""; list.adapter?.notifyDataSetChanged(); return }
        playing = url; list.adapter?.notifyDataSetChanged()
        player = MediaPlayer().apply { setDataSource(url); setOnPreparedListener { start() }
            setOnCompletionListener { playing = ""; list.adapter?.notifyDataSetChanged() }
            setOnErrorListener { _, _, _ -> playing = ""; toast("تعذّر التشغيل"); true }; prepareAsync() }
    }
    override fun onDestroy() { player?.release(); rec?.release(); super.onDestroy() }

    override fun onResume() { super.onResume(); MsgService.openChat = to; MsgService.clear(this, to); h.post(poll) }
    override fun onPause() { super.onPause(); MsgService.openChat = -1; h.removeCallbacks(poll) }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun load() {
        if (busy) return; busy = true
        Api.pool.execute {
            val r = Api.call("messages", mapOf("to" to to, "room" to room, "since" to last))
            runOnUiThread {
                busy = false
                val a = r.optJSONArray("messages") ?: return@runOnUiThread
                if (a.length() == 0) return@runOnUiThread
                for (i in 0 until a.length()) { val m = a.getJSONObject(i); if (m.getInt("id") > last) { msgs += m; last = m.getInt("id") } }
                list.adapter?.notifyDataSetChanged(); list.scrollToPosition(msgs.size - 1)
            }
        }
    }

    @Deprecated("") override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (res != RESULT_OK) return
        val uri = if (rc == 6) Uri.fromFile(camFile ?: return) else if (rc == 5) (data?.data ?: return) else return
        toast("جاري إرسال الصورة...")
        Api.pool.execute {
            val bytes = runCatching {
                val raw = if (uri.scheme == "file") File(uri.path!!).readBytes() else contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(raw, 0, raw.size, o)
                var sm = 1; while (o.outWidth / sm > 1600) sm *= 2
                val bm = BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sm })
                ByteArrayOutputStream().also { bm.compress(Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray()
            }.getOrNull() ?: return@execute
            val r = Api.sendImage(to, room, bytes)
            runOnUiThread { if (r.optBoolean("ok")) load() else toast(r.optString("error")) }
        }
    }

    inner class Ad : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = msgs.size
        override fun onCreateViewHolder(p: ViewGroup, t: Int) = object : RecyclerView.ViewHolder(LinearLayout(p.context).apply { layoutParams = RecyclerView.LayoutParams(-1, -2) }) {}
        override fun onBindViewHolder(vh: RecyclerView.ViewHolder, i: Int) {
            val c = this@ChatActivity; val d = { v: Int -> Ui.dp(c, v) }
            val m = msgs[i]; val mine = m.getInt("from") == Api.myId
            val row = vh.itemView as LinearLayout; row.removeAllViews()
            row.gravity = if (mine) Gravity.START else Gravity.END   // RTL: start = right
            row.setPadding(0, d(3), 0, d(3))
            val b = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(d(10), d(6), d(10), d(6))
                background = Ui.round(if (mine) Color.parseColor("#DCF8C6") else Color.WHITE, d(12).toFloat()) }
            if (room > 0 && !mine) b.addView(Ui.text(c, m.optString("name"), 13f, Ui.green, true))
            if (m.optString("img").isNotEmpty()) b.addView(ImageView(c).apply { adjustViewBounds = true; maxHeight = d(300); scaleType = ImageView.ScaleType.FIT_CENTER
                Api.image(this, m.optString("img")) }, LinearLayout.LayoutParams(d(220), -2))
            if (m.optString("aud").isNotEmpty()) { val u = m.optString("aud")
                b.addView(Ui.text(c, if (playing == u) "⏸  جاري التشغيل..." else "▶  🎤 رسالة صوتية", 16f, Ui.green, true).apply { setPadding(d(4), d(8), d(30), d(8))
                    setOnClickListener { play(u, this) } }) }
            if (m.optString("body").isNotEmpty()) b.addView(Ui.text(c, m.optString("body"), 16f).apply { setTextIsSelectable(true) })
            b.addView(Ui.text(c, Ui.time(m.optLong("at")) + if (mine && room == 0) (if (m.optInt("seen") == 1) "  ✓✓" else "  ✓") else "", 10f, Color.GRAY).apply { gravity = Gravity.END })
            row.addView(b, LinearLayout.LayoutParams(-2, -2).apply { if (mine) marginEnd = d(60) else marginStart = d(60) })
        }
    }
}
