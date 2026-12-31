package site.kazzaz.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
    fun reset() { ix = null; warmed = false }
    private var ix: SmartIndex? = null; private var alive = false; private var warmed = false
    suspend fun index(): SmartIndex? { ix?.let { return it }
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { val d = (Net.saved("index.php?p=search")?.first ?: runCatching { Net.get("index.php?p=search") }.getOrNull())?.doc ?: return@withContext null
        val f = Parse.main(d).select("form").map { Parse.form(it) }.firstOrNull { f -> f.fields.any { it.name in setOf("cat", "category", "category_id") } } ?: return@withContext null
        Smart.index(f).takeIf { it.cats.isNotEmpty() }?.also { ix = it } } }
    /** نجهّز الأقسام وقوائم البحث بعد ظهور الرئيسية، فتفتح دون انتظار */
    suspend fun warm() { if (warmed) return; warmed = true; kotlinx.coroutines.delay(700); if (Net.saved(Nav.CATS) == null) runCatching { Net.get(Nav.CATS) }; index() }
    fun link(u: Understood, ix: SmartIndex, hrs: Int = 0): String {
        val q = ArrayList<Pair<String, String>>(); q += "p" to "search"
        if (u.q.isNotBlank()) q += "q" to u.q; u.cat?.let { q += ix.names["cat"]!! to it.id }; u.country?.takeIf { Geo.pick == null }?.let { q += ix.names["country"]!! to it.first }; u.city?.let { q += "city" to it }
        u.min?.let { q += ix.names["min"]!! to "$it" }; u.max?.let { q += ix.names["max"]!! to "$it" }; u.sort?.let { q += ix.names["sort"]!! to it.first }; if (hrs > 0) q += "hrs" to "$hrs"
        return "index.php?" + q.joinToString("&") { it.first + "=" + Uri.encode(it.second) }
    }
    /** نبضة وجود واحدة ليُحسب مستخدم التطبيق زائراً حقيقياً في إحصاءات الموقع */
    suspend fun alive(p: Page) { if (alive || p.offline) return; alive = true; runCatching { Net.postRaw("index.php?p=alive", listOf("_csrf" to Parse.csrf(p.doc), "wd" to "0")) } }
}

@Composable fun ScreenView(s: Screen, nav: Nav) {
    if (s.url.startsWith("app:")) { when (s.url.substringBefore("?")) { "app:smart" -> SmartScreen(s, nav); "app:regions" -> PickRegion(s, nav); "app:land" -> LandScreen(nav); "app:panel" -> PanelScreen(s, nav); "app:members" -> MembersScreen(nav); "app:stats" -> StatsScreen(nav); "app:center" -> CenterScreen(s, nav); "app:perms" -> PermsScreen(nav); "app:perm" -> PermScreen(s, nav); "app:rates" -> RatesScreen(nav); "app:urgent" -> UrgentScreen(nav); "app:member" -> MemberScreen(s, nav); "app:alarms" -> AlarmsScreen(nav); "app:recent" -> RecentScreen(nav); else -> SettingsScreen(nav) }; return }
    val p = s.page; val kind = Parse.page(p?.url ?: s.url)
    if (p == null && s.error == null && kind == "ad") Known.of(Parse.param(s.url, "id"))?.let { return AdPeek(it, nav) }
    if (p == null) { Column { if (s.url != Nav.HOME) TitleBar(titleOf(kind), nav) else HomeTop(nav)
        Box(Modifier.fillMaxSize(), Alignment.Center) { if (s.error != null) EmptyBox(s.error!!, Icons.Filled.CloudOff, L("إعادة المحاولة")) { nav.load(s) } else Loader() } }; return }
    when (kind) { "" -> HomeScreen(s, p, nav); "cats" -> CatsScreen(s, p, nav); "search" -> SearchScreen(s, p, nav); "region" -> RegionScreen(s, p, nav); "seller" -> SellerScreen(s, p, nav); "ad" -> AdScreen(s, p, nav); "chat" -> ChatScreen(s, p, nav); "messages" -> MessagesScreen(s, p, nav); "feed" -> FeedScreen(s, p, nav); "account" -> AccountScreen(s, p, nav); else -> PageScreen(s, p, kind, nav) }
}

