package com.kazzaz.sat1000

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/** Foreground service: while the app is in the background the system does not stop the stream. */
class KeepAlive : Service() {
    private var wifi: WifiManager.WifiLock? = null
    private var cpu: PowerManager.WakeLock? = null
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("bg", "التشغيل في الخلفية", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 1, packageManager.getLaunchIntentForPackage(packageName), PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "bg") else @Suppress("DEPRECATION") Notification.Builder(this)
        val n = b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("SAT 1000 TV").setContentText("▶ " + (i?.getStringExtra("t") ?: "البث يعمل في الخلفية")).setContentIntent(open).setOngoing(true).build()
        try { if (Build.VERSION.SDK_INT >= 29) startForeground(77, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(77, n) } catch (_: Exception) { stopSelf() }
        if (wifi == null) try { wifi = (applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "sat:bg").apply { acquire() } } catch (_: Exception) {}
        if (cpu == null) try { cpu = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sat:bg").apply { acquire(6 * 3600 * 1000L) } } catch (_: Exception) {}
        return START_NOT_STICKY
    }
    override fun onDestroy() { try { wifi?.release() } catch (_: Exception) {}; try { cpu?.release() } catch (_: Exception) {}; super.onDestroy() }
    companion object {
        fun start(c: Context, title: String) = try { val i = Intent(c, KeepAlive::class.java).putExtra("t", title); if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i); Unit } catch (_: Exception) {}
        fun stop(c: Context) { try { c.stopService(Intent(c, KeepAlive::class.java)) } catch (_: Exception) {} }
    }
}
