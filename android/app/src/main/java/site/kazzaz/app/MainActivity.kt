package site.kazzaz.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.lifecycle.repeatOnLifecycle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException

/** صفحة من الموقع محمّلة لشاشة أصلية */
class Screen(url0: String, val id: Long) {
    var url by mutableStateOf(url0); var page by mutableStateOf<Page?>(null, neverEqualPolicy()); var loading by mutableStateOf(false); var error by mutableStateOf<String?>(null); var busy by mutableStateOf(false)
    val more = mutableStateListOf<AdCard>(); var next by mutableStateOf<String?>(null); var keep: Map<String, String> = emptyMap(); var photos: List<Uri> = emptyList()
    val opt = SearchOpt()
    /** خطوة إضافة الإعلان، والعنوان الذي كتبه التطبيق، والسنة التي ذكرها المستخدم مع الموديل */
    /** عملة السعر التي اختارها البائع، وهل كتبه بالليرة القديمة، وما كتبه قبل التحويل */
    var cur by mutableStateOf<String?>(null); var old by mutableStateOf(false); var typed: String? = null; var priced = false
    var step by mutableStateOf(0); var auto = ""; var year = ""
}

class Nav(val ctx: Context, val scope: CoroutineScope) {
    val stack = mutableStateListOf<Screen>(); private var n = 0L
    var check by mutableStateOf<String?>(null); private var retry: (() -> Unit)? = null
    var toast by mutableStateOf<Pair<String, Boolean>?>(null)
    val top get() = stack.last(); val canBack get() = stack.size > 1
    fun new(u: String) = Screen(u, ++n)
    private var home: Screen? = null
    init { fresh() }
    private fun fresh() { stack.clear(); new(HOME).let { home = it; stack += it } }

