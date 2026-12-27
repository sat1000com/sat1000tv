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

object Hub {
    fun reset() { ix = null }
    private var ix: SmartIndex? = null; private var alive = false
    suspend fun index(): SmartIndex? { ix?.let { return it }
        val d = runCatching { Net.get("index.php?p=search").doc }.getOrNull() ?: return null
        val f = Parse.main(d).select("form").map { Parse.form(it) }.firstOrNull { f -> f.fields.any { it.name in setOf("cat", "category", "category_id") } } ?: return null
        return Smart.index(f).takeIf { it.cats.isNotEmpty() }?.also { ix = it } }
    fun link(u: Understood, ix: SmartIndex): String {
        val q = ArrayList<Pair<String, String>>(); q += "p" to "search"
        if (u.q.isNotBlank()) q += "q" to u.q; u.cat?.let { q += ix.names["cat"]!! to it.id }; u.country?.takeIf { Geo.lock == null }?.let { q += ix.names["country"]!! to it.first }; u.city?.let { q += "city" to it }
        u.min?.let { q += ix.names["min"]!! to "$it" }; u.max?.let { q += ix.names["max"]!! to "$it" }; u.sort?.let { q += ix.names["sort"]!! to it.first }
        return "index.php?" + q.joinToString("&") { it.first + "=" + Uri.encode(it.second) }
    }
    /** نبضة وجود واحدة ليُحسب مستخدم التطبيق زائراً حقيقياً في إحصاءات الموقع */
    suspend fun alive(p: Page) { if (alive || p.offline) return; alive = true; runCatching { Net.postRaw("index.php?p=alive", listOf("_csrf" to Parse.csrf(p.doc), "wd" to "0")) } }
}

@Composable fun ScreenView(s: Screen, nav: Nav) {
    if (s.url.startsWith("app:")) { when (s.url.substringBefore("?")) { "app:smart" -> SmartScreen(s, nav); "app:alarms" -> AlarmsScreen(nav); "app:recent" -> RecentScreen(nav); else -> SettingsScreen(nav) }; return }
    val p = s.page; val kind = Parse.page(p?.url ?: s.url)
    if (p == null) { Column { if (s.url != Nav.HOME) TitleBar("", nav) else HomeTop(nav)
        Box(Modifier.fillMaxSize(), Alignment.Center) { if (s.error != null) EmptyBox(s.error!!, Icons.Filled.CloudOff, L("إعادة المحاولة")) { nav.load(s) } else Skeleton() } }; return }
    when (kind) { "" -> HomeScreen(s, p, nav); "cats" -> CatsScreen(s, p, nav); "search" -> SearchScreen(s, p, nav); "ad" -> AdScreen(s, p, nav); "chat" -> ChatScreen(s, p, nav); "messages" -> MessagesScreen(s, p, nav); "feed" -> FeedScreen(s, p, nav); "account" -> AccountScreen(s, p, nav); else -> PageScreen(s, p, kind, nav) }
}

/** هياكل بنفس أبعاد البطاقات أثناء التحميل بدل الشاشة البيضاء */
@Composable private fun Skeleton() { val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "s"); val a by t.animateFloat(.45f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(750), androidx.compose.animation.core.RepeatMode.Reverse), label = "a")
    val c = pal.line; @Composable fun Bone(m: Modifier) = Box(m.graphicsLayer { alpha = a }.clip(RoundedCornerShape(18.dp)).background(c))
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) { Bone(Modifier.fillMaxWidth().height(76.dp)); repeat(5) { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Bone(Modifier.weight(1f).height(124.dp)); Bone(Modifier.weight(1f).height(124.dp)) } } } }

@Composable fun Refresh(s: Screen, nav: Nav, content: @Composable () -> Unit) {
    val st = rememberPullRefreshState(s.loading, { nav.load(s) })
    Box(Modifier.fillMaxSize().pullRefresh(st)) { content(); PullRefreshIndicator(s.loading, st, Modifier.align(Alignment.TopCenter), contentColor = pal.accent, backgroundColor = pal.card) }
}

// ======================== الرئيسية ========================
@Composable private fun Logo(m: Modifier) = Box(m.size(104.dp, 74.dp).drawBehind {
        val w = size.width; val h = size.height
        fun o(x: Float, y: Float) = androidx.compose.ui.geometry.Offset(w * (x - 1075) / 330f, h * (y - 140) / 236f)
        fun path(vararg q: Float) = androidx.compose.ui.graphics.Path().apply { o(q[0], q[1]).let { moveTo(it.x, it.y) }; var i = 2; while (i < q.size) { o(q[i], q[i + 1]).let { lineTo(it.x, it.y) }; i += 2 }; close() }
        drawPath(path(1343f, 160f, 1366f, 160f, 1366f, 212f, 1343f, 194f), GoldText)
        drawPath(path(1160f, 220f, 1283f, 143f, 1405f, 232f, 1378f, 234f, 1283f, 166f, 1196f, 212f), GoldText)
        drawPath(androidx.compose.ui.graphics.Path().apply { val p0 = o(1376f, 226f); val c1 = o(1398f, 330f); val p1 = o(1238f, 374f); val c2 = o(1440f, 370f); val p2 = o(1394f, 226f); moveTo(p0.x, p0.y); quadraticBezierTo(c1.x, c1.y, p1.x, p1.y); quadraticBezierTo(c2.x, c2.y, p2.x, p2.y); close() }, GoldText)
    }) {
    Column(Modifier.align(Alignment.CenterEnd).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(L("بلدنا"), style = TextStyle(brush = GoldText, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = 29.sp, lineHeight = 31.sp))
        Text(L("للبيع والشراء"), style = TextStyle(brush = GoldText, fontFamily = Tajawal, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp)) }
}
/** رأس الرئيسية: الشعار يميناً، «للبيع والشراء» في الوسط، والدولة يساراً، والبحث على الحافة */
@Composable fun HomeTop(nav: Nav) { if (pal === Green && !Lang.tr) return GreenTop(nav)
    val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxWidth()) { val lh = (maxWidth * .108f).coerceIn(44.dp, 72.dp); val sch = (maxWidth * .08f).coerceIn(46.dp, 56.dp); val h = bar + lh + 24.dp; val big = maxWidth > 520.dp
        Box(Modifier.fillMaxWidth().height(h).brandBg())
        Row(Modifier.fillMaxWidth().padding(top = bar + 4.dp, start = 12.dp, end = 12.dp).height(lh), verticalAlignment = Alignment.CenterVertically) {
            if (Lang.tr) { Image(painterResource(R.drawable.st_mark), "Baladna", Modifier.fillMaxHeight(), contentScale = ContentScale.FillHeight); Spacer(Modifier.width(6.dp)); Text("Baladna", style = TextStyle(brush = GoldText, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = if (big) 27.sp else 19.sp), maxLines = 1) }
            else Image(painterResource(R.drawable.st_logo), L("بلدنا"), Modifier.fillMaxHeight(), contentScale = ContentScale.FillHeight)
            FitT(L("للبيع والشراء"), Modifier.weight(1f).padding(horizontal = 6.dp), if (Lang.tr) (if (big) 17 else 11) else if (big) 22 else 14, FontWeight.Bold, align = TextAlign.Center, brush = GoldText)
            Row(Modifier.height(if (big) 38.dp else 32.dp).clip(CircleShape).background(Color(0xE6EFEDEB)).clickable { nav.open("index.php?p=country") }.padding(horizontal = if (big) 11.dp else 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (Store.flag != null) coil.compose.AsyncImage(Net.abs(Store.flag!!), null, Modifier.size(if (big) 26.dp else 21.dp, if (big) 18.dp else 14.dp).clip(RoundedCornerShape(3.dp)), contentScale = ContentScale.Crop) else T("🌍", size = 13)
                FitT(Store.countryName().ifBlank { L("الدولة") }, Modifier.widthIn(max = 84.dp), if (big) 16 else 13, FontWeight.Bold, Color(0xFF1A1414)); Icon(Icons.Filled.LocationOn, null, Modifier.size(17.dp), tint = Color(0xFF0B4A2B)) } }
        SearchBar(nav, Modifier.padding(top = h - 12.dp, start = 10.dp, end = 10.dp).height(sch), big) }
}
@Composable private fun SearchBar(nav: Nav, m: Modifier, big: Boolean) { val sh = CircleShape
    Row(m.fillMaxWidth().shadow(5.dp, sh).clip(sh).background(pal.brand).border(2.5.dp, GoldLine, sh).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(54.dp).fillMaxHeight().clickable { nav.open("app:smart") }, Alignment.Center) { Icon(Icons.Filled.Search, L("بحث"), Modifier.size(28.dp), tint = Color(0xFFE9C876)) }
        Row(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)).background(Color.White).clickable { nav.open("app:smart") }, verticalAlignment = Alignment.CenterVertically) {
            FitT(L("ابحث عن شقق، سيارات، وظائف…"), Modifier.weight(1f).padding(start = 8.dp), if (big) 18 else 15, FontWeight.Medium, Color(0xFF3A3434), 1, TextAlign.Center)
            Box(Modifier.size(48.dp).clip(CircleShape).clickable { nav.open("app:smart?voice=1") }, Alignment.Center) { Icon(Icons.Filled.Mic, L("بحث صوتي"), tint = Color(0xFFC79A3C)) } } } }
