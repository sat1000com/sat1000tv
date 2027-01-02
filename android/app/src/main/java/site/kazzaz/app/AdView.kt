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

// ======================== غلاف العضو: أخضر لامع للمتصل، ورمادي لغير المتصل ========================
/** حالة العضو كما يكتبها الموقع في صفحته. null = لا نعرف، فلا ندّعي شيئاً */
fun online(m: Block.Member?): Boolean? { val v = m?.rows?.firstOrNull { Smart.norm(it.label) in setOf("الحاله", "durum") }?.value ?: return null; val n = Smart.norm(v)
    return if (n.contains("غير متصل") || n.contains("cevrimdisi")) false else if (n.contains("متصل") || n.contains("cevrimici")) true else if (Parse.isDate(v) || n.contains("اخر ظهور") || n.contains("son gorulme")) false else null }
@Composable fun MemberCover(name: String, img: String?, on: Boolean?, sub: String = "", ok: Boolean = false, small: Boolean = false, onClick: (() -> Unit)? = null) {
    val sh = RoundedCornerShape(if (small) 18.dp else 22.dp); val p = pal; val shine = when (on) { true -> Color(0xFF8FE08A); false -> Color(0xFFD3CFCC); null -> Color(0xFFD98A93) }
    val g = when (on) { true -> listOf(Color(0xFF3FA352), Color(0xFF1D6A34), Color(0xFF0F4A22), Color(0xFF1C7038)); false -> listOf(Color(0xFF98928F), Color(0xFF686260), Color(0xFF4B4644), Color(0xFF6D6765)); null -> listOf(Color(0xFFA32A3C), Color(0xFF7E1020), Color(0xFF55081A), Color(0xFF7E1020)) }
    val frame = when (on) { true -> listOf(Color(0xFFE9FFDF), Color(0xFF58CF62), Color(0xFF1D7A35)); false -> listOf(Color.White, Color(0xFFBDB7B3), Color(0xFF77706D)); null -> listOf(Color(0xFFFFF3D0), Color(0xFFDDB45C), Color(0xFF9C7626)) }
    val av = if (small) 50.dp else 78.dp
    Row(Modifier.fillMaxWidth().shadow(5.dp, sh).clip(sh).drawBehind {
            val h = size.height * .52f; drawRect(Brush.verticalGradient(listOf(g[0], g[1]), 0f, h), size = androidx.compose.ui.geometry.Size(size.width, h)); drawRect(Brush.verticalGradient(listOf(g[2], g[3]), h, size.height), androidx.compose.ui.geometry.Offset(0f, h), androidx.compose.ui.geometry.Size(size.width, size.height - h)); drawRect(Brush.radialGradient(listOf(shine.copy(alpha = .85f), Color.Transparent), androidx.compose.ui.geometry.Offset(size.width * .7f, 0f), size.width * .5f)); stars(Color.White.copy(alpha = .10f), 84.dp) }
        .border(1.5.dp, GoldLine, sh).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(if (small) 10.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
        val fs = RoundedCornerShape(if (small) 13.dp else 18.dp); val fi = RoundedCornerShape(if (small) 10.dp else 14.dp)
        Box(Modifier.size(av).shadow(4.dp, fs).clip(fs).background(Brush.linearGradient(frame)).padding(if (small) 3.dp else 4.dp).clip(fi).background(Brush.verticalGradient(listOf(Color(0xFF9A1A2D), Color(0xFF5C0915)))), Alignment.Center) {
            if (img != null) coil.compose.AsyncImage(Net.abs(img), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else T(name.trim().take(1).ifBlank { "؟" }, size = if (small) 22 else 34, w = FontWeight.ExtraBold, c = Color(0xFFF3CF7E))
            if (on == false) Box(Modifier.fillMaxSize().background(Color(0x73807A77))) }
        Spacer(Modifier.width(if (small) 11.dp else 15.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (small) 2.dp else 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { T(name.ifBlank { L("المعلن") }, Modifier.weight(1f, false), if (small) 16 else 20, FontWeight.ExtraBold, Color.White, 1); if (ok) { Spacer(Modifier.width(6.dp)); Icon(Icons.Filled.Verified, L("موثّق"), Modifier.size(19.dp), tint = Color(0xFFF3CF7E)) } }
            if (on != null) Row(Modifier.clip(CircleShape).background(Color(0x47000000)).border(1.dp, Color(0x55FFFFFF), CircleShape).padding(horizontal = 9.dp, vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(10.dp).clip(CircleShape).background(if (on) Color(0xFF5DFF6E) else Color(0xFF8B8582)).border(1.dp, Color.White, CircleShape)); Spacer(Modifier.width(6.dp)); T(if (on) L("متصل الآن") else L("غير متصل"), size = if (small) 12 else 13, w = FontWeight.Bold, c = Color.White, max = 1) }
            if (sub.isNotBlank()) T(sub, size = 13, c = Color.White, max = if (small) 1 else 2) }
        if (onClick != null) Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0x55000000)), Alignment.Center) { Icon(Fwd, null, Modifier.size(20.dp), tint = Color.White) } } }