/** اسم الصفحة يظهر فوراً قبل وصولها */
private fun titleOf(kind: String): String = when (kind) { "cats" -> L("الأقسام"); "messages" -> L("المحادثات"); "account" -> L("حسابي"); "ad" -> L("تفاصيل الإعلان"); "post" -> L("أضف إعلان"); "search" -> L("كل الإعلانات"); else -> "" }
/** إشارة التحميل: شعار بلدنا وحوله طوق ذهبي يدور */
@Composable fun Loader() { val t = rememberInfiniteTransition(label = "load")
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "turn"); val beat by t.animateFloat(.94f, 1.04f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "beat")
    var on by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { delay(120); on = true }; if (!on) return
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(132.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(4.dp)) { val w = 6.dp.toPx(); drawCircle(Color(0x33C79A3C), style = Stroke(w)); rotate(turn) { drawArc(Color(0xFFD9AE4C), -90f, 105f, false, style = Stroke(w, cap = StrokeCap.Round)); drawArc(Color(0xFF8E1326), 90f, 60f, false, style = Stroke(w, cap = StrokeCap.Round)) } }
            Box(Modifier.size(102.dp).graphicsLayer { scaleX = beat; scaleY = beat }.shadow(5.dp, CircleShape).clip(CircleShape).brandBg(), Alignment.Center) { Image(painterResource(R.drawable.st_mark), null, Modifier.size(66.dp), contentScale = ContentScale.Fit) } }
        T(L("جارٍ التحميل…"), size = 16, w = FontWeight.Bold, c = pal.accent) } }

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
        Text(L("وسيطك الخدمي"), style = TextStyle(brush = GoldText, fontFamily = Tajawal, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 14.sp)) }
}
/** رأس الرئيسية: الشعار يميناً، «وسيطك الخدمي» في الوسط، والدولة يساراً، والبحث على الحافة */
@Composable fun HomeTop(nav: Nav) { if (pal === Green && !Lang.tr) return GreenTop(nav)
    val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    BoxWithConstraints(Modifier.fillMaxWidth()) { val lh = (maxWidth * .108f).coerceIn(44.dp, 72.dp); val sch = (maxWidth * .08f).coerceIn(46.dp, 56.dp); val h = bar + lh + 24.dp; val big = maxWidth > 520.dp
        Box(Modifier.fillMaxWidth().height(h).brandBg())
        Row(Modifier.fillMaxWidth().padding(top = bar + 4.dp, start = 12.dp, end = 12.dp).height(lh), verticalAlignment = Alignment.CenterVertically) {
            if (Lang.tr) { Image(painterResource(R.drawable.st_mark), "Baladna", Modifier.fillMaxHeight(), contentScale = ContentScale.FillHeight); Spacer(Modifier.width(6.dp)); Text("Baladna", style = TextStyle(brush = GoldText, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = if (big) 27.sp else 19.sp), maxLines = 1) }
            else Image(painterResource(R.drawable.st_logo), L("بلدنا"), Modifier.fillMaxHeight(), contentScale = ContentScale.FillHeight)
            FitT(L("وسيطك الخدمي"), Modifier.weight(1f).padding(horizontal = 6.dp), if (Lang.tr) (if (big) 17 else 11) else if (big) 22 else 14, FontWeight.Bold, align = TextAlign.Center, brush = GoldText)
            Row(Modifier.height(if (big) 38.dp else 32.dp).clip(CircleShape).background(Color(0xE6EFEDEB)).border(1.5.dp, GoldLine, CircleShape).clickable { nav.open("app:land") }.padding(horizontal = if (big) 11.dp else 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val fl = Geo.pick?.flag; if (fl != null) coil.compose.AsyncImage(Net.abs(fl), null, Modifier.size(if (big) 26.dp else 21.dp, if (big) 18.dp else 14.dp).clip(RoundedCornerShape(3.dp)), contentScale = ContentScale.Crop) else T("🌍", size = if (big) 17 else 14)
                FitT(if (Lang.tr && !big && Geo.pick == null) "Tümü" else Geo.pickName, Modifier.widthIn(max = 84.dp), if (big) 16 else 13, FontWeight.Bold, Color(0xFF1A1414)); Icon(Icons.Filled.KeyboardArrowDown, L("الدولة"), Modifier.size(19.dp), tint = Color(0xFF7A0C1A)) } }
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
                Row(Modifier.height(34.dp).clip(CircleShape).background(Color(0xE6EEF4EF)).clickable { nav.open("app:land") }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    val fl = Geo.pick?.flag; if (fl != null) coil.compose.AsyncImage(Net.abs(fl), null, Modifier.size(22.dp, 15.dp).clip(RoundedCornerShape(3.dp)), contentScale = ContentScale.Crop) else T("🌍", size = 13)
                    T(Geo.pickName, Modifier.widthIn(max = 66.dp), 13, FontWeight.Bold, Color(0xFF14201A), 1); Icon(Icons.Filled.KeyboardArrowDown, L("الدولة"), Modifier.size(18.dp), tint = Color(0xFF0B4A2B)) }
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
    val a = art(c.name); val sh = RoundedCornerShape(20.dp); val n0 = adCount(c.sub); val ink = Color(0xFF12181A); val deep = if (pal === Gold) Color(0xFF8A6A1E) else pal.accent
    @Composable fun Pict(x: Modifier) { if (a.pic != null) Image(painterResource(a.pic), null, x, contentScale = ContentScale.Fit) else if (c.img != null) coil.compose.AsyncImage(Net.abs(c.img), null, x, contentScale = ContentScale.Fit) else Box(x, Alignment.Center) { if (c.emoji.isNotBlank()) T(c.emoji, size = 38) else Icon(a.icon, null, Modifier.size(46.dp), tint = Color(0xFFC79A3C)) } }
    BoxWithConstraints(m.shadow(3.dp, sh).clip(sh).background(Brush.verticalGradient(listOf(Color(0xFFFDFCFA), Color(0xFFFCF9F1)))).border(1.5.dp, Color.White, sh).clickable(onClick = onClick)) { val w = maxWidth
        if (wide) Row(Modifier.fillMaxWidth().height((w * .174f).coerceIn(78.dp, 112.dp)).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) { if (!Lang.tr) { Icon(Back, null, Modifier.size(30.dp), tint = deep); CountBadge(n0, true) }
            FitT(c.name, Modifier.weight(1f).padding(horizontal = 4.dp), if (w > 480.dp) 21 else 17, FontWeight.ExtraBold, ink, 2, TextAlign.Center); Pict(Modifier.weight(1.25f).fillMaxHeight().padding(vertical = 5.dp)); if (Lang.tr) { CountBadge(n0, true); Icon(Fwd, null, Modifier.size(30.dp), tint = deep) } }
        else { val big = w > 150.dp; val n = c.name.length
            Column(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 5.dp)) { Pict(Modifier.fillMaxWidth().height(w * .4f).padding(horizontal = 5.dp))
                Row(Modifier.fillMaxWidth().padding(start = 5.dp, end = 5.dp, top = if (big) 8.dp else 4.dp).height(if (big) 44.dp else 38.dp), verticalAlignment = Alignment.CenterVertically) {
                    FitT(c.name, Modifier.weight(1f).padding(end = 2.dp), if (big) (if (n > 15) 14 else if (n > 12) 16 else 18) else 14, FontWeight.ExtraBold, ink, if (c.name.trim().contains(' ')) 2 else 1, TextAlign.Center)
                    CountBadge(n0, big) } } }
    }
}
/** عدد الإعلانات من نص مثل «15 إعلان» */
fun adCount(s: String): Int = Regex("(\\d[\\d.,]*)").findAll(s).lastOrNull()?.value?.filter { it.isDigit() }?.toIntOrNull() ?: 0
/** عدد إعلانات القسم داخل دائرة حمراء كإشعار فيسبوك. القسم الفارغ بلا رقم */
@Composable fun CountBadge(n: Int, big: Boolean) { if (n <= 0) return; val h = if (big) 30.dp else 23.dp
    Box(Modifier.padding(horizontal = 2.dp).shadow(2.dp, CircleShape).height(h).widthIn(min = h).clip(CircleShape).background(Color(0xFFF02849)).padding(horizontal = if (big) 7.dp else 5.dp), Alignment.Center) { FitT(if (n > 999) "+999" else "$n", size = if (big) 16 else 12, w = FontWeight.Bold, c = Color.White) } }
private fun catId(u: String) = Parse.param(u, "id") ?: Parse.param(u, "cat").orEmpty()
@Composable private fun CatChips(cats: List<Tile>, sel: String?, on: (String?) -> Unit) = Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
    @Composable fun One(t: String, i: ImageVector, me: Boolean, go: () -> Unit) = Row(Modifier.clip(CircleShape).background(if (me) pal.gold.copy(alpha = .2f) else pal.card).border(1.2.dp, if (me) pal.gold else pal.line, CircleShape).clickable(onClick = go).padding(horizontal = 13.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Icon(i, null, Modifier.size(21.dp), tint = pal.accent); Spacer(Modifier.width(7.dp)); T(t, size = 14, w = if (me) FontWeight.Bold else FontWeight.Medium, max = 1) }
    One(L("الكل"), Icons.Filled.LocationOn, sel == null) { on(null) }; cats.sortedBy { art(it.name).rank }.forEach { c -> One(c.name, art(c.name).icon, sel == c.url) { on(c.url) } } }
@Composable private fun HomeScreen(s: Screen, p: Page, nav: Nav) {
    val d = p.doc; val cats = remember(p) { Parse.categories(d) }; val secs = remember(p, Geo.pick) { Parse.sections(d).map { it.copy(cards = Store.here(it.cards)) }.filter { it.cards.isNotEmpty() } }; val seen = Store.here(Store.recent); val ban = remember(p) { Parse.banners(d) }
    var pick by remember { mutableStateOf<List<AdCard>>(emptyList()) }; val top = remember(p) { Store.topCat() }
    LaunchedEffect(p) { if (!p.offline) IconBadge.seen(nav.ctx, secs.flatMap { it.cards }); Store.learnCur(secs.flatMap { it.cards }); Hub.alive(p); if (!p.offline) launch { Hub.warm() }; if (!p.offline) top?.let { (id, _) -> runCatching { pick = Store.here(Parse.cards(Parse.main(Net.get("index.php?p=search&cat=$id").doc))).filter { a -> Store.recent.none { it.id == a.id } }.take(8) } } }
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
        item { Row(side.fillMaxWidth(), Arrangement.End) { Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable { nav.tab(Nav.CATS) }.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) { FitT(L("عرض الكل"), size = 15, w = FontWeight.Bold, c = if (pal === Green) pal.ink else pal.gold); Icon(Fwd, null, tint = Color(0xFFC79A3C)) } } }
        items(catRows(cats)) { r -> CatRow(r, Modifier.padding(horizontal = 10.dp), nav) }
        item(key = "chips") { CatChips(cats, sel) { sel = it } }
        val shown = if (sel == null) secs else more?.let { l -> if (l.isEmpty()) emptyList() else listOf(Section(cats.firstOrNull { it.url == sel }?.name.orEmpty(), l)) }
        if (shown == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { CircularProgressIndicator(color = pal.accent) } }
        shown?.forEach { x -> item { Column(side) { Head(x.title.ifBlank { L("أحدث الإعلانات") }, L("عرض الكل")) { nav.open(if (sel == null) "index.php?p=search" else "index.php?p=search&cat=" + catId(sel!!)) }; Spacer(Modifier.height(6.dp)); CardGrid(x.cards, nav) } } }
        if (shown?.isEmpty() == true) item { val l = Geo.pick; if (l != null && sel == null) EmptyBox(L("لا إعلانات في %s بعد").format(l.name), Icons.Outlined.Campaign, L("شاهد إعلانات كل الدول")) { nav.land(null) } else EmptyBox(L("لا توجد إعلانات هنا بعد. كن أول من ينشر!"), Icons.Outlined.Campaign, L("أضف إعلانك")) { if (sel == null) nav.tab(Nav.POST) else nav.open(Nav.POST + "&cat=" + catId(sel!!)) } }
        if (seen.isNotEmpty()) item { Column(side) { Head(L("شاهدتها مؤخراً"), L("الكل")) { nav.open("app:recent") }; CardStrip(seen.take(8), nav) } }
        if (pick.isNotEmpty()) item { Column(side) { Head(L("مختارات لك") + (top?.second?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), L("المزيد")) { nav.open("index.php?p=search&cat=${top?.first}") }; CardStrip(pick, nav) } }
    } }
    // عند التمرير يبقى شريط الأقسام ظاهراً تحت الرأس
    if (stuck) Column(Modifier.fillMaxWidth().brandBg().statusBarsPadding().padding(top = 8.dp)) { Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(pal.bg)) { CatChips(cats, sel) { sel = it; hs.launch { list.scrollToItem(at) } }; HorizontalDivider(color = pal.line) } }
    else if (down) Box(Modifier.fillMaxWidth().brandBg().statusBarsPadding()) }
}