@Composable private fun GreenTop(nav: Nav) {
    val p = pal; val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val h = if (p === Green) maxOf(maxWidth * .341f, bar + 118.dp) else bar + 94.dp
        Box(Modifier.fillMaxWidth().height(h).then(if (p === Green) Modifier.background(Brush.horizontalGradient(listOf(Color(0xFF09472D), Color(0xFF0E4D32), Color(0xFF1C5F40), Color(0xFF176140), Color(0xFF15613B), Color(0xFF0E5A38)))) else Modifier.brandBg())) { if (p === Green) Image(painterResource(R.drawable.st_head), null, Modifier.align(Alignment.BottomCenter).fillMaxWidth(), contentScale = ContentScale.FillWidth) }
        Box(Modifier.fillMaxWidth().padding(top = bar + 3.dp, start = 12.dp, end = 12.dp)) {
            Logo(Modifier.align(Alignment.TopStart))
            Row(Modifier.align(Alignment.TopEnd).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.height(34.dp).clip(CircleShape).background(Color(0xE6EEF4EF)).clickable { nav.open("index.php?p=country") }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (Store.flag != null) coil.compose.AsyncImage(Net.abs(Store.flag!!), null, Modifier.size(22.dp, 15.dp).clip(RoundedCornerShape(3.dp)), contentScale = ContentScale.Crop) else T("🌍", size = 13)
                    T(Store.countryName().ifBlank { L("الدولة") }, Modifier.widthIn(max = 66.dp), 13, FontWeight.Bold, Color(0xFF14201A), 1); Icon(Icons.Filled.LocationOn, null, Modifier.size(16.dp), tint = Color(0xFF0B4A2B)) }
                Box(Modifier.size(38.dp).clip(CircleShape).background(p.brandDark).border(1.5.dp, GoldLine, CircleShape).clickable { nav.open("app:settings") }, Alignment.Center) { Icon(Icons.Outlined.Settings, L("الإعدادات"), Modifier.size(22.dp), tint = Color(0xFFE9C876)) }
            } }
        val sh = CircleShape
        Row(Modifier.padding(top = h - 12.dp, start = 10.dp, end = 10.dp).fillMaxWidth().height(48.dp).shadow(5.dp, sh).clip(sh).background(p.brand).border(2.dp, GoldLine, sh).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(50.dp).fillMaxHeight().clickable { nav.open("app:smart") }, Alignment.Center) { Icon(Icons.Filled.Search, L("بحث"), Modifier.size(27.dp), tint = Color(0xFFE9C876)) }
            Row(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)).background(Color.White).clickable { nav.open("app:smart") }, verticalAlignment = Alignment.CenterVertically) {
                T(L("ابحث عن شقق، سيارات، وظائف…"), Modifier.weight(1f), 15, FontWeight.Medium, Color(0xFF33403A), 1, TextAlign.Center)
                Box(Modifier.size(46.dp).clip(CircleShape).clickable { nav.open("app:smart?voice=1") }, Alignment.Center) { Icon(Icons.Filled.Mic, L("بحث صوتي"), tint = Color(0xFFC79A3C)) } }
        }
    }
}
private class CatArt(val rank: Int, val pic: Int?, val icon: ImageVector)
private fun art(name: String): CatArt { val n = Smart.norm(name); fun h(vararg k: String) = k.any { n.contains(it) }
    return when { h("مركبات", "arac", "vasita") -> CatArt(1, R.drawable.cat_cars, Icons.Filled.DirectionsCar); h("عقار", "emlak") -> CatArt(2, R.drawable.cat_estate, Icons.Filled.Home); h("اجهزه منزليه", "ev alet", "beyaz") -> CatArt(5, R.drawable.cat_appliances, Icons.Filled.Kitchen)
        h("موبايل", "telefon") -> CatArt(0, R.drawable.cat_phones, Icons.Filled.Smartphone); h("الكتروني", "elektronik") -> CatArt(3, R.drawable.cat_electronics, Icons.Filled.LaptopMac); h("اثاث", "mobilya") -> CatArt(4, R.drawable.cat_furniture, Icons.Filled.Weekend); h("ازياء", "moda", "giyim") -> CatArt(6, R.drawable.cat_fashion, Icons.Filled.Checkroom)
        h("غذاي", "gida") -> CatArt(8, null, Icons.Filled.ShoppingBasket); h("وظايف", "is ilan") -> CatArt(9, null, Icons.Filled.Work); h("خدمات", "hizmet") -> CatArt(7, R.drawable.cat_services, Icons.Filled.Handyman); h("معدات", "ekipman", "makine", "sanayi", "tarim") -> CatArt(10, null, Icons.Filled.Agriculture); else -> CatArt(20, null, Icons.Filled.Category) } }
/** صفوف الأقسام كما في التصميم: ثلاث بطاقات في الصف، ومن الأزياء فما بعدها بعرض كامل */
fun catRows(l: List<Tile>): List<List<Tile>> { val (a, b) = l.sortedBy { art(it.name).rank }.partition { art(it.name).rank < 6 }; return a.chunked(3) + b.map { listOf(it) } }
@Composable fun CatRow(r: List<Tile>, m: Modifier, nav: Nav) = Row(m.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { r.forEach { c -> BigCat(c, Modifier.weight(1f), r.size == 1 && art(c.name).rank >= 6) { nav.open(c.url) } }; if (art(r[0].name).rank < 6) repeat(3 - r.size) { Spacer(Modifier.weight(1f)) } }
@Composable private fun BigCat(c: Tile, m: Modifier, wide: Boolean, onClick: () -> Unit) {
    val a = art(c.name); val sh = RoundedCornerShape(20.dp); val ink = Color(0xFF12181A); val deep = if (pal === Gold) Color(0xFF8A6A1E) else pal.accent
    @Composable fun Pict(x: Modifier) { if (a.pic != null) Image(painterResource(a.pic), null, x, contentScale = ContentScale.Fit) else if (c.img != null) coil.compose.AsyncImage(Net.abs(c.img), null, x, contentScale = ContentScale.Fit) else Box(x, Alignment.Center) { if (c.emoji.isNotBlank()) T(c.emoji, size = 38) else Icon(a.icon, null, Modifier.size(46.dp), tint = Color(0xFFC79A3C)) } }
    BoxWithConstraints(m.shadow(3.dp, sh).clip(sh).background(Brush.verticalGradient(listOf(Color(0xFFFDFCFA), Color(0xFFFCF9F1)))).border(1.5.dp, Color.White, sh).clickable(onClick = onClick)) { val w = maxWidth
        if (wide) Row(Modifier.fillMaxWidth().height((w * .174f).coerceIn(78.dp, 112.dp)).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) { if (!Lang.tr) Icon(Back, null, Modifier.size(30.dp), tint = deep)
            FitT(c.name, Modifier.weight(1f).padding(horizontal = 4.dp), if (w > 480.dp) 21 else 17, FontWeight.ExtraBold, ink, 2, TextAlign.Center); Pict(Modifier.weight(1.25f).fillMaxHeight().padding(vertical = 5.dp)); if (Lang.tr) Icon(Fwd, null, Modifier.size(30.dp), tint = deep) }
        else { val big = w > 150.dp; val n = c.name.length
            Column(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 5.dp)) { Pict(Modifier.fillMaxWidth().height(w * .4f).padding(horizontal = 5.dp))
                Row(Modifier.fillMaxWidth().padding(start = 5.dp, end = 5.dp, top = if (big) 8.dp else 4.dp).height(if (big) 44.dp else 38.dp), verticalAlignment = Alignment.CenterVertically) {
                    FitT(c.name, Modifier.weight(1f).padding(end = 2.dp), if (big) (if (n > 15) 14 else if (n > 12) 16 else 18) else 13, FontWeight.ExtraBold, ink, if (c.name.trim().contains(' ')) 2 else 1, TextAlign.Center)
                    Box(Modifier.size(if (big) 36.dp else 26.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White), Alignment.Center) { Icon(a.icon, null, Modifier.size(if (big) 23.dp else 17.dp), tint = deep) } } } }
    }
}
private fun catId(u: String) = Parse.param(u, "id") ?: Parse.param(u, "cat").orEmpty()
@Composable private fun CatChips(cats: List<Tile>, sel: String?, on: (String?) -> Unit) = Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
    @Composable fun One(t: String, i: ImageVector, me: Boolean, go: () -> Unit) = Row(Modifier.clip(CircleShape).background(if (me) pal.gold.copy(alpha = .2f) else pal.card).border(1.2.dp, if (me) pal.gold else pal.line, CircleShape).clickable(onClick = go).padding(horizontal = 13.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Icon(i, null, Modifier.size(21.dp), tint = pal.accent); Spacer(Modifier.width(7.dp)); T(t, size = 14, w = if (me) FontWeight.Bold else FontWeight.Medium, max = 1) }
    One(L("الكل"), Icons.Filled.LocationOn, sel == null) { on(null) }; cats.sortedBy { art(it.name).rank }.forEach { c -> One(c.name, art(c.name).icon, sel == c.url) { on(c.url) } } }
