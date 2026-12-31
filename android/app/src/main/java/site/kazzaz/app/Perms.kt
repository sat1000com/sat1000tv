package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException

/** رتب الأعضاء وحدود النشر. الموقع هو الذي يمنع، والتطبيق يعرض ويطلب */
object Perms {
    /** -1 تعني بلا حد */
    class Rank(val id: Int, val name: String, val d: Int, val w: Int, val m: Int, val c: Int, val u: Boolean, val n: Int)
    class All(val on: Boolean, val hook: Boolean, val def: Int, val csrf: String, val ranks: List<Rank>)
    class Mine(val on: Boolean, val rank: Int, val name: String, val pct: Int, val until: Long, val max: List<Int>, val used: List<Int>, val why: String, val free: Boolean, val who: String) {
        /** ما بقي في اليوم والأسبوع والشهر، و-1 بلا حد */
        val left get() = max.zip(used) { a, b -> if (a < 0) -1 else (a - b).coerceAtLeast(0) } }
    class Row1(val id: Int, val name: String, val rank: String, val pct: Int, val own: Boolean, val free: Boolean)
    private fun rank(o: JSONObject) = Rank(o.getInt("id"), o.getString("name"), o.getInt("d"), o.getInt("w"), o.getInt("m"), o.getInt("c"), o.optInt("u") == 1, o.optInt("n"))
    fun all(s: String): All? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return null; val a = j.getJSONArray("ranks"); All(j.getBoolean("on"), j.optBoolean("hook", true), j.getInt("def"), j.optString("csrf"), (0 until a.length()).map { rank(a.getJSONObject(it)) }) }.getOrNull()
    fun mine(s: String): Mine? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return null; val u = j.optJSONObject("used"); val k = listOf("d", "w", "m")
        Mine(j.optBoolean("on"), j.optInt("rank"), j.optString("name"), j.optInt("pct", 100), j.optLong("until"), k.map { j.optInt(it, -1) }, k.map { u?.optInt(it) ?: 0 }, j.optString("why"), j.optBoolean("free"), j.optString("who")) }.getOrNull()
    fun list(s: String): List<Row1>? = runCatching { val a = JSONObject(s).getJSONArray("list"); (0 until a.length()).map { i -> a.getJSONObject(i).let { Row1(it.getInt("id"), it.getString("name"), it.getString("rank"), it.getInt("pct"), it.optBoolean("own"), it.optBoolean("free")) } } }.getOrNull()
    private suspend fun raw(q: String) = try { Net.raw("app-perms.php?$q") } catch (e: IOException) { "" }
    suspend fun load() = all(raw("state=1")); suspend fun me() = mine(raw("me=1")); suspend fun of(uid: String) = mine(raw("uid=$uid")); suspend fun find(q: String) = list(raw("q=" + android.net.Uri.encode(q)))
    suspend fun send(csrf: String, vararg f: Pair<String, String>): String = try { Net.postRaw("app-perms.php", listOf("_csrf" to csrf) + f) } catch (e: IOException) { "" }
    fun n(i: Int) = if (i < 0) L("بلا حد") else "$i"
}

@Composable private fun RowScope.Cell(t: String, v: String) = Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(pal.soft).padding(vertical = 7.dp, horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) { FitT(v, size = 18, w = FontWeight.ExtraBold, c = pal.accent); FitT(t, size = 12, c = pal.muted) }

