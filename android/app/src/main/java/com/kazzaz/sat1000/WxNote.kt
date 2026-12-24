package com.kazzaz.sat1000

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat

/** 🌤 weather on the lock screen with the SAT 1000 logo — a quiet notification, refreshed every hour */
object WxNote {
    private const val CH = "wx"; private const val ID = 7301
    fun on(c: Context) = Repo.sp(c).getString("wxNote", "true") != "false"
    fun set(c: Context, v: Boolean) { Repo.sp(c).edit().putString("wxNote", if (v) "true" else "false").apply(); if (v) start(c) else stop(c) }

    fun start(c: Context) {
        if (!on(c)) return
        Weather.cached(c)?.let { show(c, it) }
        Thread { Weather.load(c)?.let { show(c, it) } }.start()
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, android.os.SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_HOUR, AlarmManager.INTERVAL_HOUR, pi(c))
    }
    fun stop(c: Context) {
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(c))
        (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(ID)
    }
    private fun pi(c: Context) = PendingIntent.getBroadcast(c, 7301, Intent(c, WxReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun show(c: Context, w: Weather.W) {
        try { WxWidget.updateAll(c) } catch (_: Throwable) {}
        if (!on(c)) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CH) == null)
            nm.createNotificationChannel(NotificationChannel(CH, "الطقس — SAT 1000", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false); setSound(null, null); enableVibration(false); lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC })
        val (ic, tx) = Weather.look(w)
        val logo = try { c.assets.open("home_logo.png").use { BitmapFactory.decodeStream(it) } } catch (_: Exception) { null }
        val open = PendingIntent.getActivity(c, 0, Intent(c, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, CH).setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("$ic ${w.temp}°  ${w.city}" + if (tx.isNotEmpty()) " • $tx" else "")
            .setContentText("↑${w.hi}°  ↓${w.lo}°   💧${w.hum}%   ${w.wind} كم/س   •  SAT 1000 TV")
            .setLargeIcon(logo).setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(0xFFD9B44A.toInt()).setContentIntent(open).build()
        try { nm.notify(ID, n) } catch (_: SecurityException) {}
    }
}

class WxReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED) { WxNote.start(c); return }
        val pr = goAsync()
        Thread { try { Repo.sp(c).edit().putLong("wxT", 0).apply(); Weather.load(c)?.let { WxNote.show(c, it) } } finally { pr.finish() } }.start()
    }
}
