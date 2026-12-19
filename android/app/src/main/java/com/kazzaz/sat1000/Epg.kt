package com.kazzaz.sat1000

import android.content.Context
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * بيانات إضافية من لوحة التحكم (sapro/meta.json):
 *   { "epgUrl": "https://.../guide.xml(.gz)", "items": { "<رابط القناة>": { "epg": "id", "year": "1990", "plot": "...", "poster": "https://..." } } }
 * ودليل البرامج (XMLTV): البرنامج الحالي والتالي لكل قناة.
 */
object Epg {
    private const val META = "https://kazzaz.site/sapro/meta.json"
    private val DEFAULT = listOf("https://epgshare01.online/epgshare01/epg_ripper_AE1.xml.gz")
    data class Prog(val start: Long, val stop: Long, val title: String)
    @Volatile var meta = JSONObject()
    @Volatile private var progs: Map<String, List<Prog>> = emptyMap()
    @Volatile private var names: Map<String, String> = emptyMap()   // normalized display-name -> channel id
    @Volatile private var loading = false

    fun norm(s: String) = s.lowercase(Locale.ROOT).replace(Regex("\\b(hd|fhd|uhd|4k|sd|tv)\\b"), "").replace(Regex("[\\s\\p{Punct}|_·•]+"), "")

    fun item(url: String): JSONObject? = meta.optJSONObject("items")?.optJSONObject(url)

    /** Call from any thread; downloads at most every 6 h, otherwise reads the files kept on the phone. */
    fun load(ctx: Context) {
        if (loading) return; loading = true
        Thread {
            try {
                val mf = File(ctx.filesDir, "meta.json")
                if (System.currentTimeMillis() - mf.lastModified() > 30 * 60_000L || !mf.exists()) get(META)?.let { if (it.trim().startsWith("{")) mf.writeText(it) }
                if (mf.exists()) meta = try { JSONObject(mf.readText()) } catch (_: Exception) { JSONObject() }
                // بدون إعداد: دليل عربي/خليجي افتراضي. يمكن وضع عدة روابط في اللوحة مفصولة بفاصلة أو مسافة.
                val urls = meta.optString("epgUrl").split(Regex("[\\s,]+")).filter { it.startsWith("http") }.ifEmpty { DEFAULT }
                val pm = HashMap<String, MutableList<Prog>>(); val nm = HashMap<String, String>()
                urls.take(4).forEachIndexed { i, eu ->
                    val ef = File(ctx.filesDir, "epg_$i.xml"); val key = "epgSrc_$i"
                    val stale = System.currentTimeMillis() - ef.lastModified() > 6 * 3600_000L || ctx.getSharedPreferences("sat", 0).getString(key, "") != eu
                    if (!ef.exists() || stale) download(eu, ef)?.let { ctx.getSharedPreferences("sat", 0).edit().putString(key, eu).apply() }
                    if (ef.exists()) try { parse(ef, pm, nm) } catch (_: Throwable) {}
                }
                pm.values.forEach { it.sortBy { x -> x.start } }
                progs = pm; names = nm
            } catch (_: Throwable) {} finally { loading = false }
        }.start()
    }

    private fun get(u: String): String? = try {
        (URL(u).openConnection() as HttpURLConnection).run { connectTimeout = 10000; readTimeout = 20000; setRequestProperty("Cache-Control", "no-cache")
            if (responseCode == 200) inputStream.use { it.readBytes().toString(Charsets.UTF_8) } else null }
    } catch (_: Exception) { null }

    private fun download(u: String, out: File): File? = try {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 60000; c.instanceFollowRedirects = true
        val tmp = File(out.path + ".tmp")
        var inp = java.io.BufferedInputStream(c.inputStream)
        inp.mark(2); val gz = inp.read() == 0x1f && inp.read() == 0x8b; inp.reset()
        val src = if (gz) java.util.zip.GZIPInputStream(inp) else inp
        src.use { s -> tmp.outputStream().use { s.copyTo(it) } }
        if (tmp.length() > 100) { tmp.renameTo(out); out } else null
    } catch (_: Throwable) { null }

    private val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
    private fun time(s: String): Long = try { val t = s.trim(); fmt.parse(if (t.length > 14) t else "$t +0000")!!.time } catch (_: Exception) { 0L }

    private fun parse(f: File, pm: HashMap<String, MutableList<Prog>>, nm: HashMap<String, String>) {
        val now = System.currentTimeMillis(); val from = now - 3 * 3600_000L; val to = now + 24 * 3600_000L
        val p = android.util.Xml.newPullParser(); p.setInput(f.inputStream().buffered(), null)
        var chId = ""; var progCh = ""; var st = 0L; var sp = 0L; var n = 0
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT && n < 300_000) {
            if (ev == XmlPullParser.START_TAG) when (p.name) {
                "channel" -> chId = p.getAttributeValue(null, "id") ?: ""
                "display-name" -> if (chId.isNotEmpty()) { val d = p.nextText(); if (d.isNotBlank()) nm.putIfAbsent(norm(d), chId) }
                "programme" -> { progCh = p.getAttributeValue(null, "channel") ?: ""; st = time(p.getAttributeValue(null, "start") ?: ""); sp = time(p.getAttributeValue(null, "stop") ?: "") }
                "title" -> if (progCh.isNotEmpty()) { val t = p.nextText()
                    if (sp > from && st < to && t.isNotBlank()) { pm.getOrPut(progCh) { ArrayList() }.add(Prog(st, sp, t.trim())); n++ }
                    progCh = "" }
            } else if (ev == XmlPullParser.END_TAG && p.name == "channel") chId = ""
            ev = p.next()
        }
    }

    /** «الآن: … • التالي: …» أو null إن لم يوجد دليل لهذه القناة. */
    fun nowNext(url: String, name: String): String? {
        val n = norm(name)
        val id = item(url)?.optString("epg")?.takeIf { it.isNotBlank() } ?: names[n]
            ?: (if (n.length >= 4) names.entries.firstOrNull { (k, _) -> k.length >= 4 && (k.contains(n) || n.contains(k)) }?.value else null) ?: return null
        val l = progs[id] ?: return null; val t = System.currentTimeMillis()
        val i = l.indexOfFirst { t >= it.start && t < it.stop }; if (i < 0) return null
        val hm = SimpleDateFormat("HH:mm", Locale.US)
        val cur = l[i]; val nx = l.getOrNull(i + 1)
        return "الآن: ${cur.title} (حتى ${hm.format(cur.stop)})" + (nx?.let { " • التالي ${hm.format(it.start)}: ${it.title}" } ?: "")
    }
}