/** ترتيب لوحة الأقسام: الأكثر إعلانات كبيراً، ثم الباقي بترتيبه المعتاد */
fun mosaic(l: List<Tile>): List<Tile> { val o = l.sortedBy { art(it.name).rank }; val h = o.maxByOrNull { adCount(it.sub) } ?: return o; return listOf(h) + (o - h) }
@Composable fun CatPic(c: Tile, m: Modifier) { val a = art(c.name); if (a.pic != null) Image(painterResource(a.pic), null, m, contentScale = ContentScale.Fit) else if (c.img != null) coil.compose.AsyncImage(Net.abs(c.img), null, m, contentScale = ContentScale.Fit) else Box(m, Alignment.Center) { if (c.emoji.isNotBlank()) T(c.emoji, size = 34) else Icon(a.icon, null, Modifier.size(42.dp), tint = Color(0xFFC79A3C)) } }
private val Paper = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFCF8EE)))
@Composable private fun MTile(c: Tile, m: Modifier, size: Int, nav: Nav) { val sh = RoundedCornerShape(20.dp); val n = adCount(c.sub)
    Box(m.shadow(3.dp, sh).clip(sh).background(Paper).border(1.dp, Color.White, sh).clickable { nav.open(c.url) }) {
        Column(Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) { CatPic(c, Modifier.weight(1f).fillMaxWidth()); Spacer(Modifier.height(4.dp)); FitT(c.name, Modifier.fillMaxWidth(), size, FontWeight.ExtraBold, Color(0xFF12181A), if (c.name.trim().contains(' ')) 2 else 1, TextAlign.Center) }
        if (n > 0) Box(Modifier.align(Alignment.TopEnd).padding(7.dp)) { CountBadge(n, size > 13) } } }
