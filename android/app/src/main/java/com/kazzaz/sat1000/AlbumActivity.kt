package com.kazzaz.sat1000

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import coil.load
import org.json.JSONArray
import org.json.JSONObject

/** 🎵 Tarab album page (premium style): cover + play all / shuffle on one side, numbered songs with durations
 *  in the middle, «now listening» and other albums on the other side. */
class AlbumActivity : AppCompatActivity() {
    private lateinit var tracks: List<Ch>
    private var group = ""
    private val dur = HashMap<String, Int>()
    private val rows = ArrayList<LinearLayout>()
    private lateinit var npImg: ImageView; private lateinit var npTitle: TextView; private lateinit var npInfo: TextView; private lateinit var totalTv: TextView
    private val NAVY = 0xFF0E1E3A.toInt(); private val CARD = 0xFF13284A.toInt(); private val CYAN = 0xFF38BDF8.toInt()
    private fun d(v: Float) = Ui.dp(this, v)
    private fun yt(u: String) = VInfo.ytId(u)
    private fun thumb(c: Ch) = yt(c.url)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" } ?: c.logo
    private fun fmt(s: Int) = if (s <= 0) "" else if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
    private fun card(r: Float = 18f) = GradientDrawable().apply { cornerRadius = d(r).toFloat(); setColor(CARD); setStroke(d(1f), 0x33D9B44A) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        group = intent.getStringExtra("group") ?: return finish()
        if (Repo.data.isEmpty()) try { Repo.loadCache(this) } catch (_: Throwable) {}
        tracks = (Repo.data["radio"] ?: emptyList()).filter { it.group == group && !it.virt }
        if (tracks.isEmpty()) { finish(); return }
        val title = Repo.groupLabel(this, group)
        val root = FrameLayout(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF12284A.toInt(), 0xFF0A1830.toInt(), 0xFF1A1440.toInt())) }
        val col = Ui.row(this, true).apply { setPadding(d(24f), d(14f), d(24f), d(10f)); gravity = Gravity.TOP }
        // top bar
        val top = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        top.addView(Ui.text(this, "SAT ", 30f, 0xFFE8C565.toInt(), true).apply { typeface = Ui.HEAVY })
        top.addView(Ui.text(this, "1000", 30f, CYAN, true).apply { typeface = Ui.HEAVY })
        top.addView(Ui.text(this, "   الرئيسية ◂ طرب ◂ ألبوم: $title", 17f, 0xFFE8C565.toInt(), true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, -2, 1f))
        val clock = Ui.text(this, "", 16f, 0xFFC9D1E3.toInt()); top.addView(clock)
        clock.post(object : Runnable { override fun run() { clock.text = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date()); clock.postDelayed(this, 30_000) } })
        col.addView(top)
        col.addView(View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0x00D9B44A, 0xAAD9B44A.toInt(), 0x00D9B44A)) }, LinearLayout.LayoutParams(-1, d(1.5f)).apply { setMargins(0, d(10f), 0, d(12f)) })

        val body = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.TOP }
        // ---- right side (RTL start): now listening + other albums
        val side = Ui.row(this, true).apply { gravity = Gravity.TOP }
        val np = Ui.row(this, true).apply { background = card(); setPadding(d(12f), d(12f), d(12f), d(12f)) }
        npImg = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; clipToOutline = true; background = card(12f) }
        np.addView(npImg, LinearLayout.LayoutParams(-1, d(130f)))
        npTitle = Ui.text(this, "", 15f, Color.WHITE, true).apply { maxLines = 2; setPadding(0, d(8f), 0, 0) }; np.addView(npTitle)
        npInfo = Ui.text(this, "", 13f, 0xFFE8C565.toInt()); np.addView(npInfo)
        side.addView(np)
        val others = (Repo.data["radio"] ?: emptyList()).filter { !it.virt && it.group != group }.groupBy { it.group }.entries
            .sortedByDescending { e -> e.key.split(" ").count { w -> w.length > 2 && title.contains(w) } }.take(4)
        if (others.isNotEmpty()) {
            val oc = Ui.row(this, true).apply { background = card(); setPadding(d(12f), d(10f), d(12f), d(10f)) }
            oc.addView(Ui.text(this, "ألبومات أخرى", 16f, 0xFFE8C565.toInt(), true))
            others.forEach { (g, l) ->
                val r = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; isFocusable = true; isClickable = true; setPadding(d(8f), d(6f), d(8f), d(6f))
                    background = Ui.focusBg(context, 0x22FFFFFF, 0x55D9B44A, Ui.GOLD, d(12f).toFloat())
                    setOnClickListener { startActivity(Intent(context, AlbumActivity::class.java).putExtra("group", g)); finish() } }
                r.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; clipToOutline = true; background = card(8f); load(thumb(l[0])) { size(160) } }, LinearLayout.LayoutParams(d(54f), d(40f)))
                val t = Ui.row(this, true).apply { setPadding(d(8f), 0, d(8f), 0) }
                t.addView(Ui.text(this, Repo.groupLabel(this, g), 14f, Color.WHITE, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                t.addView(Ui.text(this, "${l.size} أغنية", 12f, 0xFFAAB4C8.toInt()))
                r.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
                oc.addView(r, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(6f) })
            }
            side.addView(oc, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(12f) })
        }
        // ---- middle: numbered songs
        val mid = Ui.row(this, true).apply { background = card(); setPadding(d(12f), d(10f), d(12f), d(10f)) }
        val mh = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        mh.addView(Ui.text(this, "أغاني الألبوم (${tracks.size} أغنية)", 18f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        mid.addView(mh)
        val list = Ui.row(this, true)
        tracks.forEachIndexed { i, c ->
            val r = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; isFocusable = true; isClickable = true; setPadding(d(14f), d(10f), d(14f), d(10f))
                background = Ui.focusBg(context, 0x14FFFFFF, 0x3338BDF8, CYAN, d(12f).toFloat())
                setOnClickListener { playFrom(i, false) }
                setOnFocusChangeListener { _, f -> if (f) nowShow(c) } }
            r.addView(Ui.text(this, "%02d".format(i + 1), 18f, 0xFFE8C565.toInt(), true).apply { typeface = Ui.HEAVY })
            r.addView(Ui.text(this, c.clean.ifEmpty { c.name }, 17f, Color.WHITE, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(d(14f), 0, d(10f), 0) }, LinearLayout.LayoutParams(0, -2, 1f))
            r.addView(Ui.text(this, "", 15f, 0xFFC9D1E3.toInt()).apply { tag = "dur" })
            list.addView(r, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(6f) }); rows.add(r)
        }
        mid.addView(ScrollView(this).apply { isVerticalScrollBarEnabled = true; addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = d(6f) })
        // ---- left (RTL end): cover + buttons
        val left = Ui.row(this, true).apply { gravity = Gravity.CENTER_HORIZONTAL }
        left.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; clipToOutline = true
            background = GradientDrawable().apply { cornerRadius = d(16f).toFloat(); setColor(CARD); setStroke(d(2f), Ui.GOLD) }; setPadding(d(3f), d(3f), d(3f), d(3f))
            load(thumb(tracks[0])) { size(640) } }, LinearLayout.LayoutParams(-1, d(190f)))
        left.addView(Ui.text(this, title, 22f, 0xFFE8C565.toInt(), true).apply { gravity = Gravity.CENTER; typeface = Ui.HEAVY; maxLines = 2; setPadding(0, d(10f), 0, 0) })
        totalTv = Ui.text(this, "${tracks.size} أغنية", 13f, 0xFFC9D1E3.toInt()).apply { gravity = Gravity.CENTER }; left.addView(totalTv)
        fun big(t: String, gold: Boolean, f: () -> Unit) = Ui.text(this, t, 17f, if (gold) 0xFF2A1E05.toInt() else Color.WHITE, true).apply {
            gravity = Gravity.CENTER; isFocusable = true; isClickable = true; setPadding(d(10f), d(12f), d(10f), d(12f))
            background = if (gold) Ui.focusBg(context, 0xFFD9B04A.toInt(), 0xFFF6DD8C.toInt(), Color.WHITE, d(12f).toFloat()) else Ui.focusBg(context, CARD, 0x5538BDF8, CYAN, d(12f).toFloat())
            setOnClickListener { f() } }
        val playAll = big("▶  تشغيل الألبوم", true) { playFrom(0, false) }
        left.addView(playAll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(12f) })
        left.addView(big("🔀  تشغيل عشوائي", false) { playFrom(0, true) }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(8f) })
        left.addView(big("❤  إضافة للمفضلة", false) { var n = 0; tracks.forEach { if (!Repo.isFav(this, it.url)) { Repo.toggleFav(this, it); n++ } }
            android.widget.Toast.makeText(this, "❤ أُضيفت $n أغنية للمفضلة", android.widget.Toast.LENGTH_SHORT).show() }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(8f) })

        body.addView(side, LinearLayout.LayoutParams(0, -1, 0.95f))
        body.addView(mid, LinearLayout.LayoutParams(0, -1, 1.45f).apply { setMargins(d(14f), 0, d(14f), 0) })
        body.addView(left, LinearLayout.LayoutParams(0, -1, 0.95f))
        col.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        col.addView(Ui.text(this, "◀ ▶ تنقل     OK اختيار     BACK رجوع", 13f, 0xFFAAB4C8.toInt()).apply { gravity = Gravity.CENTER; setPadding(0, d(8f), 0, 0) })
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        nowShow(tracks[0]); playAll.requestFocus()
        loadDurations()
    }

    private fun nowShow(c: Ch) {
        npImg.load(thumb(c)) { size(480) }; npTitle.text = "♫ الآن: " + c.clean.ifEmpty { c.name }
        npInfo.text = dur[c.url]?.let { "⏱ " + fmt(it) } ?: ""
    }
    /** durations from YouTube (sapro/vinfo.php, cached on the site for 7 days) */
    private fun loadDurations() = Thread {
        tracks.take(80).forEachIndexed { i, c ->
            if (isFinishing) return@Thread
            val id = yt(c.url) ?: return@forEachIndexed
            val s = try { JSONObject(Repo.httpGet("https://kazzaz.site/sapro/vinfo.php?id=$id")).optInt("dur") } catch (_: Exception) { 0 }
            if (s > 0) { dur[c.url] = s; runOnUiThread { rows.getOrNull(i)?.findViewWithTag<TextView>("dur")?.text = fmt(s)
                val tot = dur.values.sum(); totalTv.text = "${tracks.size} أغنية  •  مدة الألبوم: ${fmt(tot)}" } }
        }
    }.start()

    private fun playFrom(i: Int, shuffle: Boolean) {
        val order = if (shuffle) tracks.shuffled() else tracks
        val a = JSONArray(); order.forEach { c -> a.put(JSONObject().put("u", c.url).put("n", c.clean.ifEmpty { c.name }).put("l", c.logo).put("q", c.quality)
            .put("g", Repo.groupLabel(this, c.group)).put("s", "radio").put("t", c.clean.ifEmpty { c.name })) }
        Repo.recordPlay(this, order[if (shuffle) 0 else i])
        startActivity(Intent(this, PlayerActivity::class.java).putExtra("list", a.toString()).putExtra("idx", if (shuffle) 0 else i))
    }
    override fun onKeyDown(k: Int, e: KeyEvent?): Boolean { if (k == KeyEvent.KEYCODE_BACK) { finish(); return true }; return super.onKeyDown(k, e) }
}