@Composable private fun HomeScreen(s: Screen, p: Page, nav: Nav) {
    val d = p.doc; val cats = remember(p) { Parse.categories(d) }; val countries = remember(p, Geo.lock) { if (Geo.lock != null) emptyList() else Parse.countries(d) }; val secs = remember(p, Store.country) { Parse.sections(d).map { it.copy(cards = Store.here(it.cards)) }.filter { it.cards.isNotEmpty() } }; val seen = Store.here(Store.recent); val ban = remember(p) { Parse.banners(d) }
    var pick by remember { mutableStateOf<List<AdCard>>(emptyList()) }; val top = remember(p) { Store.topCat() }
    LaunchedEffect(p) { Store.flags(countries); Hub.alive(p); top?.let { (id, _) -> runCatching { pick = Store.here(Parse.cards(Parse.main(Net.get("index.php?p=search&cat=$id").doc))).filter { a -> Store.recent.none { it.id == a.id } }.take(8) } } }
    LaunchedEffect(p, Store.tick) { if (!p.offline) Store.verify(Store.here(Store.recent).take(8), secs.flatMap { it.cards }.map { it.id }.toSet()) }
    var sel by rememberSaveable { mutableStateOf<String?>(null) }; var more by remember { mutableStateOf<List<AdCard>?>(null) }; val at = 3 + catRows(cats).size
    LaunchedEffect(sel, p, Store.tick) { val u = sel ?: return@LaunchedEffect; more = null; more = runCatching { Store.here(Parse.cards(Parse.main(Net.get("index.php?p=search&cat=" + catId(u)).doc))) }.getOrDefault(emptyList()) }
    val list = rememberLazyListState(); val stuck by remember(at) { derivedStateOf { list.firstVisibleItemIndex > at || list.firstVisibleItemIndex == at && list.firstVisibleItemScrollOffset > 0 } }; val hs = rememberCoroutineScope(); val down by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 260 } }
    Box { Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { HomeTop(nav) }
        val side = Modifier.padding(horizontal = 14.dp)
        item { val ps = rememberPagerState { ban.size + 1 }; HorizontalPager(ps, contentPadding = PaddingValues(horizontal = 10.dp), pageSpacing = 8.dp) { i -> val sh = RoundedCornerShape(20.dp); val m = Modifier.fillMaxWidth().aspectRatio(5.18f).shadow(4.dp, sh).clip(sh).border(2.dp, GoldLine, sh)
            if (i == 0) Image(painterResource(if (Lang.tr) R.drawable.st_banner_tr else R.drawable.st_banner), L("مركبات بأفضل الأسعار، تصفح الآن"), m.clickable { cats.firstOrNull { art(it.name).rank == 1 }?.let { nav.open(it.url) } ?: nav.tab(Nav.CATS) }, contentScale = ContentScale.FillBounds)
            else Pic(ban[i - 1].first, m.clickable { if (ban[i - 1].second != "#") nav.open(ban[i - 1].second) }) } }
        item { Column(side) { Head(L("الأقسام الرئيسية"), L("عرض الكل")) { nav.tab(Nav.CATS) } } }
        items(catRows(cats)) { r -> CatRow(r, Modifier.padding(horizontal = 10.dp), nav) }
        item(key = "chips") { CatChips(cats, sel) { sel = it } }
        val shown = if (sel == null) secs else more?.let { l -> if (l.isEmpty()) emptyList() else listOf(Section(cats.firstOrNull { it.url == sel }?.name.orEmpty(), l)) }
        if (shown == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { CircularProgressIndicator(color = pal.accent) } }
        shown?.forEach { x -> item { Column(side) { Head(x.title.ifBlank { L("أحدث الإعلانات") }, L("عرض الكل")) { nav.open(if (sel == null) "index.php?p=search" else "index.php?p=search&cat=" + catId(sel!!)) }; Spacer(Modifier.height(6.dp)); CardGrid(x.cards, nav) } } }
        if (shown?.isEmpty() == true) item { EmptyBox(L("لا توجد إعلانات هنا بعد. كن أول من ينشر!"), Icons.Outlined.Campaign, L("أضف إعلانك")) { if (sel == null) nav.tab(Nav.POST) else nav.open(Nav.POST + "&cat=" + catId(sel!!)) } }
        if (seen.isNotEmpty()) item { Column(side) { Head(L("شاهدتها مؤخراً"), L("الكل")) { nav.open("app:recent") }; CardStrip(seen.take(8), nav) } }
        if (pick.isNotEmpty()) item { Column(side) { Head(L("مختارات لك") + (top?.second?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), L("المزيد")) { nav.open("index.php?p=search&cat=${top?.first}") }; CardStrip(pick, nav) } }
        if (countries.isNotEmpty()) { item { Column(side) { Head(L("تصفّح حسب الدولة")) } }; items(countries.chunked(2)) { r -> Row(side, horizontalArrangement = Arrangement.spacedBy(9.dp)) { r.forEach { c -> CountryTile(c, Modifier.weight(1f), nav) }; if (r.size == 1) Spacer(Modifier.weight(1f)) } } }
    } }
    // عند التمرير يبقى شريط الأقسام ظاهراً تحت الرأس
    if (stuck) Column(Modifier.fillMaxWidth().brandBg().statusBarsPadding().padding(top = 8.dp)) { Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(pal.bg)) { CatChips(cats, sel) { sel = it; hs.launch { list.scrollToItem(at) } }; HorizontalDivider(color = pal.line) } }
    else if (down) Box(Modifier.fillMaxWidth().brandBg().statusBarsPadding()) }
}
@Composable private fun CountryTile(c: Tile, m: Modifier, nav: Nav) = Panel(m, { nav.open(c.url) }, 10.dp) { Row(verticalAlignment = Alignment.CenterVertically) {
    if (c.img != null) coil.compose.AsyncImage(Net.abs(c.img), null, Modifier.size(42.dp, 28.dp).clip(RoundedCornerShape(5.dp)), contentScale = ContentScale.Crop) else T(c.emoji.ifBlank { "🌍" }, size = 24)
    Spacer(Modifier.width(9.dp)); Column { T(c.name, size = 15, w = FontWeight.Bold, c = pal.accent, max = 1); T(c.sub, size = 11, c = pal.muted, max = 1) } } }

@Composable private fun CatsScreen(s: Screen, p: Page, nav: Nav) {
    val root = Parse.param(p.url, "id") == null; val l = remember(p) { if (root) Parse.categories(p.doc) else Parse.subs(p.doc, Parse.param(p.url, "id")!!) }; val all = remember(p) { Parse.main(p.doc).select("a[href]").firstOrNull { Parse.page(it.attr("href")) == "search" && Parse.param(it.attr("href"), "cat") != null && it.closest(".crumbs") == null }?.attr("href") }
    val title = remember(p) { Parse.main(p.doc).selectFirst("h1")?.text() ?: L("الأقسام") }
    val total = remember(p) { Parse.main(p.doc).select("a[href]").firstOrNull { it.attr("href") == all }?.let { a -> Regex("\\d+").findAll(a.select(".pill, .r").text().ifBlank { a.text() }).lastOrNull()?.value } ?: "" }
    Column { TitleBar(title, nav) { BarIcon(Icons.Filled.AutoAwesome, L("بحث ذكي")) { nav.open("app:smart") } }
        Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (all != null) item { AllRow(L("كل إعلانات %s").format(title), total) { nav.open(all) } }
            if (root) items(catRows(l)) { r -> CatRow(r, Modifier, nav) }
            else items(l) { c -> RowItem(Block.Row(c.url, listOf(c.name), Regex("\\d+").find(c.sub)?.value?.takeIf { it != "0" } ?: "", c.img, c.emoji), nav) }
            if (l.isEmpty()) item { EmptyBox(L("لا أقسام فرعية هنا"), btn = L("عرض الإعلانات")) { nav.open(all ?: "index.php?p=search") } }
        } } }
}