@Composable fun PermsScreen(nav: Nav) { var x by remember { mutableStateOf<Perms.All?>(null) }; var bad by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }; var edit by remember { mutableStateOf<Perms.Rank?>(null) }; var q by rememberSaveable { mutableStateOf("") }; var found by remember { mutableStateOf<List<Perms.Row1>?>(null) }
    LaunchedEffect(Store.tick) { x = Perms.load() ?: x; bad = x == null }
    LaunchedEffect(q, Store.tick) { if (q.isBlank()) found = null else { delay(450); found = Perms.find(q.trim()) } }
    fun send(ok: String, vararg f: Pair<String, String>) { val c = x?.csrf ?: return; if (busy) return; busy = true; nav.scope.launch { val r = Perms.send(c, *f); busy = false; val n = Perms.all(r); if (n == null) nav.say(Center.why(r).ifBlank { L("تعذّر الاتصال") }, true) else { x = n; edit = null; nav.say(ok) } } }
    edit?.let { r -> RankEdit(r, x?.def == r.id, busy, { edit = null }, { send(L("حُذفت الرتبة"), "do" to "delrank", "id" to "${r.id}") }, { send(L("صارت رتبة كل الأعضاء"), "do" to "def", "id" to "${r.id}") }) { n, d, w, m, c, u -> send(L("تم الحفظ ✅"), "do" to "rank", "id" to "${r.id}", "name" to n, "d" to d, "w" to w, "m" to m, "c" to c, "u" to if (u) "1" else "0") } }
    Column { TitleBar(L("صلاحيات الأعضاء"), nav); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) { val s = x
        if (s == null) { item { if (bad) EmptyBox(L("ركّب تحديث الموقع أولاً"), Icons.Filled.AdminPanelSettings) else Box(Modifier.fillMaxWidth().padding(60.dp), Alignment.Center) { Loader() } }; return@LazyColumn }
        item { Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T(L("حدود النشر"), size = 18, w = FontWeight.ExtraBold); T(if (s.on) L("تعمل على كل الأعضاء. المدير والمشرف بلا حدود.") else L("متوقفة. الكل ينشر بلا حد."), size = 14, c = pal.muted) }
            Switch(s.on, { send(if (it) L("بدأت حدود النشر") else L("توقفت حدود النشر"), "do" to if (it) "on" else "off") }, enabled = !busy, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF1E8E4E))) }
            if (s.on && !s.hook) { Spacer(Modifier.height(8.dp)); Note(L("الحدود لا تعمل الآن على صفحة النشر. أوقفها ثم شغّلها."), "err") } } }
        item { Head(L("صلاحية عضو واحد")) }
        item { Field2(q, { q = it }, "", hint = L("ابحث بالاسم أو الرقم أو البريد"), trailing = { Icon(Icons.Filled.Search, null, tint = pal.muted) }) }
        items(found.orEmpty(), key = { "u${it.id}" }) { m -> Panel(Modifier.fillMaxWidth(), if (m.free) null else ({ nav.open("app:perm?id=${m.id}") }), 11.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Avatar(m.name, size = 44); Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { T(m.name, size = 16, w = FontWeight.Bold, max = 1); T(if (m.free) L("إدارة، بلا حدود") else m.rank + if (m.pct != 100) " · ${m.pct}%" else "", size = 14, c = if (m.own) pal.accent else pal.muted, max = 1) }; if (!m.free) Icon(Icons.Filled.Tune, null, tint = pal.accent) } } }
        if (found?.isEmpty() == true) item { T(L("لا عضو بهذا الاسم"), size = 15, c = pal.muted) }
        item { Head(L("الرتب"), L("رتبة جديدة")) { edit = Perms.Rank(0, "", 3, 10, 30, 30, true, 0) } }
        items(s.ranks, key = { it.id }) { r -> Panel(Modifier.fillMaxWidth(), { edit = r }) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.MilitaryTech, null, tint = pal.gold); Spacer(Modifier.width(8.dp)); T(r.name, Modifier.weight(1f), 17, FontWeight.ExtraBold, max = 1); if (r.id == s.def) Pill(L("كل الأعضاء"), Color(0xFF1E8E4E)) else if (r.n > 0) Pill(L("أعضاء: %s").format(r.n)); Spacer(Modifier.width(6.dp)); Icon(Icons.Filled.Edit, null, Modifier.size(20.dp), tint = pal.muted) }
            Spacer(Modifier.height(9.dp)); Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { Cell(L("في اليوم"), Perms.n(r.d)); Cell(L("في الأسبوع"), Perms.n(r.w)); Cell(L("في الشهر"), Perms.n(r.m)) } } }
        item { T(L("العدد هو الإعلانات الجديدة. تعديل الإعلان لا يُحسب، وحذفه لا يعيد الرصيد."), size = 13, c = pal.muted) } } } }

