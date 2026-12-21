package com.kazzaz.sat1000

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * Channels are updated every time the app is closed and opened again: the saved list shows at once,
 * the fresh one is downloaded in the background and the open screen refreshes by itself.
 */
object AutoSync {
    @Volatile var version = 0; private set
    @Volatile private var lastStamp = ""
    /** true while a film / channel plays: no background work at all, everything for the picture */
    @Volatile var paused = false
    private val h = Handler(Looper.getMainLooper())
    private var app: Context? = null; private var on = false
    private val tick = object : Runnable { override fun run() {
        val c = app ?: return
        if (paused) return
        Thread { val devChanged = try { Dev.fetch(c) } catch (_: Throwable) { false }
            if (devChanged) { try { if (Repo.refresh(c, false)) { Repo.invalidateCustom(); version++ } } catch (_: Throwable) {}; return@Thread }
            // cheap check first: only download config.json when the server copy changed
            val stamp = try { val u = java.net.URL(Repo.getStr(c, "cfgUrl").ifEmpty { Repo.DEF_CFG }); val con = u.openConnection() as java.net.HttpURLConnection
                con.requestMethod = "HEAD"; con.connectTimeout = 8000; con.readTimeout = 8000; con.setRequestProperty("Cache-Control", "no-cache")
                (con.getHeaderField("Last-Modified") ?: "") + "|" + (con.getHeaderField("ETag") ?: "") + "|" + con.contentLength.also { con.disconnect() } } catch (_: Exception) { "" }
            if (stamp.isEmpty() || stamp == "||-1" || stamp == lastStamp) { if (lastStamp.isEmpty()) lastStamp = stamp; return@Thread }   // unchanged / unknown → nothing to do
            lastStamp = stamp
            val before = Repo.cfg.optJSONObject("custom")?.toString().orEmpty() + Repo.cfg.optJSONObject("ui")?.toString().orEmpty() + Repo.sp(c).getString("srcSig", "")
            try { Repo.refresh(c, false) } catch (_: Throwable) {}
            val after = Repo.cfg.optJSONObject("custom")?.toString().orEmpty() + Repo.cfg.optJSONObject("ui")?.toString().orEmpty() + Repo.sp(c).getString("srcSig", "")
            if (before != after) { Repo.invalidateCustom(); version++ }
        }.start()
    } }
    /** no timer: asked only when a list screen is opened again (after you saved something it shows the new items) */
    fun bump() { Repo.invalidateCustom(); version++ }
    fun poke() { if (on) { h.removeCallbacks(tick); h.postDelayed(tick, 1500) } }
    /** Each time the app is opened (new start after closing): download the channel lists fresh, once. */
    fun start(c: Context) {
        app = c.applicationContext; if (on) return; on = true

        Thread { try { Dev.fetch(c.applicationContext) } catch (_: Throwable) {}
            try { if (Repo.refresh(c.applicationContext, false)) { Repo.invalidateCustom(); version++ } } catch (_: Throwable) {}
            try { Push.init(c.applicationContext) } catch (_: Throwable) {} }.start()
    }
    fun stop() { on = false; h.removeCallbacks(tick) }
}
