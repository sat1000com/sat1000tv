package com.kazzaz.sat1000

import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** Quick "does this link answer?" check for the channels of the open group: green / red dot before playing. */
object LinkCheck {
    private val res = ConcurrentHashMap<String, Pair<Boolean, Long>>()   // url -> (ok, time)
    private val pending = ConcurrentHashMap.newKeySet<String>()
    // newest requests first (the cards on screen now), 10 at a time
    private val pool = java.util.concurrent.ThreadPoolExecutor(4, 4, 30, java.util.concurrent.TimeUnit.SECONDS,
        object : java.util.concurrent.LinkedBlockingDeque<Runnable>() { override fun offer(e: Runnable) = offerFirst(e) })
    /** null = not checked yet, true = works, false = does not answer */
    fun state(u: String): Boolean? = res[u]?.takeIf { System.currentTimeMillis() - it.second < 10 * 60_000 }?.first
    /** leaving a section: drop every check still waiting (isolation — no work for screens you left) */
    fun cancelAll() { pool.queue.clear(); pending.clear() }
    fun check(urls: List<String>, done: (String) -> Unit) {
        for (u in urls) {
            if (state(u) != null || u.startsWith("xtseries:") || !pending.add(u)) continue
            pool.execute {
                val ok = probe(u) || (u.startsWith("http") && probe(Repo.swapScheme(u)))
                res[u] = ok to System.currentTimeMillis(); pending.remove(u); done(u)
            }
        }
    }
    private fun probe(u: String): Boolean = try {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 4000; c.readTimeout = 5000; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "VLC/3.0.20 LibVLC/3.0.20"); c.setRequestProperty("Range", "bytes=0-2047")
        val code = c.responseCode
        val ok = code in 200..399 && (c.inputStream.use { it.read(ByteArray(512)) } > 0)
        c.disconnect(); ok
    } catch (_: Throwable) { false }
}