/** تبويبات تفاصيل الإعلان: لوح أبيض بإطار ذهبي، والمختار عنابي تحته خط ذهبي */
@Composable private fun AdTabs(l: List<String>, at: Int, on: (Int) -> Unit) { val r = RoundedCornerShape(18.dp); val i2 = RoundedCornerShape(13.dp)
    Row(Modifier.fillMaxWidth().shadow(5.dp, r, ambientColor = pal.brandDark, spotColor = pal.brandDark).clip(r).background(pal.card).border(1.dp, GoldSoft, r).padding(6.dp), Arrangement.spacedBy(6.dp)) { l.forEachIndexed { i, t -> val me = i == at
        Box(Modifier.weight(if (i == 0) 1.35f else 1f).height(48.dp).clip(i2).then(if (me) Modifier.background(Brush.verticalGradient(listOf(pal.brand, pal.brandDark))) else Modifier).clickable { on(i) }, Alignment.Center) {
            FitT(t, Modifier.padding(horizontal = 6.dp), 15, FontWeight.Bold, if (me) pal.onBrand else pal.muted); if (me) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(GoldLine)) } } } }
private val GoldSoft = Color(0x80D4AF37)
/** رمز صغير قبل كل معلومة */
internal fun factIcon(k: String): String { val n = k.trim(); fun has(vararg w: String) = w.any { n.contains(it, true) }
    Money.LIST.firstOrNull { L(it.full) == n }?.let { return Money.flag(it.code) }; return when { has("السورية", "القديمة", "Suriye") -> "🇸🇾"; has("التركية", "Türk") -> "🇹🇷"; has("بالدولار", "Dolar") -> "💵"; has("كتبه البائع", "Satıcının") -> "✍️"; has("السعر", "Fiyat") -> "💰"
        has("تاريخ الإعلان", "İlan tarihi") -> "📅"; has("رقم", "İlan no") -> "🔢"; has("القسم", "Kategori") -> "📂"; n == "İl" || has("المحافظة", "المدينة", "Şehir") -> "🏙️"; has("المشاهدات", "Görüntü") -> "👁️"
        has("سنة", "Yıl") -> "🗓️"; has("كيلومتر", "المسافة", "العداد", "Kilometre", "km") -> "🛣️"; has("الماركة", "الشركة", "Marka") -> "🏷️"; has("الموديل", "Model") -> "🚘"; has("الوقود", "Yakıt") -> "⛽"; has("ناقل", "القير", "Vites") -> "⚙️"; has("الهيكل", "Kasa") -> "🚗"; has("اللون", "Renk") -> "🎨"; has("المحرك", "Motor") -> "🔧"
        has("المساحة", "Alan", "m²") -> "📐"; has("غرف", "Oda") -> "🛏️"; has("حمام", "Banyo") -> "🛁"; has("الطابق", "Kat") -> "🏢"; has("الذاكرة", "التخزين", "السعة", "Depolama", "Hafıza") -> "💾"; has("البطارية", "Pil") -> "🔋"; has("الحالة", "Durum") -> "✨"; has("الضمان", "Garanti") -> "🛡️"; has("الراتب", "Maaş") -> "💵"; has("الدوام", "Çalışma") -> "🕘"; else -> "🔸" } }
