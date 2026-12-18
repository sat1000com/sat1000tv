package com.kazzaz.sat1000

import android.content.Context
import org.json.JSONObject

/**
 * Weather for the area the user is in — found from the internet address (no location permission),
 * from the free Open-Meteo service. Cached 30 minutes.
 */
object Weather {
    data class W(val city: String, val temp: Int, val hi: Int, val lo: Int, val code: Int, val day: Boolean, val wind: Int, val hum: Int)

    fun cached(c: Context): W? = try { parse(JSONObject(Repo.sp(c).getString("wx", "") ?: "")) } catch (_: Exception) { null }
    private fun parse(o: JSONObject) = W(o.getString("city"), o.getInt("t"), o.getInt("hi"), o.getInt("lo"), o.getInt("code"), o.getBoolean("day"), o.optInt("wind"), o.optInt("hum"))

    /** Blocking: refresh if older than 30 min. */
    fun load(c: Context): W? {
        val sp = Repo.sp(c)
        if (System.currentTimeMillis() - sp.getLong("wxT", 0) < 30 * 60_000) cached(c)?.let { return it }
        return try {
            val g = JSONObject(Repo.httpGet("https://ipwho.is/?lang=ar"))
            if (!g.optBoolean("success", false)) return cached(c)
            val lat = g.getDouble("latitude"); val lon = g.getDouble("longitude"); val city = g.optString("city").ifBlank { g.optString("region") }
            val f = JSONObject(Repo.httpGet("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,weather_code,is_day,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1"))
            val cur = f.getJSONObject("current"); val d = f.getJSONObject("daily")
            val o = JSONObject().put("city", city).put("t", Math.round(cur.getDouble("temperature_2m")).toInt())
                .put("hi", Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)).toInt()).put("lo", Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)).toInt())
                .put("code", cur.getInt("weather_code")).put("day", cur.optInt("is_day", 1) == 1)
                .put("wind", Math.round(cur.optDouble("wind_speed_10m", 0.0)).toInt()).put("hum", cur.optInt("relative_humidity_2m"))
            sp.edit().putString("wx", o.toString()).putLong("wxT", System.currentTimeMillis()).apply()
            parse(o)
        } catch (_: Throwable) { cached(c) }
    }

    /** WMO weather code -> icon + Arabic text */
    fun look(w: W): Pair<String, String> = when (w.code) {
        0 -> (if (w.day) "☀️" else "🌙") to "صافٍ"
        1, 2 -> (if (w.day) "🌤" else "☁️") to "غائم جزئياً"
        3 -> "☁️" to "غائم"
        45, 48 -> "🌫" to "ضباب"
        51, 53, 55, 56, 57 -> "🌦" to "رذاذ"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧" to "ماطر"
        71, 73, 75, 77, 85, 86 -> "❄️" to "ثلج"
        95, 96, 99 -> "⛈" to "عاصفة رعدية"
        else -> "🌡" to "" }
}
