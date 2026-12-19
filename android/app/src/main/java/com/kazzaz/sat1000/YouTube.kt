package com.kazzaz.sat1000

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.net.HttpURLConnection
import java.net.URL

/**
 * قنوات يوتيوب داخل SAT 1000 — الرابط يُجلب من هاتف المشاهد (لا سيرفر، لا حظر).
 * الصيغ المقبولة في قائمة القنوات:
 *   youtube:@aljazeera        البث الحالي للقناة
 *   youtube:UCxxxxxxxxxxxx    البث الحالي للقناة بالـ ID
 *   youtube:VIDEO_ID          بث/فيديو معيّن (11 حرفاً)
 *   أي رابط youtube.com / youtu.be
 */
object YouTube {
    private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"
    private val cache = HashMap<String, Pair<String, Long>>()
    private const val TTL = 3 * 3600_000L
    @Volatile private var inited = false

    fun isYt(u: String) = u.startsWith("youtube:") || u.contains("youtube.com/") || u.contains("youtu.be/")

    private object Dl : Downloader() {
        override fun execute(request: Request): Response {
            val c = URL(request.url()).openConnection() as HttpURLConnection
            c.requestMethod = request.httpMethod(); c.connectTimeout = 15000; c.readTimeout = 20000
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Cookie", "CONSENT=YES+cb; SOCS=CAI")
            request.headers().forEach { (k, vs) -> vs.forEach { c.addRequestProperty(k, it) } }
            request.dataToSend()?.let { c.doOutput = true; c.outputStream.use { o -> o.write(it) } }
            val code = c.responseCode
            val body = (if (code >= 400) c.errorStream else c.inputStream)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            val hdrs = c.headerFields.filterKeys { it != null }
            return Response(code, c.responseMessage, hdrs, body, c.url.toString())
        }
    }

    private fun init() { if (!inited) synchronized(this) { if (!inited) { NewPipe.init(Dl); inited = true } } }

    private fun get(url: String): String = Dl.execute(Request.newBuilder().get(url).build()).responseBody()

    /** يحوّل قيمة القناة إلى رابط مشاهدة، ويبحث عن البث الحالي إن كانت قناة. */
    private fun watchUrl(src: String): String {
        val s = src.removePrefix("youtube:").trim()
        Regex("(?:v=|youtu\\.be/|/live/|/shorts/)([A-Za-z0-9_-]{11})").find(s)?.let { return "https://www.youtube.com/watch?v=${it.groupValues[1]}" }
        if (Regex("^[A-Za-z0-9_-]{11}$").matches(s)) return "https://www.youtube.com/watch?v=$s"
        val chan = when {
            s.startsWith("@") -> "https://www.youtube.com/$s/live"
            s.startsWith("UC") && !s.contains("/") -> "https://www.youtube.com/channel/$s/live"
            s.contains("youtube.com/") -> s.substringBefore("?").trimEnd('/').removeSuffix("/live").removeSuffix("/streams") + "/live"
            else -> throw Exception("صيغة يوتيوب غير معروفة: $src")
        }
        val html = get(chan)
        val id = Regex("<link rel=\"canonical\" href=\"https://www\\.youtube\\.com/watch\\?v=([A-Za-z0-9_-]{11})\"").find(html)?.groupValues?.get(1)
            ?: Regex("\"videoId\":\"([A-Za-z0-9_-]{11})\"").find(html)?.groupValues?.get(1)
            ?: throw Exception("القناة لا تبث الآن")
        return "https://www.youtube.com/watch?v=$id"
    }

    /** يُستدعى في خيط خلفي فقط. يعيد رابط m3u8 (بث مباشر) أو أفضل رابط فيديو+صوت. */
    fun resolve(src: String): String {
        cache[src]?.let { (u, t) -> if (System.currentTimeMillis() - t < TTL) return u }
        init()
        val info = StreamInfo.getInfo(ServiceList.YouTube, watchUrl(src))
        val u = info.hlsUrl?.takeIf { it.isNotEmpty() }
            ?: info.videoStreams.filter { !it.isVideoOnly && it.content.isNotEmpty() }.maxByOrNull { it.height }?.content
            ?: throw Exception("لا يوجد رابط تشغيل")
        cache[src] = u to System.currentTimeMillis()
        return u
    }

    /** صورة الفيديو من يوتيوب (بوستر تلقائي) أو "" إن لم يكن رابط فيديو. */
    fun thumb(src: String): String {
        if (!isYt(src)) return ""
        val s = src.removePrefix("youtube:").trim()
        val id = Regex("(?:v=|youtu\\.be/|/live/|/shorts/|/embed/)([A-Za-z0-9_-]{11})").find(s)?.groupValues?.get(1)
            ?: s.takeIf { Regex("^[A-Za-z0-9_-]{11}$").matches(it) } ?: return ""
        return "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    }

    fun forget(src: String) { cache.remove(src) }
}
