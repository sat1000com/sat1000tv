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

    fun dir(ctx: Context): File = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "recordings").apply { mkdirs() }

    fun start(ctx: Context, url: String, name: String): File {
        stop()
        val safe = name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifEmpty { "channel" }
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm", java.util.Locale.US).format(java.util.Date())
        val f = File(dir(ctx), "${safe}_$stamp.ts")
        file = f; channel = name; bytes = 0; paused = false; active = true; startedAt = System.currentTimeMillis()
        worker = Thread { try { FileOutputStream(f, true).use { out -> if (isHls(url)) hls(url, out) else direct(url, out) } } catch (_: Exception) {} finally { active = false } }.apply { isDaemon = true; start() }
        return f
    }

    fun stop() { active = false; worker?.interrupt(); worker = null }

    private fun open(u: String): HttpURLConnection {
        var c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 20000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) SAT1000TV")
        if (c.responseCode in 300..399) { val l = c.getHeaderField("Location"); c.disconnect(); c = URL(URL(u), l).openConnection() as HttpURLConnection }
        return c
    }

    private fun isHls(u: String) = u.substringBefore('?').lowercase().endsWith(".m3u8") || u.contains("m3u8")

    private fun text(u: String) = open(u).inputStream.bufferedReader().use { it.readText() }

    private fun copy(u: String, out: FileOutputStream, live: Boolean) {
        val buf = ByteArray(64 * 1024)
        open(u).inputStream.use { inp ->
            while (active) {
                val n = inp.read(buf); if (n < 0) break
                if (!paused) { out.write(buf, 0, n); bytes += n }
                else if (!live) { }
            }
        }
    }

    private fun direct(url: String, out: FileOutputStream) {
        while (active) { try { copy(url, out, true) } catch (_: Exception) { Thread.sleep(2000) } }
    }

    private fun hls(url: String, out: FileOutputStream) {
        var media = url
        val master = text(url)
        if (master.contains("#EXT-X-STREAM-INF")) {
            val lines = master.lines(); var bestBw = -1L; var pick: String? = null
            for (i in lines.indices) if (lines[i].startsWith("#EXT-X-STREAM-INF")) {
                val bw = Regex("BANDWIDTH=(\\d+)").find(lines[i])?.groupValues?.get(1)?.toLongOrNull() ?: 0
                val next = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") } ?: continue
                if (bw > bestBw) { bestBw = bw; pick = next.trim() }
            }
            if (pick != null) media = URL(URL(url), pick).toString()
        }
        val seen = LinkedHashSet<String>()
        while (active) {
            try {
                val pl = text(media)
                val target = Regex("#EXT-X-TARGETDURATION:(\\d+)").find(pl)?.groupValues?.get(1)?.toLongOrNull() ?: 4
                for (line in pl.lines()) {
                    if (!active) break
                    val l = line.trim(); if (l.isEmpty() || l.startsWith("#")) continue
                    val seg = URL(URL(media), l).toString()
                    if (seen.add(seg)) { if (paused) continue; try { copy(seg, out, false) } catch (_: Exception) {} }
                }
                while (seen.size > 500) seen.remove(seen.first())
                if (pl.contains("#EXT-X-ENDLIST")) break
                Thread.sleep(maxOf(1000L, target * 500))
            } catch (_: InterruptedException) { break } catch (_: Exception) { try { Thread.sleep(2000) } catch (_: InterruptedException) { break } }
        }
    }
}
