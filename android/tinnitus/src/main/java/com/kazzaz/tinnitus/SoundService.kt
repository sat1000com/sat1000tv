package com.kazzaz.tinnitus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager

/** Keeps the therapy sound playing with the screen off; counts the session time and program days. */
class SoundService : Service() {
    companion object {
        @Volatile var left = 0          // seconds left in the session
        @Volatile var running = false
        var onTick: (() -> Unit)? = null
        fun start(c: Context, minutes: Int) {
            val i = Intent(c, SoundService::class.java).putExtra("min", minutes)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
        }
        fun stop(c: Context) { c.startService(Intent(c, SoundService::class.java).setAction("stop")) }
    }
    private val h = Handler(Looper.getMainLooper())
    private var total = 0
    private var wl: PowerManager.WakeLock? = null
    private val tick = object : Runnable {
        override fun run() {
            left--; onTick?.invoke()
            if (left % 30 == 0) notifyNow()
            if (left <= 0) { finishSession(); return }
            h.postDelayed(this, 1000)
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (i?.action == "stop") { end(); return START_NOT_STICKY }
        total = (i?.getIntExtra("min", 30) ?: 30) * 60; left = total; running = true
        if (Build.VERSION.SDK_INT >= 26) (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(NotificationChannel("s", "جلسة العلاج", NotificationManager.IMPORTANCE_LOW))
        val n = build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(1, n)
        wl = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tinnitus:s").apply { acquire(total * 1000L + 60000) }
        Engine.start()
        h.removeCallbacks(tick); h.postDelayed(tick, 1000); onTick?.invoke()
        return START_NOT_STICKY
    }

    private fun build(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, SoundService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        @Suppress("DEPRECATION")
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "s") else Notification.Builder(this)
        return b.setSmallIcon(R.drawable.ic_ear).setContentTitle("جلسة علاج الطنين")
            .setContentText("باقي ${left / 60}:${String.format(java.util.Locale.US, "%02d", left % 60)}")
            .setOngoing(true).setContentIntent(open).setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(Notification.Action.Builder(null, "⏹ إيقاف", stop).build()).build()
    }
    private fun notifyNow() { try { (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(1, build()) } catch (_: Exception) {} }

    private fun finishSession() {
        // a full session counts as one program day (once per calendar day)
        val sp = getSharedPreferences("t", MODE_PRIVATE); val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
        if (sp.getString("last", "") != today) sp.edit().putInt("day", sp.getInt("day", 0) + 1).putString("last", today).apply()
        // gentle fade out
        val v = Engine.volume
        for (k in 1..20) h.postDelayed({ Engine.volume = v * (1 - k / 20.0) }, k * 150L)
        h.postDelayed({ Engine.volume = v; end() }, 3200)
    }

    private fun end() {
        h.removeCallbacks(tick); running = false; left = 0
        Engine.mode = "off"; Engine.stop()
        try { wl?.release() } catch (_: Exception) {}
        onTick?.invoke()
        stopFg()
        stopSelf()
    }

    @Suppress("DEPRECATION")
    private fun stopFg() { if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true) }

    override fun onDestroy() { h.removeCallbacksAndMessages(null); super.onDestroy() }
}