// ======================== البحث ========================
@Composable private fun SearchScreen(s: Screen, p: Page, nav: Nav) {
    val any = Parse.param(p.url, "country") != null; val first = remember(p) { Parse.cards(Parse.main(p.doc)).let { if (any) it else Store.here(it) } }; val title = remember(p) { Parse.main(p.doc).selectFirst("h1")?.text() ?: L("نتائج البحث") }
    val form = remember(p) { Parse.main(p.doc).select("form").map { Parse.form(it) }.firstOrNull { it.fields.size > 2 } }; val scope = rememberCoroutineScope(); var filt by remember { mutableStateOf(false) }
    val url = p.url.removePrefix(Net.BASE); val alarm = Store.alarms.firstOrNull { it.url == url }; val q = Parse.param(p.url, "q").orEmpty(); var paging by remember { mutableStateOf(false) }
    val list = rememberLazyListState(); val end by remember { derivedStateOf { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= list.layoutInfo.totalItemsCount - 3 } }
    LaunchedEffect(end, s.next) { val n = s.next; if (end && n != null && !paging) { paging = true; runCatching { val x = Net.get(n); s.more += Parse.cards(Parse.main(x.doc)).let { if (any) it else Store.here(it) }.filter { a -> (first + s.more).none { it.id == a.id } }; s.next = Parse.nextPage(x.doc) }.onFailure { s.next = null }; paging = false } }
    val cards = first + s.more
    Column { TitleBar(if (q.isNotBlank()) "«$q»" else title, nav) {
            BarIcon(if (alarm != null) Icons.Filled.NotificationsActive else Icons.Outlined.NotificationAdd, L("نبّهني عند إعلان جديد"), if (alarm != null) Color(0xFFE2BD63) else pal.onBrand) { if (alarm != null) { Store.delAlarm(alarm); nav.say(L("أُوقف التنبيه")) } else { Store.setAlarm(Alarm(listOf(title, q, Parse.param(p.url, "city").orEmpty()).filter { it.isNotBlank() }.distinct().joinToString(" · "), url, first.maxOfOrNull { it.id } ?: 0, Store.countryName())); nav.say(L("سننبهك عند نشر إعلان مطابق 🔔")) } }
            BarIcon(Icons.Filled.AutoAwesome, L("بحث ذكي")) { nav.open("app:smart") }; if (form != null) BarIcon(Icons.Filled.Tune, L("تصفية")) { filt = true } }
        Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (cards.isNotEmpty()) item { T(L("%s إعلان").format("${cards.size}" + if (s.next != null) "+" else ""), size = 14, c = pal.muted) }
            items(cards.chunked(2)) { CardGrid(it, nav) }
            if (cards.isEmpty() && nav.cat != null && q.isBlank()) item { EmptyBox(L("لا توجد إعلانات هنا بعد"), Icons.Outlined.SearchOff, L("＋ انشر أول إعلان في «%s»").format(title)) { nav.post() } }
            else if (cards.isEmpty()) item { EmptyBox(L("لا توجد إعلانات مطابقة الآن. فعّل الجرس في الأعلى وسننبهك عند نشر إعلان مناسب."), Icons.Outlined.SearchOff, L("كل الإعلانات")) { nav.open("index.php?p=search") } }
            if (paging) item { Box(Modifier.fillMaxWidth().padding(12.dp), Alignment.Center) { CircularProgressIndicator(Modifier.size(26.dp), color = pal.accent) } }
        } } }
    if (filt && form != null) { val st = remember(form) { FormState(form.copy(fields = form.fields.filter { Geo.lock == null || it.name !in setOf("country", "cc") }, submits = listOf(Submit("", "", L("عرض النتائج"), false)))) }; val sh = rememberModalBottomSheetState(true)
        ModalBottomSheet({ filt = false }, sheetState = sh, containerColor = pal.bg) { Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { T(L("تصفية النتائج"), size = 19, w = FontWeight.ExtraBold, c = pal.accent)
            FormView(st, s.busy) { nav.send(s, st.spec, st.pairs(it)) { scope.launch { sh.hide(); filt = false } } }; Spacer(Modifier.height(24.dp)) } } }
}

// ======================== المساعد الذكي ========================
@Composable private fun SmartScreen(s: Screen, nav: Nav) {
    var t by rememberSaveable { mutableStateOf(Parse.param(s.url.replace("app:smart", "x"), "t").orEmpty()) }; var ix by remember { mutableStateOf<SmartIndex?>(null) }; var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ix = Hub.index(); failed = ix == null }
    val u = remember(t, ix) { ix?.takeIf { t.isNotBlank() }?.let { Smart.understand(t, it) } }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == Activity.RESULT_OK) r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { t = it } }
    fun speak() { runCatching { voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.tr) "tr-TR" else "ar-SY").putExtra(RecognizerIntent.EXTRA_PROMPT, L("ماذا تريد؟"))) }.onFailure { nav.say(L("البحث الصوتي غير متاح على هذا الجهاز"), true) } }
    var asked by rememberSaveable { mutableStateOf(false) }; LaunchedEffect(Unit) { if (s.url.contains("voice=1") && !asked) { asked = true; speak() } }
    fun go() { if (t.isBlank()) return; Store.addHistory(t.trim()); nav.open(if (u != null && ix != null) Hub.link(u, ix!!) else "index.php?p=search&q=" + Uri.encode(t.trim())) }
    Column { TitleBar(L("البحث الذكي"), nav)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { OutlinedTextField(t, { t = it }, Modifier.fillMaxWidth(), placeholder = { T(L("اكتب أو قل ما تبحث عنه بكلامك العادي"), size = 15, c = pal.muted) }, shape = RoundedCornerShape(18.dp), textStyle = TextStyle(fontFamily = Tajawal, fontSize = 17.sp, color = pal.ink), minLines = 2, maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { go() }), leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, tint = pal.gold) },
                trailingIcon = { IconButton({ speak() }) { Icon(Icons.Filled.Mic, L("تحدث"), tint = pal.accent) } },
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = pal.card, unfocusedContainerColor = pal.card, focusedBorderColor = pal.accent, unfocusedBorderColor = pal.line, cursorColor = pal.accent)) }
            if (u != null) item { Panel(Modifier.fillMaxWidth()) { T(L("فهمت طلبك هكذا"), size = 14, c = pal.muted); Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    u.cat?.let { Pill("📂 " + it.path.takeLast(2).joinToString(if (Lang.tr) " › " else " ‹ ")) }; u.city?.let { Pill("📍 " + (ix?.labels?.get(it) ?: it)) }; u.country?.takeIf { Geo.lock == null }?.let { Pill("🌍 " + it.second) }; u.min?.let { Pill(L("من %,d").format(it)) }; u.max?.let { Pill(L("حتى %,d").format(it)) }; u.sort?.let { Pill("↕ " + it.second) }; if (u.q.isNotBlank()) Pill("🔎 " + u.q, pal.gold); if (u.empty && u.q.isBlank()) Pill(L("كل الإعلانات")) } } }
            item { MainBtn(L("ابحث"), Modifier.fillMaxWidth(), Icons.Filled.Search) { go() } }
            if (failed) item { Note(L("تعذّر تحميل الأقسام والمدن، سيعمل البحث بالكلمات فقط."), "warn") }
            if (Store.history.isNotEmpty()) { item { Head(L("بحثت سابقاً"), L("مسح")) { Store.clearHistory() } }; item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Store.history.forEach { h -> Chip(h, icon = Icons.Filled.History) { t = h } } } } }
            item { Head(L("جرّب مثلاً")) }
            items(listOf(L("شقة للإيجار في إسطنبول أقل من 20 ألف"), L("سيارة هيونداي من 500 ألف إلى مليون"), L("آيفون 15 برو ماكس بغازي عنتاب"), L("وظيفة في دبي"), L("أرخص غسالة في مرسين"))) { e -> Panel(Modifier.fillMaxWidth(), { t = e }, 12.dp) { T(e, size = 15) } }
        } }
}

