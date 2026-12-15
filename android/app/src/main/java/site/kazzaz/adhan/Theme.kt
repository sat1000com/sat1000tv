package site.kazzaz.adhan

import android.content.Context
import android.graphics.Color

/** ستايلات التطبيق: الاسم، الخلفية، البطاقة، الذهبي، اللون الأساسي، الأساسي الغامق، الباهت، الإطار، التمييز */
object Theme {
    val ALL = listOf(
        arrayOf("ليلي", "#0E1A33", "#1B2A4A", "#E8C26A", "#1FA37A", "#13785A", "#A9B4CC", "#2C3D63", "#24406B"),
        arrayOf("زمردي", "#06231A", "#0E3A2B", "#F2D27A", "#22C08A", "#0E7A55", "#A8CDBE", "#1C5642", "#16503B"),
        arrayOf("عنابي", "#1E0A12", "#36121F", "#F0B97A", "#D9466F", "#8E2445", "#D2A9B6", "#5A2236", "#4A1A2C"),
        arrayOf("بنفسجي", "#140E2E", "#241A4D", "#F5C76B", "#8B5CF6", "#5B32C9", "#B9AEDD", "#3B2D73", "#33266A"),
        arrayOf("أسود ذهبي", "#0B0B0B", "#1A1A1A", "#E5C07B", "#C9A04A", "#8A6A22", "#B5AC97", "#3A3322", "#2A251A"),
        arrayOf("أزرق سماوي", "#061A2B", "#0D2E4A", "#FFD166", "#26B5E8", "#147AB0", "#A7C6DD", "#1D4C70", "#174267"))
    var idx = 0
    var bg = 0; var card = 0; var gold = 0; var accent = 0; var accent2 = 0; var muted = 0; var stroke = 0; var hl = 0
    fun apply(c: Context) {
        idx = Times.p(c).getInt("theme", 0).coerceIn(0, ALL.size - 1)
        val t = ALL[idx].drop(1).map { Color.parseColor(it) }
        bg = t[0]; card = t[1]; gold = t[2]; accent = t[3]; accent2 = t[4]; muted = t[5]; stroke = t[6]; hl = t[7]
    }
}