/** صفوف «العنوان — القيمة» كما في تفاصيل الإعلان */
@Composable private fun Facts(l: List<Triple<String, String, Boolean>>, flag: String = "", link: (String) -> (@Composable () -> Unit)? = { null }) = Column(Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) { l.forEachIndexed { i, (k, v, hot) -> if (i > 0) HorizontalDivider(color = Color(0x40D4AF37)); Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Emo(if (k == L("المحافظة") && flag.isNotEmpty()) flag else factIcon(k), 16); Spacer(Modifier.width(8.dp)); T(k, Modifier.weight(1f), 14, FontWeight.Medium, pal.muted); Spacer(Modifier.width(8.dp)); link(k)?.let { x -> Box(Modifier.weight(1.7f), Alignment.CenterEnd) { x() } } ?: T(v, Modifier.weight(1.35f), if (hot) 19 else 15, if (hot) FontWeight.ExtraBold else FontWeight.Bold, if (hot) pal.accent else pal.ink, align = TextAlign.End) } } }

// ======================== الإعلان ========================
/** الصورة لا تأخذ أكثر من نصف ارتفاع الشاشة تقريباً، فيبقى السعر ظاهراً في الوضع العرضي */
@Composable private fun photoRatio(): Float { val c = androidx.compose.ui.platform.LocalConfiguration.current; return maxOf(if (c.screenWidthDp >= 520) 1.8f else 1.45f, c.screenWidthDp / (c.screenHeightDp * .56f)) }
/** الصورة والعنوان والسعر من البطاقة، ريثما تصل بقية التفاصيل */
@Composable fun AdPeek(c: AdCard, nav: Nav) = Column { TitleBar(L("تفاصيل الإعلان"), nav); Pic(c.img, Modifier.fillMaxWidth().aspectRatio(photoRatio()))
    LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = pal.gold, trackColor = pal.line)
    Panel(Modifier.padding(horizontal = 14.dp, vertical = 11.dp).fillMaxWidth()) { T(c.title, size = 19, w = FontWeight.ExtraBold); FitT(Money.show(c.id, c.price), size = 23, w = FontWeight.ExtraBold, c = pal.accent) } }
