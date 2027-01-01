package site.kazzaz.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** يراقب بهدوء: الرسائل الجديدة، والبحوث المحفوظة، وإعلانات الإدارة */
class Watcher(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result {
        val c = applicationContext; Net.init(c); Store.init(c); val sp = Store.sp
        runCatching {
            val n = JSONObject(Net.raw("tatbiq/config.json")).optJSONObject("notice")
            val id = n?.optString("id").orEmpty()
            if (id.isNotEmpty() && id != sp.getString("notice", "")) { sp.edit().putString("notice", id).apply(); notify(c, 1, n!!.optString("title").ifBlank { L("بلدنا") }, n.optString("text"), n.optString("url").ifBlank { Net.BASE }) }
        }
        if (Store.logged) runCatching {
            val pg = Net.get("index.php?p=messages", false)
            if (Parse.page(pg.url) == "messages") for (m in Parse.convos(pg.doc).filter { it.unread > 0 }) {
                val key = "m_" + Parse.param(m.url, "id"); val sig = m.last + m.unread
                if (sp.getString(key, "") != sig) { sp.edit().putString(key, sig).apply(); notify(c, m.url.hashCode(), "💬 " + m.name, m.last.ifBlank { m.ad }, Net.abs(m.url)) }
            }
        }
        // تعليق جديد على إعلاناتي أو رد على تعليقي
        if (Store.logged) runCatching {
            val at = sp.getInt("soc_at", -1); val j = JSONObject(Net.raw("app-social.php?news=" + at.coerceAtLeast(0))); val max = j.optInt("max"); val l = j.optJSONArray("items")
            if (l != null) { if (at >= 0) for (i in l.length() - 1 downTo 0) { val o = l.getJSONObject(i); if (o.getInt("id") > at) notify(c, 700000 + o.getInt("id"), "💬 " + L("%1\$s علّق على: %2\$s").format(o.optString("u"), o.optString("title")), o.optString("t"), Net.BASE + "index.php?p=ad&id=" + o.getInt("ad")) }
                if (max > at) sp.edit().putInt("soc_at", max).apply() }
        }
        // جديد «مزاج»: إعجاب وتعليق وطلب صداقة
        if (Store.logged) runCatching { val at = sp.getInt("mz_at", -1); val j = Mood.get("do=notes"); if (j.optBoolean("ok")) { val l = readNotes(j); val max = l.maxOfOrNull { it.id } ?: 0; if (at >= 0) l.filter { it.id > at && it.fresh }.take(4).reversed().forEach { n -> notify(c, 760000 + n.id % 10000, "😊 " + L("مزاج بلدنا"), moodNote(n), if (n.kind == 4) "app:mood-friends" else if (n.post > 0) "app:mood?post=${n.post}" else "app:mood-notes") }; if (max > at) sp.edit().putInt("mz_at", max).apply() } }
        // تحديث جديد للموقع، للمدير وحده
        if (Store.logged && Store.admin) runCatching { val n = Center.parse(Net.raw("app-update.php?state=1"))?.new; if (n != null && sp.getString("uc_note", "") != n.v) { sp.edit().putString("uc_note", n.v).apply(); notify(c, 690001, L("تحديث جديد للموقع %s").format(n.v), n.notes.joinToString("\n"), "app:center") } }
        for (a in Store.alarms.filter { val x = Geo.byName(it.country); Geo.pick == null || x == null || x === Geo.pick }) runCatching {
            val own = Geo.byName(a.country); val l = Store.here(Parse.cards(Parse.main(Net.get(a.url, false).doc))).filter { c -> own == null || Geo.startOf(c.city).let { it == null || it === own } }; val fresh = l.filter { it.id > a.seen }
            if (fresh.isNotEmpty()) {
                Store.setAlarm(a.copy(seen = fresh.maxOf { it.id }))
                notify(c, a.url.hashCode(), L("🔔 إعلان جديد: ") + a.name, fresh.joinToString("\n") { it.title + " — " + it.price }, Net.abs(if (fresh.size == 1) fresh[0].url else a.url))
            }
        }
        runCatching { val h = Net.get("index.php", false); Store.session(h); IconBadge.set(c, Store.unread + IconBadge.fresh(Store.here(Parse.sections(h.doc).flatMap { it.cards }), IconBadge.last())) }
        return Result.success()
    }
    companion object {
        fun start(c: Context) = WorkManager.getInstance(c).enqueueUniquePeriodicWork("watch", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<Watcher>(15, TimeUnit.MINUTES).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
        fun notify(c: Context, id: Int, title: String, text: String, url: String) {
            val nm = c.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("main", L("رسائل وتنبيهات بلدنا"), NotificationManager.IMPORTANCE_HIGH))
            val pi = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse(url)), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            nm.notify(id, NotificationCompat.Builder(c, "main").setSmallIcon(R.drawable.ic_stat).setColor(0xFF8E0B12.toInt()).setContentTitle(title).setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_HIGH).setContentIntent(pi).build())
        }
    }
}
