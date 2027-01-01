package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.IOException

/** الزوار الفعليون. يرسل كل جهاز رقماً عشوائياً لا يدل على صاحبه، والأرقام لا يعطيها الموقع إلا للمدير */
class Stats(val today: Int, val yesterday: Int, val week: Int, val month: Int, val online: Int, val since: Int, val site: Boolean, val days: List<Pair<Int, Int>>, val apps: Apps? = null, val phones: List<Phone> = emptyList(), val web: Web? = null) {
    /** جهاز فتح التطبيق: طرازه، وصاحبه إن كان عضواً، ومنذ كم ثانية */
    class Phone(val model: String, val uid: Int, val name: String, val ago: Long, val web: Boolean = false, val today: Boolean = false, val ip: String = "", val cc: String = "", val page: String = "", val title: String = "") {
        /** الصفحة التي يتصفحها زائر الموقع */
        val place get() = when (page.substringBefore(':')) { "" -> ""; "home" -> L("الرئيسية"); "ad" -> L("إعلان: %s").format(title.ifBlank { "#" + page.substringAfter(':', "") }); "cats" -> title.ifBlank { L("الأقسام") }; "search" -> title.ifBlank { L("البحث") }; "seller" -> title.ifBlank { L("صفحة بائع") }; "chat", "messages" -> L("المحادثات"); "login", "register", "google" -> L("صفحة الدخول"); "post" -> L("إضافة إعلان"); "account", "profile", "my-ads", "favorites" -> L("حسابه"); else -> title.ifBlank { L("صفحة أخرى") } } }
    /** زوار المتصفح وحدهم */
    class Web(val today: Int, val yesterday: Int, val week: Int, val month: Int, val online: Int, val days: List<Int>)
    /** مستخدمو التطبيق. null قبل تركيب ملف الموقع الجديد */
    class Apps(val total: Int, val today: Int, val week: Int, val month: Int, val fresh: Int, val members: Int, val online: Int)
    companion object {
        fun parse(s: String): Stats? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return null; val a = j.getJSONArray("days"); fun n(k: String) = j.optInt(k)
            Stats(n("today"), n("yesterday"), n("week"), n("month"), n("online"), n("since"), j.optBoolean("site"), (0 until a.length()).map { a.getJSONObject(it).let { d -> d.getInt("d") to d.getInt("n") } }, j.optJSONObject("apps")?.let { a -> val m = { k: String -> a.optInt(k) }; Apps(m("total"), m("today"), m("week"), m("month"), m("fresh"), m("members"), m("online")) }, phones(j.optJSONArray("phones")), j.optJSONObject("web")?.let { w -> val m = { k: String -> w.optInt(k) }; val l = w.optJSONArray("days"); Web(m("today"), m("yesterday"), m("week"), m("month"), m("online"), if (l == null) emptyList() else (0 until l.length()).map { l.getInt(it) }) }) }.getOrNull()
        private fun phones(p: org.json.JSONArray?): List<Phone> = if (p == null) emptyList() else (0 until p.length()).map { p.getJSONObject(it).let { o -> Phone(o.optString("m"), o.optInt("u"), o.optString("n"), o.optLong("at"), o.optString("s") == "web", o.optInt("t") == 1, o.optString("ip"), o.optString("cc"), o.optString("pg"), o.optString("pt")) } }
        /** أجهزة عضو واحد. null إن لم يُركّب ملف الموقع الجديد */
        fun devices(s: String): List<Phone>? = runCatching { phones(JSONObject(s).getJSONArray("devices")) }.getOrNull()
        suspend fun of(uid: String): List<Phone>? = try { devices(Net.raw("app-stats.php?uid=$uid")) } catch (e: IOException) { null }
        suspend fun load(): Stats? = try { parse(Net.raw("app-stats.php")) } catch (e: IOException) { null }
        suspend fun ping() { try { Net.postRaw("app-stats.php", listOf("v" to Store.visitor(), "s" to "app", "m" to model)) } catch (e: IOException) { } }
        /** الاسم التجاري إن كتبته الشركة في النظام، وإلا فالشركة والطراز */
        val model: String by lazy { fun prop(k: String) = runCatching { Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, k) as? String }.getOrNull().orEmpty().trim()
            name(android.os.Build.MANUFACTURER.orEmpty(), listOf("ro.config.marketing_name", "ro.product.marketname", "ro.vendor.oplus.market.name").firstNotNullOfOrNull { prop(it).ifBlank { null } } ?: android.os.Build.MODEL.orEmpty()) }
        fun name(maker: String, m: String) = (if (m.startsWith(maker, true)) m else maker.replaceFirstChar { it.uppercase() } + " " + m).trim().take(60)
        fun ago(s: Long) = when { s < 420 -> L("الآن"); s < 3600 -> L("قبل %s د").format(s / 60); s < 86400 -> L("قبل %s س").format(s / 3600); else -> L("قبل %s يوم").format(s / 86400) }
        /** 20261229 تصبح 12/29 */
        fun date(d: Int) = "${d % 100}/${d / 100 % 100}"
    }
}

