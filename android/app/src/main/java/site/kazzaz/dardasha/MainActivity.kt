package site.kazzaz.dardasha

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.text.InputType
import android.view.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

class MainActivity : AppCompatActivity() {
    private var tab = 0
    private var items = listOf<JSONObject>()
    private lateinit var list: RecyclerView
    private lateinit var empty: TextView
    private lateinit var fab: TextView
    private val tabViews = mutableListOf<TextView>()
    private val h = Handler(Looper.getMainLooper())
    private var filter = ""
    private val tick = object : Runnable { override fun run() { refresh(); h.postDelayed(this, 5000) } }
    private fun d(v: Int) = Ui.dp(this, v)

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Api.load(this); Ui.applyTheme(this)
        val root = FrameLayout(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(if (Ui.dark) Ui.chatBg else Color.WHITE) }
        val top = LinearLayout(this).apply { background = Ui.stripes(this@MainActivity); gravity = Gravity.CENTER_VERTICAL; setPadding(d(16), d(14), d(10), d(6)) }
        top.addView(LinearLayout(this).apply { orientation = LinearLayout.VERTICAL
            addView(Ui.text(context, "دردشة بلدنا", 21f, Color.WHITE, true))
            addView(Ui.text(context, "بيتك وأهلك · نسخة تجريبية", 11f, Color.parseColor("#CFEBDB"))) }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(Ui.text(this, "🔍", 20f, Color.WHITE).apply { setPadding(d(10), 0, d(10), 0); setOnClickListener { search() } })
        top.addView(Ui.text(this, "⋮", 24f, Color.WHITE, true).apply { setPadding(d(10), 0, d(6), 0); setOnClickListener { menu(it) } })
        col.addView(top)
        val tabs = LinearLayout(this).apply { if (Ui.modern) background = Ui.grad("#3A1C71", "#6A2C91") else setBackgroundColor(Ui.green) }
        window.statusBarColor = Ui.stripeA
        listOf("الدردشات", "الحالات", "الغرف").forEachIndexed { i, n ->
            val t = Ui.text(this, n, 15f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, d(12), 0, d(12)); setOnClickListener { select(i) } }
            tabViews += t; tabs.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        col.addView(tabs)
        if (!Ui.modern) col.addView(Ui.flag(this, 6))
        val frame = FrameLayout(this)
        list = RecyclerView(this).apply { layoutManager = LinearLayoutManager(this@MainActivity); adapter = Ad() }
        empty = Ui.text(this, "", 15f, Color.GRAY).apply { gravity = Gravity.CENTER; setPadding(d(30), 0, d(30), 0) }
        frame.addView(list, -1, -1); frame.addView(empty, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        col.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(col, -1, -1)
        fab = Ui.text(this, "💬", 24f, Color.WHITE).apply { gravity = Gravity.CENTER; elevation = d(6).toFloat()
            background = if (Ui.modern) Ui.grad("#7C4DFF", "#FF4D8D", r = d(29).toFloat()) else GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Ui.green); setStroke(d(3), Ui.gold) }; setOnClickListener { fabClick() } }
        root.addView(fab, FrameLayout.LayoutParams(d(58), d(58), Gravity.BOTTOM or Gravity.START).apply { setMargins(d(18), 0, d(18), d(22)) })
        setContentView(root)
        select(0)
        if (Build.VERSION.SDK_INT >= 33) ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        MsgService.start(this)
    }

    override fun onResume() { super.onResume(); h.post(tick) }
    override fun onPause() { super.onPause(); h.removeCallbacks(tick) }

    private fun select(i: Int) {
        tab = i; filter = ""
        tabViews.forEachIndexed { j, t -> t.alpha = if (j == i) 1f else .65f
            t.background = if (j == i && Ui.modern) Ui.round(Color.parseColor("#33FFFFFF"), d(18).toFloat()) else if (j == i) GradientDrawable().apply { setColor(Ui.green); setStroke(0, 0) }.let { android.graphics.drawable.LayerDrawable(arrayOf(it,
                GradientDrawable().apply { setColor(Color.WHITE) })).apply { setLayerInset(1, 0, d(44), 0, 0) } } else null }
        fab.text = listOf("💬", "📷", "#")[i]
        items = emptyList(); list.adapter?.notifyDataSetChanged(); empty.text = "جاري التحميل..."; refresh()
    }

    private fun refresh() {
        val t = tab
        Api.pool.execute {
            val r = when (t) { 0 -> Api.call("chats"); 1 -> Api.call("statuses"); else -> Api.call("rooms") }
            runOnUiThread {
                if (r.optString("error") == "auth") { logout(); return@runOnUiThread }
                if (t != tab) return@runOnUiThread
                var l = (r.optJSONArray(listOf("chats", "statuses", "rooms")[t]) ?: JSONArray()).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
                if (t == 1) l = l.groupBy { it.getInt("user") }.map { (_, v) -> JSONObject(v.first().toString()).put("count", v.size).put("all", JSONArray(v.map { it.toString() })) }
                if (filter.isNotEmpty()) l = l.filter { it.optString("name").contains(filter) }
                items = l; list.adapter?.notifyDataSetChanged()
                empty.text = if (!r.optBoolean("ok")) r.optString("error") else if (items.isEmpty()) listOf("لا توجد دردشات بعد\nاضغط 💬 لبدء دردشة جديدة", "لا توجد حالات\nاضغط 📷 لإضافة حالتك", "لا توجد غرف")[t] else ""
            }
        }
    }

    private fun search() {
        val e = EditText(this).apply { hint = "بحث بالاسم"; setText(filter) }
        AlertDialog.Builder(this).setView(e).setPositiveButton("بحث") { _, _ -> filter = e.text.toString().trim(); refresh() }.setNegativeButton("إلغاء", null).show()
    }

    private fun fabClick() = when (tab) {
        0 -> newChat()
        1 -> AlertDialog.Builder(this).setItems(arrayOf("✏️ حالة نصية", "🖼️ حالة بصورة")) { _, w -> if (w == 0) textStatus() else startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 11) }.show()
        else -> select(2)
    }

    private fun newChat() {
        Api.pool.execute {
            val r = Api.call("users"); val a = r.optJSONArray("users") ?: JSONArray()
            val us = (0 until a.length()).map { a.getJSONObject(it) }
            runOnUiThread {
                if (us.isEmpty()) { Toast.makeText(this, "لا يوجد أعضاء آخرون بعد", Toast.LENGTH_SHORT).show(); return@runOnUiThread }
                AlertDialog.Builder(this).setTitle("اختر جهة اتصال").setItems(us.map { (if (it.optBoolean("online")) "🟢 " else "") + it.optString("name") }.toTypedArray()) { _, w ->
                    startActivity(Intent(this, ChatActivity::class.java).putExtra("to", us[w].getInt("id")).putExtra("name", us[w].optString("name"))) }.show()
            }
        }
    }

    private val COLORS = listOf("#007A3D", "#000000", "#CE1126", "#5C6BC0", "#C2185B", "#F57C00", "#6D4C41", "#00838F", "#7B1FA2")
    private fun textStatus() {
        val e = EditText(this).apply { hint = "اكتب حالتك"; minLines = 3; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE }
        AlertDialog.Builder(this).setTitle("حالة جديدة").setView(e).setPositiveButton("نشر") { _, _ ->
            val t = e.text.toString(); Api.pool.execute { val r = Api.call("status_add", mapOf("body" to t, "color" to COLORS.random()))
                runOnUiThread { if (r.optBoolean("ok")) refresh() else Toast.makeText(this, r.optString("error"), Toast.LENGTH_SHORT).show() } } }.show()
    }
    @Deprecated("") override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        val uri = data?.data ?: return; if (rc != 11 || res != RESULT_OK) return
        Api.pool.execute {
            val bytes = runCatching { val raw = contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(raw, 0, raw.size, o)
                var sm = 1; while (o.outWidth / sm > 1400) sm *= 2
                ByteArrayOutputStream().also { BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sm }).compress(Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray() }.getOrNull() ?: return@execute
            val r = Api.sendFile(0, 0, "img", "s.jpg", "image/jpeg", bytes, "status_add")
            runOnUiThread { if (r.optBoolean("ok")) refresh() else Toast.makeText(this, r.optString("error"), Toast.LENGTH_SHORT).show() }
        }
    }

    private fun viewStatus(o: JSONObject) {
        val all = o.getJSONArray("all"); var i = all.length() - 1
        val dlg = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val box = FrameLayout(this)
        val img = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        val txt = Ui.text(this, "", 26f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(d(30), 0, d(30), 0) }
        val head = Ui.text(this, "", 15f, Color.WHITE, true).apply { setPadding(d(16), d(20), d(16), d(10)); setBackgroundColor(Color.parseColor("#55000000")) }
        box.addView(img, -1, -1); box.addView(txt, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER)); box.addView(head, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        fun showOne() { val s = JSONObject(all.getString(i))
            head.text = "${s.optString("name")} · ${Ui.time(s.optLong("at"))}   (${all.length() - i}/${all.length()})"
            if (s.optString("img").isNotEmpty()) { box.setBackgroundColor(Color.BLACK); img.visibility = View.VISIBLE; Api.image(img, s.optString("img")) } else { img.visibility = View.GONE; box.setBackgroundColor(runCatching { Color.parseColor(s.optString("color")) }.getOrDefault(Ui.green)) }
            txt.text = s.optString("body") }
        box.setOnClickListener { if (i > 0) { i--; showOne() } else dlg.dismiss() }
        showOne(); dlg.setContentView(box); dlg.show()
        val auto = object : Runnable { override fun run() { if (!dlg.isShowing) return; if (i > 0) { i--; showOne(); h.postDelayed(this, 5000) } else dlg.dismiss() } }
        h.postDelayed(auto, 5000)
    }

    private fun menu(v: View) {
        PopupMenu(this, v).apply {
            menu.add("🎨 الستايل"); menu.add("تغيير اسمي"); menu.add("تغيير النبذة"); menu.add("تسجيل الخروج")
            setOnMenuItemClickListener {
                when (it.title) {
                    "تسجيل الخروج" -> logout()
                    "🎨 الستايل" -> AlertDialog.Builder(this@MainActivity).setTitle("اختر الستايل").setSingleChoiceItems(Ui.THEMES.toTypedArray(), Ui.theme) { dl, w ->
                        getSharedPreferences("dd", 0).edit().putInt("theme", w).apply(); dl.dismiss(); recreate() }.show()
                    else -> { val about = it.title == "تغيير النبذة"; val e = EditText(this@MainActivity).apply { setText(if (about) "متاح" else Api.myName) }
                        AlertDialog.Builder(this@MainActivity).setTitle(it.title).setView(e).setPositiveButton("حفظ") { _, _ ->
                            val n = e.text.toString(); Api.pool.execute { if (Api.call(if (about) "about" else "rename", mapOf((if (about) "about" else "name") to n)).optBoolean("ok") && !about) { Api.myName = n; Api.save(this@MainActivity) } }
                        }.show() }
                }; true
            }; show()
        }
    }

    private fun logout() { stopService(Intent(this, MsgService::class.java)); Api.token = ""; Api.save(this); startActivity(Intent(this, LoginActivity::class.java)); finish() }

    inner class Ad : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = items.size
        override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
            val row = LinearLayout(p.context).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(d(14), d(11), d(14), d(11)); layoutParams = RecyclerView.LayoutParams(-1, -2)
                val out = android.util.TypedValue(); context.theme.resolveAttribute(android.R.attr.selectableItemBackground, out, true); setBackgroundResource(out.resourceId) }
            return object : RecyclerView.ViewHolder(row) {}
        }
        override fun onBindViewHolder(vh: RecyclerView.ViewHolder, i: Int) {
            val c = this@MainActivity; val o = items[i]; val row = vh.itemView as LinearLayout; row.removeAllViews()
            val name = o.optString("name")
            val av: View = when (tab) {
                1 -> Ui.avatar(c, name, 52).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#8E9BA8")); setStroke(d(3), Ui.red) } }
                2 -> Ui.text(c, "#", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Ui.green) }; layoutParams = LinearLayout.LayoutParams(d(50), d(50)) }
                else -> Ui.avatar(c, name, 50).apply { if (Ui.modern) background = Ui.grad("#00E5FF", "#7C4DFF", "#FF4D8D", r = d(25).toFloat()) }
            }
            row.addView(av)
            val mid = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(d(14), 0, d(8), 0) }
            mid.addView(Ui.text(c, name, 16.5f, if (Ui.dark) Ui.ink else Color.parseColor("#111B21"), true))
            val sub = when (tab) { 0 -> o.optString("last"); 1 -> "${o.optInt("count")} حالة · ${Ui.time(o.optLong("at"))}"; else -> o.optString("descr").ifBlank { "غرفة عامة" } }
            mid.addView(Ui.text(c, sub, 14f, if (Ui.modern) Color.parseColor("#9C93C9") else Color.parseColor("#667781")).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            row.addView(mid, LinearLayout.LayoutParams(0, -2, 1f))
            if (tab == 0) {
                val un = o.optInt("unread")
                val right = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
                right.addView(Ui.text(c, Ui.time(o.optLong("at")), 12f, if (un > 0) Ui.gold else Color.parseColor("#667781")))
                if (un > 0) right.addView(Ui.text(c, un.toString(), 12f, Color.WHITE, true).apply { gravity = Gravity.CENTER; minWidth = d(22)
                    background = if (Ui.modern) Ui.grad("#FF4D8D", "#7C4DFF", r = d(11).toFloat()) else Ui.round(Ui.green, d(11).toFloat()); setPadding(d(5), d(2), d(5), d(2)) }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = d(4) })
                row.addView(right)
            }
            row.setOnClickListener {
                if (tab == 1) viewStatus(o)
                else startActivity(Intent(c, ChatActivity::class.java).putExtra("name", name).putExtra("descr", o.optString("descr")).putExtra(if (tab == 2) "room" else "to", o.optInt("id")))
            }
        }
    }
}