// ======================== الإعلان ========================
@Composable private fun AdScreen(s: Screen, p: Page, nav: Nav) {
    val a = remember(p) { Parse.ad(p.doc)?.let { it.copy(similar = Store.here(it.similar)) } } ?: return PageScreen(s, p, "ad", nav)
    var full by remember { mutableStateOf<Int?>(null) }; var rep by remember { mutableStateOf(false) }; val url = "index.php?p=ad&id=" + (Parse.param(p.url, "id") ?: a.id)
    LaunchedEffect(a.id) { Store.seen(AdCard(Parse.param(p.url, "id")?.toIntOrNull() ?: a.id, a.title, Parse.priceOf(Parse.main(p.doc).selectFirst(".ad-head .pr")).first.ifBlank { a.price }, "", a.meta.firstOrNull().orEmpty(), "", a.images.firstOrNull()), a.trail) }
    val hint = remember(p) { Smart.priceHint(a.price, a.similar.map { it.price }) }; val scam = remember(p) { Smart.scam(a.desc) }
    Column { TitleBar(a.title, nav) { BarIcon(Icons.Filled.Share, L("مشاركة")) { nav.share(a.title + " — " + a.price, url) }
            if (Store.logged && a.favForm != null) BarIcon(if (a.isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, L("المفضلة"), if (a.isFav) Color(0xFFFF6B6B) else pal.onBrand) { val f = a.favForm; nav.scope.launch { runCatching { val r = Net.post(f.action, f.hidden); nav.say(Parse.flash(r.doc)?.first ?: L("تم")) }.onFailure { nav.say(L("تعذّر الاتصال"), true) }; nav.load(s, true) } } }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { if (a.images.isEmpty()) Pic(null, Modifier.fillMaxWidth().aspectRatio(1.9f)) else { val ps = rememberPagerState { a.images.size }; Box { HorizontalPager(ps) { i -> Pic(a.images[i], Modifier.fillMaxWidth().aspectRatio(1.2f).clickable { full = i }) }; T("${ps.currentPage + 1} / ${a.images.size}", Modifier.align(Alignment.BottomCenter).padding(10.dp).clip(CircleShape).background(Color(0x99000000)).padding(horizontal = 12.dp, vertical = 2.dp), 13, c = Color.White) } } }
            val m = Modifier.padding(horizontal = 14.dp).fillMaxWidth()
            if (a.alert.isNotBlank()) item { Box(m) { Note(a.alert) } }
            item { Panel(m) { T(a.trail.drop(1).joinToString(if (Lang.tr) " › " else " ‹ ") { it.label }, size = 13, c = pal.muted); T(a.title, size = 21, w = FontWeight.ExtraBold); T(a.price, size = 24, w = FontWeight.ExtraBold, c = pal.accent)
                hint?.let { (t, k) -> Pill((if (k < 0) "👍 " else if (k > 0) "⚠️ " else "✓ ") + t, if (k < 0) Color(0xFF1E8E4E) else if (k > 0) Color(0xFFB7791F) else pal.gold) }
                Spacer(Modifier.height(6.dp)); T(a.meta.mapIndexed { i, x -> if (x.matches(Regex("\\d+"))) L("%s مشاهدة").format(x) else if (x.startsWith("#")) L("رقم ") + x.drop(1) else x }.joinToString("  ·  "), size = 13, c = pal.muted) } }
            if (scam) item { Box(m) { Note(L("في نص هذا الإعلان عبارة عن تحويل أو دفع مسبق. لا تدفع شيئاً قبل أن ترى السلعة بنفسك."), "err") } }
            if (a.specs.isNotEmpty() || a.feats.isNotEmpty()) item { Panel(m) { Head(L("المواصفات")); SpecRows(a.specs); a.feats.forEach { (h, l) -> Spacer(Modifier.height(8.dp)); T(h, size = 14, w = FontWeight.Bold); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { l.forEach { Pill("✓ $it", pal.gold) } } } } }
            if (a.desc.isNotBlank()) item { Panel(m) { Head(L("الوصف")); SelectionContainer { T(a.desc, size = 16) } } }
            if (a.place.isNotBlank() || a.lat != null) item { Panel(m) { Head(L("الموقع")); T(a.place.ifBlank { a.meta.firstOrNull().orEmpty() }); if (a.lat != null) { Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MainBtn(L("الخريطة"), Modifier.weight(1f), Icons.Filled.Map, true) { nav.external("geo:${a.lat},${a.lng}?q=${a.lat},${a.lng}") }; MainBtn(L("إعلانات قريبة"), Modifier.weight(1f), Icons.Filled.NearMe, true) { nav.open("index.php?p=near&lat=${a.lat}&lng=${a.lng}") } } } } }
            if (a.sellerUrl != null) item { Panel(m, { nav.open(a.sellerUrl) }) { Row(verticalAlignment = Alignment.CenterVertically) { Avatar(a.seller); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { T(a.seller.ifBlank { L("المعلن") }, size = 17, w = FontWeight.Bold); T(a.sellerInfo, size = 13, c = pal.muted) }; T(L("كل إعلاناته"), size = 14, c = pal.accent, w = FontWeight.Bold) } } }
            item { Box(m) { Note(L("لا تحوّل أي مبلغ قبل معاينة السلعة، وقابل البائع في مكان عام."), "warn") } }
            if (a.report != null) item { TextButton({ rep = true }, m) { T(L("🚩 إبلاغ عن هذا الإعلان"), size = 14, c = pal.muted) } }
            if (a.similar.isNotEmpty()) item { Column(m) { Head(L("إعلانات مشابهة")); CardStrip(a.similar, nav) } }
        }
        if (a.tel != null || a.wa != null || a.chat != null) Row(Modifier.fillMaxWidth().background(pal.card).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            a.chat?.let { c -> MainBtn(L("راسله"), Modifier.weight(1f), Icons.Filled.Chat, a.tel != null) { nav.open(c) } }; a.wa?.let { w -> MainBtn(L("واتساب"), Modifier.weight(1f), Icons.Filled.Whatsapp, true) { nav.open(w) } }; a.tel?.let { t -> MainBtn(L("اتصال"), Modifier.weight(1f), Icons.Filled.Call) { nav.open(t) } } }
    }
    full?.let { Gallery(a.images, it) { full = null } }
    if (rep && a.report != null) { val st = remember { FormState(a.report) }; Dialog({ rep = false }) { Column(Modifier.clip(RoundedCornerShape(22.dp)).background(pal.bg).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { T(L("إبلاغ عن الإعلان"), size = 18, w = FontWeight.ExtraBold); FormView(st, s.busy) { nav.send(s, st.spec, st.pairs(it)) { rep = false } } } } }
}
@Composable fun SpecRows(l: List<Pair<String, String>>) = Column { l.forEach { (k, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { T(k, Modifier.weight(1f), 14, c = pal.muted); T(v, Modifier.weight(1.3f), 15, FontWeight.Bold, align = TextAlign.End) }; HorizontalDivider(color = pal.line) } }
@Composable fun Avatar(n: String, img: String? = null, size: Int = 48) = if (img != null) Pic(img, Modifier.size(size.dp).clip(CircleShape)) else Box(Modifier.size(size.dp).clip(CircleShape).background(pal.soft), Alignment.Center) { T(n.trim().take(1).ifBlank { "؟" }, size = size / 2 - 3, w = FontWeight.ExtraBold, c = pal.accent) }
@Composable private fun Gallery(l: List<String>, at: Int, close: () -> Unit) = Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) { val ps = rememberPagerState(at) { l.size }
    Box(Modifier.fillMaxSize().background(Color.Black)) { HorizontalPager(ps, Modifier.fillMaxSize()) { i -> var z by remember { mutableFloatStateOf(1f) }
            coil.compose.AsyncImage(Net.abs(l[i]), null, Modifier.fillMaxSize().graphicsLayer { scaleX = z; scaleY = z }.combinedClickable(onDoubleClick = { z = if (z > 1f) 1f else 2.5f }, onClick = {}), contentScale = ContentScale.Fit) }
        IconButton(close, Modifier.padding(10.dp).background(Color(0x66000000), CircleShape)) { Icon(Icons.Filled.Close, L("إغلاق"), tint = Color.White) } } }

// ======================== المحادثات ========================
@Composable private fun MessagesScreen(s: Screen, p: Page, nav: Nav) {
    val l = remember(p) { Parse.convos(p.doc) }
    LaunchedEffect(s.id) { while (true) { delay(45000); nav.load(s, true) } }
    Column { TitleBar(L("المحادثات"), nav); Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        items(l) { c -> Panel(Modifier.fillMaxWidth(), { nav.open(c.url) }, 11.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Avatar(c.name, c.img, 54); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { T(c.name, size = 16, w = FontWeight.Bold, max = 1); T(c.ad, size = 12, c = pal.accent, max = 1); T(c.last, size = 14, c = pal.muted, max = 1, w = if (c.unread > 0) FontWeight.Bold else FontWeight.Normal) }
            Column(horizontalAlignment = Alignment.End) { T(c.time, size = 11, c = pal.muted); if (c.unread > 0) T("${c.unread}", Modifier.clip(CircleShape).background(pal.accent).padding(horizontal = 8.dp), 12, FontWeight.Bold, if (pal === Gold) Color.Black else Color.White) } } } }
        if (l.isEmpty()) item { EmptyBox(L("لا محادثات بعد. افتح أي إعلان واضغط «راسله»."), Icons.Outlined.ChatBubbleOutline, L("تصفح الإعلانات")) { nav.open("index.php?p=search") } } } } }
}
@Composable private fun ChatScreen(s: Screen, p: Page, nav: Nav) {
    val b = remember(p) { Parse.bubbles(p.doc) }; val m = remember(p) { Parse.main(p.doc) }; val title = remember(p) { m.selectFirst("h1")?.text() ?: p.doc.title().substringBefore("—").trim() }
    val adRow = remember(p) { m.select("a[href]").firstOrNull { Parse.page(it.attr("href")) == "ad" } }; val form = remember(p) { m.select("form").firstOrNull { it.selectFirst("[name=body]") != null }?.let { Parse.form(it) } }
    var t by rememberSaveable { mutableStateOf("") }; val list = rememberLazyListState(); val warn = remember(b, t) { Smart.scam(t) || b.takeLast(12).any { !it.mine && Smart.scam(it.text) } }
    LaunchedEffect(b.size) { if (b.isNotEmpty()) list.scrollToItem(b.size) }
    LaunchedEffect(s.id) { while (true) { delay(10000); if (!s.busy) nav.load(s, true) } }
    fun send(x: String) { if (form == null || x.isBlank()) return; nav.send(s, form, form.hidden + ("body" to x.trim())) { t = "" } }
    Column(Modifier.imePadding()) { TitleBar(title, nav)
        adRow?.let { a -> val h = a.attr("href"); Row(Modifier.fillMaxWidth().background(pal.card).clickable { nav.open(h) }.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Sell, null, tint = pal.accent); Spacer(Modifier.width(9.dp)); Column { T(a.selectFirst("b")?.text().orEmpty(), size = 14, w = FontWeight.Bold, max = 1); T(a.selectFirst(".small")?.text().orEmpty(), size = 13, c = pal.accent, max = 1) } } }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(b) { x -> Box(Modifier.fillMaxWidth(), if (x.mine) Alignment.CenterStart else Alignment.CenterEnd) { Column(Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(18.dp, 18.dp, if (x.mine) 18.dp else 4.dp, if (x.mine) 4.dp else 18.dp)).background(if (x.mine) pal.brand else pal.card).padding(horizontal = 13.dp, vertical = 8.dp)) { SelectionContainer { T(x.text, size = 16, c = if (x.mine) pal.onBrand else pal.ink) }; T(x.time, size = 11, c = if (x.mine) pal.onBrand.copy(alpha = .7f) else pal.muted) } } }
            item { if (b.isEmpty()) EmptyBox(L("ابدأ المحادثة. كن مهذباً ولا تشارك معلومات بنكية."), Icons.Outlined.ChatBubbleOutline) else Spacer(Modifier.height(1.dp)) }
        }
        if (warn) Box(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) { Note(L("تنبيه: لا ترسل مالاً أو رمز تحقق أو بيانات بنكية قبل معاينة السلعة."), "err") }
        if (form == null) Box(Modifier.padding(12.dp)) { Note(L("لا يمكن الإرسال في هذه المحادثة.")) } else {
            if (b.size < 2 && t.isEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(L("مرحباً، هل ما زال متوفراً؟"), L("ما آخر سعر؟"), L("متى يمكنني المعاينة؟")).forEach { Chip(it) { t = it } } }
            Row(Modifier.fillMaxWidth().background(pal.card).padding(8.dp), verticalAlignment = Alignment.Bottom) { Box(Modifier.weight(1f)) { OutlinedTextField(t, { t = it.take(2000) }, Modifier.fillMaxWidth(), placeholder = { T(L("اكتب رسالتك…"), c = pal.muted) }, shape = RoundedCornerShape(24.dp), maxLines = 4, textStyle = TextStyle(fontFamily = Tajawal, fontSize = 16.sp, color = pal.ink), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = pal.accent, unfocusedBorderColor = pal.line, cursorColor = pal.accent)) }
                Spacer(Modifier.width(8.dp)); IconButton({ send(t) }, Modifier.size(54.dp).clip(CircleShape).background(pal.brand), enabled = !s.busy) { if (s.busy) CircularProgressIndicator(Modifier.size(22.dp), color = pal.onBrand, strokeWidth = 2.dp) else Icon(Icons.AutoMirrored.Filled.Send, L("إرسال"), tint = pal.onBrand) } } }
    }
}