@Composable fun StatsScreen(nav: Nav) { var x by remember { mutableStateOf<Stats?>(null) }; var bad by remember { mutableStateOf(false) }; var web by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { val n = Stats.load(); if (n != null) x = n; bad = n == null && x == null; delay(30_000) } }
    Column { TitleBar(L("المستخدمون والزوار"), nav); val s = x
        if (s == null) Box(Modifier.fillMaxSize(), Alignment.Center) { if (bad) EmptyBox(L("الأرقام تظهر للمدير العام بعد تركيب تحديث الموقع"), Icons.Filled.QueryStats) else Loader() }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { val r = RoundedCornerShape(18.dp); Row(Modifier.fillMaxWidth().clip(r).background(pal.card).border(1.2.dp, Color(0xFFD9B25C), r).padding(5.dp), Arrangement.spacedBy(6.dp)) { Side(L("مستخدمو التطبيق"), Icons.Filled.PhoneAndroid, !web) { web = false }; Side(L("زوار الويب"), Icons.Filled.Language, web) { web = true } } }
            if (!web) { s.apps?.let { a -> item { AppCard(a, s.since) } }; val l = s.phones.filter { !it.web }
                lands(l.filter { it.today }); item { l.filter { it.today }.let { Devices(L("فتحوا التطبيق اليوم") + " (${it.size})", it, nav, true) } }
                l.filter { !it.today }.takeIf { it.isNotEmpty() }?.let { o -> item { Devices(L("أجهزة الأيام السابقة"), o, nav) } } }
            else { val w = s.web ?: Stats.Web(s.today, s.yesterday, s.week, s.month, s.online, s.days.map { it.second }); val l = s.phones.filter { it.web && it.today }
                item { val sh = RoundedCornerShape(24.dp); Column(Modifier.fillMaxWidth().clip(sh).brandBg().border(2.dp, GoldLine, sh).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    T(L("زوار الويب اليوم"), size = 17, w = FontWeight.Bold, c = pal.onBrand); T("%,d".format(java.util.Locale.US, w.today), size = 54, w = FontWeight.ExtraBold, c = Color(0xFFF6DC93), max = 1)
                    val d = w.today - w.yesterday; T(if (s.since >= (s.days.lastOrNull()?.first ?: 0)) L("بدأ العد اليوم") else if (d == 0) L("مثل أمس") else if (d > 0) L("أكثر من أمس بـ %s").format(d) else L("أقل من أمس بـ %s حتى الآن").format(-d), size = 14, c = pal.onBrand)
                    Spacer(Modifier.height(9.dp)); Row(Modifier.clip(CircleShape).background(Color(0x33FFFFFF)).padding(horizontal = 15.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF3ED36B))); Spacer(Modifier.width(8.dp)); T(L("متواجدون الآن: %s").format(w.online), size = 15, w = FontWeight.Bold, c = pal.onBrand, max = 1) } } }
                item { Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { Num(L("أمس"), w.yesterday, Icons.Outlined.History); Num(L("آخر 7 أيام"), w.week, Icons.Outlined.DateRange); Num(L("آخر 30 يوماً"), w.month, Icons.Outlined.CalendarMonth) } }
                lands(l); item { Devices(L("يتصفحون الموقع اليوم") + " (${l.size})", l, nav) }
                item { Panel(Modifier.fillMaxWidth()) { T(L("آخر 14 يوماً"), size = 17, w = FontWeight.ExtraBold, c = pal.accent); Spacer(Modifier.height(10.dp)); val top = w.days.maxOrNull()?.coerceAtLeast(1) ?: 1
                    Row(Modifier.fillMaxWidth().height(150.dp), Arrangement.spacedBy(4.dp), Alignment.Bottom) { w.days.forEachIndexed { i, n -> val now = i == w.days.size - 1; Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.Bottom, Alignment.CenterHorizontally) {
                        if (n > 0) FitT("$n", size = 11, w = FontWeight.Bold, c = if (now) pal.accent else pal.muted); Box(Modifier.fillMaxWidth().height((3 + 100 * n / top).dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(if (now) pal.accent else Color(0xFFD9B25C)))
                        T(if (i % 2 == 1) "${(s.days.getOrNull(i)?.first ?: 0) % 100}" else " ", size = 11, c = pal.muted, max = 1) } } } } }
                if (!s.site) item { Note(L("زوار المتصفح لا يُحسبون الآن، لأن بطاقة تحميل التطبيق متوقفة في الموقع"), "err") } }
            item { T(L("كل جهاز يُحسب مرة واحدة في اليوم. لا تُحسب زياراتك أنت ولا محركات البحث."), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center) }
            item { T(L("الدولة تقريبية من عنوان الإنترنت، وتُمحى العناوين بعد 30 يوماً. تظهر لك وحدك."), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center) } } } }