    fun open(h: String) {
        Hot.open(h)
        if (h.startsWith("app:")) { stack += new(h); return }
        // رابط منشور من «مزاج» يفتح داخل التطبيق
        if (Regex("^(?:https?://(?:www\\.)?kazzaz\\.site/)?mood\\.php").containsMatchIn(h)) { stack += new(Nav.MOOD + (Regex("#post=(\\d+)").find(h)?.let { "?post=" + it.groupValues[1] } ?: "")); return }
        if (h.startsWith("baladna://auth")) { googleBack(h); return }
        if (h.startsWith("tel:")) { act(Intent(Intent.ACTION_DIAL, Uri.parse(h))); return }
        if (h.startsWith("mailto:")) { act(Intent(Intent.ACTION_SENDTO, Uri.parse(h))); return }
        val u = Net.abs(h)
        if (Net.panel(u)) { stack += new("app:panel?u=" + Uri.encode(u)); return }
        if (!Net.internal(u)) { external(u); return }
        val p = Parse.page(u)
        when {
            p == "google" -> google()
            p == "logout" -> say(L("استخدم زر تسجيل الخروج من حسابي"), true)
            p == "country" -> stack += new("app:land")
            p in Parse.COUNTRY || Parse.param(u, "site") != null -> land(Geo.ofLink(u))
            p == "lang" -> Lang.choose(Parse.param(u, "to")?.takeIf { it == "tr" || it == "en" } ?: "ar")
            p == "theme" -> Store.setTheme2(Parse.param(u, "to") ?: "crimson")
            p == "" && Parse.param(u, "q") == null -> tab(HOME)
            p in setOf("messages", "account", "cats") && Parse.param(u, "id") == null -> { if (stack.any { it.url == "index.php?p=$p" } && p != "cats") tab("index.php?p=$p") else stack += new("index.php?p=$p") }
            else -> stack += new(u)
        }
    }
    /** يفتح إعلانات دولة واحدة، أو كل الدول */
    fun land(l: Land?) { go(Geo.link(l), if (l == null) L("تشاهد الآن إعلانات كل الدول 🌍") else L("تشاهد الآن إعلانات %s").format(l.name)) { Geo.choose(l) } }
    private fun go(u: String, msg: String?, ok: () -> Unit = {}) { scope.launch { try { Net.get(u, false).let { ok(); Store.session(it) }; Net.clearPages(); Hub.reset(); fresh(); msg?.let { say(it) } } catch (e: HostCheck) { ask(u) { go(u, msg, ok) } } catch (e: IOException) { say(L("لا يوجد اتصال بالإنترنت"), true) } } }
    fun tab(u: String) { val cur = stack.firstOrNull { it.url == u }; val h = home ?: new(HOME).also { home = it }; stack.clear(); stack += h; if (u != HOME) stack += cur ?: new(u) }
    fun back(): Boolean { if (stack.size < 2) return false; stack.removeAt(stack.size - 1); return true }
    /** القسم المفتوح الآن، ليبدأ الإعلان الجديد فيه مباشرة */
    val cat: String? get() { val u = top.page?.url ?: top.url; return when (Parse.page(u)) { "cats" -> Parse.param(u, "id"); "search" -> Parse.param(u, "cat"); else -> null }?.takeIf { it.isNotBlank() && it != "0" } }
    fun post() { val c = cat; if (Parse.page(top.url) == "post") return; if (c != null) open("$POST&cat=$c") else tab(POST) }
    /** تغيير القسم داخل نموذج النشر: نحدّث الحقول في مكانها ونُبقي ما كُتب */
    fun refill(s: Screen, u: String, keep: Map<String, String>, photos: List<Uri>) { scope.launch { if (s.busy) return@launch; s.busy = true
        try { val p = Net.get(u, false); Store.session(p); s.keep = keep; s.photos = photos; s.url = p.url; s.page = p } catch (e: HostCheck) { ask(e.url) { refill(s, u, keep, photos) } } catch (e: IOException) { say(L("تعذّر الاتصال بالموقع"), true) }
        s.busy = false } }
    fun replace(u: String) { stack[stack.size - 1] = new(u) }
    fun say(s: String, err: Boolean = false) { toast = s to err }
    fun ask(u: String, r: () -> Unit) { retry = r; check = u }
    fun checked() { check = null; retry?.invoke(); retry = null }
    private fun act(i: Intent) = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { say(L("لا يوجد تطبيق يفتح هذا"), true) }
    fun external(u: String) { if (u.contains("wa.me") || u.contains("whatsapp") || u.startsWith("geo:")) act(Intent(Intent.ACTION_VIEW, Uri.parse(u))) else runCatching { CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(ctx, Uri.parse(u)) }.onFailure { act(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } }
    fun share(t: String, u: String, tail: String = "") = act(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t + "\n" + Net.abs(u) + tail), L("مشاركة")))

    // ---------- الدخول عبر Google: المتصفح ثم رمز لمرة واحدة مربوط بسر لا يغادر التطبيق ----------
    var googleBusy by mutableStateOf(false)
    var fbBusy by mutableStateOf(false)
    fun facebook() { if (fbBusy) return; fbBusy = true; scope.launch {
        try { if (Net.raw("oauth-facebook.php?ping=1").trim() == "baladna-fb-1") external(Net.BASE + "app-login.php?c=" + challenge() + "&via=fb") else say(L("الدخول عبر فيسبوك غير مفعّل بعد"), true) } catch (e: IOException) { say(L("تعذّر الاتصال بالموقع"), true) }
        fbBusy = false } }
    /** سر عشوائي يبقى في التطبيق، ونرسل بصمته فقط */
    private fun challenge(): String { val v = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        Store.sp.edit().putString("g_v", v).putLong("g_t", System.currentTimeMillis()).apply()
        return java.security.MessageDigest.getInstance("SHA-256").digest(v.toByteArray()).joinToString("") { "%02x".format(it) } }
    fun google() { if (googleBusy) return; googleBusy = true; scope.launch {
        try {
            if (Net.raw("app-login.php?ping=1").trim() != "baladna-app-login-1") say(L("ثبّت تحديث الموقع أولاً ليعمل الدخول عبر Google"), true)
            else external(Net.BASE + "app-login.php?c=" + challenge())
        } catch (e: IOException) { say(L("تعذّر الاتصال بالموقع"), true) }
        googleBusy = false } }
    private fun googleBack(u: String) { val code = Uri.parse(u).getQueryParameter("code").orEmpty(); val v = Store.sp.getString("g_v", null); val fresh = System.currentTimeMillis() - Store.sp.getLong("g_t", 0) < 900_000
        if (v == null || !fresh || code.isBlank()) { say(L("انتهت صلاحية الطلب، حاول مجدداً"), true); return }
        scope.launch {
            googleBusy = true
            try {
                val j = JSONObject(Net.postRaw("app-login.php", listOf("do" to "exchange", "code" to code, "v" to v)))
                Store.sp.edit().remove("g_v").apply()
                if (j.optBoolean("ok")) { Net.clearPages(); val nx = stack.mapNotNull { Parse.param(it.page?.url ?: it.url, "next") }.lastOrNull { Parse.page(it) == "post" } ?: Gate.wait?.let { "index.php?p=ad&id=$it" }; Gate.wait = null; val p = Net.get(ACCOUNT, false).let { Store.session(it); Geo.align(it, ACCOUNT) }; fresh(); if (nx != null) open(nx) else stack += new(ACCOUNT).also { it.page = p }; say(L("أهلاً بك ") + j.optString("msg") + " 👋") }
                else say(j.optString("msg").ifBlank { L("تعذّر الدخول") }, true)
            } catch (e: HostCheck) { ask(e.url) { googleBack(u) } } catch (e: IOException) { say(L("تعذّر الاتصال بالموقع"), true) } catch (e: org.json.JSONException) { say(L("تعذّر الدخول، حاول مجدداً"), true) }
            googleBusy = false } }

    fun load(s: Screen, silent: Boolean = false) { scope.launch {
        if (s.loading) return@launch; s.loading = !silent; if (!silent) s.error = null; val t0 = System.currentTimeMillis(); var quick = false
        // ما فُتح من قبل يظهر فوراً من الجهاز، ثم يتحدّث بهدوء
        if (s.page == null && !silent) Net.saved(s.url)?.let { (p, age) -> if (s.page == null && !Geo.wrong()) { quick = true; s.next = Parse.nextPage(p.doc); s.page = p; s.loading = false; speed(s.url, "saved", t0); if (age <= Net.FRESH) return@launch } }
        try { val p0 = Net.get(s.url); Store.session(p0); val p = Geo.align(p0, s.url); arrive(s, p, false); speed(s.url, "net", t0); if (p.offline && !silent) say(L("أنت بلا إنترنت — نعرض آخر نسخة محفوظة"), true) }
        catch (e: HostCheck) { if (quick) ask(e.url) { load(s, true) } else if (!silent) { s.error = L("تطلب الاستضافة تأكيداً سريعاً."); ask(e.url) { s.loading = false; load(s) } } } catch (e: IOException) { if (!silent) s.error = L("تعذّر الاتصال بالموقع. تحقق من الإنترنت ثم أعد المحاولة.") }
        s.loading = false } }

    private fun speed(u: String, how: String, t0: Long) { if (BuildConfig.DEBUG) android.util.Log.i("SPEED", "$how ${System.currentTimeMillis() - t0}ms ${u.removePrefix(Net.BASE)}") }
    /** وصول صفحة: إن حوّلنا الموقع إلى صفحة أخرى نفتح شاشتها الصحيحة */
    private fun arrive(s: Screen, p: Page, posted: Boolean) {
        val from = Parse.page(s.url); val to = Parse.page(p.url)
        if (from == "ad" && !p.offline && Parse.dead(p.doc, p.code)) Parse.param(s.url, "id")?.toIntOrNull()?.let { Store.drop(it) }
        Parse.flash(p.doc)?.let { (t, e) -> if (posted || from != to) say(t, e) }
        if (from == to || !Net.internal(p.url)) { s.more.clear(); s.next = Parse.nextPage(p.doc); if (posted || from == "chat") s.url = p.url; s.page = p; return }
        val i = stack.indexOf(s); if (i < 0) return
        when { to == "" -> tab(HOME).also { home?.page = p; Net.clearPages() }
            s.url == ACCOUNT || s.url == MESSAGES -> { s.page = p }
            else -> { val x = new(p.url); x.page = p; x.next = Parse.nextPage(p.doc); stack[i] = x } }
    }
    fun send(s: Screen, f: FormSpec, pairs: List<Pair<String, String>>, files: List<Pair<String, Uri>> = emptyList(), done: () -> Unit = {}) { scope.launch {
        if (s.busy) return@launch; s.busy = true; s.keep = emptyMap(); if (files.isNotEmpty()) s.photos = files.map { it.second }
        try {
            val target = f.action.ifBlank { s.page?.url ?: s.url }; if (Parse.page(target) == "logout") Stay.drop() else if (f.post && target.contains("session", true)) Stay.drop(true)
            val pairs = if (f.post) Stay.fresh(pairs) else pairs
            val q = if (pairs.any { it.first == "p" }) pairs else listOf("p" to Parse.page(target)) + pairs
            val p = if (f.post) Net.post(target, pairs, files, Store.stamp && Parse.page(target) == "post") else Net.get(target.substringBefore("?") + "?" + q.filter { it.second.isNotBlank() }.joinToString("&") { Uri.encode(it.first) + "=" + Uri.encode(it.second) })
            val was = Store.logged; Store.session(p)
            if (was != Store.logged) { Net.clearPages(); val pg = Parse.page(p.url); val p = if (pg in setOf("account", "post", "messages")) Geo.align(p, p.url) else p; fresh()
                val ad = Gate.wait?.takeIf { Store.logged }; if (ad != null) { Gate.wait = null; open("index.php?p=ad&id=$ad") } else if (pg !in setOf("", "login", "register") ) stack += new(p.url).also { it.page = p }; say(Parse.flash(p.doc)?.first ?: if (Store.logged) L("أهلاً بك 👋") else L("تم تسجيل الخروج")) }
            else { arrive(s, p, true); if (f.post && Parse.page(target) !in QUIET) changed(s, target, pairs, p) }; done()
        } catch (e: HostCheck) { ask(e.url) { send(s, f, pairs, files, done) } } catch (e: IOException) { say(L("لم يصل الطلب. تحقق من الإنترنت ثم أعد المحاولة."), true) }
        s.busy = false } }

    /** بعد حذف إعلان أو تعديله: نزيل النسخ المحفوظة ونحدّث الرئيسية وحسابي فوراً */
    private suspend fun changed(s: Screen, target: String, pairs: List<Pair<String, String>>, p: Page) {
        Net.clearPages()
        val ids = (pairs.filter { it.first in setOf("id", "ad", "ad_id") }.map { it.second } + listOf(Parse.param(target, "id"), Parse.param(target, "ad"), Parse.param(s.url, "id"))).mapNotNull { it?.toIntOrNull() }.toSet()
        val msg = Parse.flash(p.doc)?.takeIf { !it.second }?.first.orEmpty()
        if (msg.contains("حذف") && msg.contains("إعلان") || msg.contains("lan silindi")) ids.singleOrNull()?.let { Store.drop(it) }
        Store.tick++; (stack + listOfNotNull(home)).distinct().filter { it !== s && it.page != null && Parse.page(it.url) in setOf("", "account", "my-ads", "search", "favorites") }.forEach { load(it, true) }
        Store.verify(Store.recent.filter { it.id in ids }, force = true)
    }

    companion object { val QUIET = setOf("chat", "fav", "messages", "login", "register", "logout", "lang", "theme"); const val HOME = "index.php"; const val MOOD = "app:mood"; const val ACCOUNT = "index.php?p=account"; const val MESSAGES = "index.php?p=messages"; const val CATS = "index.php?p=cats"; const val POST = "index.php?p=post" }
}

