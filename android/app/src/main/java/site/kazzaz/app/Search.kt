package site.kazzaz.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.jsoup.Jsoup

/** عنوان البحث بدون أحد خياراته */
fun without(u: String, k: String): String = u.replace(Regex("([?&])" + Regex.escape(k) + "=[^&#]*&?"), "$1").trimEnd('&', '?')
/** إعلانات الوقت المطلوب فقط */
fun fresh(l: List<AdCard>, hrs: Int): List<AdCard> = if (hrs == 0) l else l.filter { a -> Parse.hours(a.date).let { it != null && it < hrs } }
/** القائمة مرتبة بالأحدث: إن كانت كل إعلانات الصفحة أقدم من المطلوب فلا شيء بعدها */
fun past(l: List<AdCard>, hrs: Int): Boolean = l.filter { it.badge.isBlank() }.let { x -> x.isNotEmpty() && fresh(x, hrs).isEmpty() }

@Composable fun SearchScreen(s: Screen, p: Page, nav: Nav) {
    val any = Parse.param(p.url, "country") != null; val first = remember(p) { Parse.cards(Parse.main(p.doc)).let { if (any) it else Store.here(it) } }; val title = remember(p) { Parse.main(p.doc).selectFirst("h1")?.text() ?: L("نتائج البحث") }
    val scope = rememberCoroutineScope(); var filt by remember { mutableStateOf(false) }; val hasForm = remember(p) { Parse.main(p.doc).select("form").any { it.select("select, input[type=number]").size > 2 } }
    val form = remember(p, filt) { if (!filt) null else Parse.main(p.doc).select("form").map { Parse.form(it) }.firstOrNull { it.fields.size > 2 } }
    val url = p.url.removePrefix(Net.BASE); val alarm = Store.alarms.firstOrNull { it.url == url }; val q = Parse.param(p.url, "q").orEmpty(); var paging by remember { mutableStateOf(false) }
    val hrs = Parse.param(p.url, "hrs")?.toIntOrNull()?.takeIf { it > 0 } ?: 0; val byNew = Parse.param(p.url, "sort").isNullOrBlank(); var budget by remember(p) { mutableIntStateOf(10) }
    val ix by produceState<SmartIndex?>(null) { value = Hub.index() }
    val list = rememberLazyListState(); val end by remember { derivedStateOf { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= list.layoutInfo.totalItemsCount - 3 } }
    LaunchedEffect(p) { if (hrs > 0 && byNew && past(first, hrs)) s.next = null }
    LaunchedEffect(end, s.next, budget) { val n = s.next; if (end && n != null && !paging && (hrs == 0 || budget > 0)) { paging = true
        runCatching { val x = Net.get(n); val l = Parse.cards(Parse.main(x.doc)).let { if (any) it else Store.here(it) }; s.more += l.filter { a -> (first + s.more).none { it.id == a.id } }; budget--; s.next = if (hrs > 0 && byNew && past(l, hrs)) null else Parse.nextPage(x.doc) }.onFailure { s.next = null }; paging = false } }
    val cards = fresh(first + s.more, hrs)
    val on = listOfNotNull(Parse.param(url, "country")?.let { c -> Geo.ALL.firstOrNull { it.iso.equals(c, true) } }?.takeIf { Geo.pick == null }?.let { "country" to "🌍 " + it.name }, Parse.param(url, "city")?.takeIf { it.isNotBlank() }?.let { "city" to "📍 " + (ix?.labels?.get(it) ?: it) }, Parse.param(url, "min")?.toLongOrNull()?.let { "min" to L("من %,d").format(it) }, Parse.param(url, "max")?.toLongOrNull()?.let { "max" to L("حتى %,d").format(it) },
        hrs.takeIf { it > 0 }?.let { "hrs" to L("آخر %s ساعة").format(it) }, Parse.param(url, "sort")?.takeIf { it.isNotBlank() }?.let { k -> when (k) { Smart.sortKey(ix, "low") -> L("الأدنى سعراً"); Smart.sortKey(ix, "high") -> L("الأعلى سعراً"); Smart.sortKey(ix, "pop") -> L("الأكثر شيوعاً"); else -> null }?.let { "sort" to it } })
    Column { TitleBar(if (q.isNotBlank()) "«$q»" else title, nav) {
            BarIcon(if (alarm != null) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationAdd, L("نبّهني عند إعلان جديد"), if (alarm != null) Color(0xFFE2BD63) else pal.onBrand) { if (alarm != null) { Store.delAlarm(alarm); nav.say(L("أُوقف التنبيه")) } else { Store.setAlarm(Alarm(listOf(title, q, Parse.param(p.url, "city").orEmpty()).filter { it.isNotBlank() }.distinct().joinToString(" · "), url, first.maxOfOrNull { it.id } ?: 0, Store.countryName())); nav.say(L("سننبهك عند نشر إعلان مطابق 🔔")) } }
            BarIcon(Icons.Filled.Search, L("بحث")) { nav.open("app:smart") }; if (hasForm) BarIcon(Icons.Filled.Tune, L("تصفية")) { filt = true } }
        Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (on.isNotEmpty()) item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { on.forEach { (k, t) -> OptChip(t) { nav.replace(Net.abs(without(url, k))) } } } }
            if (cards.any { Money.of(it.id) != null || Money.parse(it.price) != null }) item { Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { MoneyBar(Money.view.ifBlank { null }) { Money.choose(it) }; T(if (Money.view.isBlank()) L("المس عملة لترى كل الأسعار بها") else L("تحويل تقريبي. المس العملة ثانية لعرض السعر الأصلي"), size = 12, c = pal.muted) } }
            if (cards.isNotEmpty()) item { T(L("%s إعلان").format("${cards.size}" + if (s.next != null) "+" else ""), size = 14, c = pal.muted) }
            items(cards.chunked(2)) { CompositionLocalProvider(LocalCur provides Money.view) { CardGrid(it, nav) } }
            if (cards.isEmpty() && s.next == null && !paging) { if (nav.cat != null && q.isBlank() && on.isEmpty()) item { EmptyBox(L("لا توجد إعلانات هنا بعد"), Icons.Outlined.SearchOff, L("＋ انشر أول إعلان في «%s»").format(title)) { nav.post() } }
                else item { EmptyBox(L("لا توجد إعلانات مطابقة الآن. فعّل الجرس في الأعلى وسننبهك عند نشر إعلان مناسب."), Icons.Outlined.SearchOff, L("كل الإعلانات")) { nav.open("index.php?p=search") } } }
            if (hrs > 0 && s.next != null && budget <= 0 && !paging) item { MainBtn(L("متابعة البحث في إعلانات أقدم"), Modifier.fillMaxWidth(), ghost = true) { budget = 10 } }
            if (paging) item { Box(Modifier.fillMaxWidth().padding(12.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(26.dp), color = pal.accent) } }
        } } }
    if (filt && form != null) { val st = remember(form) { FormState(form.copy(hidden = form.hidden + (if (hrs > 0) listOf("hrs" to "$hrs") else emptyList()), fields = form.fields.filter { Geo.pick == null || it.name !in setOf("country", "cc") }, submits = listOf(Submit("", "", L("عرض النتائج"), false)))) }; val sh = rememberModalBottomSheetState(true)
        ModalBottomSheet({ filt = false }, sheetState = sh, containerColor = pal.bg) { Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { T(L("تصفية النتائج"), size = 19, w = FontWeight.ExtraBold, c = pal.accent)
            FormView(st, s.busy) { nav.send(s, st.spec, st.pairs(it)) { scope.launch { sh.hide(); filt = false } } }; Spacer(Modifier.height(24.dp)) } } }
}
@Composable private fun OptChip(t: String, off: () -> Unit) { val fg = if (pal === Gold) Color.Black else Color.White
    Row(Modifier.clip(CircleShape).background(pal.accent).clickable(onClick = off).padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) { T(t, size = 14, w = FontWeight.Bold, c = fg, max = 1); Spacer(Modifier.width(7.dp)); Icon(Icons.Filled.Close, L("إزالة"), Modifier.size(17.dp), tint = fg) } }

