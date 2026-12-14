package site.kazzaz.adhan

import android.app.*
import android.content.*
import android.media.*
import android.net.Uri
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.io.File
import java.net.URL

// تشغيل صوت الأذان مع إشعار فيه زر إيقاف
class AdhanService : Service() {
    companion object {
        const val CH = "adhan_v1"; const val CH_PRE = "pre_v1"
        fun channels(c: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH, "الأذان", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); enableVibration(true) })
            nm.createNotificationChannel(NotificationChannel(CH_PRE, "تنبيه قبل الأذان", NotificationManager.IMPORTANCE_DEFAULT))
        }
        fun preNotice(c: Context, i: Int) {
            channels(c)
            val pi = PendingIntent.getActivity(c, 3, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            runCatching { NotificationManagerCompat.from(c).notify(20 + i, NotificationCompat.Builder(c, CH_PRE).setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("اقترب موعد صلاة ${Times.NAMES[i]}").setContentText("بعد ${Sched.before(c)} دقائق — ${Times.city(c)}")
                .setContentIntent(pi).setAutoCancel(true).build()) }
        }
        /** ملف صوت الأذان المحفوظ (يُنزّل من لوحة التحكم) */
        fun soundFile(c: Context, fajr: Boolean): File = File(c.filesDir, if (fajr) "fajr.mp3" else "adhan.mp3")
        fun downloadSounds(c: Context, adhan: String, fajr: String) {
            val p = Times.p(c)
            for ((url, f) in listOf(adhan to soundFile(c, false), fajr.ifBlank { adhan } to soundFile(c, true))) {
                if (url.isBlank() || (p.getString("src_" + f.name, "") == url && f.exists())) continue
                runCatching { val tmp = File(f.path + ".tmp"); tmp.writeBytes(URL(url).readBytes()); tmp.renameTo(f); p.edit().putString("src_" + f.name, url).apply() }
            }
        }
    }

    private var mp: MediaPlayer? = null
    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "stop") { stopSelf(); return START_NOT_STICKY }
        channels(this)
        val idx = i?.getIntExtra("i", 0) ?: 0
        val stop = PendingIntent.getService(this, 9, Intent(this, AdhanService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 4, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val title = if (idx == 1) "حان وقت الشروق" else "حان الآن موعد أذان ${Times.NAMES[idx]}"
        val n = NotificationCompat.Builder(this, CH).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title)
            .setContentText("حسب التوقيت المحلي لمدينة ${Times.city(this)}").setContentIntent(open).setDeleteIntent(stop)
            .addAction(android.R.drawable.ic_media_pause, "إيقاف الأذان", stop).setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX).setOngoing(false).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(77, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(77, n)
        val mode = Times.p(this).getInt("mode$idx", if (idx == 1) 1 else 0) // 0 أذان كامل، 1 تنبيه قصير، 2 صامت
        if (mode == 2) { stopForeground(STOP_FOREGROUND_DETACH); stopSelf(); return START_NOT_STICKY }
        val file = soundFile(this, idx == 0)
        val uri: Uri = if (mode == 0 && file.exists()) Uri.fromFile(file) else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        runCatching {
            mp = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(this@AdhanService, uri); setOnCompletionListener { stopForeground(STOP_FOREGROUND_DETACH); stopSelf() }
                setVolume(Times.p(this@AdhanService).getInt("vol", 100) / 100f, Times.p(this@AdhanService).getInt("vol", 100) / 100f)
                prepare(); start()
            }
        }.onFailure { stopForeground(STOP_FOREGROUND_DETACH); stopSelf() }
        Handler(Looper.getMainLooper()).postDelayed({ stopSelf() }, 6 * 60000L)
        return START_NOT_STICKY
    }

    override fun onDestroy() { mp?.runCatching { stop(); release() }; mp = null; super.onDestroy() }
}