class MainActivity : ComponentActivity() {
    private var link by mutableStateOf<String?>(null)
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); link = intent?.dataString?.takeIf { b == null } ?: intent?.getStringExtra("go")
        if (Build.VERSION.SDK_INT >= 33 && !BuildConfig.DEBUG) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        window.setBackgroundDrawableResource(R.color.crimson)
        WindowCompat.setDecorFitsSystemWindows(window, false); window.statusBarColor = 0
        if (Build.VERSION.SDK_INT >= 29) { window.isStatusBarContrastEnforced = false; window.isNavigationBarContrastEnforced = false }
        setContent { val conf = androidx.compose.ui.platform.LocalConfiguration.current; LaunchedEffect(conf) { Lang.follow() }
            // الخط الكبير في النظام يكبّر التطبيق أيضاً، لكن إلى حد يبقى فيه التصميم سليماً
            val den = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides androidx.compose.ui.unit.Density(den.density, den.fontScale.coerceAtMost(1.2f)), LocalLayoutDirection provides if (Lang.tr) LayoutDirection.Ltr else LayoutDirection.Rtl) { AppTheme { key(Lang.key) { Root(link) { link = null } } } } }
    }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); link = i.dataString ?: i.getStringExtra("go") }
}

@Composable fun Root(link: String?, used: () -> Unit) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val nav = remember { Nav(ctx, scope) }; val holder = rememberSaveableStateHolder()
    var cfg by remember { mutableStateOf<JSONObject?>(null) }
    LaunchedEffect(Unit) { delay(1500); Geo.detect(ctx) }
    LaunchedEffect(Unit) { delay(2500); En.fetch(); Gate.fetch() }
    LaunchedEffect(Store.logged) { if (Store.logged) { delay(1800); Stay.keep(); Mood.state() } else Mood.forget() }
    // عدّ الزائر ما دام التطبيق مفتوحاً أمامه
    LaunchedEffect(Unit) { (ctx as? ComponentActivity)?.let { a -> a.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) { while (true) { delay(3000); Stats.ping(); delay(240_000) } } } }
    LaunchedEffect(Unit) { runCatching { cfg = JSONObject(Net.raw("tatbiq/config.json")) } }
    LaunchedEffect(link) { if (link != null) { nav.open(link); used() } }
    LaunchedEffect(nav.toast) { if (nav.toast != null) { delay(3200); nav.toast = null } }
    BackHandler(nav.canBack) { nav.back() }
    val s = nav.top
    LaunchedEffect(s.id) { if (s.page == null && !s.url.startsWith("app:")) nav.load(s) }
    val barDark = pal.brandDark; val bg = pal.bg; val light = pal !== Gold; val act = ctx as? ComponentActivity
    SideEffect { act?.window?.let { w -> WindowCompat.getInsetsController(w, w.decorView).run { isAppearanceLightStatusBars = false; isAppearanceLightNavigationBars = light && Parse.page(s.url) == "chat" }; w.navigationBarColor = if (Build.VERSION.SDK_INT >= 26) (if (Parse.page(s.url) == "chat") bg else barDark).toArgb() else 0xFF000000.toInt() } }
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0; val chat = Parse.page(s.url) == "chat"
    // مقاس واحد لكل الأجهزة: المحتوى لا يتمدد أكثر من عرض مريح، والهاتف العرضي تنتقل أزراره إلى الجانب
    val real = LocalConfiguration.current; val low = real.screenHeightDp < 500 && real.screenWidthDp > real.screenHeightDp + 100; val rail = low && !chat
    val room = real.screenWidthDp - if (rail) RAIL else 0; val fit = remember(real, room) { android.content.res.Configuration(real).apply { screenWidthDp = minOf(room, WIDE) } }
    Row(Modifier.fillMaxSize().background(if (room > WIDE) barDark else bg).windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal)).imePadding()) {
        Column(Modifier.weight(1f).fillMaxHeight().then(if (chat || low) Modifier.navigationBarsPadding() else Modifier)) {
            Box(Modifier.weight(1f).fillMaxWidth().then(if (room > WIDE) Modifier.brandBg() else Modifier), Alignment.TopCenter) {
                Box(Modifier.widthIn(max = WIDE.dp).fillMaxSize().background(bg)) { CompositionLocalProvider(LocalConfiguration provides fit) {
                    if (cfg?.optBoolean("maintenance") == true) EmptyBox(cfg?.optString("maintenanceText") ?: "", Icons.Filled.Build)
                    else holder.SaveableStateProvider(s.id) { ScreenView(s, nav) } } }
                nav.toast?.let { (t, e) -> Box(Modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp, bottom = 34.dp).shadow(6.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(if (e) Color(0xFFB3261E) else Color(0xFF1E7A46)).clickable { nav.toast = null }.padding(horizontal = 20.dp, vertical = 11.dp)) { T(t, c = Color.White, w = FontWeight.Medium) } }
            }
            if (!chat && !typing && !rail) BottomBar(nav)
        }
        if (rail) SideBar(nav)
    }
    Over.Host()
    nav.check?.let { HostCheckDialog(it, nav) }
    // التحديث متوقف ما لم يُطلب من اللوحة (رقم أعلى من المثبّت) أو من الإعدادات، ويتوقف من نفسه بعد التثبيت
    val want = cfg?.optJSONObject("update"); val force = want?.optBoolean("force") == true
    LaunchedEffect(cfg) { if (want != null && want.optInt("versionCode") > BuildConfig.VERSION_CODE) Updater.start(ctx, scope, true) { t, e -> nav.say(t, e) } else if (Updater.phase == Updater.Phase.OFF) Updater.stop(ctx) }
    LaunchedEffect(Unit) { Money.ask(emptyList(), true) }
    BellWatch()
    CenterAsk(nav)
    UpdateDialog(nav, scope, force && (want?.optInt("versionCode") ?: 0) > BuildConfig.VERSION_CODE)
}