@Composable private fun RowScope.Side(t: String, i: ImageVector, on: Boolean, tap: () -> Unit) { val r = RoundedCornerShape(13.dp); Row(Modifier.weight(1f).height(50.dp).clip(r).then(if (on) Modifier.brandBg() else Modifier).clickable(onClick = tap).padding(horizontal = 6.dp), Arrangement.Center, Alignment.CenterVertically) { Icon(i, null, Modifier.size(21.dp), tint = if (on) Color(0xFFF0CC78) else pal.muted); Spacer(Modifier.width(6.dp)); FitT(t, size = 15, w = FontWeight.Bold, c = if (on) pal.onBrand else pal.muted) } }
/** كم شخصاً من كل دولة اليوم */
@OptIn(ExperimentalLayoutApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.lands(l: List<Stats.Phone>) { val g = l.filter { it.cc.isNotBlank() }.groupingBy { it.cc }.eachCount().entries.sortedByDescending { it.value }; if (g.isNotEmpty()) item { Panel(Modifier.fillMaxWidth()) { T(L("من أي دولة اليوم"), size = 17, w = FontWeight.ExtraBold, c = pal.accent); Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { g.take(14).forEach { (c, n) -> Row(Modifier.clip(CircleShape).background(pal.soft).border(1.dp, Color(0xFFD9B25C), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Emo(flagOf(c), 16); Spacer(Modifier.width(7.dp)); T(landName(c), size = 14, w = FontWeight.Bold, max = 1); Spacer(Modifier.width(7.dp)); T("$n", size = 15, w = FontWeight.ExtraBold, c = pal.accent, max = 1) } } } } } }
/** كم شخصاً يستخدم التطبيق */
@Composable private fun AppCard(a: Stats.Apps, since: Int) = Panel(Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(62.dp).clip(RoundedCornerShape(20.dp)).brandBg().border(1.5.dp, GoldLine, RoundedCornerShape(20.dp)), Alignment.Center) { Icon(Icons.Filled.PhoneAndroid, null, Modifier.size(33.dp), tint = Color(0xFFF6DC93)) }
        Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { FitT(L("مستخدمو التطبيق"), size = 17, w = FontWeight.Bold, c = pal.muted); T("%,d".format(java.util.Locale.US, a.total), size = 42, w = FontWeight.ExtraBold, c = pal.accent, max = 1) }
        T("● " + L("الآن: %s").format(a.online), Modifier.clip(CircleShape).background(Color(0xFFE2F5E8)).padding(horizontal = 12.dp, vertical = 5.dp), 14, FontWeight.Bold, Color(0xFF157A3A), 1) }
    Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Num(L("فتحوه اليوم"), a.today, Icons.Outlined.Today); Num(L("آخر 7 أيام"), a.week, Icons.Outlined.DateRange); Num(L("آخر 30 يوماً"), a.month, Icons.Outlined.CalendarMonth) }
    Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Num(L("جدد اليوم"), a.fresh, Icons.Outlined.PersonAdd); Num(L("أعضاء مسجلون"), a.members, Icons.Outlined.HowToReg); Num(L("بدون تسجيل"), (a.total - a.members).coerceAtLeast(0), Icons.Outlined.PersonOutline) }
    if (since > 0) T(L("العد منذ %s").format("\u2066" + Stats.date(since) + "\u2069"), Modifier.fillMaxWidth().padding(top = 9.dp), 13, c = pal.muted, align = TextAlign.Center) }
