package site.kazzaz.dardasha

import android.app.*
import android.content.*
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat

// خدمة تنبيهات مثل واتساب: تبقى شغالة بالخلفية وتجلب الرسائل الجديدة كل بضع ثوانٍ
class MsgService : Service() {
    companion object {
        const val CH = "msgs_v1"; const val CH_BG = "bg"; const val GROUP = "dd_msgs"
        @Volatile var openChat = -1
        val convo = mutableMapOf<Int, MutableList<Pair<String, Long>>>()
        val names = mutableMapOf<Int, String>()
        fun start(c: Context) { Api.load(c); if (Api.token.isEmpty()) return
            runCatching { ContextCompat.startForegroundService(c, Intent(c, MsgService::class.java)) } }
        fun clear(c: Context, from: Int) { convo.remove(from); NotificationManagerCompat.from(c).cancel(from); summary(c) }
        fun channels(c: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH, "رسائل جديدة", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true); vibrationPattern = longArrayOf(0, 250, 150, 250); enableLights(true); lightColor = 0xFF0B7A3E.toInt()
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT).build())
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE; setShowBadge(true) })
            nm.createNotificationChannel(NotificationChannel(CH_BG, "تشغيل بالخلفية", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        }
        fun show(c: Context, from: Int, silent: Boolean = false) {
            val lines = convo[from] ?: return; val name = names[from] ?: ""
            val me = Person.Builder().setName("أنا").build(); val him = Person.Builder().setName(name).setKey("u$from").build()
            val style = NotificationCompat.MessagingStyle(me)
            lines.takeLast(8).forEach { (t, at) -> style.addMessage(t, at, if (t.startsWith("أنا: ")) me else him) }
            val open = PendingIntent.getActivity(c, from, Intent(c, ChatActivity::class.java).putExtra("to", from).putExtra("name", name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val replyPi = PendingIntent.getBroadcast(c, from, Intent(c, NotifReceiver::class.java).setAction("reply").putExtra("to", from),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val readPi = PendingIntent.getBroadcast(c, 100000 + from, Intent(c, NotifReceiver::class.java).setAction("read").putExtra("to", from),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val reply = NotificationCompat.Action.Builder(android.R.drawable.ic_menu_send, "رد",  replyPi)
                .addRemoteInput(RemoteInput.Builder("txt").setLabel("اكتب رداً").build()).setAllowGeneratedReplies(true)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY).build()
            val read = NotificationCompat.Action.Builder(android.R.drawable.checkbox_on_background, "تحديد كمقروء", readPi)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ).build()
            val n = NotificationCompat.Builder(c, CH).setSmallIcon(android.R.drawable.stat_notify_chat).setColor(0xFF0B7A3E.toInt())
                .setStyle(style).setContentIntent(open).setAutoCancel(true).addAction(reply).addAction(read)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE).setPriority(NotificationCompat.PRIORITY_HIGH)
                .setGroup(GROUP).setNumber(lines.count { !it.first.startsWith("أنا: ") }).setOnlyAlertOnce(silent)
                .setDefaults(NotificationCompat.DEFAULT_ALL).build()
            runCatching { NotificationManagerCompat.from(c).notify(from, n) }
            summary(c)
        }
        fun summary(c: Context) {
            val nm = NotificationManagerCompat.from(c)
            if (convo.size < 2) { nm.cancel(0); return }
            val total = convo.values.sumOf { l -> l.count { !it.first.startsWith("أنا: ") } }
            runCatching { nm.notify(0, NotificationCompat.Builder(c, CH).setSmallIcon(android.R.drawable.stat_notify_chat).setColor(0xFF0B7A3E.toInt())
                .setContentTitle("دردشة بلدنا").setContentText("$total رسالة من ${convo.size} محادثات")
                .setStyle(NotificationCompat.InboxStyle().setSummaryText("$total رسالة جديدة"))
                .setGroup(GROUP).setGroupSummary(true).setOnlyAlertOnce(true).setAutoCancel(true).build()) }
        }
    }

    @Volatile private var run = true
    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        channels(this)
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val fg = NotificationCompat.Builder(this, CH_BG).setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle("دردشة بلدنا")
            .setContentText("جاهز لاستقبال الرسائل").setContentIntent(pi).setPriority(NotificationCompat.PRIORITY_MIN).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(999, fg, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(999, fg)
        if (!loopStarted) { loopStarted = true; Thread { loop() }.start() }
        return START_STICKY
    }
    private var loopStarted = false

    private fun loop() {
        val p = getSharedPreferences("dd", 0)
        while (run) {
            Api.load(this)
            if (Api.token.isEmpty()) { stopSelf(); return }
            val r = Api.call("inbox", mapOf("since" to p.getInt("lastN", 0)))
            if (r.optString("error") == "auth") { stopSelf(); return }
            val a = r.optJSONArray("messages")
            if (a != null && a.length() > 0) {
                val touched = mutableSetOf<Int>(); var max = p.getInt("lastN", 0)
                for (k in 0 until a.length()) {
                    val m = a.getJSONObject(k); val from = m.getInt("from"); max = maxOf(max, m.getInt("id"))
                    if (from == openChat) continue
                    names[from] = m.optString("name")
                    convo.getOrPut(from) { mutableListOf() } += m.optString("body") to m.optLong("at") * 1000
                    touched += from
                }
                p.edit().putInt("lastN", max).apply()
                Handler(Looper.getMainLooper()).post { touched.forEach { show(this, it) } }
            }
            Thread.sleep(if (a != null) 6000 else 20000)
        }
    }

    override fun onDestroy() { run = false; super.onDestroy() }
    override fun onTaskRemoved(i: Intent?) { start(this); super.onTaskRemoved(i) }
}

class NotifReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val to = i.getIntExtra("to", 0); Api.load(c)
        val res = goAsync()
        if (i.action == "reply") {
            val t = RemoteInput.getResultsFromIntent(i)?.getCharSequence("txt")?.toString()?.trim().orEmpty()
            if (t.isEmpty()) { res.finish(); return }
            Api.pool.execute {
                Api.call("send", mapOf("to" to to, "body" to t)); Api.call("markread", mapOf("to" to to))
                Handler(Looper.getMainLooper()).post {
                    MsgService.convo.getOrPut(to) { mutableListOf() } += "أنا: $t" to System.currentTimeMillis()
                    MsgService.show(c, to, silent = true); res.finish()
                }
            }
        } else {
            Api.pool.execute { Api.call("markread", mapOf("to" to to)); Handler(Looper.getMainLooper()).post { MsgService.clear(c, to); res.finish() } }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { MsgService.start(c) }
}