// ======================== صفحة البحث: الكلام العادي والصوت، ومعهما الخيارات ========================
@Composable fun SmartScreen(s: Screen, nav: Nav) { val o = s.opt
    var t by rememberSaveable { mutableStateOf(Parse.param(s.url.replace("app:smart", "x"), "t").orEmpty()) }; var ix by remember { mutableStateOf<SmartIndex?>(null) }; var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ix = Hub.index(); failed = ix == null }
    val u = remember(t, ix) { ix?.takeIf { t.isNotBlank() }?.let { Smart.understand(t, it) } }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == Activity.RESULT_OK) r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { t = it } }
    fun speak() { runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.tr) "tr-TR" else "ar-SY").putExtra(RecognizerIntent.EXTRA_PROMPT, L("ماذا تريد؟"))) }.onFailure { nav.say(L("البحث الصوتي غير متاح على هذا الجهاز"), true) } }
    var asked by rememberSaveable { mutableStateOf(false) }; LaunchedEffect(Unit) { if (s.url.contains("voice=1") && !asked) { asked = true; speak() } }
    fun go() { if (t.isNotBlank()) Store.addHistory(t.trim()); nav.open(Hub.link(o.over(u ?: t.trim().takeIf { it.isNotBlank() }?.let { Understood(it, null, null, null, null, null, null) }), ix ?: Smart.PLAIN, o.hrs)) }
    val city = o.city ?: u?.city
    Column { TitleBar(L("البحث"), nav)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { OutlinedTextField(t, { t = it }, Modifier.fillMaxWidth(), placeholder = { T(L("اكتب ما تبحث عنه…"), size = 15, c = pal.muted, max = 1) }, shape = RoundedCornerShape(18.dp), textStyle = TextStyle(fontFamily = Tajawal, fontSize = 17.sp, color = pal.ink), maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { go() }), leadingIcon = { Icon(Icons.Filled.Search, null, tint = pal.muted) },
                trailingIcon = { IconButton({ speak() }) { Icon(Icons.Filled.Mic, L("تحدث"), tint = Color(0xFFC79A3C)) } },
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = pal.card, unfocusedContainerColor = pal.card, focusedBorderColor = pal.accent, unfocusedBorderColor = Color(0xFFDDB866), cursorColor = pal.accent)) }
            if (u != null && (!u.empty || u.q.isNotBlank())) item { Panel(Modifier.fillMaxWidth()) { T(L("فهمت طلبك هكذا"), size = 14, c = pal.muted); Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    u.cat?.let { Pill("📂 " + it.path.takeLast(2).joinToString(if (Lang.tr) " › " else " ‹ ")) }; u.city?.takeIf { o.city == null }?.let { Pill("📍 " + (ix?.labels?.get(it) ?: it)) }; u.country?.takeIf { Geo.pick == null && o.land == null }?.let { Pill("🌍 " + it.second) }; u.min?.takeIf { o.min.isBlank() }?.let { Pill(L("من %,d").format(it)) }; u.max?.takeIf { o.max.isBlank() }?.let { Pill(L("حتى %,d").format(it)) }; u.sort?.takeIf { o.sort.isBlank() }?.let { Pill("↕ " + it.second) }; if (u.q.isNotBlank()) Pill("🔎 " + u.q, pal.gold) } } }
            item { Panel(Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Lbl(L("المحافظة")); val sh = RoundedCornerShape(14.dp)
                Row(Modifier.fillMaxWidth().height(54.dp).clip(sh).border(1.dp, pal.line, sh).clickable { nav.open("app:regions") }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.LocationOn, null, tint = pal.accent); Spacer(Modifier.width(9.dp)); T(city?.let { ix?.labels?.get(it) ?: it } ?: o.land?.let { L("كل محافظات %s").format(it.name) } ?: L("كل المحافظات"), Modifier.weight(1f), 16, if (city != null || o.land != null) FontWeight.Bold else FontWeight.Medium, max = 1)
                    if (o.city != null || o.land != null) IconButton({ o.city = null; o.land = null }) { Icon(Icons.Filled.Close, L("إزالة"), tint = pal.muted) } else Icon(Icons.Filled.KeyboardArrowDown, null, tint = pal.accent) }
                Spacer(Modifier.height(1.dp)); Lbl(L("السعر"))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Money(o.min, { o.min = it }, L("من"), Modifier.weight(1f)); Money(o.max, { o.max = it }, L("إلى"), Modifier.weight(1f)) }
                Spacer(Modifier.height(1.dp)); Lbl(L("الترتيب"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf("" to L("الأجدد"), Smart.sortKey(ix, "low") to L("الأدنى سعراً"), Smart.sortKey(ix, "high") to L("الأعلى سعراً"), Smart.sortKey(ix, "pop") to L("الأكثر شيوعاً")).forEach { (k, n) -> if (k != null) Chip(n, o.sort == k) { o.sort = k } } }
                Spacer(Modifier.height(1.dp)); Lbl(L("وقت النشر"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf(0, 24, 48).forEach { h -> Chip(if (h == 0) L("أي وقت") else L("آخر %s ساعة").format(h), o.hrs == h) { o.hrs = h } } }
                Spacer(Modifier.height(3.dp)); MainBtn(L("عرض النتائج"), Modifier.fillMaxWidth().height(52.dp), Icons.Filled.Search) { go() }
                if (o.any || t.isNotBlank()) TextButton({ o.clear(); t = "" }, Modifier.fillMaxWidth()) { T(L("مسح الخيارات"), size = 15, w = FontWeight.Bold, c = pal.accent) } } } }
            if (failed) item { Note(L("تعذّر تحميل الأقسام والمدن، سيعمل البحث بالكلمات فقط."), "warn") }
            if (Store.history.isNotEmpty()) { item { Head(L("بحثت سابقاً"), L("مسح")) { Store.clearHistory() } }; item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Store.history.forEach { h -> Chip(h, icon = Icons.Filled.History) { t = h } } } } }
            item { Head(L("جرّب مثلاً")) }
            items(listOf(L("شقة للإيجار في إسطنبول أقل من 20 ألف"), L("سيارة هيونداي من 500 ألف إلى مليون"), L("آيفون 15 برو ماكس بغازي عنتاب"), L("وظيفة في دبي"), L("أرخص غسالة في مرسين"))) { e -> Panel(Modifier.fillMaxWidth(), { t = e }, 12.dp) { T(e, size = 15) } }
        } }
}
@Composable private fun Lbl(t: String) = T(t, size = 16, w = FontWeight.Bold)
@Composable private fun Money(v: String, on: (String) -> Unit, hint: String, m: Modifier) = Field2(v, { x -> on(Smart.norm(x).filter { it in '0'..'9' }.take(12)) }, "", m, hint = hint, type = "number",
    trailing = if (Store.cur.isBlank() || Geo.pick == null) null else ({ T(Store.cur, Modifier.padding(end = 8.dp).clip(RoundedCornerShape(9.dp)).background(pal.soft).padding(horizontal = 9.dp, vertical = 2.dp), 14, FontWeight.Bold, pal.accent, 1) }))

