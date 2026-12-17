package com.kazzaz.sat1000

import android.content.Context
import android.net.TrafficStats
import android.os.Process
import org.json.JSONArray

/**
 * App data usage over the last hour. Samples this app's received+sent bytes (TrafficStats)
 * and keeps one point per minute for 70 minutes in prefs, so the home screen can show "last hour".
 */
object DataMeter {
    private var last = 0L
    private fun bytes(): Long { val u = Process.myUid(); val r = TrafficStats.getUidRxBytes(u); val t = TrafficStats.getUidTxBytes(u); return if (r < 0) -1 else r + maxOf(0, t) }

    /** Call often (every few seconds is fine): stores at most one point a minute. */
    fun sample(c: Context) {
        val now = System.currentTimeMillis(); if (now - last < 60_000) return; last = now
        val b = bytes(); if (b < 0) return
        val sp = c.getSharedPreferences("dm", Context.MODE_PRIVATE)
        val a = try { JSONArray(sp.getString("p", "[]")) } catch (_: Exception) { JSONArray() }
        val out = JSONArray()
        for (i in 0 until a.length()) { val p = a.getJSONArray(i); if (now - p.getLong(0) <= 70 * 60_000L) out.put(p) }
        out.put(JSONArray().put(now).put(b))
        sp.edit().putString("p", out.toString()).apply()
    }

    /** Bytes used in the last 60 minutes (counter resets after a reboot are handled). */
    fun lastHour(c: Context): Long {
        sample(c)
        val now = System.currentTimeMillis(); val cur = bytes(); if (cur < 0) return -1
        val a = try { JSONArray(c.getSharedPreferences("dm", Context.MODE_PRIVATE).getString("p", "[]")) } catch (_: Exception) { JSONArray() }
        var sum = 0L; var prev = -1L
        for (i in 0 until a.length()) { val p = a.getJSONArray(i); if (now - p.getLong(0) > 60 * 60_000L) { prev = p.getLong(1); continue }
            val v = p.getLong(1); if (prev >= 0 && v >= prev) sum += v - prev; prev = v }
        if (prev >= 0 && cur >= prev) sum += cur - prev
        return sum
    }

    // ---- live counter for the channel being watched ----
    private var chBase = 0L; private var chT0 = 0L; private var spB = 0L; private var spT = 0L; private var speed = 0L
    /** Call when a channel starts: the counter starts from zero. */
    fun chanStart() { chBase = bytes(); chT0 = System.currentTimeMillis(); spB = chBase; spT = chT0; speed = 0 }
    /** "📥 12.3 MB • ⏱ 05:12 • ⚡ 1.4 Mb/s" — downloaded by this channel, watch time, current speed. */
    fun chanLine(): String {
        val now = System.currentTimeMillis(); val b = bytes(); if (b < 0 || chT0 == 0L) return ""
        if (now - spT >= 1500) { speed = (b - spB) * 8000 / maxOf(1, now - spT); spB = b; spT = now }
        val sec = (now - chT0) / 1000
        val t = if (sec >= 3600) String.format(java.util.Locale.US, "%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60) else String.format(java.util.Locale.US, "%02d:%02d", sec / 60, sec % 60)
        val sp = if (speed >= 1_000_000) String.format(java.util.Locale.US, "%.1f Mb/s", speed / 1e6) else "${speed / 1000} kb/s"
        return "📥 " + fmt(maxOf(0, b - chBase)) + "  •  ⏱ " + t + "  •  ⚡ " + sp
    }

    fun fmt(b: Long) = when { b < 0 -> "—"; b < 1_048_576 -> "${b / 1024} KB"; b < 1_073_741_824 -> String.format(java.util.Locale.US, "%.1f MB", b / 1_048_576.0); else -> String.format(java.util.Locale.US, "%.2f GB", b / 1_073_741_824.0) }
}
