package site.kazzaz.adhan

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.util.*

// مواقيت الصلاة: تُجلب شهرياً من خدمة AlAdhan وتُحفظ للعمل بدون إنترنت
object Times {
    const val CONFIG = "https://kazzaz.site/adhan-app/config.json"
    val NAMES = listOf("الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء")
    val KEYS = listOf("Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha")
    val METHODS = linkedMapOf(13 to "الشؤون الدينية التركية", 3 to "رابطة العالم الإسلامي", 4 to "أم القرى - مكة",
        5 to "الهيئة المصرية العامة", 2 to "أمريكا الشمالية ISNA", 8 to "الخليج", 9 to "الكويت", 10 to "قطر", 12 to "فرنسا", 15 to "الأردن")

    fun p(c: Context) = c.getSharedPreferences("adhan", 0)
    fun lat(c: Context) = p(c).getFloat("lat", 39.93f).toDouble()
    fun lng(c: Context) = p(c).getFloat("lng", 32.86f).toDouble()
    fun city(c: Context) = p(c).getString("city", "أنقرة")!!
    fun method(c: Context) = p(c).getInt("method", 13)

    private fun key(c: Context, y: Int, m: Int) = "cal_${y}_${m}_${"%.2f".format(Locale.US, lat(c))}_${"%.2f".format(Locale.US, lng(c))}_${method(c)}"

    /** يجلب الشهر (من الذاكرة أو الإنترنت). يُستدعى من خيط خلفي */
    fun month(c: Context, y: Int, m: Int, net: Boolean = true): JSONArray? {
        val k = key(c, y, m)
        p(c).getString(k, null)?.let { return JSONArray(it) }
        if (!net) return null
        return runCatching {
            val u = "https://api.aladhan.com/v1/calendar/$y/$m?latitude=${lat(c)}&longitude=${lng(c)}&method=${method(c)}"
            val a = JSONObject(URL(u).readText()).getJSONArray("data")
            p(c).edit().putString(k, a.toString()).apply(); a
        }.getOrNull()
    }

    data class Day(val cal: Calendar, val times: List<Long>, val hijri: String, val hijriMonth: Int, val hijriYear: Int)

    fun day(c: Context, cal: Calendar, net: Boolean = true): Day? {
        val a = month(c, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, net) ?: return null
        val o = a.optJSONObject(cal.get(Calendar.DAY_OF_MONTH) - 1) ?: return null
        val t = o.getJSONObject("timings")
        val times = KEYS.map { k ->
            val hm = t.getString(k).substring(0, 5).split(":")
            (cal.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, hm[0].toInt()); set(Calendar.MINUTE, hm[1].toInt()); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        }
        val h = o.getJSONObject("date").getJSONObject("hijri")
        val hs = "${h.getString("day").toInt()} ${h.getJSONObject("month").optString(if (I18n.lang == "ar") "ar" else "en")} ${h.getString("year")} هـ"
        return Day(cal, times, hs, h.getJSONObject("month").getInt("number"), h.getString("year").toInt())
    }

    fun today(c: Context, net: Boolean = true) = day(c, Calendar.getInstance(), net)
    fun tomorrow(c: Context, net: Boolean = true) = day(c, Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }, net)

    /** الصلاة القادمة (بدون الشروق إلا إذا طُلب) : index , time */
    fun next(c: Context, net: Boolean = true, withSunrise: Boolean = false): Pair<Int, Long>? {
        val now = System.currentTimeMillis()
        for (d in listOfNotNull(today(c, net), tomorrow(c, net)))
            d.times.forEachIndexed { i, t -> if ((withSunrise || i != 1) && t > now) return i to t }
        return null
    }

    /** تاريخ أول رمضان القادم */
    fun ramadan(c: Context, hYear: Int, hMonth: Int): Long? {
        val y = if (hMonth >= 9) hYear + 1 else hYear
        val k = "ram_$y"
        p(c).getLong(k, 0L).takeIf { it > 0 }?.let { return it }
        return runCatching {
            val g = JSONObject(URL("https://api.aladhan.com/v1/hToG/01-09-$y").readText()).getJSONObject("data").getJSONObject("gregorian").getString("date").split("-")
            val t = Calendar.getInstance().apply { set(g[2].toInt(), g[1].toInt() - 1, g[0].toInt(), 0, 0, 0) }.timeInMillis
            p(c).edit().putLong(k, t).apply(); t
        }.getOrNull()
    }
}