// ======================== المحافظات كصفوف الأقسام ========================
/** عدد إعلانات كل دولة كما يكتبه الموقع */
fun landCounts(d: org.jsoup.nodes.Document): Map<String, Int> = Parse.countries(d).mapNotNull { t -> val n = Regex("(\\d[\\d.,]*)\\s*(?:إعلان|[iİ]lan)").findAll(t.sub).lastOrNull()?.groupValues?.get(1)?.filter { it.isDigit() }?.toIntOrNull(); if (n == null) null else (Geo.ofLink(t.url)?.iso ?: "") to n }.toMap()
/** الأكثر إعلانات أولاً، ثم بلد المستخدم، ثم الباقي بترتيب الموقع */
fun landOrder(n: Map<String, Int>, me: Land?): List<Land> = Geo.ALL.sortedWith(compareByDescending<Land> { n[it.iso] ?: 0 }.thenByDescending { it === me })
@Composable private fun Lands(all: String, now: Land?, mark: Boolean, on: (Land?) -> Unit) { var n by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }; val u = "index.php?p=country"
    LaunchedEffect(Unit) { Net.saved(u)?.let { n = landCounts(it.first.doc) }; runCatching { landCounts(Net.get(u).doc) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { n = it } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item { AllRow("🌍  $all" + if (mark && now == null) "  ✓" else "", (n[""] ?: n.values.sum()).toString()) { on(null) } }
        items(landOrder(n, Geo.land)) { l -> PlaceRow(Region(l.iso, l.name + if (mark && now === l) "  ✓" else "", n[l.iso] ?: -1), l.flag) { on(l) } } } }
