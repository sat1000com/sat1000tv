package com.kazzaz.sat1000

import android.app.Activity
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject

/** ℹ «EPG» for videos: duration • date • views • channel • description, shown at the bottom when a YouTube item is focused */
object VInfo {
    private val cache = HashMap<String, JSONObject>()
    private val YT = Regex("(?:youtu\\.be/|[?&]v=|/live/|/shorts/|/embed/)([\\w-]{11})")
    fun ytId(u: String) = YT.find(u)?.groupValues?.get(1)
    private var panel: LinearLayout? = null; private var t1: TextView? = null; private var t2: TextView? = null; private var t3: TextView? = null
    private var want = ""
    private val run = Runnable { }

    private val hider = Runnable { hide() }
    /** autoHide > 0: the player shows it for that long when you switch channel */
    fun show(a: Activity, ch: Ch, autoHide: Long = 0) {
        val id = ytId(ch.url)
        val p = panel(a); p.removeCallbacks(hider); if (autoHide > 0) p.postDelayed(hider, autoHide)
        if (id == null) { if (autoHide <= 0) { hide(); return }   // live channel in the player: name + folder
            want = ch.url; t1?.text = ch.clean.ifEmpty { ch.name }; t2?.text = "📺 " + ch.group; t3?.visibility = View.GONE; p.animate().alpha(1f).setDuration(200).start(); return }
        want = id
        if (autoHide > 0) { t1?.text = ch.clean.ifEmpty { ch.name }; t2?.text = "⏳"; t3?.visibility = View.GONE; p.animate().alpha(1f).setDuration(200).start() }
        p.postDelayed({ if (want != id) return@postDelayed
            cache[id]?.let { fill(it, ch) } ?: Thread { val j = try { JSONObject(Repo.httpGet("https://kazzaz.site/sapro/vinfo.php?id=$id")) } catch (_: Exception) { null }
                if (j != null && j.optBoolean("ok")) { cache[id] = j; a.runOnUiThread { if (want == id && !a.isFinishing) fill(j, ch) } } }.start()
        }, 500)
    }
    fun hide() { want = ""; panel?.animate()?.alpha(0f)?.setDuration(150)?.start() }
    fun detach() { panel = null; want = "" }

    private fun fmtDur(s: Int) = if (s <= 0) "" else if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    private fun fmtViews(v: Int) = when { v >= 1_000_000 -> "%.1f مليون".format(v / 1e6); v >= 1000 -> "%.0f ألف".format(v / 1e3); v > 0 -> "$v"; else -> "" }
    private fun fill(j: JSONObject, ch: Ch) {
        val p = panel ?: return
        t1?.text = ch.clean.ifEmpty { ch.name }
        t2?.text = listOfNotNull(if (j.optBoolean("live")) "🔴 بث مباشر" else fmtDur(j.optInt("dur")).takeIf { it.isNotEmpty() }?.let { "⏱ $it" },
            j.optString("date").takeIf { it.isNotEmpty() }?.let { "📅 $it" }, fmtViews(j.optInt("views")).takeIf { it.isNotEmpty() }?.let { "👁 $it مشاهدة" },
            j.optString("author").takeIf { it.isNotEmpty() }?.let { "📺 $it" }).joinToString("   •   ")
        t3?.text = j.optString("desc").replace(Regex("\\s+"), " ").trim(); t3?.visibility = if (t3?.text.isNullOrEmpty()) View.GONE else View.VISIBLE
        p.animate().alpha(1f).setDuration(200).start()
    }
    private fun panel(a: Activity): LinearLayout {
        panel?.let { if (it.context === a) return it }
        val d = a.resources.displayMetrics.density
        val p = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; alpha = 0f; isFocusable = false
            setPadding((22 * d).toInt(), (12 * d).toInt(), (22 * d).toInt(), (12 * d).toInt()); layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0xF2081324.toInt(), 0xE60F1F3A.toInt())).apply { cornerRadius = 18 * d; setStroke((1.5f * d).toInt(), 0x99D9B44A.toInt()) }
            elevation = 12 * d }
        t1 = TextView(a).apply { textSize = 18f; setTextColor(Color.WHITE); typeface = android.graphics.Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        t2 = TextView(a).apply { textSize = 14f; setTextColor(0xFFE8C565.toInt()); setPadding(0, (4 * d).toInt(), 0, 0) }
        t3 = TextView(a).apply { textSize = 13f; setTextColor(0xFFC9D1E3.toInt()); maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END; setPadding(0, (4 * d).toInt(), 0, 0) }
        p.addView(t1); p.addView(t2); p.addView(t3)
        (a.window.decorView as FrameLayout).addView(p, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins((24 * d).toInt(), 0, (24 * d).toInt(), (16 * d).toInt()) })
        panel = p; return p
    }
}
