package com.kazzaz.sat1000

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Xtream Codes panels: instead of one huge M3U, read the panel API and sort everything into its section:
 * live -> بث مباشر, VOD -> أفلام, series -> مسلسلات (episodes are fetched when a series is opened).
 */
object Xtream {
    data class Acc(val base: String, val user: String, val pass: String)
    private const val MAX = 40000

    /** http://host:port/get.php?username=..&password=..  (or player_api.php) -> account, else null */
    fun parse(url: String): Acc? = try {
        val u = android.net.Uri.parse(Repo.normUrl(url))
        val user = u.getQueryParameter("username"); val pass = u.getQueryParameter("password")
        if (user.isNullOrEmpty() || pass.isNullOrEmpty() || !(u.path ?: "").let { it.endsWith("get.php") || it.endsWith("player_api.php") }) null
        else Acc("${u.scheme}://${u.encodedAuthority}", user, pass)
    } catch (_: Throwable) { null }

    private fun api(a: Acc, action: String, extra: String = ""): String =
        Repo.httpGet("${a.base}/player_api.php?username=${enc(a.user)}&password=${enc(a.pass)}&action=$action$extra")
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun cats(a: Acc, action: String): Map<String, String> = try {
        val arr = JSONArray(api(a, action)); (0 until arr.length()).associate { arr.getJSONObject(it).let { o -> o.optString("category_id") to o.optString("category_name").ifBlank { "عام" } } }
    } catch (_: Throwable) { emptyMap() }

    /** Whole panel, sorted into sections. Empty list = not a working Xtream panel (caller falls back to M3U). */
    fun load(a: Acc): List<Ch> {
        val out = ArrayList<Ch>()
        fun pull(catAction: String, action: String, section: String, url: (JSONObject) -> String) {
            val cs = cats(a, catAction)
            try {
                val arr = JSONArray(api(a, action))
                for (i in 0 until minOf(arr.length(), MAX)) {
                    val o = arr.optJSONObject(i) ?: continue
                    val name = o.optString("name").ifBlank { o.optString("title") }.trim(); if (name.isEmpty()) continue
                    val logo = o.optString("stream_icon").ifBlank { o.optString("cover") }
                    val grp = cs[o.optString("category_id")] ?: "عام"
                    val (cn, q) = Repo.cleanName(name)
                    out.add(Ch(name, url(o), if (logo.startsWith("http")) logo else "", grp, section, quality = q, clean = cn))
                }
            } catch (_: Throwable) {}
        }
        pull("get_live_categories", "get_live_streams", "live") { "${a.base}/live/${a.user}/${a.pass}/${it.optString("stream_id")}.ts" }
        pull("get_vod_categories", "get_vod_streams", "movies") { "${a.base}/movie/${a.user}/${a.pass}/${it.optString("stream_id")}.${it.optString("container_extension").ifBlank { "mp4" }}" }
        pull("get_series_categories", "get_series", "series") { "xtseries:${a.base}|${a.user}|${a.pass}|${it.optString("series_id")}" }
        return out
    }

    /** Episodes of a series item (url "xtseries:base|user|pass|id"), in order. Blocking. */
    fun episodes(url: String): List<Ch> = try {
        val p = url.removePrefix("xtseries:").split("|"); val a = Acc(p[0], p[1], p[2])
        val o = JSONObject(api(a, "get_series_info", "&series_id=${p[3]}"))
        val eps = o.optJSONObject("episodes") ?: JSONObject(); val out = ArrayList<Ch>()
        eps.keys().asSequence().sortedBy { it.toIntOrNull() ?: 0 }.forEach { season ->
            val arr = eps.optJSONArray(season) ?: return@forEach
            for (i in 0 until arr.length()) { val e = arr.getJSONObject(i)
                val en = e.optString("episode_num").ifBlank { (i + 1).toString() }
                val tt = e.optString("title").substringAfterLast(" - ").trim()
                val extra = if (tt.isEmpty() || Regex("(?i)^s\\d+\\s*e\\d+$").matches(tt) || tt.all { it.isDigit() }) "" else " — " + tt.take(50)
                val t = "الموسم $season • الحلقة $en$extra"
                out.add(Ch(t, "${a.base}/series/${a.user}/${a.pass}/${e.optString("id")}.${e.optString("container_extension").ifBlank { "mp4" }}",
                    e.optJSONObject("info")?.optString("movie_image").orEmpty(), "الموسم $season", "series", clean = t)) }
        }
        out
    } catch (_: Throwable) { emptyList() }
}