/** اختيار الدولة: كل الدول أو دولة واحدة */
@Composable fun LandScreen(nav: Nav) = Column { TitleBar(L("اختر الدولة"), nav); Lands(L("كل الدول"), Geo.pick, true) { nav.land(it) } }
/** اختيار محافظة لصفحة البحث: الدولة أولاً إن كان التصفح على كل الدول */
@Composable fun PickRegion(s: Screen, nav: Nav) { val o = nav.stack.getOrNull(nav.stack.size - 2)?.opt; var land by remember { mutableStateOf(Geo.pick) }; val x = land
    if (x == null) Column { TitleBar(L("اختر الدولة"), nav); Lands(L("كل الدول"), null, false) { if (it == null) { o?.city = null; o?.land = null; nav.back() } else land = it } }
    else { if (Geo.pick == null) androidx.activity.compose.BackHandler { land = null }; RegionsOf(x, nav) { c -> o?.city = c; o?.land = x.takeIf { c == null && Geo.pick == null }; nav.back() } } }
@Composable private fun RegionsOf(land: Land, nav: Nav, pick: (String?) -> Unit) { var l by remember { mutableStateOf<List<Region>?>(null) }
    LaunchedEffect(Unit) { l = land.let { runCatching { val u = "index.php?p=region&c=" + it.iso.lowercase(); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Net.saved(u)?.let { x -> l = Parse.regions(x.first.doc).takeIf { r -> r.isNotEmpty() } }; Parse.regions(Net.get(u).doc) } }.getOrNull() }?.takeIf { it.isNotEmpty() } ?: l?.takeIf { it.isNotEmpty() } ?: Hub.index()?.takeIf { Geo.pick != null }?.let { x -> x.cities.map { Region(it, x.labels[it] ?: it, -1) } }.orEmpty() }
    Column { TitleBar(L("المحافظات"), nav); Regions(l, land.name, { pick(null) }) { pick(it.value) } } }