@Composable private fun Mosaic(l: List<Tile>, nav: Nav) { val o = remember(l) { mosaic(l) }; if (o.isEmpty()) return; val g = 10.dp; val h = o[0]; val n = adCount(h.sub); val sh = RoundedCornerShape(22.dp)
    BoxWithConstraints(Modifier.fillMaxWidth()) { val w = maxWidth; val big = w > 520.dp; val top = w * .5f; val fs = if (big) 18 else 14
        Column(verticalArrangement = Arrangement.spacedBy(g)) {
            Row(Modifier.fillMaxWidth().height(top), horizontalArrangement = Arrangement.spacedBy(g)) {
                Box(Modifier.weight(1.32f).fillMaxHeight().shadow(4.dp, sh).clip(sh).brandBg().border(2.dp, GoldLine, sh).clickable { nav.open(h.url) }) {
                    Column(Modifier.fillMaxSize().padding(if (big) 15.dp else 10.dp)) {
                        FitT(h.name, Modifier.fillMaxWidth().padding(end = 40.dp), if (big) 28 else 21, FontWeight.ExtraBold, brush = GoldText); if (n > 0) FitT(L("الأكثر إعلانات الآن"), size = if (big) 14 else 12, c = Color.White)
                        Spacer(Modifier.height(8.dp)); Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Paper), Alignment.Center) { CatPic(h, Modifier.fillMaxSize().padding(6.dp)) } }
                    if (n > 0) Box(Modifier.align(Alignment.TopEnd).padding(9.dp)) { CountBadge(n, true) } }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(g)) { o.drop(1).take(2).forEach { MTile(it, Modifier.weight(1f).fillMaxWidth(), fs, nav) } } }
            Rows(o.drop(3).take(3), 3, w * .27f, if (big) 17 else 13, g, nav); Rows(o.drop(6), if (big) 4 else 3, if (big) w * .21f else w * .27f, if (big) 15 else 13, g, nav) } } }
