package com.kazzaz.sat1000

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Sends a heartbeat to the server every 60 s: device id, current channel, app version. */
object Presence {
    @Volatile var channel = ""
    private var started = false
    const val BASE = "https://kazzaz.site/sapro/"

    private var app: Context? = null
    fun start(ctx: Context) {
        app = ctx.applicationContext
        if (started) return; started = true
        val sp = ctx.getSharedPreferences("sat", Context.MODE_PRIVATE)
        val id = sp.getString("devId", null) ?: java.util.UUID.randomUUID().toString().replace("-", "").also { sp.edit().putString("devId", it).apply() }
        Thread {
            while (true) {
                ping(id)
                try { Thread.sleep(60_000) } catch (_: InterruptedException) { break }
            }
        }.apply { isDaemon = true; start() }
    }

    fun ping(id: String) {
        try {
            val n = app?.let { NetInfo.info(it) } ?: emptyMap()
            val u = BASE + "ping.php?id=" + id + "&v=" + BuildConfig.VERSION_NAME + "&ch=" + URLEncoder.encode(channel, "UTF-8") +
                n.entries.joinToString("") { "&" + it.key + "=" + URLEncoder.encode(it.value, "UTF-8") }
            val c = URL(u).openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 8000
            c.inputStream.use { it.readBytes() }; c.disconnect()
        } catch (_: Exception) {}
    }
}
