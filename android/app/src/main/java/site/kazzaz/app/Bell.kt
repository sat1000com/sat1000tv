package site.kazzaz.app

import android.annotation.SuppressLint
import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import java.io.IOException
import java.util.Calendar

/** تنبيه صوتي للمدير عندما يدخل أحد الموقع أو التطبيق. الموقع لا يعطي الأسماء إلا للمدير العام */
object Bell {
    class Guest(val id: Int, val ago: Long, val uid: Int, val name: String, val app: Boolean, val model: String, val fresh: Boolean)
    class Live(val max: Int, val online: Int, val items: List<Guest>)
    enum class State { WAIT, OK, OFFLINE, LOGIN, OLD }
    /** null إن لم يكن الرد من ملف الموقع الجديد */
    fun parse(s: String): Live? = runCatching { val j = JSONObject(s); if (!j.has("max")) return null; val a = j.getJSONArray("items"); Live(j.getInt("max"), j.optInt("online"), (0 until a.length()).map { a.getJSONObject(it).let { o -> Guest(o.getInt("id"), o.optLong("at"), o.optInt("u"), o.optString("n"), o.optString("s") == "app", o.optString("m"), o.optInt("f") == 1) } }) }.getOrNull()
    /** من نرنّ لهم: بعد آخر ما سمعناه، وليس قديماً من وقت كان فيه الهاتف بلا اتصال */
    fun ring(l: Live, at: Int, members: Boolean): List<Guest> = if (at < 0) emptyList() else l.items.filter { it.id > at && it.ago < 600 && (!members || it.uid > 0) }
    fun quiet(hour: Int) = hour < 7

    private val sp get() = Store.sp
    var on by mutableStateOf(true); private set; var members by mutableStateOf(false); private set; var night by mutableStateOf(false); private set; var tone by mutableIntStateOf(1); private set
    var online by mutableIntStateOf(0); private set; var state by mutableStateOf(State.WAIT); private set
    fun load() { on = sp.getBoolean("bell_on", true); members = sp.getBoolean("bell_mem", false); night = sp.getBoolean("bell_night", false); tone = sp.getInt("bell_tone", 1).coerceIn(0, 3); mine = sp.getString("bell_uri", "")!!; if (tone == 0 && mine.isBlank()) tone = 1 }
    /** صوت اختاره المدير من أصوات هاتفه. tone يكون 0 */
    var mine by mutableStateOf(""); private set
    fun mine2(c: Context, u: Uri) { mine = u.toString(); sp.edit().putString("bell_uri", mine).apply(); tone2(c, 0) }
    fun mineName(c: Context): String = if (mine.isBlank()) "" else runCatching { RingtoneManager.getRingtone(c.applicationContext, Uri.parse(mine))?.getTitle(c) }.getOrNull().orEmpty().take(40)
    fun members2(x: Boolean) { members = x; sp.edit().putBoolean("bell_mem", x).apply() }
    fun night2(x: Boolean) { night = x; sp.edit().putBoolean("bell_night", x).apply() }
    fun tone2(c: Context, x: Int) { tone = x; sp.edit().putInt("bell_tone", x).apply(); runCatching { old?.stop(); old = RingtoneManager.getRingtone(c.applicationContext, sound(c, x)).apply { audioAttributes = attrs; play() } } }
    private var old: android.media.Ringtone? = null
    fun turn(c: Context, x: Boolean) { on = x; sp.edit().putBoolean("bell_on", x).putInt("bell_at", -1).apply(); if (x) start(c) else stop(c) }
    val wanted get() = Store.logged && Store.admin && on

    /** الخدمة في نسخة الموقع فقط. نسخة Google Play تنبّه والتطبيق مفتوح */
    fun start(c: Context) { if (BuildConfig.SELF_UPDATE && wanted && !BellService.live) runCatching { androidx.core.content.ContextCompat.startForegroundService(c, Intent(c, BellService::class.java)) } }
    fun stop(c: Context) { runCatching { c.stopService(Intent(c, BellService::class.java)) } }