@Composable fun AdScreen(s: Screen, p: Page, nav: Nav) {
    val a = remember(p) { Parse.ad(p.doc)?.let { it.copy(similar = Store.here(it.similar)) } } ?: return PageScreen(s, p, "ad", nav)
    val ps = rememberPagerState { a.images.size }; var full by remember { mutableStateOf<Int?>(null) }; var rep by remember { mutableStateOf(false) }; val url = "index.php?p=ad&id=" + (Parse.param(p.url, "id") ?: a.id); var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(a.id) { Gate.saw(Parse.param(p.url, "id")?.toIntOrNull() ?: a.id); Store.seen(AdCard(Parse.param(p.url, "id")?.toIntOrNull() ?: a.id, a.title, Parse.priceOf(Parse.main(p.doc).selectFirst(".ad-head .pr")).first.ifBlank { a.price }, "", a.meta.firstOrNull().orEmpty(), "", a.images.firstOrNull()), a.trail) }
    var who by remember(a.sellerUrl) { mutableStateOf<Block.Member?>(null) }; LaunchedEffect(a.sellerUrl) { a.sellerUrl?.let { u -> runCatching { who = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Parse.flat(Parse.blocks(Parse.main(Net.get(u).doc))).filterIsInstance<Block.Member>().firstOrNull() } } } }
    // التفاعل والتعليقات، والأقسام التي يتبعها الإعلان
    val num = Parse.param(p.url, "id")?.toIntOrNull() ?: a.id; var so by remember(num) { mutableStateOf<Social?>(null) }; LaunchedEffect(num, Store.logged) { if (num > 0) Social.of(num)?.let { so = it } }; var typing by remember(num) { mutableStateOf(false) }; var reply by remember(num) { mutableStateOf<Remark?>(null) }; val list = rememberLazyListState(); LaunchedEffect(num) { Money.ask(listOf(num)) }
    val trail = remember(p) { a.trail.filter { Parse.param(it.url, "cat") != null || Parse.param(it.url, "id") != null } }; val town = remember(p) { Parse.main(p.doc).select(".ad-head a[href]").firstOrNull { Parse.param(it.attr("href"), "city") != null }?.attr("href") }
    var tools by remember { mutableStateOf(false) }; if (tools) Parse.param(p.url, "id")?.toIntOrNull()?.let { AdTools(it, a.title, nav) { tools = false } }
    val hint = remember(p) { Smart.priceHint(a.price, a.similar.map { it.price }) }; val scam = remember(p) { Smart.scam(a.desc) }
    val born = Born.full(Born.at[num] ?: 0L); val facts = remember(p, born) { ArrayList<Triple<String, String, Boolean>>().apply { fun f(k: String, v: String, hot: Boolean = false) { if (v.isNotBlank()) add(Triple(k, v, hot)) }
        f(L("السعر"), a.price, true); f(L("تاريخ الإعلان"), born.ifBlank { a.meta.firstOrNull { Parse.isDate(it) }.orEmpty() }); f(L("رقم الإعلان"), a.meta.firstOrNull { it.startsWith("#") }?.drop(1).orEmpty())
        f(L("القسم"), a.trail.drop(1).joinToString(if (Lang.tr) " › " else " ‹ ") { it.label }); a.specs.forEach { (k, v) -> f(k, v) }
        f(L("المحافظة"), a.meta.firstOrNull { !Parse.isDate(it) && !it.startsWith("#") && it.any { c -> c.isLetter() } }?.let { placeOf(it) }.orEmpty()); f(L("المشاهدات"), a.meta.firstOrNull { it.matches(Regex("[\\d,.]+")) }.orEmpty()) } }
    val spot = a.meta.firstOrNull { Geo.startOf(it) != null }.orEmpty(); val land = Geo.startOf(spot)?.let { flagOf(it.iso) }.orEmpty()
    Column(Modifier.imePadding()) { TitleBar(L("تفاصيل الإعلان"), nav) { BarIcon(Icons.Filled.Share, L("مشاركة")) { nav.share(a.title + " — " + Money.show(num, a.price, ""), url) }
            if (Store.admin && Parse.param(p.url, "id") != null) BarIcon(Icons.Filled.AdminPanelSettings, L("أدوات المدير"), Color(0xFFE2BD63)) { tools = true }
            if (Store.logged && a.favForm != null) BarIcon(if (a.isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, L("المفضلة"), if (a.isFav) Color(0xFFFF6B6B) else pal.onBrand) { val f = a.favForm; nav.scope.launch { runCatching { val r = Net.post(f.action, f.hidden); nav.say(Parse.flash(r.doc)?.first ?: L("تم")) }.onFailure { nav.say(L("تعذّر الاتصال"), true) }; nav.load(s, true) } } }
        LazyColumn(Modifier.weight(1f), list, contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            item { if (a.images.isEmpty()) Pic(null, Modifier.fillMaxWidth().aspectRatio(1.9f)) else Box { Photos(a.images, photoRatio(), ps) { full = it }; FlagOn(spot, Modifier.align(Alignment.TopCenter).padding(top = 13.dp), 25) } }
            val m = Modifier.padding(horizontal = 14.dp).fillMaxWidth()
            if (a.alert.isNotBlank()) item { Box(m) { Note(a.alert) } }
            item { Panel(m) { if (trail.isNotEmpty()) { Trail(trail, nav); Spacer(Modifier.height(7.dp)) }; T(a.title, size = 19, w = FontWeight.ExtraBold); val (main, other) = Money.rows(num, a.price); FitT(main, size = 23, w = FontWeight.ExtraBold, c = pal.accent); other.firstOrNull { it.first == L("كتبه البائع") }?.let { T(it.first + ": " + it.second, size = 14, w = FontWeight.Medium, c = pal.muted) }
                if (other.isNotEmpty()) FlowRow(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { other.filter { it.first != L("بالليرة القديمة") && it.first != L("كتبه البائع") }.forEach { Pill(it.second, pal.gold) } }
                val since = a.meta.firstOrNull { Parse.isDate(it) }.orEmpty(); if (born.isNotBlank() || since.isNotBlank()) Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.CalendarMonth, null, Modifier.size(21.dp), tint = pal.gold); Spacer(Modifier.width(7.dp)); Column { FitT(L("نُشر: %s").format(born.ifBlank { since }), size = 15, w = FontWeight.Bold); if (born.isNotBlank() && since.isNotBlank() && !since.contains("-")) T(since, size = 13, c = pal.muted, max = 1) } }
                if (land.isNotEmpty()) Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Emo(land, 18); Spacer(Modifier.width(8.dp)); T(placeOf(spot), size = 15, w = FontWeight.Bold, max = 1) }
                so?.let { x -> val at = 3 + (if (a.alert.isNotBlank()) 1 else 0) + (if (a.sellerUrl != null) 1 else 0) + (if (scam) 1 else 0); Row(Modifier.clip(CircleShape).clickable { nav.scope.launch { list.animateScrollToItem(at) } }.padding(vertical = 5.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    if (x.rates > 0) T("★ ${x.avg} (${x.rates})", size = 15, w = FontWeight.Bold, c = Color(0xFFA9741A), max = 1); T((Social.face(x.kinds.firstOrNull() ?: 1) ?: "👍") + " ${x.likes}", size = 15, w = FontWeight.Bold, max = 1); T("💬 ${x.items.size}", size = 15, w = FontWeight.Bold, max = 1) } }
                UrgentRow(num, nav)
                hint?.let { (t, k) -> Spacer(Modifier.height(4.dp)); Pill((if (k < 0) "👍 " else if (k > 0) "⚠️ " else "✓ ") + t, if (k < 0) Color(0xFF1E8E4E) else if (k > 0) Color(0xFFB7791F) else pal.gold) } } }
            if (a.sellerUrl != null) item { Box(m) { MemberCover(a.seller.ifBlank { who?.name.orEmpty() }, who?.img, online(who), a.sellerInfo, who?.verified == true, true) { nav.open(a.sellerUrl) } } }
            if (scam) item { Box(m) { Note(L("في نص هذا الإعلان عبارة عن تحويل أو دفع مسبق. لا تدفع شيئاً قبل أن ترى السلعة بنفسك."), "err") } }
            item { Column(m, Arrangement.spacedBy(11.dp)) { AdTabs(listOf(L("معلومات الإعلان"), L("الوصف"), L("الموقع")), tab) { tab = it }
                val sh = RoundedCornerShape(18.dp); Column(Modifier.fillMaxWidth().shadow(5.dp, sh, ambientColor = pal.brandDark, spotColor = pal.brandDark).clip(sh).background(pal.card).border(1.dp, GoldSoft, sh)) { when (tab) {
                    0 -> { val pr = Money.rows(num, a.price); Facts(facts.flatMap { x -> if (x.third) listOf(Triple(x.first, pr.first, true)) + pr.second.map { Triple(it.first, it.second, false) } else listOf(x) }, land) { k -> when (k) { L("القسم") -> trail; L("المحافظة") -> town?.let { t -> listOf(Link(t, facts.firstOrNull { it.first == k }?.second.orEmpty())) }.orEmpty(); else -> emptyList() }.takeIf { it.isNotEmpty() }?.let { x -> { Trail(x, nav, end = true) } } }; a.feats.forEach { (h, l) -> HorizontalDivider(color = pal.line); Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { T(h, size = 14, w = FontWeight.Bold); FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { l.forEach { Pill("✓ $it", pal.gold) } } } } }
                    1 -> SelectionContainer { T(a.desc.ifBlank { L("لم يكتب المعلن وصفاً") }, Modifier.fillMaxWidth().padding(14.dp), 16, c = if (a.desc.isBlank()) pal.muted else pal.ink) }
                    else -> Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { T("📍 " + a.place.ifBlank { a.meta.firstOrNull().orEmpty().let { placeOf(it) } }, size = 16, w = FontWeight.Medium)
                        if (a.lat != null) { T(L("الموقع تقريبي حفاظاً على خصوصية المعلن"), size = 13, c = pal.muted); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MainBtn(L("الخريطة"), Modifier.weight(1f), Icons.Filled.Map, true) { nav.external("geo:${a.lat},${a.lng}?q=${a.lat},${a.lng}") }; MainBtn(L("إعلانات قريبة"), Modifier.weight(1f), Icons.Filled.NearMe, true) { nav.open("index.php?p=near&lat=${a.lat}&lng=${a.lng}") } } } } } } } }
            so?.let { x -> item { Box(m) { SocialBox(num, x, nav, { reply = it; typing = true }) { so = it } } } }
            item { Box(m) { Note(L("لا تحوّل أي مبلغ قبل معاينة السلعة، وقابل البائع في مكان عام."), "warn") } }
            if (a.report != null) item { TextButton({ rep = true }, m) { T(L("🚩 إبلاغ عن هذا الإعلان"), size = 14, c = pal.muted) } }
            if (a.similar.isNotEmpty()) item { Column(m) { Head(L("إعلانات مشابهة")); CardStrip(a.similar, nav) } }
        }
        val sx = so; if (typing && sx != null) Composer(num, sx, reply, nav, { typing = false; reply = null }) { so = it }
        else if (!WindowInsets.isImeVisible && (a.tel != null || a.wa != null || a.chat != null)) Row(Modifier.fillMaxWidth().background(pal.card).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            a.tel?.let { t -> MainBtn(L("اتصال"), Modifier.weight(1f), Icons.Filled.Call) { nav.open(t) } }; a.wa?.let { w -> MainBtn(L("واتساب"), Modifier.weight(1f), Icons.Filled.Whatsapp, true) { nav.open(w) } }; a.chat?.let { c -> MainBtn(L("راسله"), Modifier.weight(1f), Icons.Filled.Chat, a.tel != null) { nav.open(c) } } }
    }
    full?.let { f -> Gallery(a.images, f, a.title, a.tel?.let { t -> { nav.open(t) } }, a.wa?.let { w -> { nav.open(w) } }) { i -> full = null; nav.scope.launch { ps.scrollToPage(i) } } }
    if (rep && a.report != null) { val st = remember { FormState(a.report) }; Dialog({ rep = false }) { Column(Modifier.clip(RoundedCornerShape(22.dp)).background(pal.bg).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { T(L("إبلاغ عن الإعلان"), size = 18, w = FontWeight.ExtraBold); FormView(st, s.busy) { nav.send(s, st.spec, st.pairs(it)) { rep = false } } } } }
}

