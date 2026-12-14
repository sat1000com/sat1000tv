package site.kazzaz.dardasha

import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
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
    private var busy = false; private var pollN = 0
    private fun reloadSeen() { if (room > 0) return; Api.pool.execute { val r = Api.call("messages", mapOf("to" to to, "since" to 0)); val a = r.optJSONArray("messages") ?: return@execute
        val m = (0 until a.length()).associate { a.getJSONObject(it).let { o -> o.getInt("id") to o } }
        runOnUiThread { var ch = false; msgs.forEach { x -> m[x.getInt("id")]?.let { n -> if (n.optInt("seen") != x.optInt("seen") || n.optInt("deleted") != x.optInt("deleted")) { x.put("seen", n.optInt("seen")).put("deleted", n.optInt("deleted")).put("body", n.optString("body")); ch = true } } }
            if (ch) list.adapter?.notifyDataSetChanged() } } }
    private val poll = object : Runnable { override fun run() { load(); peer(); if (++pollN % 3 == 0) { reloadSeen(); if (room > 0) reloadReacts() }; h.postDelayed(this, (Api.cfg.optString("poll").toLongOrNull() ?: 3) * 1000) } }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Ui.applyTheme(this); window.statusBarColor = Ui.stripeA
        to = intent.getIntExtra("to", 0); room = intent.getIntExtra("room", 0)
        val d = { v: Int -> Ui.dp(this, v) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Ui.chatBg) }
        val header = Ui.bar(this, intent.getStringExtra("name") ?: "", if (room > 0) "غرفة عامة" else " ") { finish() }
        header.addView(Ui.avatar(this, intent.getStringExtra("name") ?: "?", 38).apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = d(10) }, 1)
        subLine = header.findViewWithTag("sub")
        col.addView(header)
        header.background = Ui.stripes(this); if (Ui.modern) col.background = Ui.grad("#0E0B1F", "#160F33", "#0E0B1F") else if (room > 0) col.setBackgroundColor(if (Ui.dark) Ui.chatBg else Color.parseColor("#FAFAFB"))
        if (!Ui.modern) col.addView(Ui.flag(this, 4))
        if (room > 0) { voice = VoicePanel(this, room) { load() }; col.addView(voice!!.view) }
        val topic = intent.getStringExtra("descr").orEmpty()
        if (room > 0 && Ui.modern) { val strip = LinearLayout(this).apply { setPadding(d(8), d(8), d(8), d(4)) }
            col.addView(Ui.text(this, "المقاهي والغرف", 15f, Ui.gold, true).apply { setPadding(d(14), d(8), d(14), 0) })
            col.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(strip) })
            Api.pool.execute { val r = Api.call("rooms"); val a = r.optJSONArray("rooms") ?: return@execute
                runOnUiThread { for (k in 0 until a.length()) { val o = a.getJSONObject(k); val cur = o.getInt("id") == room
                    strip.addView(LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(d(6), 0, d(6), 0)
                        addView(Ui.text(context, listOf("🎙️", "🔥", "📜", "🎵", "🌙", "☕", "💬")[k % 7], 26f).apply { gravity = Gravity.CENTER
                            background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(Ui.c("#2A2450")); setStroke(d(if (cur) 3 else 2), if (cur) Ui.c("#7C4DFF") else Ui.c("#4D3F8F")) }
                            layoutParams = LinearLayout.LayoutParams(d(62), d(62)) })
                        addView(Ui.text(context, o.optString("name"), 12f, if (cur) Ui.gold else Ui.c("#C9C2F0"), cur).apply { maxLines = 1 })
                        if (!cur) setOnClickListener { startActivity(android.content.Intent(this@ChatActivity, ChatActivity::class.java).putExtra("room", o.getInt("id")).putExtra("name", o.optString("name")).putExtra("descr", o.optString("descr"))); finish() } }) } } } }
        if (room > 0 && Ui.modern) col.addView(LinearLayout(this).apply { background = Ui.round(Ui.c("#1E1A36"), d(12).toFloat(), Ui.c("#4D3F8F")); gravity = Gravity.CENTER_VERTICAL; setPadding(d(12), d(10), d(12), d(10))
            addView(Ui.text(context, "📌 ", 16f)); addView(Ui.text(context, "همسة الليلة: " + topic.ifBlank { "منورين ${intent.getStringExtra("name")} ❤️" }, 14f, Ui.c("#C9C2F0")).apply { maxLines = 2 }, LinearLayout.LayoutParams(0, -2, 1f))
            val me = this; addView(Ui.text(context, "✕", 15f, Color.GRAY).apply { setOnClickListener { me.visibility = View.GONE } }) }, LinearLayout.LayoutParams(-1, -2).apply { setMargins(d(10), d(6), d(10), d(4)) })
        else if (room > 0) col.addView(LinearLayout(this).apply { if (Ui.modern) background = Ui.grad("#2A1B5E", "#4A1F6E") else setBackgroundColor(Color.BLACK); gravity = Gravity.CENTER_VERTICAL; setPadding(d(14), d(10), d(14), d(10))
            addView(Ui.text(context, "📢", 26f).apply { setPadding(0, 0, d(10), 0) })
            addView(LinearLayout(context).apply { orientation = LinearLayout.VERTICAL
                addView(Ui.text(context, "الموضوع", 17f, Color.WHITE, true)); addView(Ui.text(context, topic.ifBlank { "منورين غرفة ${intent.getStringExtra("name")} ❤️" }, 14f, Color.WHITE)) }, LinearLayout.LayoutParams(0, -2, 1f))
            val me = this; addView(Ui.text(context, "✕", 18f, Color.WHITE).apply { setOnClickListener { me.visibility = View.GONE } }) })
        list = RecyclerView(this).apply { layoutManager = LinearLayoutManager(this@ChatActivity).apply { stackFromEnd = true }; adapter = Ad(); setPadding(d(6), d(6), d(6), d(6)); clipToPadding = false }
        col.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        val emojiGrid = GridLayout(this).apply { columnCount = 8; visibility = View.GONE; setBackgroundColor(Color.WHITE); setPadding(d(4), d(4), d(4), d(4)) }
        val emojiScroll = ScrollView(this).apply { addView(emojiGrid); visibility = View.GONE }
        val bottom = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(d(6), d(6), d(6), d(6)) }
        val input = EditText(this).apply { hint = if (Ui.rose) "🌹 اكتب همسة أو شارك خاطرة..." else "اكتب رسالة"; maxLines = 5; setPadding(d(12), d(10), d(12), d(10)); background = null }
        val field = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = Ui.round(Color.WHITE, d(24).toFloat()); setPadding(d(6), 0, d(6), 0) }
        fun icon(t: String, f: () -> Unit) = Ui.text(this, t, 22f).apply { setPadding(d(6), d(6), d(6), d(6)); setOnClickListener { f() } }
        field.addView(icon("😊") { val v = if (emojiScroll.visibility == View.VISIBLE) View.GONE else View.VISIBLE; emojiScroll.visibility = v; emojiGrid.visibility = v })
        field.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        field.addView(icon("📎") { startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 5) })
        field.addView(icon("📷") { camera() })
        val send = Ui.text(this, "🎤", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = Ui.round(Ui.green, d(24).toFloat()) }
        bottom.addView(field, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = d(6) }); bottom.addView(send, LinearLayout.LayoutParams(d(48), d(48)))
        val recBar = Ui.text(this, "", 15f, Color.parseColor("#C62828"), true).apply { gravity = Gravity.CENTER; visibility = View.GONE; setBackgroundColor(Color.WHITE); setPadding(0, d(8), 0, d(8)) }
        replyBar = LinearLayout(this).apply { visibility = View.GONE; setBackgroundColor(Color.WHITE); setPadding(d(14), d(8), d(14), d(8)); gravity = Gravity.CENTER_VERTICAL }
        replyText = Ui.text(this, "", 14f, Color.parseColor("#667781")).apply { maxLines = 2 }
        replyBar.addView(LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(d(10), 0, d(10), 0); background = Ui.round(Color.parseColor("#F0F2F5"), d(8).toFloat())
            addView(Ui.text(context, "رد على", 12f, Ui.green, true)); addView(replyText) }, LinearLayout.LayoutParams(0, -2, 1f))
        replyBar.addView(Ui.text(this, "✕", 20f, Color.GRAY).apply { setPadding(d(12), 0, 0, 0); setOnClickListener { setReply(null) } })
        if (room > 0 || Ui.modern) bottom.background = Ui.stripes(this)
        if (Ui.modern) { field.background = Ui.round(Ui.c("#2A2450"), d(26).toFloat(), Ui.c("#4D3F8F")); input.setTextColor(Color.WHITE); input.setHintTextColor(Ui.c("#9C93C9"))
            send.background = Ui.grad("#7C4DFF", "#FF4D8D", r = d(24).toFloat()); replyBar.setBackgroundColor(Ui.c("#1E1A36")); replyText.setTextColor(Ui.c("#C9C2F0")); emojiGrid.setBackgroundColor(Ui.c("#1E1A36")) }
        if (Ui.modern) col.addView(LinearLayout(this).apply { gravity = Gravity.CENTER; setPadding(d(8), d(6), d(8), d(2))
            listOf("💖", "🌹", "👍", "✨", "🕊️").forEach { e -> addView(Ui.text(context, e, 22f).apply { gravity = Gravity.CENTER; background = Ui.round(Ui.c("#2A2450"), d(22).toFloat(), Ui.c("#4D3F8F"))
                setOnClickListener { msgs.lastOrNull { it.getInt("from") != Api.myId }?.let { react(it, e); toast("$e") } ?: toast("لا توجد رسالة للتفاعل") } }, LinearLayout.LayoutParams(d(46), d(44)).apply { setMargins(d(4), 0, d(4), 0) }) } })
        col.addView(recBar); col.addView(replyBar); col.addView(bottom); col.addView(emojiScroll, LinearLayout.LayoutParams(-1, d(220)))
        EMOJI.split(" ").forEach { e -> emojiGrid.addView(Ui.text(this, e, 26f).apply { gravity = Gravity.CENTER
            setOnClickListener { input.text.insert(input.selectionStart.coerceAtLeast(0), e) } }, GridLayout.LayoutParams().apply { width = d(44); height = d(48) }) }
        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(e: android.text.Editable?) { typing(); send.text = if (e.isNullOrBlank()) "🎤" else if (Ui.rose) "✨" else "➤"; send.rotation = if (e.isNullOrBlank() || Ui.rose) 0f else 180f }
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
            input.setText(""); val rid = replyId; setReply(null)
            Api.pool.execute { val r = Api.call("send", mapOf("to" to to, "room" to room, "body" to t, "reply" to rid))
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
        val uri = FileProvider.getUriForFile(this, "site.kazzaz.dardasha.test.files", camFile!!)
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
    override fun onDestroy() { voice?.stop(); player?.release(); rec?.release(); super.onDestroy() }

    private var voice: VoicePanel? = null
    private var subLine: TextView? = null
    private lateinit var replyBar: LinearLayout; private lateinit var replyText: TextView
    private var replyId = 0; private var lastTyping = 0L
    private fun setReply(m: JSONObject?) { replyId = m?.getInt("id") ?: 0; replyBar.visibility = if (m == null) View.GONE else View.VISIBLE
        replyText.text = m?.let { (if (it.getInt("from") == Api.myId) "أنت: " else it.optString("name") + ": ") + preview(it) } ?: "" }
    private fun preview(m: JSONObject) = m.optString("body").ifEmpty { if (m.optString("img").isNotEmpty()) "📷 صورة" else if (m.optString("aud").isNotEmpty()) "🎤 رسالة صوتية" else "" }
    private fun typing() { if (room > 0 || System.currentTimeMillis() - lastTyping < 3000) return; lastTyping = System.currentTimeMillis(); Api.pool.execute { Api.call("typing", mapOf("to" to to)) } }
    private fun peer() { if (room > 0) return; Api.pool.execute { val r = Api.call("peer", mapOf("to" to to)); runOnUiThread {
        subLine?.text = when { r.optBoolean("typing") -> "يكتب..."; r.optBoolean("online") -> "متصل الآن"
            r.optLong("seen") > 0 -> "آخر ظهور " + (if (System.currentTimeMillis() / 1000 - r.optLong("seen") < 86400) "اليوم " else "") + Ui.time(r.optLong("seen")); else -> "" } } } }
    private fun react(m: JSONObject, e: String) = Api.pool.execute { Api.call("react", mapOf("id" to m.getInt("id"), "e" to e)); reloadReacts() }
    private fun reloadReacts() { if (msgs.isEmpty()) return; val from = msgs.first().getInt("id") - 1
        Api.pool.execute { val r = Api.call("messages", mapOf("to" to to, "room" to room, "since" to from)); val a = r.optJSONArray("messages") ?: return@execute
            val mp = (0 until a.length()).associate { a.getJSONObject(it).let { o -> o.getInt("id") to o } }
            runOnUiThread { var ch = false; msgs.forEach { x -> mp[x.getInt("id")]?.let { n -> if (n.optJSONArray("reacts").toString() != x.optJSONArray("reacts").toString()) { x.put("reacts", n.optJSONArray("reacts")); ch = true } } }
                if (ch) list.adapter?.notifyDataSetChanged() } } }
    private fun msgMenu(m: JSONObject) {
        val mine = m.getInt("from") == Api.myId; val opts = mutableListOf("↩️ رد", "📋 نسخ"); if (mine && m.optInt("deleted") == 0) opts += "🗑️ حذف لدى الجميع"
        android.app.AlertDialog.Builder(this).setItems(opts.toTypedArray()) { _, w -> when (opts[w]) {
            "💖", "🌹", "✨", "👍", "🕊️" -> react(m, opts[w])
            "↩️ رد" -> setReply(m)
            "📋 نسخ" -> { (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("m", m.optString("body"))); toast("تم النسخ") }
            else -> Api.pool.execute { Api.call("delete", mapOf("id" to m.getInt("id"))); runOnUiThread { m.put("deleted", 1).put("body", "🚫 تم حذف هذه الرسالة").put("img", "").put("aud", ""); list.adapter?.notifyDataSetChanged() } }
        } }.show()
    }

    override fun onResume() { super.onResume(); MsgService.openChat = to; MsgService.clear(this, to); h.post(poll); voice?.start() }
    override fun onPause() { super.onPause(); MsgService.openChat = -1; h.removeCallbacks(poll) }
    override fun onStop() { super.onStop(); if (isFinishing) voice?.stop() }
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
                background = GradientDrawable().apply { setColor(if (mine) Ui.mine else Ui.other); cornerRadii = if (mine) floatArrayOf(d(16).toFloat(), d(16).toFloat(), d(4).toFloat(), d(4).toFloat(), d(16).toFloat(), d(16).toFloat(), d(16).toFloat(), d(16).toFloat()) else floatArrayOf(d(4).toFloat(), d(4).toFloat(), d(16).toFloat(), d(16).toFloat(), d(16).toFloat(), d(16).toFloat(), d(16).toFloat(), d(16).toFloat()); if (mine) setStroke(1, Ui.gold) }; elevation = d(1).toFloat() }
            row.orientation = LinearLayout.VERTICAL
            val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date(m.optLong("at") * 1000))
            val prevDay = if (i > 0) java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date(msgs[i - 1].optLong("at") * 1000)) else ""
            if (day != prevDay) row.addView(Ui.text(c, java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale("ar")).format(java.util.Date(m.optLong("at") * 1000)), 12f, Color.parseColor("#54656F")).apply {
                background = Ui.round(if (Ui.modern) Ui.c("#2A2450") else Color.WHITE, d(10).toFloat()); if (Ui.modern) setTextColor(Ui.c("#C9C2F0")); setPadding(d(10), d(4), d(10), d(4)) }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = d(6) })
            if (room > 0 && !mine) b.addView(Ui.text(c, m.optString("name"), 13f, Ui.green, true))
            val rq = m.optInt("reply"); if (rq > 0) msgs.firstOrNull { it.getInt("id") == rq }?.let { q ->
                b.addView(LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(d(8), d(4), d(8), d(4)); background = Ui.round(Color.parseColor("#14000000"), d(6).toFloat())
                    addView(Ui.text(c, if (q.getInt("from") == Api.myId) "أنت" else q.optString("name"), 12f, Ui.green, true)); addView(Ui.text(c, preview(q), 13f, Color.parseColor("#667781")).apply { maxLines = 2 }) },
                    LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = d(4) }) }
            b.setOnLongClickListener { msgMenu(m); true }
            if (m.optString("img").isNotEmpty()) b.addView(ImageView(c).apply { adjustViewBounds = true; maxHeight = d(300); scaleType = ImageView.ScaleType.FIT_CENTER
                Api.image(this, m.optString("img")) }, LinearLayout.LayoutParams(d(220), -2))
            if (m.optString("aud").isNotEmpty()) { val u = m.optString("aud")
                b.addView(Ui.text(c, if (playing == u) "⏸  جاري التشغيل..." else "▶  🎤 رسالة صوتية", 16f, Ui.green, true).apply { setPadding(d(4), d(8), d(30), d(8))
                    setOnClickListener { play(u, this) } }) }
            if (m.optString("body").isNotEmpty()) b.addView(Ui.text(c, m.optString("body"), 16f, Ui.ink).apply { setTextIsSelectable(true) })
            val ra = m.optJSONArray("reacts")
            if (ra != null && ra.length() > 0) b.addView(LinearLayout(c).apply { setPadding(0, d(6), 0, 0)
                for (k in 0 until ra.length()) { val x = ra.getJSONObject(k)
                    addView(Ui.text(c, "${x.optString("e")} ${x.optInt("n")}", 13f, if (Ui.dark) Color.WHITE else Color.DKGRAY).apply { setPadding(d(9), d(3), d(9), d(3))
                        background = Ui.round(if (x.optInt("me") == 1) Ui.c("#7C4DFF") and 0x66FFFFFF or 0x66000000 else Ui.c("#2A2450"), d(14).toFloat(), Ui.c("#4D3F8F"))
                        setOnClickListener { react(m, x.optString("e")) } }, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = d(5) }) } })
            if (m.optString("role") == "admin") b.addView(Ui.text(c, "👑 إدارة", 11f, Ui.gold, true).apply { setPadding(d(8), d(1), d(8), d(1)); background = Ui.round(0x33F2B37A, d(8).toFloat()) }, if (b.childCount > 0) 1 else 0)
            b.addView(Ui.text(c, Ui.time(m.optLong("at")), 10f, Color.GRAY).apply { gravity = Gravity.END
                if (mine && room == 0) { text = Ui.time(m.optLong("at")) + "  ✓" + (if (m.optInt("seen") == 1) "✓" else ""); if (m.optInt("seen") == 1) setTextColor(Ui.blue) } })
            if (Ui.modern) {
                b.background = if (mine) Ui.grad("#7C4DFF", "#B04DFF", "#FF4D8D", r = d(18).toFloat()) else Ui.round(Ui.c("#1E1A36"), d(18).toFloat(), Ui.c("#2F2858"))
                b.elevation = d(3).toFloat()
                for (k in 0 until b.childCount) (b.getChildAt(k) as? TextView)?.let { if (it.currentTextColor == Ui.ink || it.currentTextColor == Color.GRAY) it.setTextColor(if (it.textSize < Ui.dp(c, 12)) Ui.c("#C9C2F0") else Color.WHITE) }
                if (room > 0 && !mine) {
                    val name = m.optString("name")
                    (b.getChildAt(0) as? TextView)?.takeIf { it.text == name }?.apply { setTextColor(Ui.nameColor(name) or 0xFF404040.toInt()); setTextColor((if (Ui.rose) listOf(0xFFF2B37A, 0xFFE8A0A8, 0xFFF5C98B, 0xFFE07A9A, 0xFFD9B38C) else listOf(0xFF00E5FF, 0xFFFFC93C, 0xFF7CFFB2, 0xFFFF8AD8, 0xFFB79CFF)).map { it.toInt() }[Math.abs(name.hashCode()) % 5]) }
                    val line = LinearLayout(c).apply { gravity = Gravity.BOTTOM }
                    line.addView(Ui.avatar(c, name, 38).apply { background = Ui.grad("#00E5FF", "#7C4DFF", r = d(19).toFloat()) })
                    line.addView(b, LinearLayout.LayoutParams(-2, -2).apply { marginStart = d(6); marginEnd = d(50) })
                    row.addView(line, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.END })
                } else row.addView(b, LinearLayout.LayoutParams(-2, -2).apply { gravity = if (mine) Gravity.START else Gravity.END; if (mine) marginEnd = d(60) else marginStart = d(60) })
            } else if (room > 0) {
                // ستايل غرف الدردشة: بطاقة بعرض الشاشة، صورة دائرية بإطار، اسم ملوّن، الوقت على الطرف
                b.background = null; b.elevation = 0f; b.removeViewAt(b.childCount - 1)
                val name = m.optString("name"); val nc = Ui.nameColor(name)
                (b.getChildAt(0) as? TextView)?.takeIf { it.text == name }?.let { b.removeViewAt(0) }
                b.addView(Ui.text(c, "♛ $name", 16f, nc, true).apply { textDirection = View.TEXT_DIRECTION_RTL; gravity = Gravity.START; typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD_ITALIC) }, 0)
                for (k in 0 until b.childCount) (b.getChildAt(k) as? TextView)?.let { it.textDirection = View.TEXT_DIRECTION_ANY_RTL; it.gravity = Gravity.START }
                for (k in 1 until b.childCount) (b.getChildAt(k) as? TextView)?.let { if (it.currentTextColor == Ui.ink) { it.setTextColor(if (mine) Ui.gold.takeIf { Ui.dark } ?: Ui.green else Ui.ink); it.textSize = 17f; it.typeface = android.graphics.Typeface.DEFAULT_BOLD } }
                val card = LinearLayout(c).apply { gravity = Gravity.TOP; setPadding(d(12), d(12), d(12), d(12))
                    background = GradientDrawable().apply { setColor(if (Ui.dark) (if (i % 2 == 0) Color.parseColor("#1A1A1A") else Color.parseColor("#232323")) else if (i % 2 == 0) Color.parseColor("#F4F4F7") else Color.WHITE); cornerRadius = d(10).toFloat(); setStroke(d(1), if (Ui.dark) Ui.green else Color.parseColor("#E2E2EA")) } }
                card.addView(Ui.avatar(c, name, 54).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#5D7B99")); setStroke(d(3), if (mine) Ui.gold else Ui.green) } })
                card.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = d(8) })
                card.addView(Ui.text(c, "⋯   " + java.text.SimpleDateFormat("HH:mm dd/MM", java.util.Locale.US).format(java.util.Date(m.optLong("at") * 1000)), 12f, Color.parseColor("#444444")).apply { setOnClickListener { msgMenu(m) } })
                card.setOnLongClickListener { msgMenu(m); true }
                row.addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(d(2), 0, d(2), 0) })
            } else
            row.addView(b, LinearLayout.LayoutParams(-2, -2).apply { gravity = if (mine) Gravity.START else Gravity.END; if (mine) marginEnd = d(60) else marginStart = d(60) })
        }
    }
}