// ======================== المنشورات ========================
@Composable private fun FeedScreen(s: Screen, p: Page, nav: Nav) {
    val bl = remember(p) { Parse.blocks(Parse.main(p.doc)).filter { it !is Block.Head } }
    Column { TitleBar(L("المنشورات"), nav); Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { items(bl) { BlockView(it, s, p, nav) } } } }
}
@Composable private fun PostCard(x: PostItem, p: Page, nav: Nav) {
    val scope = rememberCoroutineScope(); var liked by remember(x) { mutableStateOf(x.liked) }; var n by remember(x) { mutableIntStateOf(x.likes) }; var open by remember { mutableStateOf(false) }; var all by remember { mutableStateOf(false) }
    Panel(Modifier.fillMaxWidth(), pad = 0.dp) { x.img?.let { Pic(it, Modifier.fillMaxWidth().heightIn(max = 420.dp), ContentScale.FillWidth) }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { T(x.date, size = 12, c = pal.muted); T(x.body, Modifier.clickable { all = true }, 16, max = if (all) Int.MAX_VALUE else 6); x.link?.let { MainBtn(x.linkLabel.ifBlank { L("التفاصيل") }) { nav.open(it) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("$n", liked, if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder) { scope.launch { runCatching { val j = JSONObject(Net.postRaw("index.php?p=feed&do=like", listOf("_csrf" to Parse.csrf(p.doc), "id" to "${x.id}"))); if (j.optBoolean("ok")) { liked = j.optBoolean("liked"); n = j.optInt("n") } else nav.say(j.optString("msg").ifBlank { L("تعذّر الإعجاب") }, true) }.onFailure { nav.say(L("تعذّر الاتصال"), true) } } }
                Chip(L("%s تعليق").format(x.comments), icon = Icons.Outlined.ChatBubbleOutline) { open = true }; Chip(L("مشاركة"), icon = Icons.Outlined.Share) { nav.share(x.body.take(120), "index.php?p=feed&id=${x.id}") } } } }
    if (open) CommentSheet(x.id, p, nav) { open = false }
}
@Composable private fun CommentSheet(id: Int, p: Page, nav: Nav, close: () -> Unit) = ModalBottomSheet(close, containerColor = pal.bg) {
    var l by remember { mutableStateOf<List<Comment>?>(null) }; var t by remember { mutableStateOf("") }; var k by remember { mutableIntStateOf(0) }; val scope = rememberCoroutineScope()
    LaunchedEffect(k) { l = runCatching { Parse.comments(Jsoup.parse(Net.raw("index.php?p=feed&do=comments&id=$id"))) }.getOrDefault(emptyList()) }
    Column(Modifier.fillMaxHeight(.8f).padding(14.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) { T(L("التعليقات"), size = 18, w = FontWeight.ExtraBold)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { items(l.orEmpty()) { c -> Panel(Modifier.fillMaxWidth().padding(start = if (c.reply) 28.dp else 0.dp), pad = 11.dp) { Row { T((if (c.site) "✔ " else "") + c.name, Modifier.weight(1f), 14, FontWeight.Bold, if (c.site) pal.accent else pal.ink); T(c.time, size = 11, c = pal.muted) }; T(c.text) } }; if (l?.isEmpty() == true) item { EmptyBox(L("كن أول من يعلّق")) }; if (l == null) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = pal.accent) } }
        if (Store.logged) { Field2(t, { t = it.take(600) }, "", hint = L("اكتب تعليقاً…")); MainBtn(L("إرسال"), Modifier.fillMaxWidth()) { if (t.isNotBlank()) scope.launch { runCatching { val j = JSONObject(Net.postRaw("index.php?p=feed&do=comment", listOf("_csrf" to Parse.csrf(p.doc), "id" to "$id", "body" to t))); if (j.optBoolean("ok")) { t = ""; k++ } else nav.say(j.optString("msg"), true) }.onFailure { nav.say(L("تعذّر الاتصال"), true) } } } }
        else MainBtn(L("سجّل الدخول لتعلّق"), Modifier.fillMaxWidth()) { close(); nav.tab(Nav.ACCOUNT) } }
}

// ======================== كل الصفحات الأخرى بعناصر أصلية ========================
@Composable fun PageScreen(s: Screen, p: Page, kind: String, nav: Nav) {
    val raw = remember(p, Store.admin) { Parse.blocks(Parse.main(if (!Store.admin && kind in setOf("profile", "account", "security", "sessions")) Parse.noIp(p.doc) else p.doc)) }; val h1 = remember(p) { Parse.main(p.doc).selectFirst("h1")?.text()?.trim() }
    val title = mapOf("login" to L("تسجيل الدخول"), "register" to L("حساب جديد"), "account" to L("حسابي"))[kind] ?: h1 ?: p.doc.title().substringBefore("—").trim()
    fun List<Block>.clean(): List<Block> = filter { !(it is Block.Head && it.text == (h1 ?: title)) }.map { if (it is Block.Box) Block.Box(it.blocks.clean()) else it }
    val bl = remember(p) { raw.clean() }
    val home = s.url == Nav.ACCOUNT && kind == "account"
    val hasGoogle = remember(p) { kind in setOf("login", "register") && Parse.main(p.doc).selectFirst("a[href*='p=google']") != null }
    var hasFb by remember { mutableStateOf(Store.sp.getBoolean("fb", false)) }
    if (kind == "login" || kind == "register") LaunchedEffect(Unit) { runCatching { hasFb = Net.raw("oauth-facebook.php?ping=1").trim() == "baladna-fb-1"; Store.sp.edit().putBoolean("fb", hasFb).apply() } }
    Column(Modifier.imePadding()) { TitleBar(title.ifBlank { L("بلدنا") }, nav); Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        if (kind == "login") item { Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Image(painterResource(R.drawable.st_icon), null, Modifier.size(104.dp)); T(L("أهلاً بك في بلدنا"), size = 20, w = FontWeight.ExtraBold); T(L("سجّل الدخول لتنشر وتراسل وتحفظ مفضلتك"), size = 14, c = pal.muted) } }
        if (hasGoogle) item { GoogleBtn(kind, nav) }
        if (hasFb && kind in setOf("login", "register")) item { FacebookBtn(kind, nav) }
        if (kind == "near") item { NearMe(p, nav) }
        if (kind == "post") item { SmartFill(s, nav) }
        items(bl) { BlockView(it, s, p, nav) }
        if (kind == "login") item { RowItem(Block.Row("app:settings", listOf(L("المظهر واللغة وإعدادات التطبيق")), "", null, "⚙️"), nav) }
        if (home) { item { Head(L("التطبيق")) }; item { RowItem(Block.Row("app:alarms", listOf(L("تنبيهات البحث")), if (Store.alarms.isEmpty()) "" else "${Store.alarms.size}", null, "🔔"), nav) }; item { RowItem(Block.Row("app:recent", listOf(L("شاهدتها مؤخراً")), "", null, "🕘"), nav) }; item { RowItem(Block.Row("app:settings", listOf(L("إعدادات التطبيق")), "", null, "⚙️"), nav) } }
    } } }
}
@Composable private fun FacebookBtn(kind: String, nav: Nav) = Row(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1877F2)).clickable(enabled = !nav.fbBusy) { nav.facebook() }.padding(horizontal = 14.dp), Arrangement.Center, Alignment.CenterVertically) {
    if (nav.fbBusy) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp) else { Icon(Icons.Filled.Facebook, null, Modifier.size(26.dp), tint = Color.White); Spacer(Modifier.width(9.dp)); T(if (kind == "login") L("تسجيل الدخول باستخدام فيسبوك") else L("التسجيل باستخدام فيسبوك"), size = 16, w = FontWeight.Bold, c = Color.White, max = 1) } }
