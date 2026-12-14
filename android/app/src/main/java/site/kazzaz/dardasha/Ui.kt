package site.kazzaz.dardasha

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

object Ui {
    var green = Color.parseColor("#007A3D"); var gold = Color.parseColor("#0FA958"); var chatBg = Color.parseColor("#F3F7F4"); var mine = Color.parseColor("#DFF3E6")
    var other = Color.WHITE; var ink = Color.parseColor("#1A1A1A"); var stripeA = Color.parseColor("#14233F"); var stripeB = Color.parseColor("#2E4468"); var dark = false; var theme = 5; var modern = true; var rose = false; var inter = true; var accent2 = Color.parseColor("#FF4D8D")
    /** ستايلات روم بلدنا: الأخضر (بلدنا)، الأحمر، الأزرق، البنفسجي، الذهبي الداكن */
    val THEMES = listOf("🟢 أخضر بلدنا", "🔴 أحمر", "🔵 أزرق", "🟣 بنفسجي", "✨ ذهبي داكن", "💎 متطور (نيون)", "🌹 عشّاق (وردي ذهبي)", "⚡ تفاعلي (الأفضل)")
    fun applyTheme(c: Context) {
        theme = c.getSharedPreferences("dd", 0).getInt("theme", 7)
        val t = when (theme) {
            1 -> arrayOf("#C62828", "#E53935", "#FFF5F5", "#FFE1E1", "#FFFFFF", "#1A1A1A", "#3B0D0D", "#6B1A1A")
            2 -> arrayOf("#1565C0", "#1E88E5", "#F3F8FE", "#DCEBFF", "#FFFFFF", "#1A1A1A", "#0D1F3B", "#1D3E6E")
            3 -> arrayOf("#6A1B9A", "#8E24AA", "#F8F3FC", "#EEDDF8", "#FFFFFF", "#1A1A1A", "#22103A", "#432070")
            7 -> arrayOf("#7B5CFF", "#3FE0D0", "#10131D", "#7B5CFF", "#1B1F2E", "#EEF1FA", "#12151F", "#1A1E2C")
            6 -> arrayOf("#D9466F", "#F2B37A", "#170B15", "#D9466F", "#2A1724", "#F7E9E4", "#1C0D18", "#3A1A30")
            5 -> arrayOf("#7C4DFF", "#00E5FF", "#0E0B1F", "#7C4DFF", "#1E1A36", "#F2F0FF", "#120C2E", "#3A1C71")
            4 -> arrayOf("#B8860B", "#E8C26A", "#121212", "#3A2F12", "#1F1F1F", "#F1E6C8", "#0B0B0B", "#2A2210")
            else -> arrayOf("#007A3D", "#0FA958", "#F3F7F4", "#DFF3E6", "#FFFFFF", "#1A1A1A", "#14233F", "#2E4468")
        }.map { Color.parseColor(it) }
        green = t[0]; gold = t[1]; chatBg = t[2]; mine = t[3]; other = t[4]; ink = t[5]; stripeA = t[6]; stripeB = t[7]; dark = theme >= 4; modern = theme >= 5; rose = theme == 6; inter = theme == 7
    } val blue = Color.parseColor("#1E88E5"); val red = Color.parseColor("#CE1126")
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
    val ROSE = mapOf("#7C4DFF" to "#D9466F", "#FF4D8D" to "#F2A65A", "#C9C2F0" to "#E9C9B8", "#1E1A36" to "#2A1724", "#00E5FF" to "#F2B37A", "#9C93C9" to "#B78E9A", "#2A2450" to "#331C2C", "#0E0B1F" to "#170B15", "#B04DFF" to "#E8577A", "#8E3FC0" to "#B83A63", "#6A2C91" to "#3A1A30", "#5B3CC4" to "#7A2A4C", "#4D3F8F" to "#5A3048", "#4A1F6E" to "#3D1F33", "#3A1C71" to "#2A1222", "#2F2858" to "#3D2436", "#2A1B5E" to "#2E1828", "#1B0F45" to "#1C0D18", "#160F33" to "#1F0F1B")
    val INTER = mapOf("#7C4DFF" to "#7B5CFF", "#FF4D8D" to "#FF4FA3", "#C9C2F0" to "#B8C2DC", "#1E1A36" to "#1B1F2E", "#00E5FF" to "#3FE0D0", "#9C93C9" to "#8A93B0", "#2A2450" to "#252A3D", "#0E0B1F" to "#10131D", "#B04DFF" to "#9B5CFF", "#8E3FC0" to "#6E4BD8", "#6A2C91" to "#1A1E2C", "#5B3CC4" to "#2D7FE0", "#4D3F8F" to "#39405C", "#4A1F6E" to "#1F2536", "#3A1C71" to "#151926", "#2F2858" to "#343B57", "#2A1B5E" to "#1D2233", "#1B0F45" to "#12151F", "#160F33" to "#141826")
    fun c(h: String) = Color.parseColor(if (rose) ROSE[h] ?: h else if (inter) INTER[h] ?: h else h)
    fun grad(vararg cs: String, r: Float = 0f) = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, cs.map { c(it) }.toIntArray()).apply { cornerRadius = r }
    fun stripes(c: Context): android.graphics.drawable.Drawable {
        if (modern) return grad("#1B0F45", "#3A1C71", "#6A2C91")
        val sz = dp(c, 60); val bm = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bm); cv.drawColor(stripeA)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = sz / 5f }
        for (k in -1..2) { p.color = if (k % 2 == 0) stripeB else Color.argb(255, (Color.red(stripeA) + Color.red(stripeB)) / 2, (Color.green(stripeA) + Color.green(stripeB)) / 2, (Color.blue(stripeA) + Color.blue(stripeB)) / 2)
            cv.drawLine(k * sz / 2f, 0f, k * sz / 2f + sz, sz.toFloat(), p) }
        return android.graphics.drawable.BitmapDrawable(c.resources, bm).apply { setTileModeXY(android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT) }
    }
    val NAME_COLORS = intArrayOf(0xFF8E0E3C.toInt(), 0xFF1565C0.toInt(), 0xFF00897B.toInt(), 0xFF6A1B9A.toInt(), 0xFFB8860B.toInt(), 0xFFC62828.toInt(), 0xFF2E7D32.toInt(), 0xFF0277BD.toInt())
    fun nameColor(n: String) = NAME_COLORS[Math.abs(n.hashCode()) % NAME_COLORS.size]
}
