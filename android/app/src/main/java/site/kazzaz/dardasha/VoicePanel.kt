package site.kazzaz.dardasha

import android.Manifest
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** لوحة الغرفة الصوتية: المايكات، رفع اليد، الحاضرون، الهدايا والكوينز (عبر LiveKit) */
class VoicePanel(private val a: AppCompatActivity, private val room: Int, private val onMsg: () -> Unit) {
    private fun d(v: Int) = Ui.dp(a, v)
    val view = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = Ui.stripes(a); setPadding(d(6), d(4), d(6), d(6)) }
    private val seats = LinearLayout(a).apply { gravity = Gravity.CENTER }
    private val info = Ui.text(a, "", 12f, Color.parseColor("#CFD8E6")).apply { gravity = Gravity.CENTER }
    private val btnMic = button("✋ ارفع يدك"); private val btnGift = button("🎁 هدية"); private val btnUsers = button("👥 0")
    private var state = JSONObject(); private var lk: Room? = null; private var connecting = false; private var onMic = false
    private var lastGiftId = 0; private val h = Handler(Looper.getMainLooper()); private var speaking = setOf<String>()
    private val tick = object : Runnable { override fun run() { poll(); h.postDelayed(this, 2500) } }

    private fun button(t: String) = Ui.text(a, t, 13f, Color.WHITE, true).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(d(8), d(7), d(8), d(7))
        background = if (Ui.modern) Ui.grad("#5B3CC4", "#8E3FC0", r = d(22).toFloat()) else Ui.round(Color.parseColor("#33FFFFFF"), d(20).toFloat(), Color.parseColor("#55FFFFFF")); elevation = d(2).toFloat() }

    init {
        view.addView(HorizontalScrollView(a).apply { isHorizontalScrollBarEnabled = false; addView(seats) }, LinearLayout.LayoutParams(-1, -2))
        view.addView(info)
        view.addView(LinearLayout(a).apply { gravity = Gravity.CENTER; setPadding(0, d(6), 0, 0)
            listOf(btnMic, btnGift, btnUsers).forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(d(4), 0, d(4), 0) }) } })
        btnMic.setOnClickListener { micClick() }; btnGift.setOnClickListener { pickUser("لمن الهدية؟") { giftTo(it) } }; btnUsers.setOnClickListener { usersDialog() }
    }
    var onState: ((JSONObject) -> Unit)? = null
    fun start() { h.post(tick) }
    fun stop() { h.removeCallbacks(tick); lk?.disconnect(); lk = null; Api.pool.execute { Api.call("mic_leave", mapOf("room" to room)) } }

    private fun poll() = Api.pool.execute {
        val r = Api.call("room_state", mapOf("room" to room)); if (!r.optBoolean("ok")) return@execute
        a.runOnUiThread { state = r; onState?.invoke(r); render(); if (r.optBoolean("voice")) connect() }
    }

    private fun render() {
        val sp = state.optJSONArray("speakers") ?: JSONArray(); val me = state.optJSONObject("me") ?: JSONObject()
        seats.removeAllViews()
        val n = maxOf(state.optInt("seats", 3), sp.length())
        onMic = false
        for (i in 0 until n) {
            val s = sp.optJSONObject(i)
            val cell = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(d(6), 0, d(6), 0) }
            if (s != null) {
                if (s.getInt("id") == me.optInt("id")) onMic = true
                val talking = speaking.contains("u" + s.getInt("id"))
                cell.addView(Ui.avatar(a, s.optString("name"), 44).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#5D7B99"))
                    setStroke(d(if (talking) 4 else 2), if (talking) (if (Ui.modern) Ui.c("#00E5FF") else Color.parseColor("#2EE59D")) else if (s.optString("role") == "admin") Color.parseColor("#FFD54F") else Color.WHITE) } })
                val left = if (s.optString("role") == "admin") "∞" else maxOf(0, state.optInt("mic_seconds") - (System.currentTimeMillis() / 1000 - s.optLong("since")).toInt()).toString() + "ث"
                cell.addView(Ui.text(a, "🎙️ " + s.optString("name"), 12f, Color.WHITE, true).apply { maxLines = 1 })
                cell.addView(Ui.text(a, "Lv${s.optInt("level")} · $left", 10f, Color.parseColor("#FFD54F")))
                cell.setOnClickListener { userMenu(s) }
            } else {
                cell.addView(Ui.text(a, "🎤", 19f).apply { gravity = Gravity.CENTER; background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#22FFFFFF")); setStroke(d(2), Color.parseColor("#55FFFFFF")) }; layoutParams = LinearLayout.LayoutParams(d(44), d(44)) })
                cell.addView(Ui.text(a, "فارغ", 11f, Color.parseColor("#AFC0D8")))
                cell.setOnClickListener { micClick() }
            }
            seats.addView(cell)
        }
        val hands = state.optJSONArray("hands") ?: JSONArray(); val myHand = (0 until hands.length()).any { hands.getJSONObject(it).getInt("id") == me.optInt("id") }
        btnMic.text = when { onMic -> "🔇 اترك المايك"; myHand -> "✋ بالدور (${(0 until hands.length()).indexOfFirst { hands.getJSONObject(it).getInt("id") == me.optInt("id") } + 1})"; state.optBoolean("admin") -> "🎙️ خذ المايك"; else -> "✋ ارفع يدك" }
        btnUsers.text = "👥 ${state.optJSONArray("users")?.length() ?: 0}"
        info.text = "💰 ${me.optInt("coins")} كوينز · ⭐ مستوى ${me.optInt("level")}" + (if (hands.length() > 0) " · ✋ ${hands.length()} بالدور" else "") + (if (!state.optBoolean("voice")) " · الصوت غير مفعّل" else "")
        lk?.let { r -> a.lifecycleScope.launch { runCatching { r.localParticipant.setMicrophoneEnabled(onMic) } } }
        state.optJSONObject("last_gift")?.let { g -> if (g.optInt("id") != lastGiftId) { val first = lastGiftId == 0; lastGiftId = g.optInt("id"); if (!first) giftAnim(g) } }
        // إذا جاء دوري (أول اليد والمايك فاضي) خذ المايك تلقائياً
        if (myHand && !onMic && hands.optJSONObject(0)?.getInt("id") == me.optInt("id") && (state.optJSONArray("speakers")?.length() ?: 0) < state.optInt("seats", 3)) micTake()
    }

    private fun connect() {
        if (lk != null || connecting) return; connecting = true
        if (ActivityCompat.checkSelfPermission(a, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(a, arrayOf(Manifest.permission.RECORD_AUDIO), 21)
        Api.pool.execute {
            val t = Api.call("lk_token", mapOf("room" to room))
            a.runOnUiThread {
                if (!t.optBoolean("ok")) { connecting = false; return@runOnUiThread }
                val r = LiveKit.create(a.applicationContext); lk = r
                a.lifecycleScope.launch {
                    launch { r.events.collect { e -> if (e is RoomEvent.ActiveSpeakersChanged) { speaking = e.speakers.mapNotNull { it.identity?.value }.toSet(); render() } } }
                    runCatching { r.connect(t.getString("url"), t.getString("token")); r.localParticipant.setMicrophoneEnabled(onMic) }
                        .onFailure { Toast.makeText(a, "تعذّر الاتصال بسيرفر الصوت", Toast.LENGTH_SHORT).show(); lk = null }
                    connecting = false
                }
            }
        }
    }

    private fun micTake() = Api.pool.execute { val r = Api.call("mic_take", mapOf("room" to room)); a.runOnUiThread { if (!r.optBoolean("ok")) toast(r.optString("error")); poll() } }
    private fun micClick() {
        if (onMic) { Api.pool.execute { Api.call("mic_leave", mapOf("room" to room)); poll() }; return }
        if (ActivityCompat.checkSelfPermission(a, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(a, arrayOf(Manifest.permission.RECORD_AUDIO), 21); return }
        val sp = state.optJSONArray("speakers")?.length() ?: 0; val hands = state.optJSONArray("hands")?.length() ?: 0
        if (state.optBoolean("admin") || (sp < state.optInt("seats", 3) && hands == 0)) micTake()
        else Api.pool.execute { Api.call("hand", mapOf("room" to room)); poll() }
    }
    private fun toast(s: String) = Toast.makeText(a, s, Toast.LENGTH_SHORT).show()

    private fun users(): List<JSONObject> { val u = state.optJSONArray("users") ?: JSONArray(); return (0 until u.length()).map { u.getJSONObject(it) } }
    private fun pickUser(title: String, f: (JSONObject) -> Unit) {
        val l = users().filter { it.getInt("id") != state.optJSONObject("me")?.optInt("id") }
        if (l.isEmpty()) { toast("لا يوجد أحد آخر في الغرفة"); return }
        AlertDialog.Builder(a).setTitle(title).setItems(l.map { it.optString("name") }.toTypedArray()) { _, w -> f(l[w]) }.show()
    }
    private fun usersDialog() {
        val l = users(); val hands = state.optJSONArray("hands") ?: JSONArray()
        val names = l.map { u -> (if (u.optString("role") == "admin") "👑 " else "") + u.optString("name") + "  · Lv${u.optInt("level")}" +
            (if ((0 until hands.length()).any { hands.getJSONObject(it).getInt("id") == u.getInt("id") }) "  ✋" else "") }
        AlertDialog.Builder(a).setTitle("الحاضرون (${l.size})").setItems(names.toTypedArray()) { _, w -> userMenu(l[w]) }.show()
    }
    private fun userMenu(u: JSONObject) {
        val mine = u.getInt("id") == state.optJSONObject("me")?.optInt("id"); if (mine) return
        val opts = mutableListOf("🎁 إرسال هدية", "💰 تحويل كوينز")
        if (state.optBoolean("admin")) { opts += "🎙️ إعطاء المايك"; opts += "🔇 سحب المايك" }
        AlertDialog.Builder(a).setTitle(u.optString("name")).setItems(opts.toTypedArray()) { _, w -> when (opts[w]) {
            "🎁 إرسال هدية" -> giftTo(u)
            "💰 تحويل كوينز" -> { val e = EditText(a).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER; hint = "المبلغ" }
                AlertDialog.Builder(a).setTitle("تحويل إلى ${u.optString("name")}").setMessage("يُخصم ${100 - 65}% عمولة").setView(e).setPositiveButton("تحويل") { _, _ ->
                    Api.pool.execute { val r = Api.call("transfer", mapOf("to" to u.getInt("id"), "amount" to (e.text.toString().toIntOrNull() ?: 0)))
                        a.runOnUiThread { toast(if (r.optBoolean("ok")) "✔ وصل ${r.optInt("received")} كوينز" else r.optString("error")); poll() } } }.show() }
            "🎙️ إعطاء المايك" -> Api.pool.execute { Api.call("mic_give", mapOf("room" to room, "user" to u.getInt("id"))); poll() }
            else -> Api.pool.execute { Api.call("mic_give", mapOf("room" to room, "user" to u.getInt("id"), "kick" to 1)); poll() }
        } }.show()
    }
    private fun giftTo(u: JSONObject) {
        val g = state.optJSONArray("gifts") ?: JSONArray()
        val names = (0 until g.length()).map { val x = g.getJSONArray(it); "${x.getString(0)}  ${x.getString(1)} — ${x.getInt(2)} 💰" }
        AlertDialog.Builder(a).setTitle("🎁 هدية إلى ${u.optString("name")}  (رصيدك ${state.optJSONObject("me")?.optInt("coins")})").setItems(names.toTypedArray()) { _, w ->
            Api.pool.execute { val r = Api.call("gift", mapOf("to" to u.getInt("id"), "gift" to w, "room" to room)); a.runOnUiThread { if (!r.optBoolean("ok")) toast(r.optString("error")); poll(); onMsg() } } }.show()
    }
    private fun giftAnim(g: JSONObject) {
        val root = a.window.decorView as FrameLayout
        val v = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            addView(Ui.text(a, g.optString("gift").split(" ").first(), 110f).apply { gravity = Gravity.CENTER })
            addView(Ui.text(a, "${g.optString("sn")} ➜ ${g.optString("rn")}\n${g.optString("gift")}", 18f, Color.WHITE, true).apply { gravity = Gravity.CENTER
                setShadowLayer(8f, 0f, 0f, Color.BLACK) }) }
        root.addView(v, FrameLayout.LayoutParams(-1, -1)); v.scaleX = .2f; v.scaleY = .2f; v.alpha = 0f
        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(600).withEndAction {
            v.animate().translationY(-d(200).toFloat()).alpha(0f).setStartDelay(1600).setDuration(700).withEndAction { root.removeView(v) } }
        (a.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? Vibrator)?.vibrate(120)
    }
}
