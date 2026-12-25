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

    // ---------- قناة متواصلة من رابط واحد ----------
    // ytlist:ids=ID1,ID2,...      (فيديوهات مختارة من اللوحة)
    // ytlist:<رابط قائمة تشغيل أو قناة أو @handle>   (تتحدث تلقائياً)
    // أضف |shuffle في النهاية للتشغيل العشوائي
    fun isList(u: String) = u.startsWith("ytlist:")
    fun listShuffle(u: String) = u.endsWith("|shuffle")
    private val listCache = HashMap<String, Pair<List<String>, Long>>()
    /** خيط خلفي فقط: معرّفات الفيديوهات بالترتيب. */
    fun listIds(src: String): List<String> {
        val s = src.removePrefix("ytlist:").removeSuffix("|shuffle").trim()
        listCache[s]?.let { (l, t) -> if (System.currentTimeMillis() - t < 6 * 3600_000L) return l }
        val ids: List<String> = if (s.startsWith("ids=")) s.removePrefix("ids=").split(',').map { it.trim() }.filter { Regex("^[A-Za-z0-9_-]{11}$").matches(it) }
        else {
            init()
            var pl = Regex("[?&]list=([A-Za-z0-9_-]+)").find(s)?.groupValues?.get(1)
            if (pl == null) {   // channel: its uploads playlist is UU + channel id without UC
                val cid = Regex("(UC[A-Za-z0-9_-]{22})").find(s)?.groupValues?.get(1) ?: run {
                    val h = Regex("(@[^/?#\\s]+)").find(s)?.groupValues?.get(1) ?: throw Exception("رابط غير معروف")
                    Regex("\"(?:externalId|channelId)\":\"(UC[A-Za-z0-9_-]{22})\"").find(get("https://www.youtube.com/$h"))?.groupValues?.get(1) ?: throw Exception("لم أجد القناة")
                }
                pl = "UU" + cid.substring(2)
            }
            val out = ArrayList<String>()
            var info = org.schabi.newpipe.extractor.playlist.PlaylistInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/playlist?list=$pl")
            info.relatedItems.forEach { out.add(it.url) }
            var page = info.nextPage; var n = 0
            while (page != null && out.size < 300 && n++ < 6) {
                val more = org.schabi.newpipe.extractor.playlist.PlaylistInfo.getMoreItems(ServiceList.YouTube, "https://www.youtube.com/playlist?list=$pl", page)
                more.items.forEach { out.add(it.url) }; page = more.nextPage
            }
            out.mapNotNull { Regex("v=([A-Za-z0-9_-]{11})").find(it)?.groupValues?.get(1) }.distinct()
        }
        if (ids.isEmpty()) throw Exception("القائمة فارغة")
        listCache[s] = ids to System.currentTimeMillis()
        return ids
    }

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


    /** طلب مباشر لمشغّل يوتيوب بعميل iOS (HLS) أو VR (رابط مدمج). */
    private fun player(id: String, cl: String): String? = try {
        val ios = cl == "IOS"
        val client = org.json.JSONObject().put("clientName", cl).put("hl", "ar").put("gl", "TR")
        val ua: String
        if (ios) { client.put("clientVersion", "20.10.4").put("deviceMake", "Apple").put("deviceModel", "iPhone16,2").put("osName", "iPhone").put("osVersion", "18.3.2.22D82")
            ua = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)" }
        else if (cl == "TVHTML5_SIMPLY_EMBEDDED_PLAYER") { client.put("clientVersion", "2.0"); ua = "Mozilla/5.0 (PlayStation; PlayStation 4/12.00) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/15.4 Safari/605.1.15" }
        else if (cl == "ANDROID") { client.put("clientVersion", "19.44.38").put("osName", "Android").put("osVersion", "11").put("androidSdkVersion", 30)
            ua = "com.google.android.youtube/19.44.38 (Linux; U; Android 11) gzip" }
        else { client.put("clientVersion", "1.60.19").put("deviceMake", "Oculus").put("deviceModel", "Quest 3").put("osName", "Android").put("osVersion", "12L").put("androidSdkVersion", 32)
            ua = "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip" }
        val body = org.json.JSONObject().put("videoId", id).put("contentCheckOk", true).put("racyCheckOk", true)
            .put("context", org.json.JSONObject().put("client", client).apply { if (cl.startsWith("TVHTML5")) put("thirdParty", org.json.JSONObject().put("embedUrl", "https://www.youtube.com/")) })
        val c = URL("https://www.youtube.com/youtubei/v1/player?prettyPrint=false").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 12000; c.readTimeout = 15000
        c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("User-Agent", ua)
        c.outputStream.use { it.write(body.toString().toByteArray()) }
        val j = org.json.JSONObject(c.inputStream.bufferedReader().readText())
        val sd = j.optJSONObject("streamingData")
        sd?.optString("hlsManifestUrl")?.takeIf { it.isNotEmpty() } ?: run {
            val f = sd?.optJSONArray("formats"); var best: String? = null; var h = -1
            if (f != null) for (i in 0 until f.length()) { val o = f.getJSONObject(i); val u = o.optString("url")
                if (u.isNotEmpty() && o.optInt("height") > h) { h = o.optInt("height"); best = u } }
            best }
    } catch (_: Throwable) { null }

    /** يُستدعى في خيط خلفي فقط. يعيد رابط m3u8 (بث مباشر) أو أفضل رابط فيديو+صوت. */
    fun resolve(src: String): String {
        cache[src]?.let { (u, t) -> if (System.currentTimeMillis() - t < TTL) return u }
        val w = watchUrl(src); val vid = w.substringAfter("v=").take(11)
        val u = player(vid, "IOS") ?: player(vid, "ANDROID_VR") ?: player(vid, "TVHTML5_SIMPLY_EMBEDDED_PLAYER") ?: player(vid, "ANDROID") ?: run {
            init()
            val info = StreamInfo.getInfo(ServiceList.YouTube, w)
            info.hlsUrl?.takeIf { it.isNotEmpty() }
                ?: info.videoStreams.filter { !it.isVideoOnly && it.content.isNotEmpty() }.maxByOrNull { it.height }?.content
        } ?: throw Exception("لا يوجد رابط تشغيل")
        cache[src] = u to System.currentTimeMillis()
        return u
    }

    /** صورة الفيديو من يوتيوب (بوستر تلقائي) أو "" إن لم يكن رابط فيديو. */
    fun thumb(src: String): String {
        if (isList(src)) return Regex("ids=([A-Za-z0-9_-]{11})").find(src)?.let { "https://i.ytimg.com/vi/${it.groupValues[1]}/hqdefault.jpg" } ?: ""
        if (!isYt(src)) return ""
        val s = src.removePrefix("youtube:").trim()
        val id = Regex("(?:v=|youtu\\.be/|/live/|/shorts/|/embed/)([A-Za-z0-9_-]{11})").find(s)?.groupValues?.get(1)
            ?: s.takeIf { Regex("^[A-Za-z0-9_-]{11}$").matches(it) } ?: return ""
        return "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    }

    fun forget(src: String) { cache.remove(src) }
}