@Composable private fun RowScope.Num(t: String, n: Int, i: ImageVector) { val sh = RoundedCornerShape(18.dp); Column(Modifier.weight(1f).clip(sh).background(pal.card).border(1.2.dp, Color(0xFFD9B25C), sh).padding(horizontal = 5.dp, vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(i, null, Modifier.size(25.dp), tint = pal.accent); FitT("%,d".format(java.util.Locale.US, n), size = 23, w = FontWeight.ExtraBold); FitT(t, size = 13, c = pal.muted) } }

@Composable private fun Devices(t: String, l: List<Stats.Phone>, nav: Nav, me: Boolean = false) = Panel(Modifier.fillMaxWidth()) { T(t, size = 17, w = FontWeight.ExtraBold, c = pal.accent); if (me) Device(Stats.Phone(Stats.model, 0, "", 0), L("أنت (المدير، لا تُحسب)"), null); l.forEachIndexed { i, x -> if (i > 0 || me) HorizontalDivider(color = pal.line); Device(x, x.name.ifBlank { L("ضيف بدون تسجيل") }, if (x.uid > 0) ({ nav.open("app:member?id=${x.uid}") }) else if (x.page.startsWith("ad:")) ({ nav.open("index.php?p=ad&id=" + x.page.drop(3)) }) else null) } }
@Composable private fun Device(x: Stats.Phone, top: String?, tap: (() -> Unit)?) = Row(Modifier.fillMaxWidth().clickable(enabled = tap != null) { tap?.invoke() }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
    val dev = if (x.web) L("متصفح الموقع") else x.model.ifBlank { L("طراز غير معروف بعد") }
    Icon(if (x.web) Icons.Outlined.Language else Icons.Outlined.PhoneAndroid, null, Modifier.size(28.dp), tint = pal.accent); Spacer(Modifier.width(11.dp))
    val ctx = LocalContext.current; val sold by produceState("", x.model) { if (!x.web && x.model.isNotBlank()) { Phones.load(ctx); value = Phones.name(x.model) } }
    Column(Modifier.weight(1f)) { val main = sold.ifBlank { dev }; if (top != null) T(top, size = 16, w = FontWeight.Bold, max = 1); T(main, size = if (top == null) 16 else 15, w = if (top == null) FontWeight.Bold else FontWeight.Medium, c = if (top == null) pal.ink else pal.accent, max = 1); if (sold.isNotBlank()) T(x.model.substringAfter(' '), size = 13, c = pal.muted, max = 1)
        if (x.web && x.place.isNotBlank()) T("👁 " + x.place, size = 14, w = FontWeight.Medium, max = 2)
        if (x.cc.isNotBlank() || x.ip.isNotBlank()) Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) { Emo(flagOf(x.cc), 14); Spacer(Modifier.width(6.dp)); T((if (x.cc.isBlank()) "" else landName(x.cc) + (if (x.ip.length < 20) "  ·  \u2066" + x.ip + "\u2069" else "")).ifBlank { x.ip }, size = 13, w = FontWeight.Medium, c = pal.muted, max = 1) }
        if (x.cc.isNotBlank() && x.ip.length >= 20) FitT("\u2066" + x.ip + "\u2069", size = 12, c = pal.muted) }
    if (x.ago < 420) T("● " + L("الآن"), size = 13, w = FontWeight.Bold, c = Color(0xFF157A3A), max = 1) else T(Stats.ago(x.ago), size = 13, w = FontWeight.Medium, c = pal.muted, max = 1) }
/** في ملف العضو، للمدير فقط */
@Composable fun MemberDevices(uid: String) { val l by produceState<List<Stats.Phone>?>(null, uid) { if (Store.admin && uid.isNotBlank()) value = Stats.of(uid) }; val x = l ?: return
    Panel(Modifier.fillMaxWidth()) { T(L("جهاز العضو"), size = 17, w = FontWeight.ExtraBold, c = pal.accent); if (x.isEmpty()) T(L("لم يفتح التطبيق منذ بدء العد"), Modifier.padding(top = 6.dp), 15, c = pal.muted) else x.forEachIndexed { i, d -> if (i > 0) HorizontalDivider(color = pal.line); Device(d, null, null) } } }
