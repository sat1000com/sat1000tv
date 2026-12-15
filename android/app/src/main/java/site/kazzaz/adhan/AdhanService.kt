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
                .also { I18n.init(c) }.setContentTitle(I18n.t("اقترب موعد صلاة ${Times.NAMES[i]}")).setContentText(I18n.t("بعد ${Sched.before(c)} دقائق — ${Times.city(c)}"))
                .setContentIntent(pi).setAutoCancel(true).build()) }
        }
        /** ملف صوت الأذان المحفوظ (يُنزّل من لوحة التحكم) */
        fun soundFile(c: Context, fajr: Boolean): File = File(c.filesDir, if (fajr) "fajr.mp3" else "adhan.mp3")
        fun azkarFile(c: Context, i: Int) = File(c.filesDir, "zikr$i.mp3")
        /** يحفظ الأذكار القادمة من لوحة التحكم وينزّل أصواتها */
        fun saveAzkar(c: Context, a: org.json.JSONArray?) {
            val p = Times.p(c); p.edit().putString("azkar", (a ?: org.json.JSONArray()).toString()).apply()
            for (i in 0 until (a?.length() ?: 0)) {
                val url = a!!.getJSONObject(i).optString("audio"); val f = azkarFile(c, i)
                if (url.isBlank() || (p.getString("src_" + f.name, "") == url && f.exists())) continue
                runCatching { val tmp = File(f.path + ".tmp"); tmp.writeBytes(URL(url).readBytes()); tmp.renameTo(f); p.edit().putString("src_" + f.name, url).apply() }
            }
        }
        val DEFAULT_AZKAR = listOf(
            "الصلاة على النبي" to "اللهم صلِّ على محمد وعلى آل محمد، كما صليت على إبراهيم وعلى آل إبراهيم، إنك حميد مجيد.",
            "دعاء الوسيلة" to "اللهم ربَّ هذه الدعوة التامة، والصلاة القائمة، آتِ محمداً الوسيلة والفضيلة، وابعثه مقاماً محموداً الذي وعدته.",
            "الشهادة بعد الأذان" to "أشهد أن لا إله إلا الله وحده لا شريك له، وأن محمداً عبده ورسوله، رضيت بالله رباً، وبمحمد رسولاً، وبالإسلام ديناً.",
            "الاستغفار" to "أستغفر الله، أستغفر الله، أستغفر الله. اللهم أنت السلام ومنك السلام، تباركت يا ذا الجلال والإكرام.",
            "التسبيح" to "سبحان الله (33)، الحمد لله (33)، الله أكبر (33)، ثم: لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير.")
        fun azkar(c: Context): org.json.JSONArray { val a = runCatching { org.json.JSONArray(Times.p(c).getString("azkar", "[]")) }.getOrDefault(org.json.JSONArray())
            if (a.length() > 0) return a
            return org.json.JSONArray().apply { DEFAULT_AZKAR.forEach { (t, x) -> put(org.json.JSONObject().put("title", t).put("text", x).put("prayers", "all")) } } }
        fun downloadSounds(c: Context, adhan: String, fajr: String) {
            val p = Times.p(c)
            for ((url, f) in listOf(adhan to soundFile(c, false), fajr.ifBlank { adhan } to soundFile(c, true))) {
                if (url.isBlank() || (p.getString("src_" + f.name, "") == url && f.exists())) continue
                runCatching { val tmp = File(f.path + ".tmp"); tmp.writeBytes(URL(url).readBytes()); tmp.renameTo(f); p.edit().putString("src_" + f.name, url).apply() }
            }
        }
    }

    private var mp: MediaPlayer? = null
    private val queue = ArrayDeque<Pair<Uri, String>>()
    private fun playNext() {
        mp?.runCatching { release() }; mp = null
        val (u, title) = queue.removeFirstOrNull() ?: run { stopForeground(STOP_FOREGROUND_DETACH); stopSelf(); return }
        if (title.isNotEmpty()) zikrNotice(title)
        val vol = Times.p(this).getInt("vol", 100) / 100f
        runCatching {
            mp = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(this@AdhanService, u); setOnCompletionListener { Handler(Looper.getMainLooper()).postDelayed({ playNext() }, 1200) }
                setOnErrorListener { _, _, _ -> playNext(); true }
                setVolume(vol, vol); prepare(); start()
            }
        }.onFailure { playNext() }
    }
    private fun zikrNotice(text: String) {
        val stop = PendingIntent.getService(this, 9, Intent(this, AdhanService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 4, Intent(this, MainActivity::class.java).putExtra("tab", 2), PendingIntent.FLAG_IMMUTABLE)
        runCatching { NotificationManagerCompat.from(this).notify(77, NotificationCompat.Builder(this, CH).setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("📿 أذكار بعد الأذان").setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open).addAction(android.R.drawable.ic_media_pause, "إيقاف", stop).setOnlyAlertOnce(true).build()) }
    }
    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "stop") { stopSelf(); return START_NOT_STICKY }
        channels(this)
        val idx = i?.getIntExtra("i", 0) ?: 0
        val stop = PendingIntent.getService(this, 9, Intent(this, AdhanService::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 4, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        I18n.init(this); val title = I18n.t(if (idx == 1) "حان وقت الشروق" else "حان الآن موعد أذان ${Times.NAMES[idx]}")
        val n = NotificationCompat.Builder(this, CH).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title)
            .setContentText(I18n.t("حسب التوقيت المحلي لمدينة") + " " + Times.city(this)).setContentIntent(open).setDeleteIntent(stop)
            .addAction(android.R.drawable.ic_media_pause, I18n.t("إيقاف الأذان"), stop).setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX).setOngoing(false).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(77, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(77, n)
        val mode = Times.p(this).getInt("mode$idx", if (idx == 1) 1 else 0) // 0 أذان كامل، 1 تنبيه قصير، 2 صامت
        if (mode == 2) { stopForeground(STOP_FOREGROUND_DETACH); stopSelf(); return START_NOT_STICKY }
        val file = soundFile(this, idx == 0)
        val uri: Uri = if (mode == 0 && file.exists()) Uri.fromFile(file) else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        queue.clear(); queue += uri to ""
        // الأذكار تُشغَّل تلقائياً بعد الأذان (إن كانت مفعّلة ولم تكن الصلاة الشروق)
        if (idx != 1 && Times.p(this).getBoolean("azkarOn", true)) {
            val a = azkar(this)
            for (k in 0 until a.length()) { val o = a.getJSONObject(k); val pr = o.optString("prayers", "all")
                if (pr != "all" && !pr.split(",").contains(idx.toString())) continue
                val f = azkarFile(this, k); if (f.exists()) queue += Uri.fromFile(f) to o.optString("text", o.optString("title")) }
        }
        playNext()
        Handler(Looper.getMainLooper()).postDelayed({ stopSelf() }, 20 * 60000L)
        return START_NOT_STICKY
    }

    override fun onDestroy() { mp?.runCatching { stop(); release() }; mp = null; super.onDestroy() }
}
