package com.kazzaz.sat1000

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import coil.load
import org.json.JSONArray
import org.json.JSONObject

/** 🎞 «دمج الأقسام الذكي»: one series with all its parts — parts on the side, a big banner with «continue watching»,
 *  and rows of large episode cards (this part, the next part, a suggestion). */
class SeriesActivity : AppCompatActivity() {
    private data class Part(val key: String, val label: String, val eps: List<Ch>)
    private lateinit var parts: List<Part>
    private var sug: List<Part> = emptyList()
    private var title = ""; private var active = 0
    private lateinit var side: LinearLayout; private lateinit var main: LinearLayout
    private val CARD = 0xFF141C35.toInt(); private val GOLD = 0xFFF5B942.toInt()
    private fun d(v: Float) = Ui.dp(this, v)
    private fun thumb(c: Ch) = VInfo.ytId(c.url)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" } ?: c.logo
    private val EP = Regex("(?:الحلقة|حلقة|Ep(?:isode)?\\.?|E)\\s*(\\d{1,4})", RegexOption.IGNORE_CASE)
    private fun epn(c: Ch) = EP.find(c.name)?.groupValues?.get(1)?.toIntOrNull()
    private fun sorted(l: List<Ch>): List<Ch> { val withN = l.map { it to epn(it) }; return if (withN.count { it.second != null } >= l.size / 2) withN.sortedBy { it.second ?: Int.MAX_VALUE }.map { it.first } else l }
    private fun frac(u: String): Float { val sp = getSharedPreferences("resume", MODE_PRIVATE); val p = sp.getLong(u, 0L); val dd = sp.getLong("$u#d", 0L); return if (p > 0 && dd > 0) (p.toFloat() / dd).coerceIn(0.02f, 1f) else 0f }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Repo.data.isEmpty()) try { Repo.loadCache(this) } catch (_: Throwable) {}
        val all = (Repo.data["series"] ?: emptyList()).filter { !it.virt }
        val byG = all.groupBy { it.group }
        val parent = intent.getStringExtra("parent"); val group = intent.getStringExtra("group")
        parts = if (parent != null) { title = parent
            byG.filterKeys { Repo.groupLabel(this, it).startsWith("$parent / ") }.map { (g, l) -> Part(g, Repo.groupLabel(this, g).substringAfter(" / ").trim(), sorted(l)) }
        } else { val g = group ?: return finish(); title = Repo.groupLabel(this, g); listOf(Part(g, title, sorted(byG[g] ?: emptyList()))) }
        if (parts.isEmpty() || parts.all { it.eps.isEmpty() }) { finish(); return }
        val mine = parts.map { it.key }.toSet()
        sug = byG.filterKeys { it !in mine && !Repo.groupLabel(this, it).contains(" / ") }.entries.shuffled().take(3).map { (g, l) -> Part(g, Repo.groupLabel(this, g), sorted(l)) }
        // last watched part opens first
        val last = Repo.getStr(this, "lastUrl_series"); parts.indexOfFirst { p -> p.eps.any { it.url == last } }.let { if (it >= 0) active = it }

        val root = FrameLayout(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TR_BL, intArrayOf(0xFF162247.toInt(), 0xFF070B1A.toInt(), 0xFF0B1024.toInt())) }
        val col = Ui.row(this, true)
        // top bar
        val top = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(d(22f), d(10f), d(22f), d(10f)); background = GradientDrawable().apply { setColor(0xE00B1024.toInt()) } }
        val brand = Ui.row(this, true)
        brand.addView(Ui.text(this, "SAT 1000", 26f, GOLD, true).apply { typeface = Ui.HEAVY })
        brand.addView(Ui.text(this, "4K UHD", 11f, GOLD, true))
        top.addView(brand)
        val mid = Ui.row(this, true).apply { gravity = Gravity.CENTER; setPadding(d(16f), 0, d(16f), 0) }
        mid.addView(Ui.text(this, "✦ دمج الأقسام الذكي • Smart Merged Sections", 13f, GOLD, true).apply { setPadding(d(14f), d(4f), d(14f), d(4f))
            background = GradientDrawable().apply { cornerRadius = d(12f).toFloat(); setColor(0x22F5B942); setStroke(d(1f), 0x88F5B942.toInt()) } })
        mid.addView(Ui.text(this, "🏠 الرئيسية • الأقسام المدمجة • $title", 13f, 0xFFC9D1E3.toInt()).apply { setPadding(0, d(4f), 0, 0); maxLines = 1 })
        top.addView(mid, LinearLayout.LayoutParams(0, -2, 1f))
        val clock = Ui.text(this, "", 18f, Color.WHITE, true); top.addView(clock)
        clock.post(object : Runnable { override fun run() { clock.text = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date()); clock.postDelayed(this, 30_000) } })
        col.addView(top)
        val body = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; gravity = Gravity.TOP }
        side = Ui.row(this, true).apply { setPadding(d(12f), d(14f), d(12f), d(14f)); background = GradientDrawable().apply { setColor(0xEB0F162D.toInt()) } }
        body.addView(ScrollView(this).apply { addView(side) }, LinearLayout.LayoutParams(d(250f), -1))
        main = Ui.row(this, true).apply { setPadding(d(22f), d(14f), d(22f), d(14f)) }
        body.addView(ScrollView(this).apply { addView(main) }, LinearLayout.LayoutParams(0, -1, 1f))
        col.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        render(true)
    }

    private fun render(focusResume: Boolean) {
        val p = parts[active]
        // ---- side: merged sections
        side.removeAllViews()
        side.addView(Ui.text(this, "📂  الأقسام المدمجة", 17f, Color.WHITE, true).apply { setPadding(d(6f), 0, d(6f), d(10f)) })
        (parts.mapIndexed { i, x -> Triple(x, i, true) } + sug.map { Triple(it, -1, false) }).forEach { (x, i, own) ->
            val on = i == active
            val r = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; isFocusable = true; isClickable = true; setPadding(d(12f), d(10f), d(12f), d(10f))
                background = if (on) Ui.focusBg(context, 0x29F5B942, 0x55F5B942, GOLD, d(12f).toFloat()) else Ui.focusBg(context, 0x00000000, 0x22FFFFFF, GOLD, d(12f).toFloat())
                setOnClickListener { if (own) { active = i; render(false) } else startActivity(Intent(context, SeriesActivity::class.java).putExtra("group", x.key)) } }
            r.addView(Ui.text(this, if (on) "▶" else "📁", 16f, if (on) GOLD else 0xFFAAB4C8.toInt()))
            val t = Ui.row(this, true).apply { setPadding(d(10f), 0, d(10f), 0) }
            t.addView(Ui.text(this, x.label, 15f, Color.WHITE, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            t.addView(Ui.text(this, "(${x.eps.size} حلقة)" + if (!own) " • مقترح لك" else "", 12f, 0xFF94A3B8.toInt()))
            r.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
            if (on) r.addView(Ui.text(this, "نشط", 11f, 0xFF070B1A.toInt(), true).apply { setPadding(d(8f), d(2f), d(8f), d(2f)); background = Ui.round(GOLD, d(6f).toFloat()) })
            side.addView(r, LinearLayout.LayoutParams(-1, -2).apply { topMargin = d(6f) })
        }
        // ---- main
        main.removeAllViews()
        val full = if (parts.size > 1) "$title - ${p.label}" else title
        main.addView(Ui.text(this, "$full • ${p.eps.size} حلقة", 24f, Color.WHITE, true).apply { typeface = Ui.HEAVY; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        // hero banner
        val resumeIdx = p.eps.indexOfFirst { it.url == Repo.getStr(this, "lastUrl_series") }.let { if (it >= 0) it else p.eps.indexOfFirst { e -> frac(e.url) in 0.02f..0.95f } }
        val hero = FrameLayout(this).apply { clipToOutline = true; background = GradientDrawable().apply { cornerRadius = d(16f).toFloat(); setColor(CARD); setStroke(d(1f), 0x55F5B942) } }
        hero.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; load(thumb(p.eps[maxOf(0, resumeIdx)])) { size(1280) } }, FrameLayout.LayoutParams(-1, -1))
        hero.addView(View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT, intArrayOf(0xF20B1024.toInt(), 0xCC0B1024.toInt(), 0x330B1024)) }, FrameLayout.LayoutParams(-1, -1))
        val hc = Ui.row(this, true).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(d(26f), d(20f), d(26f), d(20f)); gravity = Gravity.CENTER_VERTICAL or Gravity.START }
        hc.addView(Ui.text(this, "$full • ${p.eps.size} حلقة", 22f, Color.WHITE, true).apply { typeface = Ui.HEAVY; maxLines = 2 })
        val meta = if (resumeIdx >= 0) "متابعة المشاهدة: الحلقة ${resumeIdx + 1} (${(frac(p.eps[resumeIdx].url) * 100).toInt()}% مكتمل)" else "جاهز للمشاهدة • ${p.eps.size} حلقة"
        hc.addView(Ui.text(this, meta, 14f, 0xFFE8C565.toInt()).apply { setPadding(0, d(6f), 0, d(10f)) })
        val acts = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL }
        fun btn(t: String, primary: Boolean, f: () -> Unit) = Ui.text(this, t, 15f, if (primary) 0xFF0B1024.toInt() else Color.WHITE, true).apply {
            isFocusable = true; isClickable = true; gravity = Gravity.CENTER; setPadding(d(20f), d(10f), d(20f), d(10f))
            background = if (primary) Ui.focusBg(context, Color.WHITE, GOLD, GOLD, d(10f).toFloat()) else Ui.focusBg(context, 0x22FFFFFF, 0x55F5B942, GOLD, d(10f).toFloat()); setOnClickListener { f() } }
        val resumeBtn = btn(if (resumeIdx >= 0) "▶ استئناف المشاهدة" else "▶ مشاهدة من الحلقة 1", true) { play(p, maxOf(0, resumeIdx)) }
        acts.addView(resumeBtn)
        if (resumeIdx > 0) acts.addView(btn("⏮ من البداية", false) { play(p, 0) }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = d(10f) })
        if (parts.size > 1) acts.addView(btn("📂 الجزء التالي", false) { active = (active + 1) % parts.size; render(true) }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = d(10f) })
        hc.addView(acts)
        hero.addView(hc, FrameLayout.LayoutParams(-1, -1))
        main.addView(hero, LinearLayout.LayoutParams(-1, d(220f)).apply { topMargin = d(12f) })
        // rows
        row("حلقات ${p.label} (${p.eps.size} حلقة)", "شاهد الآن • تصفح كل الحلقات في صف واحد", p, maxOf(0, resumeIdx))
        if (parts.size > 1) parts.getOrNull((active + 1) % parts.size)?.takeIf { it !== p }?.let { row("$title - ${it.label} (${it.eps.size} حلقة)", "الجزء التالي", it, -1) }
        sug.firstOrNull()?.let { row("${it.label} (${it.eps.size} حلقة)", "مقترح لك", it, -1) }
        if (focusResume) resumeBtn.post { resumeBtn.requestFocus() }
    }

    private fun row(head: String, sub: String, p: Part, mark: Int) {
        val h = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(0, d(18f), 0, d(6f)) }
        val ht = Ui.row(this, true)
        ht.addView(Ui.text(this, head, 18f, Color.WHITE, true).apply { typeface = Ui.HEAVY; maxLines = 1 })
        ht.addView(Ui.text(this, sub, 12f, 0xFF94A3B8.toInt()))
        h.addView(ht, LinearLayout.LayoutParams(0, -2, 1f))
        h.addView(Ui.text(this, "عرض الكل (${p.eps.size}) ‹", 13f, 0xFF94A3B8.toInt()))
        main.addView(h)
        val line = Ui.row(this).apply { layoutDirection = View.LAYOUT_DIRECTION_RTL; setPadding(d(4f), d(6f), d(4f), d(10f)) }
        var markView: View? = null
        p.eps.take(150).forEachIndexed { i, c ->
            val card = Ui.row(this, true).apply { isFocusable = true; isClickable = true; clipToOutline = true
                background = Ui.focusBg(context, CARD, 0xFF1C2747.toInt(), GOLD, d(14f).toFloat()); setPadding(d(2f), d(2f), d(2f), d(2f))
                setOnClickListener { play(p, i) }
                setOnFocusChangeListener { v, f -> v.animate().scaleX(if (f) 1.05f else 1f).scaleY(if (f) 1.05f else 1f).setDuration(120).start() } }
            val th = FrameLayout(this).apply { clipToOutline = true; background = GradientDrawable().apply { cornerRadius = d(12f).toFloat(); setColor(0xFF1E293B.toInt()) } }
            th.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; load(thumb(c)) { size(480) } }, FrameLayout.LayoutParams(-1, -1))
            th.addView(TextView(this).apply { text = "▶"; gravity = Gravity.CENTER; setTextColor(0xFF0B1024.toInt()); textSize = 13f; background = Ui.round(0xEEFFFFFF.toInt(), d(17f).toFloat()) },
                FrameLayout.LayoutParams(d(34f), d(34f), Gravity.BOTTOM or Gravity.START).apply { setMargins(d(10f), 0, d(10f), d(10f)) })
            val fr = frac(c.url); if (fr > 0f) th.addView(View(this).apply { setBackgroundColor(GOLD) }, FrameLayout.LayoutParams((d(232f) * fr).toInt(), d(4f), Gravity.BOTTOM or Gravity.END))
            card.addView(th, LinearLayout.LayoutParams(d(232f), d(130f)))
            card.addView(Ui.text(this, "الحلقة ${epn(c) ?: (i + 1)}", 16f, Color.WHITE, true).apply { setPadding(d(10f), d(8f), d(10f), 0) })
            card.addView(Ui.text(this, c.clean.ifEmpty { c.name }, 12f, 0xFF94A3B8.toInt()).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(d(10f), 0, d(10f), d(10f)) })
            line.addView(card, LinearLayout.LayoutParams(d(236f), -2).apply { marginEnd = d(16f) })
            if (i == mark) markView = card
        }
        val hs = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(line) }
        main.addView(hs)
        markView?.let { mv -> hs.post { hs.smoothScrollTo(maxOf(0, mv.left - d(40f)), 0) } }
    }

    private fun play(p: Part, i: Int) {
        val a = JSONArray(); p.eps.forEachIndexed { k, c -> a.put(JSONObject().put("u", c.url).put("n", "${if (parts.size > 1) "$title - ${p.label}" else title} • الحلقة ${epn(c) ?: (k + 1)}")
            .put("l", c.logo).put("q", c.quality).put("g", Repo.groupLabel(this, c.group)).put("s", "series").put("t", "")) }
        Repo.recordPlay(this, p.eps[i]); Repo.putStr(this, "lastUrl_series", p.eps[i].url)
        startActivity(Intent(this, PlayerActivity::class.java).putExtra("list", a.toString()).putExtra("idx", i))
    }
    override fun onRestart() { super.onRestart(); render(false) }
}