    private val one = Mutex(); private var next = 0L; private var revived = -400_000L; private val seen = ArrayDeque<Guest>()
    /** يسأل الموقع مرة واحدة، ويرجع كم ننتظر قبل السؤال التالي */
    suspend fun tick(c: Context): Long { if (!one.tryLock()) return 5000
        try { val wait = next - SystemClock.elapsedRealtime(); if (wait > 0) return wait
            val at = sp.getInt("bell_at", -1)
            val r = try { Net.raw("app-stats.php?live=" + at.coerceAtLeast(0)) } catch (e: IOException) { state = State.OFFLINE; return later(40_000) }
            val l = parse(r); if (l == null) { val no = r.contains("للمدير العام"); if (no && Store.admin && Stay.on && SystemClock.elapsedRealtime() - revived > 300_000) { revived = SystemClock.elapsedRealtime(); if (Stay.back(Stay.gen)) return later(1000) }; state = if (no) State.LOGIN else if (r.contains("\"today\"")) State.OLD else State.OFFLINE; return later(if (state == State.OFFLINE) 60_000 else 300_000) }
            state = State.OK; online = l.online; if (l.max != at) sp.edit().putInt("bell_at", l.max).apply()
            val n = ring(l, at, members); if (n.isNotEmpty() && wanted) { Phones.load(c); show(c, n) }
            return later(if (c.getSystemService(PowerManager::class.java).isInteractive) 10_000 else 20_000)
        } finally { one.unlock() } }
    private fun later(ms: Long): Long { next = SystemClock.elapsedRealtime() + ms - 300; return ms }
    fun again() { next = 0 }

    private val attrs: AudioAttributes get() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    /** بالاسم لا بالرقم، لأن القناة تبقى في الهاتف بعد تحديث التطبيق والأرقام تتغيّر */
    private fun sound(c: Context, n: Int): Uri = if (n == 0) Uri.parse(mine) else Uri.parse("android.resource://${c.packageName}/raw/" + c.resources.getResourceEntryName(listOf(R.raw.bell_1, R.raw.bell_2, R.raw.bell_3)[n - 1]))
    /** صوت القناة لا يتغيّر بعد إنشائها، فلكل صوت قناة ونحذف الباقي */
    private fun channel(c: Context): String { val q = night && quiet(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)); val id = if (q) "enter_quiet" else if (tone == 0) "enter_m" + Integer.toHexString(mine.hashCode()) else "enter_$tone"; if (Build.VERSION.SDK_INT < 26) return id; val nm = c.getSystemService(NotificationManager::class.java)
        if (!q) nm.notificationChannels.filter { it.id.startsWith("enter_") && it.id != id && it.id != "enter_quiet" }.forEach { nm.deleteNotificationChannel(it.id) }
        nm.createNotificationChannel(NotificationChannel(id, if (q) L("دخول الزوار ليلاً (صامت)") else L("دخول الزوار"), if (q) NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_HIGH).apply { if (!q) { setSound(sound(c, tone), attrs); enableVibration(true); vibrationPattern = longArrayOf(0, 90, 70, 90) } }); return id }
    fun who(g: Guest) = g.name.ifBlank { if (g.fresh) L("زائر جديد") else L("زائر") }
    fun where(g: Guest) = if (!g.app) L("من المتصفح") else L("من التطبيق") + Phones.name(g.model).ifBlank { g.model }.let { if (it.isBlank()) "" else " · $it" }
    private fun tap(c: Context, url: String, id: Int) = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse(url)), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    @SuppressLint("MissingPermission") fun show(c: Context, n: List<Guest>) { n.sortedBy { it.id }.forEach { seen.addFirst(it) }; while (seen.size > 6) seen.removeLast(); val g = n.maxBy { it.id }; val ch = channel(c)
        val t = if (n.size == 1) "👋 " + L("%s دخل بلدنا").format(who(g)) else "👋 " + L("دخل %s الآن").format(n.size); val d = if (n.size == 1) where(g) else n.take(3).joinToString("، ") { who(it) }
        val b = NotificationCompat.Builder(c, ch).setSmallIcon(R.drawable.ic_stat).setColor(0xFF8E0B12.toInt()).setContentTitle(t).setContentText(d).setAutoCancel(true).setPriority(if (ch == "enter_quiet") NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH).setContentIntent(tap(c, "app:bell", ENTER)).setCategory(NotificationCompat.CATEGORY_SOCIAL)
        if (Build.VERSION.SDK_INT < 26 && ch != "enter_quiet") b.setSound(sound(c, tone)).setVibrate(longArrayOf(0, 90, 70, 90))
        if (seen.size > 1) b.setStyle(NotificationCompat.InboxStyle().also { s -> seen.forEach { s.addLine(who(it) + " — " + where(it)) } })
        runCatching { NotificationManagerCompat.from(c).notify(ENTER, b.build()) } }
    fun test(c: Context) = show(c, listOf(Guest(Int.MAX_VALUE, 0, 0, L("تجربة"), false, "", false))).also { seen.removeAll { it.id == Int.MAX_VALUE } }
    /** الإشعار الهادئ الذي يشترطه أندرويد ما دامت الخدمة تعمل */
    fun steady(c: Context): Notification { if (Build.VERSION.SDK_INT >= 26) c.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("bell_run", L("تنبيه الدخول يعمل"), NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        val off = PendingIntent.getService(c, 1, Intent(c, BellService::class.java).setAction("off"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(c, "bell_run").setSmallIcon(R.drawable.ic_stat).setColor(0xFF8E0B12.toInt()).setContentTitle(L("تنبيه الدخول يعمل")).setContentText(says()).setOngoing(true).setShowWhen(false).setSilent(true).setPriority(NotificationCompat.PRIORITY_MIN).setContentIntent(tap(c, "app:bell", RUN)).addAction(0, L("إيقاف"), off).build() }
    fun says() = when (state) { State.OK -> L("متواجدون الآن: %s").format(online); State.WAIT -> L("يتصل بالموقع…"); State.OFFLINE -> L("لا يوجد اتصال بالموقع"); State.LOGIN -> L("ادخل بحساب المدير من جديد"); State.OLD -> L("ركّب تحديث الموقع أولاً") }
    const val ENTER = 680001; const val RUN = 680002
}

/** تبقى تعمل بعد إغلاق التطبيق، لأن أندرويد يوقف غيرها */
class BellService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO); private var job: Job? = null; private var lock: PowerManager.WakeLock? = null; private var said = ""
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int { live = true
        val ok = runCatching { ServiceCompat.startForeground(this, Bell.RUN, Bell.steady(this), if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0) }.isSuccess
        if (i?.action == "off") Bell.turn(this, false); if (!ok || !Bell.wanted) { stopSelf(); return START_NOT_STICKY }
        if (job == null) { lock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "baladna:bell").apply { setReferenceCounted(false) }
            job = scope.launch { while (isActive && Bell.wanted) { lock?.acquire(400_000); val w = runCatching { Bell.tick(this@BellService) }.getOrDefault(60_000)
                val s = Bell.says(); if (s != said) { said = s; runCatching { getSystemService(NotificationManager::class.java).notify(Bell.RUN, Bell.steady(this@BellService)) } }
                // عند انقطاع الموقع ننتظر طويلاً، فنترك الهاتف ينام
                if (w > 30_000) lock?.release(); delay(w.coerceIn(1000, 300_000)) }; stopSelf() } }
        return START_STICKY }
    override fun onDestroy() { live = false; scope.cancel(); runCatching { lock?.release() }; super.onDestroy() }
    companion object { @Volatile var live = false }
}
/** بعد إعادة تشغيل الهاتف أو تحديث التطبيق */
class BellBoot : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) Bell.start(c.applicationContext) } }

