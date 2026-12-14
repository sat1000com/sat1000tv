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
        val bottom = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(d(6), d(6), d(6), d(6)) }
        val img = Ui.text(this, "📷", 24f).apply { setPadding(d(8), 0, d(8), 0); setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 5) } }
        val input = EditText(this).apply { hint = "اكتب رسالة"; maxLines = 5; setPadding(d(16), d(10), d(16), d(10)); background = Ui.round(Color.WHITE, d(24).toFloat()) }
        val send = Ui.text(this, "➤", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER; rotation = 180f; background = Ui.round(Ui.green, d(24).toFloat()) }
        bottom.addView(img); bottom.addView(input, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = d(6) }); bottom.addView(send, LinearLayout.LayoutParams(d(48), d(48)))
        col.addView(bottom)
        setContentView(col)
        send.setOnClickListener {
            val t = input.text.toString().trim(); if (t.isEmpty()) return@setOnClickListener
            input.setText("")
            Api.pool.execute { val r = Api.call("send", mapOf("to" to to, "room" to room, "body" to t))
                runOnUiThread { if (!r.optBoolean("ok")) { input.setText(t); toast(r.optString("error")) } else load() } }
        }
    }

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
        val uri = data?.data ?: return; if (rc != 5 || res != RESULT_OK) return
        toast("جاري إرسال الصورة...")
        Api.pool.execute {
            val bytes = runCatching {
                val raw = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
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
            if (m.optString("body").isNotEmpty()) b.addView(Ui.text(c, m.optString("body"), 16f).apply { setTextIsSelectable(true) })
            b.addView(Ui.text(c, Ui.time(m.optLong("at")) + if (mine && room == 0) (if (m.optInt("seen") == 1) "  ✓✓" else "  ✓") else "", 10f, Color.GRAY).apply { gravity = Gravity.END })
            row.addView(b, LinearLayout.LayoutParams(-2, -2).apply { if (mine) marginEnd = d(60) else marginStart = d(60) })
        }
    }
}
