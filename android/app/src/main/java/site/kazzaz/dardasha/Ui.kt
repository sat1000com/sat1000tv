package site.kazzaz.dardasha

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

object Ui {
    var green = Color.parseColor("#007A3D"); val gold = Color.parseColor("#0FA958"); val chatBg = Color.parseColor("#F3F7F4"); val mine = Color.parseColor("#DFF3E6"); val blue = Color.parseColor("#1E88E5"); val red = Color.parseColor("#CE1126")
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

    /** شريط علم سوريا الجديد (أخضر - أبيض بثلاث نجوم حمراء - أسود) */
    fun flag(c: Context, h: Int = 6) = object : View(c) {
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(cv: android.graphics.Canvas) {
            val w = width.toFloat(); val t = height / 3f
            p.color = Color.parseColor("#007A3D"); cv.drawRect(0f, 0f, w, t, p)
            p.color = Color.WHITE; cv.drawRect(0f, t, w, 2 * t, p)
            p.color = Color.BLACK; cv.drawRect(0f, 2 * t, w, 3 * t, p)
            if (height >= dp(c, 18)) { p.color = red; val r = t * 0.38f
                for (k in -1..1) star(cv, w / 2 + k * t * 1.3f, t * 1.5f, r) }
        }
        fun star(cv: android.graphics.Canvas, cx: Float, cy: Float, r: Float) {
            val path = android.graphics.Path()
            for (i in 0 until 10) { val rr = if (i % 2 == 0) r else r * 0.42f; val a = Math.toRadians(-90.0 + i * 36)
                val x = cx + (rr * Math.cos(a)).toFloat(); val y = cy + (rr * Math.sin(a)).toFloat(); if (i == 0) path.moveTo(x, y) else path.lineTo(x, y) }
            path.close(); cv.drawPath(path, p)
        }
    }.apply { layoutParams = LinearLayout.LayoutParams(-1, dp(c, h)) }

    /** خلفية مخططة كحلية (ستايل غرف الدردشة) */
    fun stripes(c: Context): android.graphics.drawable.Drawable {
        val sz = dp(c, 60); val bm = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bm); cv.drawColor(Color.parseColor("#14233F"))
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = sz / 5f }
        for (k in -1..2) { p.color = if (k % 2 == 0) Color.parseColor("#2E4468") else Color.parseColor("#1C2E50")
            cv.drawLine(k * sz / 2f, 0f, k * sz / 2f + sz, sz.toFloat(), p) }
        return android.graphics.drawable.BitmapDrawable(c.resources, bm).apply { setTileModeXY(android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT) }
    }
    val NAME_COLORS = intArrayOf(0xFF8E0E3C.toInt(), 0xFF1565C0.toInt(), 0xFF00897B.toInt(), 0xFF6A1B9A.toInt(), 0xFFB8860B.toInt(), 0xFFC62828.toInt(), 0xFF2E7D32.toInt(), 0xFF0277BD.toInt())
    fun nameColor(n: String) = NAME_COLORS[Math.abs(n.hashCode()) % NAME_COLORS.size]
}