private const val WIDE = 900; private const val RAIL = 82
/** أزرار التنقل على الجانب حين يكون الهاتف بالعرض */
@Composable private fun SideBar(nav: Nav) { val u = nav.stack.getOrNull(1)?.url ?: Nav.HOME; val g = Color(0xFFFFE3A0); val off = Color(0xFFE2BE72)
    Row(Modifier.width(RAIL.dp).fillMaxHeight()) { Box(Modifier.width(2.dp).fillMaxHeight().background(GoldLine)); Column(Modifier.weight(1f).fillMaxHeight().brandBg().statusBarsPadding().navigationBarsPadding()) {
        @Composable fun ColumnScope.Item(i: ImageVector, t: String, sel: Boolean, badge: Int = 0, click: () -> Unit) = Column(Modifier.weight(1f).fillMaxWidth().then(if (sel) Modifier.background(Color(0x33FFFFFF)) else Modifier).clickable(onClick = click), Arrangement.Center, Alignment.CenterHorizontally) {
            BadgedBox({ if (badge > 0) Badge(containerColor = Color(0xFFD9A63C), contentColor = Color(0xFF2A0A0D)) { Text("$badge") } }) { Icon(i, t, Modifier.size(24.dp), tint = if (sel) g else off) }; FitT(t, Modifier.padding(horizontal = 3.dp), 11, if (sel) FontWeight.ExtraBold else FontWeight.Medium, if (sel) g else off) }
        Item(if (!nav.canBack) Icons.Filled.Home else Icons.Outlined.Home, L("الرئيسية"), !nav.canBack) { nav.tab(Nav.HOME) }
        Item(Icons.Outlined.EmojiEmotions, L("مزاج"), u.startsWith(Nav.MOOD), Mood.req + Mood.fresh) { nav.tab(Nav.MOOD) }
        Item(Icons.Filled.AddCircle, L("إضافة إعلان"), false) { nav.post() }
        Item(Icons.Outlined.Sms, L("المحادثات"), u == Nav.MESSAGES, Store.unread) { nav.tab(Nav.MESSAGES) }
        Item(Icons.Outlined.Person, if (Store.logged) L("حسابي") else L("دخول"), u == Nav.ACCOUNT) { nav.tab(Nav.ACCOUNT) } } } }
