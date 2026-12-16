package com.kazzaz.sat1000

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Missing pictures: find a poster from the film / series name (free iTunes search, no key),
 * and a channel logo from the built-in logo list. Results (and misses) are cached on the device.
 */
object Posters {
    private val mem = ConcurrentHashMap<String, String>()
    private val pending = ConcurrentHashMap.newKeySet<String>()
    private val pool = Executors.newFixedThreadPool(2)
    private var loaded = false
    private fun file(c: Context) = File(c.filesDir, "posters.json")
    private fun load(c: Context) { if (loaded) return; loaded = true
        try { val o = JSONObject(file(c).readText()); o.keys().forEach { mem[it] = o.getString(it) } } catch (_: Throwable) {} }
    private fun save(c: Context) = try { file(c).writeText(JSONObject(mem as Map<*, *>).toString()) } catch (_: Throwable) {}

    /** "AR | 10 أيام من حياة رجل طيب (2022) مدبلج" -> "10 أيام من حياة رجل طيب" , year 2022 */
    fun title(n: String): Pair<String, String> {
        var t = n.replace(Regex("^[A-Z]{2,4}\\s*[|:-]\\s*"), "")
        val y = Regex("(19|20)\\d{2}").find(t)?.value ?: ""
        t = t.replace(Regex("\\((19|20)\\d{2}\\)|\\b(19|20)\\d{2}\\b"), "")
            .replace(Regex("(?i)\\b(4k|fhd|uhd|hd|sd|multi|vip|dubbed|subbed)\\b|مدبلج|مترجم|مدبلجة|مترجمة|النسخة العربية"), "")
            .replace(Regex("[|()\\[\\]_]+"), " ").replace(Regex("\\s+"), " ").trim()
        return t to y
    }

    /** Cached picture or "" ; when unknown, looks it up in the background and calls [done] with the url. */
    fun get(c: Context, ch: Ch, done: (String) -> Unit): String {
        load(c)
        if (ch.section == "live" || ch.section == "radio") return Repo.wlogo(ch.clean)
        val (t, y) = title(ch.clean); if (t.length < 2) return ""
        val key = ch.section + ":" + t.lowercase() + ":" + y
        mem[key]?.let { return it }
        if (pending.add(key)) pool.execute {
            val url = try {
                val media = if (ch.section == "series") "tvShow" else "movie"
                val j = JSONObject(Repo.httpGet("https://itunes.apple.com/search?term=" + URLEncoder.encode(t, "UTF-8") + "&media=$media&limit=5"))
                val arr = j.optJSONArray("results"); var best = ""
                if (arr != null) for (i in 0 until arr.length()) { val r = arr.getJSONObject(i)
                    val a = r.optString("artworkUrl100"); if (a.isEmpty()) continue
                    if (best.isEmpty() || (y.isNotEmpty() && r.optString("releaseDate").startsWith(y))) best = a.replace("100x100", "600x600")
                    if (y.isNotEmpty() && r.optString("releaseDate").startsWith(y)) break }
                best
            } catch (_: Throwable) { "" }
            mem[key] = url; pending.remove(key); save(c)
            if (url.isNotEmpty()) done(url)
        }
        return ""
    }
}
