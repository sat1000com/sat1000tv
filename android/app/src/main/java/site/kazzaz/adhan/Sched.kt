package site.kazzaz.adhan

import android.app.*
import android.content.*
import android.os.Build
import androidx.core.content.ContextCompat

// جدولة الأذان التلقائي حتى لو كان التطبيق مغلقاً
object Sched {
    fun enabled(c: Context, i: Int) = Times.p(c).getBoolean("on$i", i != 1)
    fun before(c: Context) = Times.p(c).getInt("before", 0)

    fun schedule(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        val now = System.currentTimeMillis()
        // ابحث عن أقرب حدث: أذان مفعّل أو تنبيه قبله
        var best: Triple<Long, Int, Boolean>? = null
        for (d in listOfNotNull(Times.today(c, false), Times.tomorrow(c, false))) {
            d.times.forEachIndexed { i, t ->
                if (!enabled(c, i)) return@forEachIndexed
                if (t > now && (best == null || t < best!!.first)) best = Triple(t, i, false)
                val pre = t - before(c) * 60000L
                if (before(c) > 0 && i != 1 && pre > now && (best == null || pre < best!!.first)) best = Triple(pre, i, true)
            }
        }
        val b = best ?: return
        val pi = PendingIntent.getBroadcast(c, 1, Intent(c, AlarmReceiver::class.java).putExtra("i", b.second).putExtra("pre", b.third),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val show = PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        runCatching {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, b.first, pi)
            else am.setAlarmClock(AlarmManager.AlarmClockInfo(b.first, show), pi)
        }
        Times.p(c).edit().putLong("nextAlarm", b.first).putInt("nextIdx", b.second).apply()
    }

    /** تحديث بيانات الشهر القادم بالخلفية ثم إعادة الجدولة */
    fun refresh(c: Context) = Thread {
        val cal = java.util.Calendar.getInstance()
        Times.month(c, cal.get(1), cal.get(2) + 1); cal.add(2, 1); Times.month(c, cal.get(1), cal.get(2) + 1)
        schedule(c)
    }.start()
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val idx = i.getIntExtra("i", 0); val pre = i.getBooleanExtra("pre", false)
        if (pre) AdhanService.preNotice(c, idx)
        else runCatching { ContextCompat.startForegroundService(c, Intent(c, AdhanService::class.java).putExtra("i", idx)) }
        Sched.refresh(c)
    }
}

class BootReceiver : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { Sched.refresh(c) } }