@Composable private fun GoogleBtn(kind: String, nav: Nav) { val sh = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().height(52.dp).clip(sh).background(Color.White).border(1.dp, Color(0xFFC9CDD2), sh).clickable(enabled = !nav.googleBusy) { nav.google() }.padding(horizontal = 14.dp), Arrangement.Center, Alignment.CenterVertically) {
        if (nav.googleBusy) CircularProgressIndicator(Modifier.size(22.dp), color = pal.accent, strokeWidth = 2.dp) else { Image(painterResource(R.drawable.ic_google), null, Modifier.size(22.dp)); Spacer(Modifier.width(10.dp)); T(if (kind == "login") L("تسجيل الدخول باستخدام Google") else L("التسجيل باستخدام Google"), size = 16, w = FontWeight.Bold, c = Color(0xFF1F2328), max = 1) } } }
/** سطر بنفس مبدأ الموقع: شريط جانبي بارز، أيقونة في مربع، عدد، وسهم داخل دائرة */
@Composable fun RowItem(b: Block.Row, nav: Nav) { val p = pal; val sh = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth().shadow(2.dp, sh).clip(sh).background(if (p === Green || p === Gold) Color(0xFFC9A24A) else Color(0xFFA5A0A0))) {
        Row(Modifier.padding(start = 5.dp).fillMaxWidth().heightIn(min = 62.dp).clip(sh).background(p.card).border(1.dp, p.line, sh).clickable { nav.open(b.url) }.padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (b.img != null || b.emoji.isNotBlank()) { Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(if (b.img != null) Brush.linearGradient(listOf(p.brand, p.brandDark)) else Brush.linearGradient(listOf(p.soft, p.soft))), Alignment.Center) { if (b.img != null) coil.compose.AsyncImage(Net.abs(b.img), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) else T(b.emoji, size = 19) }; Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) { b.lines.forEachIndexed { i, l -> T(l, size = if (i == 0) 16 else 13, w = if (i == 0) FontWeight.Bold else FontWeight.Normal, c = if (i == 0) p.ink else p.muted) } }
            if (b.badge.isNotBlank()) { T(b.badge, Modifier.clip(CircleShape).background(p.soft).padding(horizontal = 11.dp, vertical = 1.dp), 13, FontWeight.Bold, p.accent, 1); Spacer(Modifier.width(9.dp)) }
            Box(Modifier.size(30.dp).clip(CircleShape).background(p.accent), Alignment.Center) { Icon(Fwd, null, Modifier.size(20.dp), tint = if (p === Gold) Color.Black else Color.White) } } } }
@Composable private fun AllRow(t: String, n: String, onClick: () -> Unit) { val sh = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(sh).brandBg().border(1.5.dp, GoldLine, sh).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { T(t, Modifier.weight(1f), 17, FontWeight.ExtraBold, pal.onBrand)
        if (n.isNotBlank() && n != "0") { T(n, Modifier.clip(CircleShape).background(Color(0xFFE2BD63)).padding(horizontal = 11.dp, vertical = 1.dp), 13, FontWeight.Bold, Color.Black, 1); Spacer(Modifier.width(9.dp)) }
        Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xFFE2BD63)), Alignment.Center) { Icon(Fwd, null, Modifier.size(20.dp), tint = Color.Black) } } }

@Composable private fun BlockView(b: Block, s: Screen, p: Page, nav: Nav) { when (b) {
    is Block.Head -> Head(b.text, b.link?.label) { b.link?.let { nav.open(it.url) } }
    is Block.Txt -> SelectionContainer { T(b.text, size = if (b.muted) 14 else 16, c = if (b.muted) pal.muted else pal.ink) }
    is Block.Alert -> Note(b.text, b.kind)
    is Block.Row -> RowItem(b, nav)
    is Block.Btn -> MainBtn(b.label.ifBlank { L("فتح") }, Modifier.fillMaxWidth(), ghost = true) { nav.open(b.url) }
    is Block.Img -> if (b.small) Pic(b.url, Modifier.size(84.dp).clip(RoundedCornerShape(18.dp))) else Pic(b.url, Modifier.fillMaxWidth().heightIn(max = 340.dp).clip(RoundedCornerShape(16.dp)), ContentScale.Fit)
    is Block.Member -> Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.border(2.dp, GoldLine, CircleShape).padding(3.dp)) { Avatar(b.name, b.img, 76) }; Spacer(Modifier.width(14.dp))
            Column { T(b.name, size = 20, w = FontWeight.ExtraBold, max = 2); if (b.role.isNotBlank()) { Spacer(Modifier.height(3.dp)); Pill(b.role, pal.gold) } } }
        Spacer(Modifier.height(8.dp))
        b.rows.forEach { r -> HorizontalDivider(color = pal.line); Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { T(r.label, Modifier.weight(1f), 14, c = pal.muted)
            if (r.icon != null) { coil.compose.AsyncImage(Net.abs(r.icon), null, Modifier.size(26.dp, 18.dp).clip(RoundedCornerShape(3.dp)), contentScale = ContentScale.Crop); Spacer(Modifier.width(7.dp)) }
            T(r.value, Modifier.weight(1.6f, false), 15, FontWeight.Bold, align = TextAlign.End) } } }
    is Block.Chips -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { b.links.forEach { l -> Chip(l.label, l.on) { nav.replace(Net.abs(l.url)) } } }
    is Block.Cards -> CardGrid(if (Parse.page(p.url) in setOf("seller", "store")) Store.here(b.cards) else b.cards, nav)
    is Block.Specs -> Panel(Modifier.fillMaxWidth()) { SpecRows(b.rows) }
    is Block.Post -> PostCard(b.post, p, nav)
    is Block.Empty -> EmptyBox(b.text)
    is Block.User -> Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Avatar(b.name, b.img, 60); Spacer(Modifier.width(13.dp)); Column { T(b.name, size = 19, w = FontWeight.ExtraBold); if (b.sub.isNotBlank()) T(b.sub, size = 14, c = pal.muted) } } }
    is Block.Box -> Panel(Modifier.fillMaxWidth()) { Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { b.blocks.forEach { BlockView(it, s, p, nav) } } }
    is Block.Form -> { val st = remember(b.form) { FormState(b.form, s.keep).also { x -> if (s.photos.isNotEmpty()) x.spec.fields.firstOrNull { it.type == "file" }?.let { f -> x.files[f.key] = s.photos } } }
        val post = b.form.fields.any { it.name == "description" }
        if (post) { SideEffect { Draft.form = st }; if (st.spec.fields.any { it.name.startsWith("attr") }) MainBtn(L("✨ اكتب الوصف من المواصفات"), Modifier.fillMaxWidth().padding(bottom = 10.dp), ghost = true) { Draft.describe(st)?.let { st.text["description"] = it } ?: nav.say(L("املأ العنوان وبعض المواصفات أولاً"), true) } }
        val gps = if (st.spec.fields.any { it.gps }) rememberGps(st, nav) else null
        Column(if (post) Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(pal.card).border(1.dp, pal.line, RoundedCornerShape(20.dp)).padding(14.dp) else Modifier) {
            FormView(st, s.busy, { u -> nav.refill(s, u, st.kept(), st.files.values.flatten()) }, gps) { sub -> nav.send(s, st.spec, st.pairs(sub), st.uris()) } } }
} }