// ======================== بطاقة البائع ومبيعاته ========================
@Composable fun SellerScreen(s: Screen, p: Page, nav: Nav) {
    val bl = remember(p) { Parse.flat(Parse.blocks(Parse.main(p.doc))) }; val m = bl.filterIsInstance<Block.Member>().firstOrNull() ?: return PageScreen(s, p, "seller", nav); val id = Parse.param(p.url, "id").orEmpty()
    val all = remember(bl) { bl.filterIsInstance<Block.Cards>().flatMap { it.cards } }; val now = Store.here(all); var sales by remember(id) { mutableStateOf<Sales.Info?>(null) }; var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(id) { sales = Sales.of(id) }; SideEffect { Known.add(all + sales?.items.orEmpty()) }; LaunchedEffect(now.map { it.id }) { Extra.ask(now.map { it.id }) }
    fun v(vararg k: String) = m.rows.firstOrNull { Smart.norm(it.label) in k.map { x -> Smart.norm(x) } }
    val nRow = v("الإعلانات المنشورة", "Yayındaki ilanlar"); val rRow = v("التقييم", "Puan"); val land = v("البلد", "الدولة", "Ülke"); val prov = v("المحافظة", "İl"); val since = v("تاريخ التسجيل", "Kayıt tarihi"); val st = v("الحالة", "Durum")
    val rate = now.firstNotNullOfOrNull { Extra.of(it.id) }?.takeIf { it.n > 0 }?.avg?.toString() ?: rRow?.value?.let { Regex("(\\d(?:[.,]\\d+)?)\\s*(?:من|/|üzerinden)\\s*5").find(it)?.groupValues?.get(1) }
    val sold = sales?.items?.let { Store.here(it) }.orEmpty(); val nSold = sales?.let { if (sold.size == it.items.size) it.total else sold.size }; val nNow = if (now.size == all.size) nRow?.value?.filter { it.isDigit() }?.toIntOrNull() ?: now.size else now.size
    val clash = Geo.clash(land?.value.orEmpty(), prov?.value.orEmpty())
    val hasRate = bl.any { it is Block.Form && isRate(it.form) }; val rest = bl.filter { !(hasRate && it is Block.Txt && myRate(it.text) > 0) && it !is Block.Member && it !is Block.Cards && it !is Block.Head && it !is Block.Empty }
    val num = v("رقم العضو", "Üye no", "Üye numarası"); val bio = v("نبذة", "نبذة عنك", "نبذة عني", "Hakkında", "Hakkımda"); var info by remember(id) { mutableStateOf<MemberInfo?>(null) }; LaunchedEffect(id, Store.tick) { if (id.isNotBlank()) { MemberInfo.see(id); info = MemberInfo.of(id) } }
    val mine = Store.logged && Parse.param(ProfileSave.mine.ifBlank { Store.sp.getString("my_page", "").orEmpty() }, "id") == id; val iso = (clash ?: Geo.byName(land?.value.orEmpty()))?.iso.orEmpty(); val lname = clash?.name ?: land?.value.orEmpty(); val votes = now.firstNotNullOfOrNull { Extra.of(it.id) }?.n ?: rRow?.value?.let { Regex("\\((\\d+)").find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: 0; val m1 = Modifier.padding(horizontal = 14.dp)
    Column { TitleBar(if (m.verified) L("بطاقة العضو المعتمد") else L("بطاقة العضو"), nav, L("الهوية والتوثيق الرقمي")) { if (mine || Store.admin && id.isNotBlank()) { val r = RoundedCornerShape(12.dp); Box(Modifier.padding(horizontal = 8.dp).size(44.dp).clip(r).background(Color(0x33FFFFFF)).border(1.5.dp, GoldLine, r).clickable { nav.open(if (mine) "index.php?p=profile" else "app:member?id=$id") }, Alignment.Center) { Icon(Icons.Filled.Edit, L("تعديل بيانات العضو"), Modifier.size(24.dp), tint = Color(0xFFF6DC93)) } } }; Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { MemberHero(m, num?.value ?: id, online(m), listOf(prov?.value.orEmpty(), lname).filter { x -> x.any { it.isLetter() } }.joinToString(if (Lang.tr) ", " else "، "), iso, info?.rank.orEmpty(), m.role.contains("المدير")) }
        item { MemberStats(nNow, nSold, rate, votes, m1) }
        if (mine) item { MyDevice(m1) } else if (Store.admin && id.isNotBlank()) { item { Box(m1) { PermRow(id, nav) } }; item { Box(m1) { MemberDevices(id) } } }
        item { MemberFacts(m.rows.filter { it !in listOfNotNull(nRow, rRow, land, prov, st, num, bio, since) && it.value.isNotBlank() }, lname, iso, prov?.value.orEmpty(), num?.value ?: id, since?.value?.substringBefore("،")?.substringBefore(",")?.trim().orEmpty(), bio?.value.orEmpty(), info, mine, nav, m1) }
        items(rest) { Box(m1) { BlockView(it, s, p, nav) } }
        item { Column(m1, Arrangement.spacedBy(9.dp)) { T(L("عروض وإعلانات العضو"), size = 19, w = FontWeight.ExtraBold); MemberTabs(listOfNotNull(L("معروض الآن (%s)").format(nNow), nSold?.let { L("مبيعاته السابقة (%s)").format(it) }), if (nSold == null) 0 else tab, Modifier) { tab = it } } }
        val list = if (tab == 1 && nSold != null) sold else now
        items(list, key = { "${tab}_${it.id}" }) { Box(m1) { AdWide(it, nav, tab == 1 && nSold != null) } }
        if (list.isEmpty()) item { Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) { T("🏷️", size = 54, max = 1); T(if (tab == 1 && nSold != null) L("لم يبع شيئاً بعد") else L("لا توجد إعلانات معروضة حالياً"), size = 18, w = FontWeight.ExtraBold, align = TextAlign.Center); if (tab == 0) T(L("سيتم عرض إعلانات العضو هنا فور نشرها"), size = 14, c = pal.muted, align = TextAlign.Center) } }
    } } }
}