@Composable private fun Rows(l: List<Tile>, per: Int, h: androidx.compose.ui.unit.Dp, fs: Int, g: androidx.compose.ui.unit.Dp, nav: Nav) = l.chunked(per).forEach { r -> if (r.size == 1) CatRow(r, Modifier, nav) else Row(Modifier.fillMaxWidth().height(h), horizontalArrangement = Arrangement.spacedBy(g)) { r.forEach { MTile(it, Modifier.weight(1f).fillMaxHeight(), fs, nav) } } }
@Composable private fun CatsScreen(s: Screen, p: Page, nav: Nav) {
    val root = Parse.param(p.url, "id") == null; val l = remember(p) { if (root) Parse.categories(p.doc) else Parse.subs(p.doc, Parse.param(p.url, "id")!!) }; val all = remember(p) { Parse.main(p.doc).select("a[href]").firstOrNull { Parse.page(it.attr("href")) == "search" && Parse.param(it.attr("href"), "cat") != null && it.closest(".crumbs") == null }?.attr("href") }
    val title = remember(p) { Parse.main(p.doc).selectFirst("h1")?.text() ?: L("الأقسام") }
    val total = remember(p) { Parse.main(p.doc).select("a[href]").firstOrNull { it.attr("href") == all }?.let { a -> Regex("\\d+").findAll(a.select(".pill, .r").text().ifBlank { a.text() }).lastOrNull()?.value } ?: "" }
    var q by rememberSaveable { mutableStateOf("") }; val ix by produceState<SmartIndex?>(null) { if (root) value = Hub.index() }
    LaunchedEffect(p, Geo.pick) { if (!p.offline) Hot.load() }
    // آخر ما نُشر: من نسخة الرئيسية المحفوظة فوراً، ثم من الموقع
    val hot by produceState(emptyList<AdCard>(), p, Geo.pick) { if (root) { fun of(x: Page) = Store.here(Parse.sections(x.doc).flatMap { it.cards }).distinctBy { it.id }.sortedByDescending { it.id }.take(10)
        Net.saved("index.php")?.let { value = of(it.first) }; if (!p.offline) runCatching { value = of(Net.get("index.php")) } } }
    val hits = remember(q, ix) { val n = Smart.norm(q); if (n.isBlank()) emptyList() else ix?.cats.orEmpty().filter { Smart.norm(it.name).contains(n) }.sortedBy { it.path.size }.take(30) }
    Column { TitleBar(title, nav) { BarIcon(Icons.Filled.AutoAwesome, L("بحث ذكي")) { nav.open("app:smart") } }
        Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (all != null) item { AllRow(L("كل إعلانات %s").format(title), total) { nav.open(all) } }
            if (root) { item { Field2(q, { q = it }, "", hint = L("ابحث عن قسم…"), trailing = { Icon(Icons.Filled.Search, null, tint = pal.muted) }) }
                if (q.isBlank()) item { QuickBar(nav) }
                if (q.isBlank() && hot.isNotEmpty()) item { Column { Head(L("🆕 جديد الآن"), L("عرض الكل")) { nav.open("index.php?p=search") }; Hot.now?.list?.takeIf { it.isNotEmpty() }?.let { SubStrip(it, nav) }; NewStrip(hot, nav) } }
                if (q.isBlank()) item { Mosaic(l, nav) }
                else { items(hits) { n -> RowItem(Block.Row("index.php?p=search&cat=" + n.id, listOf(n.name, n.path.dropLast(1).joinToString(if (Lang.tr) " › " else " ‹ ")).filter { it.isNotBlank() }, "", null, "📁"), nav) }; if (hits.isEmpty()) item { EmptyBox(L("لا قسم بهذا الاسم"), Icons.Outlined.SearchOff) } } }
            else items(Hot.sort(l)) { c -> val f = Hot.fresh(c); RowItem(Block.Row(c.url, listOf(c.name), if (f > 0) L("%s جديد").format(f) else Regex("\\d+").find(c.sub)?.value?.takeIf { it != "0" } ?: "", c.img, c.emoji), nav) }
            if (l.isEmpty()) item { EmptyBox(L("لا أقسام فرعية هنا"), btn = L("عرض الإعلانات")) { nav.open(all ?: "index.php?p=search") } }
        } } }
}

