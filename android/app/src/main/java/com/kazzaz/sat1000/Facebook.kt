package com.kazzaz.sat1000

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * فيديوهات فيسبوك العامة داخل SAT 1000 — الرابط يُجلب من جهاز المشاهد نفسه.
 * يقبل: facebook.com/…/videos/ID ، /watch?v=ID ، /reel/ID ، /share/v/… ، /share/r/… ، fb.watch/…
 * إذا لم يوجد رابط مباشر يُفتح مشغّل فيسبوك الرسمي (FbWebActivity).
 */
object Facebook {
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    data class Info(val page: String, val title: String, val thumb: String, val direct: String)
    private val cache = HashMap<String, Pair<Info, Long>>()
    private const val TTL = 2 * 3600_000L

    private val LINK = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)
    /** أول رابط فيسبوك داخل أي نص (تطبيق فيسبوك يشارك أحياناً نصاً مع الرابط). */
    fun find(text: String): String? = LINK.findAll(text).map { it.value }.firstOrNull { isFb(it) }
        ?: text.trim().takeIf { !it.contains(' ') && !it.contains("://") }?.let { "https://$it" }?.takeIf { isFb(it) }
    fun isFb(u: String): Boolean = try {
        val h = URL(u).host.lowercase()
        h == "facebook.com" || h.endsWith(".facebook.com") || h == "fb.watch" || h == "fb.com" || h.endsWith(".fb.com")
    } catch (_: Exception) { false }

    private val VID = Regex("(?:/videos/(?:[^/?#]+/)?|/reel/|[?&]v=|[?&]video_id=)(\\d{6,})")
    fun videoId(u: String) = VID.find(u)?.groupValues?.get(1)

    private fun open(u: String): Pair<String, String> {   // final address, html
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 12000; c.readTimeout = 20000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", UA); c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        c.setRequestProperty("Accept-Language", "ar,en;q=0.8")
        c.setRequestProperty("Sec-Fetch-Mode", "navigate"); c.setRequestProperty("Sec-Fetch-Dest", "document"); c.setRequestProperty("Sec-Fetch-Site", "none")
        try {
            val html = (if (c.responseCode >= 400) c.errorStream else c.inputStream)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            return c.url.toString() to html
        } finally { c.disconnect() }
    }

    private fun unesc(s: String): String {
        val t = Regex("\\\\u([0-9a-fA-F]{4})").replace(s) { it.groupValues[1].toInt(16).toChar().toString() }
        return t.replace("\\/", "/").replace("&amp;", "&")
    }
    private fun html(s: String) = Regex("&#(x[0-9a-fA-F]+|\\d+);").replace(s) { m ->
        val v = m.groupValues[1]; val n = if (v[0] == 'x') v.drop(1).toInt(16) else v.toInt(); String(Character.toChars(n)) }
        .replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
    private fun meta(h: String, p: String) = Regex("<meta (?:property|name)=\"$p\" content=\"([^\"]*)\"").find(h)?.groupValues?.get(1)?.let { html(it) } ?: ""

    private val HD = Regex("\"?(?:browser_native_hd_url|playable_url_quality_hd|hd_src_no_ratelimit|hd_src)\"?\\s*:\\s*\"(https?:[^\"]+)\"")
    private val SD = Regex("\"?(?:browser_native_sd_url|playable_url|sd_src_no_ratelimit|sd_src)\"?\\s*:\\s*\"(https?:[^\"]+)\"")
    private val PROG = Regex("\"progressive_url\":\"(https?:[^\"]+)\"[^{}]{0,200}\"metadata\":\\{\"quality\":\"(HD|SD)\"")
    /** الصفحة تحوي أحياناً فيديوهات مقترحة: نأخذ الرابط الأقرب لرقم الفيديو المطلوب، والأعلى جودة. */
    internal fun pick(h: String, id: String?): String? {
        val marks = if (id == null) emptyList() else Regex("\"$id\"").findAll(h).map { it.range.first }.toList()
        fun dist(p: Int) = if (marks.isEmpty()) p else marks.minOf { kotlin.math.abs(it - p) }
        val hd = ArrayList<Pair<Int, String>>(); val sd = ArrayList<Pair<Int, String>>()
        HD.findAll(h).forEach { hd.add(dist(it.range.first) to it.groupValues[1]) }
        SD.findAll(h).forEach { sd.add(dist(it.range.first) to it.groupValues[1]) }
        PROG.findAll(h).forEach { (if (it.groupValues[2] == "HD") hd else sd).add(dist(it.range.first) to it.groupValues[1]) }
        val a = hd.minByOrNull { it.first }; val b = sd.minByOrNull { it.first }
        val best = when { a == null -> b; b == null -> a; a.first <= b.first + 6000 -> a; else -> b } ?: return null
        return unesc(best.second)
    }

    fun embed(page: String) = "https://www.facebook.com/plugins/video.php?href=" + URLEncoder.encode(page, "UTF-8") + "&show_text=false&autoplay=true&mute=0&allowfullscreen=true"

    /** خيط خلفي فقط. direct فارغ = لا يوجد رابط مباشر. */
    fun info(src: String): Info {
        synchronized(cache) { cache[src]?.let { (i, t) -> if (System.currentTimeMillis() - t < TTL) return i } }
        var page = src; var title = ""; var thumb = ""; var direct: String? = null
        fun visit(u: String, main: Boolean) { try {
            val (fin, h) = open(u)
            if (main) { // الروابط القصيرة تتحول للرابط الأصلي، وأحياناً عبر صفحة تسجيل الدخول
                val real = Regex("[?&]next=([^&]+)").find(fin)?.let { URLDecoder.decode(it.groupValues[1], "UTF-8") } ?: fin
                if (isFb(real) && !real.contains("/login")) page = real
                val og = meta(h, "og:url"); if (videoId(page) == null && isFb(og) && videoId(og) != null) page = og }
            if (title.isEmpty()) title = meta(h, "og:title"); if (thumb.isEmpty()) thumb = meta(h, "og:image")
            direct = pick(h, videoId(page))
        } catch (_: Exception) {} }
        visit(src, true)
        val id = videoId(page)
        if (direct == null) visit(embed(if (id != null) "https://www.facebook.com/watch/?v=$id" else page), false)
        if (direct == null && id != null) visit("https://www.facebook.com/reel/$id", false)
        if (direct == null && id != null) visit("https://www.facebook.com/watch/?v=$id", false)
        if (Regex("^(facebook|log in.*|تسجيل الدخول.*|فيسبوك)$", RegexOption.IGNORE_CASE).matches(title.trim())) title = ""
        title = title.replace(Regex("^[^|]*(?:views|reactions|shares|مشاهد|تفاعل|مشارك)[^|]*\\|\\s*"), "").replace(Regex("^.*\\| (?:Facebook|فيسبوك)$"), "").replace(Regex("[\\u200e\\u200f]"), "").replace(Regex("\\s+"), " ").trim().take(120)
        val i = Info(page.substringBefore("&rdid").substringBefore("?rdid"), title, thumb, direct ?: "")
        if (i.direct.isNotEmpty()) synchronized(cache) { cache[src] = i to System.currentTimeMillis() }
        return i
    }
    fun forget(src: String) { synchronized(cache) { cache.remove(src) } }
}