/** يشغّل الخدمة عند فتح التطبيق، وإن لم تعمل ينبّه ما دام التطبيق مفتوحاً */
@Composable fun BellWatch() { val c = LocalContext.current; val go = Bell.wanted
    LaunchedEffect(go) { if (go) (c as? ComponentActivity)?.let { a -> a.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { Bell.start(c); delay(4000); while (true) { if (BellService.live) delay(5000) else delay(runCatching { Bell.tick(c.applicationContext) }.getOrDefault(60_000).coerceAtLeast(1000)) } } } else Bell.stop(c) } }

@SuppressLint("BatteryLife") @Composable fun BellScreen(nav: Nav) { val c = LocalContext.current; var l by remember { mutableStateOf<Bell.Live?>(null) }; var free by remember { mutableStateOf(true) }; var allowed by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { Phones.load(c); (c as? ComponentActivity)?.lifecycle?.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { free = runCatching { c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName) }.getOrDefault(true); allowed = NotificationManagerCompat.from(c).areNotificationsEnabled(); if (Store.admin) l = runCatching { Bell.parse(Net.raw("app-stats.php?live=0")) }.getOrNull() ?: l; delay(10_000) } } }
    val sw = SwitchDefaults.colors(checkedTrackColor = Color(0xFF1E8E4E)); val name = remember(Bell.mine) { Bell.mineName(c) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r -> @Suppress("DEPRECATION") r.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)?.let { Bell.mine2(c, it) } }
    Column { TitleBar(L("تنبيه دخول الزوار"), nav); if (!Store.admin) { EmptyBox(L("للمدير العام فقط"), Icons.Filled.NotificationsOff); return@Column }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            item { Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(if (Bell.on) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff, null, Modifier.size(34.dp), tint = pal.gold); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { T(L("رنّة عند كل دخول"), size = 18, w = FontWeight.ExtraBold); T(if (Bell.on) Bell.says() else L("متوقف"), size = 14, c = pal.muted) }; Switch(Bell.on, { Bell.turn(c, it) }, colors = sw) } } }
            if (Bell.on && !allowed) item { Panel(Modifier.fillMaxWidth()) { T(L("الإشعارات مقفلة لتطبيق بلدنا، فلن تسمع شيئاً."), size = 15, w = FontWeight.Bold, c = Color(0xFFB3261E)); Spacer(Modifier.height(9.dp)); MainBtn(L("السماح بالإشعارات"), Modifier.fillMaxWidth()) { runCatching { c.startActivity(if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName) else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName))) } } } }
            if (Bell.on && BuildConfig.SELF_UPDATE && !free) item { Panel(Modifier.fillMaxWidth()) { T(L("ليصلك الصوت والشاشة مطفأة"), size = 16, w = FontWeight.ExtraBold); T(L("اسمح للتطبيق بالعمل في الخلفية، وإلا أوقفه الهاتف لتوفير البطارية."), size = 14, c = pal.muted); Spacer(Modifier.height(9.dp)); MainBtn(L("السماح بالعمل في الخلفية"), Modifier.fillMaxWidth(), Icons.Filled.BatteryChargingFull) { runCatching { c.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + c.packageName))) }.onFailure { runCatching { c.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } } } } }
            if (Bell.on) item { Panel(Modifier.fillMaxWidth()) { T(L("الصوت"), size = 17, w = FontWeight.ExtraBold); Spacer(Modifier.height(8.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { listOf(L("رنّة"), L("فقاعة"), L("جرس")).forEachIndexed { i, t -> Chip(t, Bell.tone == i + 1) { Bell.tone2(c, i + 1) } }; if (Bell.mine.isNotBlank()) Chip(name.ifBlank { L("من هاتفي") }, Bell.tone == 0) { Bell.tone2(c, 0) } }
                Spacer(Modifier.height(9.dp)); MainBtn(L("اختر من أصوات هاتفي"), Modifier.fillMaxWidth(), Icons.Filled.LibraryMusic, ghost = true) { runCatching { pick.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER).putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION).putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false).putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true).putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, L("صوت دخول الزوار")).putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Bell.mine.ifBlank { null }?.let(Uri::parse))) }.onFailure { nav.say(L("لا يوجد تطبيق يفتح هذا"), true) } }
                Spacer(Modifier.height(13.dp)); T(L("نبّهني عند دخول"), size = 17, w = FontWeight.ExtraBold); Spacer(Modifier.height(8.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { Chip(L("الجميع"), !Bell.members) { Bell.members2(false) }; Chip(L("الأعضاء فقط"), Bell.members) { Bell.members2(true) } }
                Spacer(Modifier.height(9.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T(L("صامت وقت النوم"), size = 16, w = FontWeight.Bold); T(L("من 12 ليلاً إلى 7 صباحاً"), size = 13, c = pal.muted) }; Switch(Bell.night, { Bell.night2(it) }, colors = sw) }
                Spacer(Modifier.height(9.dp)); MainBtn(L("جرّب التنبيه الآن"), Modifier.fillMaxWidth(), Icons.Filled.PlayArrow, ghost = true) { Bell.test(c) } } }
            l?.let { x -> item { Panel(Modifier.fillMaxWidth()) { T(L("آخر من دخل"), size = 17, w = FontWeight.ExtraBold, c = pal.accent); if (x.items.isEmpty()) T(L("لم يدخل أحد بعد منذ تركيب التحديث"), Modifier.padding(top = 6.dp), 14, c = pal.muted)
                x.items.take(25).forEachIndexed { i, g -> if (i > 0) HorizontalDivider(color = pal.line); Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { Icon(if (g.app) Icons.Outlined.PhoneAndroid else Icons.Outlined.Language, null, Modifier.size(27.dp), tint = pal.accent); Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { T(Bell.who(g), size = 16, w = FontWeight.Bold, max = 1); T(Bell.where(g), size = 14, c = pal.muted, max = 2) }; T(Stats.ago(g.ago), size = 13, c = if (g.ago < 420) Color(0xFF157A3A) else pal.muted, max = 1) } } } } }
            item { T(L("يرنّ مرة واحدة لكل زائر، ثم مرة أخرى إن عاد بعد نصف ساعة. زياراتك أنت لا ترنّ."), size = 13, c = pal.muted) } } } }