/** شريط بزوايا علوية دائرية وانخفاض حول زر الإضافة. نرسمه مباشرة: إطار Compose لشكل حر يحجز صورة كاملة في كل رسم */
private fun Modifier.notch(fill: Brush): Modifier = drawnOnce { val d = density; val r = 28 * d; val n = 38 * d; val o = 4 * d; val w = size.width; val h = size.height; val c = w / 2; val dip = 17 * d; val e = 20 * d; val t = 1.3f * d
    val p = Path().apply { moveTo(-o, h + o); lineTo(-o, r); quadraticBezierTo(-o, t, r, t); lineTo(c - n - e, t); cubicTo(c - n - e * .2f, t, c - n + e * .1f, dip, c - n * .55f, dip * 1.25f); lineTo(c + n * .55f, dip * 1.25f); cubicTo(c + n - e * .1f, dip, c + n + e * .2f, t, c + n + e, t); lineTo(w - r, t); quadraticBezierTo(w + o, t, w + o, r); lineTo(w + o, h + o); close() }
    drawPath(p, fill); drawPath(p, GoldLine, style = Stroke(2.5f * d)) }
@Composable private fun BottomBar(nav: Nav) {
    val u = nav.stack.getOrNull(1)?.url ?: Nav.HOME; val p = pal; val g = Color(0xFFFFE3A0); val off = Color(0xFFE2BE72)
    @Composable fun RowScope.Item(i: ImageVector, on: ImageVector, t: String, sel: Boolean, badge: Int = 0, click: () -> Unit) = Box(Modifier.weight(1f).fillMaxHeight().then(if (sel) Modifier.background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x12FFFFFF), Color(0x55E2B252)))) else Modifier).clickable(onClick = click), Alignment.Center) {
        if (sel) { Box(Modifier.align(Alignment.TopCenter).fillMaxWidth(.6f).height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFFFF3C4), Color.Transparent)))); Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth(.8f).height(3.dp).background(GoldLine)) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BadgedBox({ if (badge > 0) Badge(containerColor = Color(0xFFD9A63C), contentColor = Color(0xFF2A0A0D)) { Text("$badge") } }) { Icon(if (sel) on else i, t, Modifier.size(28.dp), tint = if (sel) g else off) }
            FitT(t, Modifier.padding(horizontal = 2.dp), 12, if (sel) FontWeight.ExtraBold else FontWeight.Medium, if (sel) g else off) }
    }
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(top = 16.dp).fillMaxWidth().notch(Brush.verticalGradient(listOf(p.brand, p.brandDark))).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) { Row(Modifier.widthIn(max = WIDE.dp).fillMaxWidth().height(66.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Item(Icons.Outlined.Home, Icons.Filled.Home, L("الرئيسية"), !nav.canBack) { nav.tab(Nav.HOME) }
            Item(Icons.Outlined.EmojiEmotions, Icons.Filled.EmojiEmotions, L("مزاج"), u.startsWith(Nav.MOOD), Mood.req + Mood.fresh) { nav.tab(Nav.MOOD) }
            Box(Modifier.weight(1.15f).fillMaxHeight().clickable { nav.post() }, Alignment.BottomCenter) { FitT(L("إضافة إعلان"), Modifier.padding(start = 2.dp, end = 2.dp, bottom = 7.dp), 12, FontWeight.Medium, off) }
            Item(Icons.Outlined.Sms, Icons.Filled.Sms, L("المحادثات"), u == Nav.MESSAGES, Store.unread) { nav.tab(Nav.MESSAGES) }
            Item(Icons.Outlined.Person, Icons.Filled.Person, if (Store.logged) L("حسابي") else L("دخول"), u == Nav.ACCOUNT) { nav.tab(Nav.ACCOUNT) }
        } }
        Box(Modifier.align(Alignment.TopCenter).size(54.dp).shadow(8.dp, CircleShape, ambientColor = g, spotColor = g).clip(CircleShape).background(Brush.radialGradient(listOf(Color(0xFFFBE6A9), Color(0xFFDDAF52)))).border(2.dp, Color(0xFFF7DE9C), CircleShape).clickable { nav.post() }, Alignment.Center) { Icon(Icons.Filled.Add, L("أضف إعلان"), Modifier.size(34.dp), tint = Color(0xFF6B0D1A)) }
    }
}