/** مساعد كتابة الإعلان */
object Draft {
    var form: FormState? = null
    fun describe(st: FormState): String? {
        val t = st.text["title"].orEmpty(); val rows = st.spec.fields.filter { it.name.startsWith("attr") }.mapNotNull { f ->
            val v = when (f.type) { "check", "checks" -> f.options.filter { it.value in st.sets[f.key].orEmpty() }.joinToString("، ") { it.label }; "select", "radio" -> f.options.firstOrNull { it.value == st.text[f.key] && it.value.isNotBlank() }?.label; else -> st.text[f.key] }
            if (v.isNullOrBlank()) null else "• " + f.label.trim(' ', '*') + ": " + v }
        if (t.isBlank() || rows.isEmpty()) return null
        val city = st.text["city"].orEmpty()
        return t + "\n\n" + rows.joinToString("\n") + (if (city.isNotBlank()) "\n\n📍 $city" else "") + L("\n\nللاستفسار تواصل معي بالاتصال أو برسالة داخل التطبيق.")
    }
}
@Composable private fun SmartFill(s: Screen, nav: Nav) {
    var open by remember { mutableStateOf(false) }; var t by remember { mutableStateOf("") }; val scope = rememberCoroutineScope()
    Panel(Modifier.fillMaxWidth(), { open = true }) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.AutoAwesome, null, tint = pal.gold); Spacer(Modifier.width(10.dp)); Column { T(L("تعبئة ذكية"), size = 17, w = FontWeight.ExtraBold); T(L("الصق نص إعلانك من واتساب أو فيسبوك، وسنملأ الحقول"), size = 13, c = pal.muted) } } }
    if (open) Dialog({ open = false }) { Column(Modifier.clip(RoundedCornerShape(22.dp)).background(pal.bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { T(L("الصق نص الإعلان"), size = 18, w = FontWeight.ExtraBold); Field2(t, { t = it }, "", hint = L("هيونداي توسان 2019، السعر 920 ألف ليرة، بورصة، 05xx…"), lines = 7)
        MainBtn(L("املأ الحقول"), Modifier.fillMaxWidth(), Icons.Filled.AutoAwesome) { scope.launch { val ix = Hub.index(); if (ix == null || t.length < 10) { nav.say(L("الصق نص الإعلان وتأكد من الاتصال"), true); return@launch }
            val d = Smart.draft(t, ix); open = false; val vals = mapOf("title" to d.title, "price" to d.price, "phone" to d.phone, "city" to d.city.orEmpty(), "description" to d.desc).filterValues { it.isNotBlank() }
            val f = Draft.form; val x = nav.new(Net.abs((if (Parse.param(s.url, "id") != null) Nav.POST + "&id=" + Parse.param(s.url, "id") else Nav.POST) + ((d.cat?.id?.toString() ?: Parse.param(s.page?.url ?: s.url, "cat"))?.let { "&cat=" + it } ?: ""))); x.keep = vals; x.photos = f?.files?.values?.flatten().orEmpty(); nav.stack[nav.stack.size - 1] = x
            nav.say(L("ملأنا ما وجدناه، راجعه قبل النشر") + (d.cat?.let { " · " + it.name } ?: "")) } } } }
}
/** يملأ المحافظة والعنوان من موقع الهاتف، بعد إذن المستخدم فقط */
@SuppressLint("MissingPermission")
@Composable private fun rememberGps(st: FormState, nav: Nav): () -> Unit {
    val c = LocalContext.current; val sc = rememberCoroutineScope()
    fun fill(l: android.location.Location) { sc.launch {
        val la = "%.5f".format(java.util.Locale.US, l.latitude); val lo = "%.5f".format(java.util.Locale.US, l.longitude)
        val j = runCatching { org.json.JSONObject(Net.raw("index.php?p=geo&lat=$la&lng=$lo")) }.getOrNull()
        if (j == null || !j.optBoolean("ok")) { st.place = L("تعذّر معرفة العنوان. اختر المحافظة بنفسك."); return@launch }
        if (!j.optBoolean("in_site", true)) { st.place = L("موقعك خارج هذه الدولة، اختر المحافظة بنفسك."); return@launch }
        st.over["lat"] = la; st.over["lng"] = lo; val city = if (j.isNull("city")) "" else j.optString("city")
        st.spec.fields.firstOrNull { it.name == "city" }?.let { f -> if (f.options.any { it.value == city }) st.text[f.key] = city }
        j.optString("address").takeIf { it.isNotBlank() }?.let { st.text["address"] = it }
        st.place = L("✅ تم تحديد الموقع") + if (city.isNotBlank()) ": $city" else "" } }
    fun locate() { val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager; st.place = L("جارٍ تحديد موقعك…")
        val on = runCatching { lm.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER } }.getOrDefault(emptyList())
        val last = on.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 30 * 60_000) return fill(last)
        if (on.isEmpty()) { st.place = L("شغّل الموقع في هاتفك ثم أعد المحاولة"); return }
        sc.launch { val now = kotlinx.coroutines.withTimeoutOrNull(15_000) { kotlinx.coroutines.suspendCancellableCoroutine<android.location.Location?> { k ->
                val li = object : android.location.LocationListener { override fun onLocationChanged(l: android.location.Location) { lm.removeUpdates(this); if (k.isActive) k.resumeWith(Result.success(l)) }
                    override fun onProviderEnabled(p: String) {}; override fun onProviderDisabled(p: String) {}; @Deprecated("") override fun onStatusChanged(p: String?, s: Int, b: android.os.Bundle?) {} }
                k.invokeOnCancellation { lm.removeUpdates(li) }; if (on.count { runCatching { lm.requestLocationUpdates(it, 0L, 0f, li, android.os.Looper.getMainLooper()) }.isSuccess } == 0 && k.isActive) k.resumeWith(Result.success(null)) } }
            (now ?: last)?.let { fill(it) } ?: run { st.place = L("تعذّر تحديد موقعك، اختر المحافظة بنفسك.") } } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) locate() else st.place = L("لم يُسمح بمعرفة موقعك، اختر المحافظة بنفسك.") }
    return { if (androidx.core.content.ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == 0) locate() else ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
}
@SuppressLint("MissingPermission")
@Composable private fun NearMe(p: Page, nav: Nav) {
    val c = LocalContext.current
    fun locate() { val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager; val l = runCatching { lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time } }.getOrNull()
        if (l != null) nav.replace(Net.abs("index.php?p=near&lat=%.3f&lng=%.3f".format(java.util.Locale.US, l.latitude, l.longitude))) else nav.say(L("شغّل الموقع في هاتفك ثم أعد المحاولة"), true) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) locate() else nav.say(L("لم يُسمح بمعرفة موقعك"), true) }
    MainBtn(if (Parse.param(p.url, "lat") == null) L("استخدم موقعي") else L("تحديث موقعي"), Modifier.fillMaxWidth(), Icons.Filled.MyLocation) { if (c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == 0) locate() else ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
}

// ======================== شاشات التطبيق ========================
@Composable private fun AlarmsScreen(nav: Nav) = Column { TitleBar(L("تنبيهات البحث"), nav); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
    item { Note(L("يفحص التطبيق الموقع كل ربع ساعة تقريباً، ويرسل لك إشعاراً عند نشر إعلان يطابق بحثك.")) }
    items(Store.alarms) { a -> Panel(Modifier.fillMaxWidth(), { nav.open(a.url) }, 11.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.NotificationsActive, null, tint = pal.gold); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { T(a.name, size = 16, w = FontWeight.Medium); if (a.country.isNotBlank()) T(a.country, size = 12, c = pal.muted) }; IconButton({ Store.delAlarm(a) }) { Icon(Icons.Filled.Delete, L("حذف"), tint = pal.muted) } } } }
    if (Store.alarms.isEmpty()) item { EmptyBox(L("ابحث عن أي شيء ثم اضغط الجرس 🔔 أعلى النتائج"), Icons.Outlined.NotificationAdd, L("ابحث الآن")) { nav.open("app:smart") } } } }
@Composable private fun RecentScreen(nav: Nav) = Column { LaunchedEffect(Unit) { Store.verify(Store.here(Store.recent), force = true) }; TitleBar(L("شاهدتها مؤخراً"), nav); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { items(Store.here(Store.recent).chunked(2)) { CardGrid(it, nav) }; if (Store.here(Store.recent).isEmpty()) item { EmptyBox(L("لم تفتح أي إعلان بعد")) } } }
@Composable private fun SettingsScreen(nav: Nav) = Column { TitleBar(L("الإعدادات"), nav); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item { Head(L("المظهر")) }; item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Chip(L("أخضر ملكي"), Store.theme == "green") { Store.setTheme2("green") }; Chip(L("قرمزي"), Store.theme == "crimson") { Store.setTheme2("crimson") }; Chip(L("أسود وذهبي"), Store.theme == "gold") { Store.setTheme2("gold") } } }
    item { Head(L("الدولة واللغة")) }; item { RowItem(Block.Row("index.php?p=country", listOf(L("الدولة"), Store.country), "", null, "🌍"), nav) }
    item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Chip(L("حسب لغة الجهاز"), Lang.mode == "auto") { Lang.choose("auto") }; Chip("العربية", Lang.mode == "ar") { Lang.choose("ar") }; Chip("Türkçe", Lang.mode == "tr") { Lang.choose("tr") } } }
    if (BuildConfig.SELF_UPDATE) { item { Head(L("التحديث")) }; item { val ctx = LocalContext.current; val sc = rememberCoroutineScope(); val on = Updater.phase != Updater.Phase.OFF; val flip = { if (on) Updater.stop(ctx) else Updater.start(ctx, sc) { t, e -> nav.say(t, e) } }
        Panel(Modifier.fillMaxWidth(), flip) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T(L("تحديث التطبيق"), w = FontWeight.Bold); T(if (on) L("يبحث عن نسخة جديدة…") else L("متوقف · الإصدار %s").format(BuildConfig.VERSION_NAME), size = 13, c = pal.muted) }
            Switch(on, { flip() }, colors = SwitchDefaults.colors(checkedTrackColor = pal.accent)) } } } }
    item { Head(L("ذكاء التطبيق")) }; item { RowItem(Block.Row("app:alarms", listOf(L("تنبيهات البحث")), "", null, "🔔"), nav) }
    item { Panel(Modifier.fillMaxWidth(), { Store.forgetMe(); nav.say(L("مُسح ما يعرفه التطبيق عن اهتماماتك")) }) { T(L("مسح سجل المشاهدة والاهتمامات"), w = FontWeight.Medium); T(L("اقتراحاتك تُحسب داخل هاتفك فقط ولا تُرسل لأحد"), size = 13, c = pal.muted) } }
    item { Head(L("عن بلدنا")) }; items(listOf("about" to L("من نحن"), "safety" to L("نصائح الأمان"), "terms" to L("شروط الاستخدام"), "privacy" to L("سياسة الخصوصية"))) { (k, v) -> RowItem(Block.Row("index.php?p=page&slug=$k", listOf(v), "", null, ""), nav) }
    item { RowItem(Block.Row("index.php?p=contact", listOf(L("اتصل بنا")), "", null, "✉️"), nav) }; item { T(L("بلدنا — الإصدار %s").format(BuildConfig.VERSION_NAME), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center) } } }