/** صفحة محافظات الدولة عند فتحها من رابط */
@Composable fun RegionScreen(s: Screen, p: Page, nav: Nav) { val l = remember(p) { Parse.regions(p.doc) }; val iso = Parse.param(p.url, "c").orEmpty(); val land = Geo.ALL.firstOrNull { it.iso.equals(iso, true) }
    Column { TitleBar(L("المحافظات"), nav); Regions(l, land?.name, { nav.open("index.php?p=search&country=$iso") }) { nav.open("index.php?p=search&city=" + Uri.encode(it.value)) } } }
@Composable private fun Regions(l: List<Region>?, land: String?, all: () -> Unit, on: (Region) -> Unit) { var q by rememberSaveable { mutableStateOf("") }
    val shown = remember(l, q) { val n = Smart.norm(q); l.orEmpty().filter { n.isBlank() || Smart.norm(it.name).contains(n) || Smart.norm(it.value).contains(n) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item { Field2(q, { q = it }, "", hint = L("ابحث عن محافظة…"), trailing = { Icon(Icons.Filled.Search, null, tint = pal.muted) }) }
        if (q.isBlank()) item { AllRow(if (land == null) L("كل المحافظات") else L("كل محافظات %s").format(land), l.orEmpty().sumOf { it.n.coerceAtLeast(0) }.toString(), all) }
        items(shown, key = { it.value }) { r -> PlaceRow(r) { on(r) } }
        if (l == null) item { Box(Modifier.fillMaxWidth().padding(30.dp), Alignment.Center) { CircularProgressIndicator(color = pal.accent) } } else if (shown.isEmpty()) item { EmptyBox(L("لا محافظة بهذا الاسم"), Icons.Outlined.SearchOff) } } }
@Composable private fun PlaceRow(r: Region, flag: String? = null, onClick: () -> Unit) { val sh = RoundedCornerShape(18.dp); val p = pal
    Row(Modifier.graphicsLayer { alpha = if (r.n == 0) .62f else 1f }.fillMaxWidth().shadow(if (r.n == 0) 0.dp else 2.dp, sh).clip(sh).background(p.card).border(1.dp, p.line, sh).clickable(onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(p.soft), Alignment.Center) { if (flag != null) coil.compose.AsyncImage(Net.abs(flag), null, Modifier.size(30.dp, 20.dp).clip(RoundedCornerShape(4.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop) else Icon(Icons.Filled.LocationOn, null, Modifier.size(22.dp), tint = p.accent) }; Spacer(Modifier.width(12.dp)); T(r.name, Modifier.weight(1f), 16, FontWeight.Bold, max = 1)
        if (r.n >= 0) { T("${r.n}", Modifier.clip(CircleShape).background(p.soft).padding(horizontal = 11.dp, vertical = 1.dp), 13, FontWeight.Bold, p.accent, 1); Spacer(Modifier.width(9.dp)) }
        Box(Modifier.size(30.dp).clip(CircleShape).background(p.accent), Alignment.Center) { Icon(Fwd, null, Modifier.size(20.dp), tint = if (p === Gold) Color.Black else Color.White) } } }