/** تطلب الاستضافة أحياناً التأكد أن الزائر إنسان: يظهر الفحص كما هو، ثم يكمل التطبيق */
@SuppressLint("SetJavaScriptEnabled")
@Composable private fun HostCheckDialog(url: String, nav: Nav) = Dialog({ nav.check = null }, DialogProperties(usePlatformDefaultWidth = false)) {
    Column(Modifier.fillMaxWidth(.94f).fillMaxHeight(.75f).background(pal.card).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T(L("تأكيد سريع من الاستضافة"), size = 18, w = FontWeight.Bold); T(L("إذا ظهر لك طلب تأكيد أكمله، وسيتابع التطبيق وحده."), c = pal.muted, size = 14)
        AndroidView({ c -> WebView(c).apply { settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.userAgentString = Net.ua
            webViewClient = object : WebViewClient() { override fun onPageFinished(v: WebView, u: String) { v.evaluateJavascript("(function(){var h=document.documentElement.innerHTML;return h.indexOf('wsidchk')<0&&h.indexOf('being verified')<0&&!!document.querySelector('main')})()") { if (it == "true") { Net.takeCookies(Net.BASE); nav.checked() } } } }
            loadUrl(url) } }, Modifier.weight(1f).fillMaxWidth())
        MainBtn(L("متابعة"), Modifier.fillMaxWidth(), ghost = true) { Net.takeCookies(Net.BASE); nav.checked() }
    }
}