// ======================== الإعلان ========================
@Composable fun SpecRows(l: List<Pair<String, String>>) = Column { l.forEach { (k, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { T(k, Modifier.weight(1f), 14, c = pal.muted); T(v, Modifier.weight(1.3f), 15, FontWeight.Bold, align = TextAlign.End) }; HorizontalDivider(color = pal.line) } }
@Composable fun Avatar(n: String, img: String? = null, size: Int = 48) = if (img != null) Pic(img, Modifier.size(size.dp).clip(CircleShape)) else Box(Modifier.size(size.dp).clip(CircleShape).background(pal.soft), Alignment.Center) { T(n.trim().take(1).ifBlank { "؟" }, size = size / 2 - 3, w = FontWeight.ExtraBold, c = pal.accent) }
@Composable fun Gallery(l: List<String>, at: Int, close: () -> Unit) = Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) { val ps = rememberPagerState(at) { l.size }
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
    if (kind == "post") { val bl = remember(p) { Parse.flat(Parse.blocks(Parse.main(p.doc))) }; remember(p) { Wizard.form(bl) }?.let { f -> return PostScreen(s, p, f, bl.filter { !(it is Block.Form && it.form === f) }, Parse.main(p.doc).selectFirst("h1")?.text()?.trim()?.ifBlank { null } ?: L("أضف إعلان"), nav) } }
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
@Composable fun AllRow(t: String, n: String, onClick: () -> Unit) { val sh = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(sh).brandBg().border(1.5.dp, GoldLine, sh).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { T(t, Modifier.weight(1f), 17, FontWeight.ExtraBold, pal.onBrand)
        if (n.isNotBlank() && n != "0") { T(n, Modifier.clip(CircleShape).background(Color(0xFFE2BD63)).padding(horizontal = 11.dp, vertical = 1.dp), 13, FontWeight.Bold, Color.Black, 1); Spacer(Modifier.width(9.dp)) }
        Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xFFE2BD63)), Alignment.Center) { Icon(Fwd, null, Modifier.size(20.dp), tint = Color.Black) } } }