@Composable private fun RankEdit(r: Perms.Rank, def: Boolean, busy: Boolean, no: () -> Unit, del: () -> Unit, all: () -> Unit, save: (String, String, String, String, String, Boolean) -> Unit) {
    fun t(i: Int) = if (i < 0) "" else "$i"
    var n by remember { mutableStateOf(r.name) }; var d by remember { mutableStateOf(t(r.d)) }; var w by remember { mutableStateOf(t(r.w)) }; var m by remember { mutableStateOf(t(r.m)) }; var c by remember { mutableStateOf(t(r.c)) }; var u by remember { mutableStateOf(r.u) }
    fun v(s: String) = Money.num(s).filter { it in '0'..'9' }.take(4).ifBlank { "-1" }
    AlertDialog(no, containerColor = pal.card, title = { T(if (r.id == 0) L("رتبة جديدة") else r.name, size = 19, w = FontWeight.ExtraBold) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { Field2(n, { n = it.take(30) }, L("اسم الرتبة")); T(L("اترك الخانة فارغة لتكون بلا حد. واكتب 0 للمنع."), size = 13, c = pal.muted)
            Field2(d, { d = it }, L("إعلانات في اليوم"), type = "number"); Field2(w, { w = it }, L("إعلانات في الأسبوع"), type = "number"); Field2(m, { m = it }, L("إعلانات في الشهر"), type = "number"); Field2(c, { c = it }, L("تعليقات في اليوم"), type = "number")
            Row(verticalAlignment = Alignment.CenterVertically) { T(L("يستعمل البيع العاجل"), Modifier.weight(1f), 16); Switch(u, { u = it }, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF1E8E4E))) }
            if (r.id > 0 && !def) { MainBtn(L("اجعلها رتبة كل الأعضاء"), Modifier.fillMaxWidth(), ghost = true, busy = busy, onClick = all); MainBtn(L("حذف الرتبة"), Modifier.fillMaxWidth(), ghost = true, danger = true, busy = busy, onClick = del) } } },
        confirmButton = { TextButton({ save(n.trim(), v(d), v(w), v(m), v(c), u) }, enabled = !busy && n.isNotBlank()) { T(L("حفظ"), size = 16, w = FontWeight.ExtraBold, c = pal.accent) } }, dismissButton = { TextButton(no) { T(L("إلغاء"), c = pal.muted) } }) }

