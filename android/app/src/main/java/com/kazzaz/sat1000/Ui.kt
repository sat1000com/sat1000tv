package com.kazzaz.sat1000

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Small helpers for building native views quickly (no XML). */
object Ui {
    const val GOLD = 0xFFD9B44A.toInt()
    const val BG1 = 0xFF0B1030.toInt()
    const val BG2 = 0xFF05060F.toInt()
    const val CARD = 0xFF141A38.toInt()
    fun dp(c: Context, v: Float) = (v * c.resources.displayMetrics.density).toInt()
    fun round(color: Int, r: Float, stroke: Int = 0, sw: Int = 0) = GradientDrawable().apply { cornerRadius = r; setColor(color); if (sw > 0) setStroke(sw, stroke) }
    fun focusBg(c: Context, normal: Int, focused: Int, accent: Int, r: Float = dp(c, 14f).toFloat()): StateListDrawable = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), round(focused, r, accent, dp(c, 3f)))
        addState(intArrayOf(android.R.attr.state_selected), round(focused, r, accent, dp(c, 2f)))
        addState(intArrayOf(), round(normal, r, 0x22FFFFFF, dp(c, 1f)))
    }
    fun text(c: Context, s: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(c).apply {
        text = s; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    fun pill(c: Context, s: String, color: Int) = TextView(c).apply {
        text = s; textSize = 11f; setTextColor(color); setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(dp(c, 8f), dp(c, 2f), dp(c, 8f), dp(c, 2f)); background = round(0x44000000, dp(c, 8f).toFloat(), color, dp(c, 1f))
    }
    fun initials(n: String): String = n.replace(Regex("[^\\p{L}\\p{N} ]"), "").split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1) }.uppercase().ifEmpty { "TV" }
    fun row(c: Context, vertical: Boolean = false) = LinearLayout(c).apply { orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    fun gone(v: View, g: Boolean) { v.visibility = if (g) View.GONE else View.VISIBLE }

    /** Bold "professional" type for names. */
    val HEAVY: android.graphics.Typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
    private const val NO_JOIN = "اأإآدذرزوؤءةى"
    /** Arabic kashida: "السورية" -> "الســـورية" (stretch after the first letter that can join), Latin text unchanged. */
    fun stretch(t: String, n: Int = 3): String {
        val words = t.split(" ").toMutableList()
        val i = words.indexOfFirst { w -> w.count { it in '\u0621'..'\u064A' } >= 3 }
        if (i < 0) return t
        val w = words[i]; var start = if (w.startsWith("ال")) 2 else 0
        while (start < w.length - 1) {
            val ch = w[start]; val nx = w[start + 1]
            if (ch in '\u0621'..'\u064A' && ch !in NO_JOIN && nx in '\u0621'..'\u064A') { words[i] = w.substring(0, start + 1) + "ـ".repeat(n) + w.substring(start + 1); break }
            start++
        }
        return words.joinToString(" ")
    }
}
