package com.kazzaz.sat1000

import android.content.Context
import android.os.Handler
import android.os.Looper

/**
 * Every 1 minute while the app is open: read the small config from the site; if the admin changed the
 * servers / channel edits / design, the lists are reloaded and the open screen refreshes by itself.
 * (The big channel lists are downloaded again only when something really changed, to save data.)
 */
object AutoSync {
    @Volatile var version = 0; private set
    private val h = Handler(Looper.getMainLooper())
    private var app: Context? = null; private var on = false
    private val tick = object : Runnable { override fun run() {
        val c = app ?: return
        Thread {
            val before = Repo.cfg.optJSONObject("custom")?.toString().orEmpty() + Repo.cfg.optJSONObject("ui")?.toString().orEmpty() + Repo.sp(c).getString("srcSig", "")
            try { Repo.refresh(c, false) } catch (_: Throwable) {}
            val after = Repo.cfg.optJSONObject("custom")?.toString().orEmpty() + Repo.cfg.optJSONObject("ui")?.toString().orEmpty() + Repo.sp(c).getString("srcSig", "")
            if (before != after) { Repo.invalidateCustom(); version++ }
        }.start()
        h.postDelayed(this, 60_000)
    } }
    fun start(c: Context) { app = c.applicationContext; if (!on) { on = true; h.postDelayed(tick, 60_000) } }
    fun stop() { on = false; h.removeCallbacks(tick) }
}