/** صلاحية عضو واحد: رتبته، ونسبة من حدودها، ومدتها */
@OptIn(ExperimentalLayoutApi::class) @Composable fun PermScreen(s: Screen, nav: Nav) { val id = Parse.param(s.url.replace("app:perm", "x"), "id").orEmpty(); var all by remember { mutableStateOf<Perms.All?>(null) }; var me by remember { mutableStateOf<Perms.Mine?>(null) }; var bad by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }
    var rank by remember { mutableIntStateOf(0) }; var pct by remember { mutableFloatStateOf(100f) }; var days by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { all = Perms.load(); me = Perms.of(id); me?.let { rank = it.rank; pct = it.pct.toFloat() }; bad = all == null || me == null }
    Column { TitleBar(L("صلاحية العضو"), nav); val a = all; val m = me
        if (a == null || m == null) { Box(Modifier.fillMaxSize(), Alignment.Center) { if (bad) EmptyBox(L("تعذّر الاتصال"), Icons.Filled.PersonOff) else Loader() }; return@Column }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Avatar(m.who, size = 52); Spacer(Modifier.width(12.dp)); Column { T(m.who, size = 19, w = FontWeight.ExtraBold, max = 1); T(if (m.free) L("إدارة، بلا حدود") else m.name + " · ${m.pct}%", size = 14, c = pal.muted) } }
                Spacer(Modifier.height(10.dp)); T(L("نشر حتى الآن"), size = 14, c = pal.muted); Spacer(Modifier.height(5.dp)); Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { listOf(L("في اليوم"), L("في الأسبوع"), L("في الشهر")).forEachIndexed { i, t -> Cell(t, "\u2066${m.used[i]} / ${if (m.max[i] < 0) "∞" else "${m.max[i]}"}\u2069") } } }
            if (!m.free) {
                if (!a.on) Note(L("حدود النشر متوقفة. ما تختاره هنا يُحفظ ويعمل عند تشغيلها."), "warn")
                Panel(Modifier.fillMaxWidth()) { T(L("الرتبة"), size = 17, w = FontWeight.ExtraBold); Spacer(Modifier.height(8.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { a.ranks.forEach { r -> Chip(r.name, rank == r.id) { rank = r.id } } } }
                val r = a.ranks.firstOrNull { it.id == rank }; val p = pct.toInt(); fun k(i: Int) = if (p == 0) 0 else if (i < 0) -1 else Math.ceil(i * p / 100.0).toInt()
                Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { T(L("نسبة الصلاحية"), Modifier.weight(1f), 17, FontWeight.ExtraBold); T("\u2066$p%\u2069", size = 24, w = FontWeight.ExtraBold, c = pal.accent) }
                    Slider(pct, { pct = Math.round(it / 10) * 10f }, valueRange = 0f..300f, colors = SliderDefaults.colors(thumbColor = pal.accent, activeTrackColor = pal.accent, inactiveTrackColor = pal.soft))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { listOf(0, 50, 100, 200).forEach { x -> Chip("\u2066$x%\u2069", p == x) { pct = x.toFloat() } } }
                    if (r != null) { Spacer(Modifier.height(11.dp)); T(L("يصبح حدّه:"), size = 14, c = pal.muted); Spacer(Modifier.height(5.dp)); Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { Cell(L("في اليوم"), Perms.n(k(r.d))); Cell(L("في الأسبوع"), Perms.n(k(r.w))); Cell(L("في الشهر"), Perms.n(k(r.m))) } } }
                Panel(Modifier.fillMaxWidth()) { T(L("المدة"), size = 17, w = FontWeight.ExtraBold); Spacer(Modifier.height(8.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { listOf(0 to L("دائمة"), 7 to L("أسبوع"), 30 to L("شهر"), 365 to L("سنة")).forEach { (d, t) -> Chip(t, days == d) { days = d } } }
                    T(L("بعد المدة يعود إلى رتبة كل الأعضاء."), Modifier.padding(top = 7.dp), 13, c = pal.muted) }
                MainBtn(L("حفظ"), Modifier.fillMaxWidth(), Icons.Filled.Check, busy = busy) { busy = true; nav.scope.launch { val x = Perms.send(a.csrf, "do" to "member", "uid" to id, "rank" to "$rank", "pct" to "$p", "days" to "$days"); busy = false; if (Perms.mine(x) == null) nav.say(Center.why(x).ifBlank { L("تعذّر الاتصال") }, true) else { Store.tick++; nav.back(); nav.say(L("تم الحفظ ✅")) } } } }
            Spacer(Modifier.height(20.dp)) } } }

/** للعضو في صفحة النشر: ما بقي له، أو سبب المنع */
@Composable fun PermLeft(m: Perms.Mine) { val l = m.left; Note(if (m.why.isNotBlank()) (if (Lang.tr) L("وصلت حد النشر لرتبتك") else m.why) else L("بقي لك: اليوم %1\$s · الأسبوع %2\$s · الشهر %3\$s").format(Perms.n(l[0]), Perms.n(l[1]), Perms.n(l[2])), if (m.why.isNotBlank()) "err" else "info") }
/** زر الصلاحية في بيانات العضو */
@Composable fun PermRow(uid: String, nav: Nav) { val m by produceState<Perms.Mine?>(null, uid, Store.tick) { if (Store.admin && uid.isNotBlank()) value = Perms.of(uid) }; val x = m ?: return; if (x.free) return
    Panel(Modifier.fillMaxWidth(), { nav.open("app:perm?id=$uid") }) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.MilitaryTech, null, tint = pal.gold); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { T(L("صلاحية النشر"), size = 17, w = FontWeight.ExtraBold, c = pal.accent); T(x.name + " · ${x.pct}% · " + L("في اليوم") + " " + Perms.n(x.max[0]), size = 14, c = pal.muted) }; Icon(Fwd, null, tint = pal.muted) } } }
