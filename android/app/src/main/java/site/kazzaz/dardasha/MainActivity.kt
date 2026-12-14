package site.kazzaz.dardasha

import android.Manifest
import android.app.*
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.recyclerview.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private var tab = 0
    private var items = listOf<JSONObject>()
    private lateinit var list: RecyclerView
    private lateinit var search: EditText
    private lateinit var empty: TextView
    private val tabViews = mutableListOf<TextView>()
    private val h = Handler(Looper.getMainLooper())
    private var lastUnread = -1
    private val tick = object : Runnable { override fun run() { refresh(); h.postDelayed(this, 5000) } }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Api.load(this)
        val d = { v: Int -> Ui.dp(this, v) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE) }
        val top = Ui.bar(this, "دردشة بلدنا", "أهلاً ${Api.myName}")
        top.addView(Ui.text(this, "⋮", 26f, Color.WHITE, true).apply { setPadding(d(12), 0, d(4), 0); setOnClickListener { menu(it) } })
        col.addView(top)
        val tabs = LinearLayout(this).apply { setBackgroundColor(Ui.green) }
        listOf("المحادثات", "الغرف", "الأعضاء").forEachIndexed { i, n ->
            val t = Ui.text(this, n, 15f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, d(10), 0, d(12)); setOnClickListener { select(i) } }
            tabViews += t; tabs.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        col.addView(tabs)
        search = EditText(this).apply { hint = "🔍 ابحث عن عضو"; visibility = View.GONE; setPadding(d(14), d(10), d(14), d(10))
            background = Ui.round(Color.parseColor("#F0F2F1"), d(22).toFloat()); setSingleLine()
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(e: android.text.Editable?) { refresh() }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {} }) }
        col.addView(search, LinearLayout.LayoutParams(-1, -2).apply { setMargins(d(10), d(8), d(10), d(4)) })
        val frame = FrameLayout(this)
        list = RecyclerView(this).apply { layoutManager = LinearLayoutManager(this@MainActivity); adapter = Ad() }
        empty = Ui.text(this, "", 15f, Color.GRAY).apply { gravity = Gravity.CENTER }
        frame.addView(list, -1, -1); frame.addView(empty, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        col.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(col)
        select(0)
        if (Build.VERSION.SDK_INT >= 33) ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        loadConfig()
    }

    override fun onResume() { super.onResume(); h.post(tick) }
    override fun onPause() { super.onPause(); h.removeCallbacks(tick) }

    private fun select(i: Int) {
        tab = i; tabViews.forEachIndexed { j, t -> t.alpha = if (j == i) 1f else .6f; t.setBackgroundColor(if (j == i) Color.parseColor("#09693A") else Color.TRANSPARENT) }
        search.visibility = if (i == 2) View.VISIBLE else View.GONE
        items = emptyList(); list.adapter?.notifyDataSetChanged(); empty.text = "جاري التحميل..."; refresh()
    }

    private fun refresh() {
        val t = tab
        Api.pool.execute {
            val r = when (t) { 0 -> Api.call("chats"); 1 -> Api.call("rooms"); else -> Api.call("users", mapOf("q" to search.text.toString())) }
            val key = listOf("chats", "rooms", "users")[t]
            runOnUiThread {
                if (r.optString("error") == "auth") { logout(); return@runOnUiThread }
                if (t != tab) return@runOnUiThread
                val a = r.optJSONArray(key) ?: JSONArray()
                items = (0 until a.length()).map { a.getJSONObject(it) }
                list.adapter?.notifyDataSetChanged()
                empty.text = if (!r.optBoolean("ok")) r.optString("error") else if (items.isEmpty()) listOf("لا توجد محادثات بعد\nابدأ من تبويب الأعضاء", "لا توجد غرف", "لا يوجد أعضاء")[t] else ""
                if (t == 0) notifyUnread(items.sumOf { it.optInt("unread") }, items.firstOrNull { it.optInt("unread") > 0 })
            }
        }
    }

    private fun notifyUnread(n: Int, from: JSONObject?) {
        if (lastUnread in 0 until n && from != null) {
            val nm = getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("m", "الرسائل", NotificationManager.IMPORTANCE_HIGH))
            val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            runCatching { nm.notify(1, NotificationCompat.Builder(this, "m").setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(from.optString("name")).setContentText(from.optString("last")).setContentIntent(pi).setAutoCancel(true).build()) }
        }
        lastUnread = n
    }

    private fun loadConfig() = Api.pool.execute {
        val c = Api.call("config"); if (!c.optBoolean("ok")) return@execute
        Api.cfg = c
        runOnUiThread {
            val p = getSharedPreferences("dd", 0)
            if (c.optString("notice").isNotBlank() && p.getString("nid", "") != c.optString("notice_id")) {
                p.edit().putString("nid", c.optString("notice_id")).apply()
                AlertDialog.Builder(this).setTitle("📢 إعلان").setMessage(c.optString("notice")).setPositiveButton("حسناً", null).show()
            }
            if ((c.optString("ver_code").toIntOrNull() ?: 0) > BuildConfig.VERSION_CODE) {
                val b = AlertDialog.Builder(this).setTitle("تحديث جديد ${c.optString("ver_name")}").setMessage(c.optString("changelog").ifBlank { "يتوفر إصدار جديد" })
                    .setPositiveButton("تحديث") { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.optString("apk")))) }
                if (c.optString("force") == "1") b.setCancelable(false) else b.setNegativeButton("لاحقاً", null)
                b.show()
            }
        }
    }

    private fun menu(v: View) {
        PopupMenu(this, v).apply {
            menu.add("تغيير اسمي"); menu.add("تسجيل الخروج")
            setOnMenuItemClickListener {
                if (it.title == "تسجيل الخروج") logout() else {
                    val e = EditText(this@MainActivity).apply { setText(Api.myName) }
                    AlertDialog.Builder(this@MainActivity).setTitle("الاسم").setView(e).setPositiveButton("حفظ") { _, _ ->
                        val n = e.text.toString(); Api.pool.execute { if (Api.call("rename", mapOf("name" to n)).optBoolean("ok")) { Api.myName = n; Api.save(this@MainActivity) } }
                    }.show()
                }; true
            }; show()
        }
    }

    private fun logout() { Api.token = ""; Api.save(this); startActivity(Intent(this, LoginActivity::class.java)); finish() }

    inner class Ad : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = items.size
        override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
            val d = { v: Int -> Ui.dp(this@MainActivity, v) }
            val row = LinearLayout(p.context).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(d(14), d(10), d(14), d(10)); layoutParams = RecyclerView.LayoutParams(-1, -2)
                val out = android.util.TypedValue(); context.theme.resolveAttribute(android.R.attr.selectableItemBackground, out, true); setBackgroundResource(out.resourceId) }
            return object : RecyclerView.ViewHolder(row) {}
        }
        override fun onBindViewHolder(vh: RecyclerView.ViewHolder, i: Int) {
            val c = this@MainActivity; val d = { v: Int -> Ui.dp(c, v) }
            val o = items[i]; val row = vh.itemView as LinearLayout; row.removeAllViews()
            val name = o.optString("name")
            row.addView(if (tab == 1) Ui.text(c, "#", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = Ui.round(Ui.green, d(23).toFloat()); layoutParams = LinearLayout.LayoutParams(d(46), d(46)) } else Ui.avatar(c, name))
            val mid = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(d(12), 0, d(8), 0) }
            mid.addView(Ui.text(c, name + if (o.optBoolean("online")) "  🟢" else "", 16f, bold = true))
            val sub = when (tab) { 0 -> o.optString("last"); 1 -> o.optString("descr").ifBlank { "غرفة عامة" }; else -> if (o.optBoolean("online")) "متصل الآن" else "" }
            if (sub.isNotEmpty()) mid.addView(Ui.text(c, sub, 13f, Color.GRAY).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            row.addView(mid, LinearLayout.LayoutParams(0, -2, 1f))
            if (tab == 0) {
                val right = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
                right.addView(Ui.text(c, Ui.time(o.optLong("at")), 11f, Color.GRAY))
                if (o.optInt("unread") > 0) right.addView(Ui.text(c, o.optInt("unread").toString(), 12f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = Ui.round(Ui.green, d(11).toFloat()); minWidth = d(22); setPadding(d(4), d(2), d(4), d(2)) })
                row.addView(right)
            }
            row.setOnClickListener {
                startActivity(Intent(c, ChatActivity::class.java).putExtra("name", name)
                    .putExtra(if (tab == 1) "room" else "to", o.optInt("id")))
            }
        }
    }
}
