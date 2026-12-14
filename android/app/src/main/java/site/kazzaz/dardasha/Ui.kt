package site.kazzaz.dardasha

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

object Ui {
    var green = Color.parseColor("#008069"); val gold = Color.parseColor("#25D366"); val chatBg = Color.parseColor("#EFEAE2"); val mine = Color.parseColor("#D9FDD3"); val blue = Color.parseColor("#53BDEB")
    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()
    fun round(color: Int, r: Float, stroke: Int = 0) = GradientDrawable().apply { setColor(color); cornerRadius = r; if (stroke != 0) setStroke(2, stroke) }
    fun text(c: Context, s: String, size: Float = 15f, color: Int = Color.parseColor("#222222"), bold: Boolean = false) = TextView(c).apply {
        text = s; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD }
    fun avatar(c: Context, name: String, size: Int = 46) = TextView(c).apply {
        text = name.trim().take(1); gravity = Gravity.CENTER; setTextColor(Color.WHITE); textSize = 18f; typeface = Typeface.DEFAULT_BOLD
        val colors = intArrayOf(0xFF0B7A3E.toInt(), 0xFF1565C0.toInt(), 0xFF8E24AA.toInt(), 0xFFEF6C00.toInt(), 0xFF00838F.toInt(), 0xFFC62828.toInt())
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(colors[Math.abs(name.hashCode()) % colors.size]) }
        layoutParams = LinearLayout.LayoutParams(dp(c, size), dp(c, size))
    }
    fun bar(c: Context, title: String, sub: String = "", back: (() -> Unit)? = null): LinearLayout = LinearLayout(c).apply {
        setBackgroundColor(green); gravity = Gravity.CENTER_VERTICAL; setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12))
        if (back != null) addView(text(c, "→", 24f, Color.WHITE, true).apply { setPadding(0, 0, dp(c, 14), 0); setOnClickListener { back() } })
        addView(LinearLayout(c).apply { orientation = LinearLayout.VERTICAL
            addView(text(c, title, 19f, Color.WHITE, true)); if (sub.isNotEmpty()) addView(text(c, sub, 12f, Color.parseColor("#D8F0E0")).apply { tag = "sub" }) },
            LinearLayout.LayoutParams(0, -2, 1f))
    }
    fun time(at: Long): String {
        val f = if (System.currentTimeMillis() / 1000 - at < 86400) "HH:mm" else "dd/MM"
        return java.text.SimpleDateFormat(f, java.util.Locale.US).format(java.util.Date(at * 1000))
    }
}