@Composable private fun UpdateDialog(nav: Nav, scope: kotlinx.coroutines.CoroutineScope, force: Boolean) { val ctx = LocalContext.current; val ph = Updater.phase; val say = { t: String, e: Boolean -> nav.say(t, e) }
    if (ph == Updater.Phase.OFF || ph == Updater.Phase.CHECK) return
    AlertDialog({ if (!force && ph != Updater.Phase.LOAD) Updater.stop(ctx) }, containerColor = pal.card,
        title = { T(when (ph) { Updater.Phase.LOAD -> L("جارٍ تنزيل التحديث…"); Updater.Phase.READY -> L("التحديث جاهز ✅"); else -> L("تحديث جديد %s").format(Updater.name) }, size = 18, w = FontWeight.Bold) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ph == Updater.Phase.LOAD) { LinearProgressIndicator({ Updater.progress }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)), color = pal.accent, trackColor = pal.soft); T("${(Updater.progress * 100).toInt()}%", c = pal.muted) }
            else if (ph == Updater.Phase.READY) T(L("اضغط «تثبيت» ثم وافق في نافذة النظام. يبقى حسابك وإعداداتك كما هي."))
            else T(Updater.notes.ifBlank { L("تتوفر نسخة أحدث من التطبيق.") }) } },
        confirmButton = { if (ph != Updater.Phase.LOAD) TextButton({ if (ph == Updater.Phase.ASK) Updater.load(ctx, scope, say) else Updater.install(ctx, say) }) { T(if (ph == Updater.Phase.ASK) L("تحديث الآن") else L("تثبيت"), c = pal.accent, w = FontWeight.Bold) } },
        dismissButton = { if (!force) TextButton({ Updater.stop(ctx) }) { T(if (ph == Updater.Phase.LOAD) L("إيقاف") else L("لاحقاً"), c = pal.muted) } }) }