@Composable fun BlockView(b: Block, s: Screen, p: Page, nav: Nav) { when (b) {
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
    is Block.Form -> if (isRate(b.form)) RateBox(b.form, remember(p) { myRate(Parse.main(p.doc).text()) }, s.busy) { x -> nav.send(s, b.form, FormState(b.form).pairs(x)) } else if (b.form.post && b.form.confirm == null && Faces.field(b.form) != null) ProfileForm(b.form, s, p, nav) else { val st = remember(b.form) { FormState(b.form, s.keep).also { x -> if (s.photos.isNotEmpty()) x.spec.fields.firstOrNull { it.type == "file" }?.let { f -> x.files[f.key] = s.photos } } }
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
@Composable fun SmartFill(s: Screen, nav: Nav) {
    var open by remember { mutableStateOf(false) }; var t by remember { mutableStateOf("") }; val scope = rememberCoroutineScope()
    val speak = rememberVoice(nav) { t = if (t.isBlank()) it else "$t $it"; open = true }; val sh = RoundedCornerShape(20.dp)
    Row(Modifier.fillMaxWidth().clip(sh).background(pal.card).border(2.dp, GoldLine, sh).clickable { open = true }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(pal.brand), Alignment.Center) { Icon(Icons.Filled.AutoAwesome, null, tint = Color(0xFFF6DC93)) }; Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) { T(L("تعبئة ذكية"), size = 17, w = FontWeight.ExtraBold); T(L("تكلّم أو الصق نص إعلانك، ونملأ الحقول عنك"), size = 13, c = pal.muted) }
        Box(Modifier.size(44.dp).clip(CircleShape).background(pal.soft).border(1.5.dp, Color(0xFFD9B25C), CircleShape).clickable { speak() }, Alignment.Center) { Icon(Icons.Outlined.Mic, L("تحدث"), tint = pal.accent) } }
    if (open) Dialog({ open = false }) { Column(Modifier.clip(RoundedCornerShape(22.dp)).background(pal.bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { T(L("الصق نص الإعلان"), size = 18, w = FontWeight.ExtraBold); Field2(t, { t = it }, "", hint = L("هيونداي توسان 2019، السعر 920 ألف ليرة، بورصة، 05xx…"), lines = 7)
        MainBtn(L("املأ الحقول"), Modifier.fillMaxWidth(), Icons.Filled.AutoAwesome) { scope.launch { val ix = Hub.index(); if (ix == null || t.length < 10) { nav.say(L("الصق نص الإعلان وتأكد من الاتصال"), true); return@launch }
            val d = Smart.draft(t, ix); open = false; val vals = mapOf("title" to d.title, "price" to d.price, "phone" to d.phone, "city" to d.city.orEmpty(), "description" to d.desc).filterValues { it.isNotBlank() }
            val f = Draft.form; val x = nav.new(Net.abs((if (Parse.param(s.url, "id") != null) Nav.POST + "&id=" + Parse.param(s.url, "id") else Nav.POST) + ((d.cat?.id?.toString() ?: Parse.param(s.page?.url ?: s.url, "cat"))?.let { "&cat=" + it } ?: ""))); x.keep = vals; x.photos = f?.files?.values?.flatten().orEmpty(); x.step = if (d.cat == null) 1 else 2; nav.stack[nav.stack.size - 1] = x
            nav.say(L("ملأنا ما وجدناه، راجعه قبل النشر") + (d.cat?.let { " · " + it.name } ?: "")) } } } }
}
/** يملأ المحافظة والعنوان من موقع الهاتف، بعد إذن المستخدم فقط */
@SuppressLint("MissingPermission")
@Composable fun rememberGps(st: FormState, nav: Nav): () -> Unit {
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
    item { Head(L("الدولة واللغة")) }; item { RowItem(Block.Row("app:land", listOf(L("الدولة"), Geo.pickName), "", null, "🌍"), nav) }
    item { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Chip(L("حسب لغة الجهاز"), Lang.mode == "auto") { Lang.choose("auto") }; Chip("العربية", Lang.mode == "ar") { Lang.choose("ar") }; Chip("Türkçe", Lang.mode == "tr") { Lang.choose("tr") } } }
    if (BuildConfig.SELF_UPDATE) { item { Head(L("التحديث")) }; item { val ctx = LocalContext.current; val sc = rememberCoroutineScope(); val on = Updater.phase != Updater.Phase.OFF; val flip = { if (on) Updater.stop(ctx) else Updater.start(ctx, sc) { t, e -> nav.say(t, e) } }
        Panel(Modifier.fillMaxWidth(), flip) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { T(L("تحديث التطبيق"), w = FontWeight.Bold); T(if (on) L("يبحث عن نسخة جديدة…") else L("متوقف · الإصدار %s").format(BuildConfig.VERSION_NAME), size = 13, c = pal.muted) }
            Switch(on, { flip() }, colors = SwitchDefaults.colors(checkedTrackColor = pal.accent)) } } } }
    item { Head(L("ذكاء التطبيق")) }; item { RowItem(Block.Row("app:alarms", listOf(L("تنبيهات البحث")), "", null, "🔔"), nav) }
    item { Panel(Modifier.fillMaxWidth(), { Store.forgetMe(); nav.say(L("مُسح ما يعرفه التطبيق عن اهتماماتك")) }) { T(L("مسح سجل المشاهدة والاهتمامات"), w = FontWeight.Medium); T(L("اقتراحاتك تُحسب داخل هاتفك فقط ولا تُرسل لأحد"), size = 13, c = pal.muted) } }
    item { Head(L("عن بلدنا")) }; items(listOf("about" to L("من نحن"), "safety" to L("نصائح الأمان"), "terms" to L("شروط الاستخدام"), "privacy" to L("سياسة الخصوصية"))) { (k, v) -> RowItem(Block.Row("index.php?p=page&slug=$k", listOf(v), "", null, ""), nav) }
    item { RowItem(Block.Row("index.php?p=contact", listOf(L("اتصل بنا")), "", null, "✉️"), nav) }; item { T(L("بلدنا — الإصدار %s").format(BuildConfig.VERSION_NAME), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center) } } }
