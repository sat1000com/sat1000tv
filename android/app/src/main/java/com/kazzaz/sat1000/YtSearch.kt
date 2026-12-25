package com.kazzaz.sat1000

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Searches YouTube directly from the device (youtubei, no key). Videos only, no shorts/live. */
object YtSearch {
    data class V(val id: String, val title: String, val channel: String, val dur: String, val cid: String = "")

    fun search(q: String): List<V> {
        val out = ArrayList<V>(); val seen = HashSet<String>()
        try {
            val body = JSONObject().put("query", q).put("params", "EgIQAQ%3D%3D")
                .put("context", JSONObject().put("client", JSONObject().put("clientName", "WEB").put("clientVersion", "2.20241201.00.00").put("hl", "ar").put("gl", "TR")))
            val c = URL("https://www.youtube.com/youtubei/v1/search?prettyPrint=false").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 12000; c.readTimeout = 15000
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/120 Safari/537.36")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val js = c.inputStream.bufferedReader().readText()
            walk(JSONObject(js), out, seen)
        } catch (_: Throwable) {}
        if (out.isEmpty()) try {   // fallback: own server
            val a = JSONObject(Repo.httpGet("https://kazzaz.site/sapro/ytsearch.php?q=" + java.net.URLEncoder.encode(q, "UTF-8"))).optJSONArray("items") ?: JSONArray()
            for (i in 0 until a.length()) { val o = a.optJSONObject(i) ?: continue; if (seen.add(o.optString("id"))) out.add(V(o.optString("id"), o.optString("title"), o.optString("channel"), o.optString("dur"))) }
        } catch (_: Throwable) {}
        return out
    }

    private fun txt(o: JSONObject?): String {
        if (o == null) return ""
        o.optString("simpleText").let { if (it.isNotEmpty()) return it }
        val r = o.optJSONArray("runs") ?: return ""
        return (0 until r.length()).joinToString("") { r.optJSONObject(it)?.optString("text") ?: "" }
    }

    private fun walk(x: Any?, out: MutableList<V>, seen: HashSet<String>) {
        if (out.size >= 60) return
        when (x) {
            is JSONObject -> {
                val v = x.optJSONObject("videoRenderer")
                if (v != null) {
                    val id = v.optString("videoId"); val dur = txt(v.optJSONObject("lengthText"))
                    if (id.isNotEmpty() && dur.isNotEmpty() && seen.add(id))
                        out.add(V(id, txt(v.optJSONObject("title")), txt(v.optJSONObject("ownerText")), dur, v.optJSONObject("ownerText")?.optJSONArray("runs")?.optJSONObject(0)?.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId") ?: ""))
                    return
                }
                val it = x.keys(); while (it.hasNext()) walk(x.opt(it.next()), out, seen)
            }
            is JSONArray -> for (i in 0 until x.length()) walk(x.opt(i), out, seen)
        }
    }
}
