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
    /** Each time the app is opened (new start after closing): download the channel lists fresh, once. */
    fun start(c: Context) {
        app = c.applicationContext; if (on) return; on = true
        Thread { try { if (Repo.refresh(c.applicationContext, true)) { Repo.invalidateCustom(); version++ } } catch (_: Throwable) {} }.start()
    }
    fun stop() { on = false; h.removeCallbacks(tick) }
}
