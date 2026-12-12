package com.kazzaz.sat1000

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Records a live stream to a file on this device (HLS segments or direct stream). Supports pause/resume. */
object Recorder {
    @Volatile var active = false; private set
    @Volatile var paused = false
    @Volatile var bytes = 0L; private set
    @Volatile var channel = ""; private set
    var file: File? = null; private set
    var startedAt = 0L; private set
    private var worker: Thread? = null
    private var audioWorker: Thread? = null

    fun dir(ctx: Context): File = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "recordings").apply { mkdirs() }

    fun start(ctx: Context, url: String, name: String): File {
        stop()
        val safe = name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "channel" }
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm", java.util.Locale.US).format(java.util.Date())
        val f = File(dir(ctx), "${safe}_$stamp.ts")
        file = f; channel = name; bytes = 0; paused = false; active = true; startedAt = System.currentTimeMillis()
        worker = Thread {
            try {
                if (isHls(url)) {
                    val (video, audio) = pickHls(url)
                    if (audio != null) {
                        val af = File(f.parentFile, f.nameWithoutExtension + ".audio.ts")
                        audioWorker = Thread { try { FileOutputStream(af, true).use { hls(audio, it, false) } } catch (_: Exception) {} }.apply { isDaemon = true; start() }
                    }
                    FileOutputStream(f, true).use { hls(video, it, true) }
                } else FileOutputStream(f, true).use { direct(url, it) }
            } catch (_: Exception) {} finally { active = false }
        }.apply { isDaemon = true; start() }
        return f
    }

    fun stop() { active = false; worker?.interrupt(); audioWorker?.interrupt(); worker = null; audioWorker = null }

    private fun open(u: String): HttpURLConnection {
        var c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 20000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) SAT1000TV")
        if (c.responseCode in 300..399) { val l = c.getHeaderField("Location"); c.disconnect(); c = URL(URL(u), l).openConnection() as HttpURLConnection }
        return c
    }

    private fun isHls(u: String) = u.substringBefore('?').lowercase().endsWith(".m3u8") || u.contains("m3u8")

    private fun text(u: String) = open(u).inputStream.bufferedReader().use { it.readText() }

    private fun copy(u: String, out: FileOutputStream, live: Boolean, countBytes: Boolean = true) {
        val buf = ByteArray(64 * 1024)
        open(u).inputStream.use { inp ->
            while (active) {
                val n = inp.read(buf); if (n < 0) break
                if (!paused) { out.write(buf, 0, n); if (countBytes) bytes += n }
                else if (!live) { }
            }
        }
    }

    private fun direct(url: String, out: FileOutputStream) {
        while (active) { try { copy(url, out, true) } catch (_: Exception) { Thread.sleep(2000) } }
    }

    /** Choose a video variant that already contains audio; if audio is a separate rendition, return its playlist too. */
    private fun pickHls(url: String): Pair<String, String?> {
        val master = text(url)
        if (!master.contains("#EXT-X-STREAM-INF")) return url to null
        val lines = master.lines()
        data class V(val bw: Long, val uri: String, val audioGroup: String?, val codecs: String)
        val vs = mutableListOf<V>()
        for (i in lines.indices) if (lines[i].startsWith("#EXT-X-STREAM-INF")) {
            val l = lines[i]
            val next = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") } ?: continue
            vs.add(V(Regex("BANDWIDTH=(\\d+)").find(l)?.groupValues?.get(1)?.toLongOrNull() ?: 0,
                URL(URL(url), next.trim()).toString(), Regex("AUDIO=\"([^\"]+)\"").find(l)?.groupValues?.get(1),
                Regex("CODECS=\"([^\"]+)\"").find(l)?.groupValues?.get(1) ?: ""))
        }
        if (vs.isEmpty()) return url to null
        val muxed = vs.filter { it.audioGroup == null }
        if (muxed.isNotEmpty()) return muxed.maxBy { it.bw }.uri to null
        val v = vs.maxBy { it.bw }
        val media = lines.filter { it.startsWith("#EXT-X-MEDIA") && it.contains("TYPE=AUDIO") && it.contains("GROUP-ID=\"${v.audioGroup}\"") }
        val pick = media.firstOrNull { it.contains("DEFAULT=YES") } ?: media.firstOrNull()
        val au = pick?.let { Regex("URI=\"([^\"]+)\"").find(it)?.groupValues?.get(1) }?.let { URL(URL(url), it).toString() }
        return v.uri to au
    }

    private fun hls(media: String, out: FileOutputStream, countBytes: Boolean) {
        val seen = LinkedHashSet<String>(); var initDone = false
        while (active) {
            try {
                val pl = text(media)
                val target = Regex("#EXT-X-TARGETDURATION:(\\d+)").find(pl)?.groupValues?.get(1)?.toLongOrNull() ?: 4
                if (!initDone) Regex("#EXT-X-MAP:URI=\"([^\"]+)\"").find(pl)?.groupValues?.get(1)?.let { try { copy(URL(URL(media), it).toString(), out, false, countBytes) } catch (_: Exception) {} }
                initDone = true
                for (line in pl.lines()) {
                    if (!active) break
                    val l = line.trim(); if (l.isEmpty() || l.startsWith("#")) continue
                    val seg = URL(URL(media), l).toString()
                    if (seen.add(seg)) { if (paused) continue; try { copy(seg, out, false, countBytes) } catch (_: Exception) {} }
                }
                while (seen.size > 500) seen.remove(seen.first())
                if (pl.contains("#EXT-X-ENDLIST")) break
                Thread.sleep(maxOf(1000L, target * 500))
            } catch (_: InterruptedException) { break } catch (_: Exception) { try { Thread.sleep(2000) } catch (_: InterruptedException) { break } }
        }
    }
}
