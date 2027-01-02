package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val G = Color(0xFFC9A24A)
private class Entry(val icon: ImageVector, val label: String, val n: String, val url: String)

/** لوحة تحكم العضو */
@Composable fun AccountScreen(s: Screen, p: Page, nav: Nav) {
    val all = remember(p) { Parse.flat(Parse.blocks(Parse.main(p.doc))) }; val rows = remember(p) { all.filterIsInstance<Block.Row>() + all.filterIsInstance<Block.Btn>().map { Block.Row(it.url, listOf(it.label), "", null, "") } }
    val m = remember(p) { all.filterIsInstance<Block.Member>().firstOrNull() ?: all.filterIsInstance<Block.User>().firstOrNull()?.let { Block.Member(it.name, "", it.img, emptyList()) } } ?: return PageScreen(s, p, "account", nav)
    LaunchedEffect(rows) { rows.firstOrNull { Parse.page(it.url) == "seller" }?.url?.let { ProfileSave.mine = it; Store.sp.edit().putString("my_page", it).apply() } }
    LaunchedEffect(m.img) { Mood.face(m.img) }
    val out = remember(p) { all.filterIsInstance<Block.Form>().firstOrNull { it.form.action.contains("p=logout") }?.form }
    fun row(pg: String, t: String? = null) = rows.firstOrNull { Parse.page(it.url) == pg && Parse.param(it.url, "t") == t }
    fun num(pg: String) = row(pg)?.badge?.filter { it.isDigit() }?.ifBlank { null }
    var ads by remember { mutableStateOf<List<MyAd>?>(null) }; var whole by remember { mutableStateOf(false) }; var ask by remember { mutableStateOf(false) }
    LaunchedEffect(p, Store.tick) { runCatching { val d = Net.get("index.php?p=my-ads").doc; whole = Parse.nextPage(d) == null; ads = Parse.myAds(d); Money.ask(ads.orEmpty().mapNotNull { Parse.param(it.url, "id")?.toIntOrNull() }) } }
    val bell = num("notifications"); val nMsg = num("messages") ?: "0"; val nFav = num("favorites") ?: "0"; val nAds = if (whole && ads != null) "${ads!!.size}" else num("my-ads") ?: "${ads?.size ?: 0}"
    val admin = rows.filter { it.url.contains("admin.php") }.distinctBy { it.url }
    var visits by remember { mutableStateOf<Stats?>(null) }; LaunchedEffect(p, admin.isNotEmpty()) { if (admin.isNotEmpty()) visits = Stats.load() }
    val used = setOf("my-ads", "post", "favorites", "messages", "notifications", "seller", "contact", "account", "logout", "lang", "theme")
    val rest = rows.filter { r -> !r.url.contains("admin.php") && r.lines.firstOrNull()?.any { it.isLetter() } == true && !(Parse.page(r.url) in used) && !(Parse.page(r.url) == "profile" && Parse.param(r.url, "t") == null) && !(Parse.page(r.url) == "page") && Net.internal(r.url) && Parse.page(r.url).isNotBlank() }.distinctBy { it.url }
    val slim = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp / it.fontScale } < 350
    Column {
        Column(Modifier.fillMaxWidth().brandBg().statusBarsPadding()) { Row(Modifier.fillMaxWidth().height(82.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), Alignment.CenterStart) { val r = RoundedCornerShape(11.dp); Row(Modifier.clip(r).background(Color(0x22FFFFFF)).border(1.2.dp, Color(0x99D9A25C), r).clickable { nav.open("app:settings") }.heightIn(min = 40.dp).padding(start = 9.dp, end = 3.dp), verticalAlignment = Alignment.CenterVertically) { Emo(Geo.pick?.let { flagOf(it.iso) } ?: "🌍", 17); Spacer(Modifier.width(6.dp)); FitT((if (slim) "" else (Geo.pick?.name ?: L("الكل")) + " • ") + Lang.key.uppercase(), Modifier.weight(1f, false), 14, FontWeight.Bold, pal.onBrand); Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(22.dp), tint = Color(0xFFE2B252)) } }
            Column(Modifier.weight(if (slim) 2f else 1.35f).padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) { FitT(L("حسابي"), size = 25, w = FontWeight.ExtraBold, brush = GoldText); Spacer(Modifier.height(6.dp)); FitT(if (admin.isNotEmpty()) L("لوحة التحكم والخدمات السريعة") else L("إعلاناتك وخدماتك السريعة"), size = 13, w = FontWeight.Medium, c = Color(0xFFE9CF98)) }
            Box(Modifier.weight(1f), Alignment.CenterEnd) { Box(Modifier.size(50.dp).clickable { nav.open("index.php?p=notifications") }, Alignment.Center) { val q = RoundedCornerShape(12.dp); Box(Modifier.size(42.dp).clip(q).background(Color(0x22FFFFFF)).border(1.2.dp, Color(0x99D9A25C), q)); Icon(Icons.Outlined.Notifications, L("الإشعارات"), Modifier.size(25.dp), tint = Color(0xFFE9C876)); if (bell != null && bell != "0") T(bell, Modifier.align(Alignment.TopEnd).clip(CircleShape).background(Color(0xFFF0413E)).padding(horizontal = 6.dp), 11, FontWeight.Bold, Color.White, 1) } }
        }; Box(Modifier.fillMaxWidth().height(3.dp).background(GoldLine)) }
        Refresh(s, nav) { val m1 = Modifier.padding(horizontal = 14.dp); val ca = pal.brand; val cb = pal.brandDark; LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            item { Box(Modifier.fillMaxWidth().drawnOnce { val h = size.height * .66f; val c = 22.dp.toPx(); drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, h - c); quadraticBezierTo(size.width / 2, h + c, 0f, h - c); close() }, Brush.verticalGradient(listOf(ca, cb), 0f, h)) }.padding(start = 14.dp, end = 14.dp, top = 14.dp)) { MemberCard(m, rows.firstOrNull { Parse.page(it.url) == "seller" }?.url, nav) } }
            all.filterIsInstance<Block.Alert>().filter { it.kind != "ok" }.forEach { a -> item { Box(m1) { Note(a.text, a.kind) } } }
            item { Group(L("ملخص الحساب"), m1) { Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
                Stat(Icons.Outlined.Campaign, L("إعلاناتي"), nAds, pal.accent) { nav.open("index.php?p=my-ads") }
                Stat(Icons.Filled.Star, L("المفضلة"), nFav, G) { nav.open("index.php?p=favorites") }
                Stat(Icons.Outlined.Sms, L("الرسائل"), nMsg, pal.accent) { nav.open(Nav.MESSAGES) }
                Stat(Icons.Outlined.Visibility, L("المشاهدات"), ads?.let { l -> "%,d".format(java.util.Locale.US, l.sumOf { it.views }) } ?: "…", pal.accent) { nav.open("index.php?p=my-ads") } } } }
            val boss = admin.isNotEmpty()
            item { Fold("ads", Icons.Outlined.Campaign, L("إدارة الإعلانات"), L("إعلاناتي (%s)").format(nAds), !boss, m1) { Spacer(Modifier.height(6.dp))
                run { ads?.take(3)?.forEach { a -> Row(Modifier.fillMaxWidth().clickable { nav.open(a.url) }.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Pic(a.img, Modifier.size(64.dp, 52.dp).clip(RoundedCornerShape(10.dp))); Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) { T(a.title, size = 15, w = FontWeight.Medium, max = 1); T(Money.show(Parse.param(a.url, "id")?.toIntOrNull() ?: 0, a.price, ""), size = 15, w = FontWeight.Bold, c = pal.accent, max = 1) }; if (a.status.isNotBlank()) Pill(a.status, if (a.live) Color(0xFF1E8E4E) else G) } }
                    if (ads?.isEmpty() == true) T(L("لم تنشر أي إعلان بعد"), Modifier.padding(horizontal = 14.dp).padding(bottom = 6.dp), 15, c = pal.muted)
                    if ((ads?.size ?: 0) > 0) T(L("تعديل وإدارة كل إعلاناتي ‹"), Modifier.fillMaxWidth().clickable { nav.open("index.php?p=my-ads") }.padding(10.dp), 14, FontWeight.Bold, pal.accent, align = TextAlign.Center) }
                GoldBtn(L("إضافة إعلان جديد"), Icons.Filled.Add, Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 13.dp), true) { nav.tab(Nav.POST) } } }
            if (boss) { val top = listOf(Entry(Icons.Outlined.MilitaryTech, L("صلاحيات الأعضاء"), "", "app:perms"), Entry(Icons.Outlined.PhoneAndroid, visits?.apps?.let { L("مستخدمو التطبيق: %s").format("%,d".format(java.util.Locale.US, it.total)) } ?: L("مستخدمو التطبيق"), "", "app:stats"),
                    Entry(Icons.Outlined.Visibility, L("الأكثر مشاهدة ومن شاهدها"), "", "app:seen"), Entry(Icons.Outlined.SystemUpdateAlt, L("مركز التحديثات"), if (Center.now?.new != null) "1" else "", "app:center"), Entry(Icons.Outlined.Settings, L("المظهر واللغة وإعدادات التطبيق"), "", "app:settings"), Entry(Icons.Outlined.ManageAccounts, L("تعديل الأعضاء"), "", "app:members"))
                val more = admin.filter { panelOf(it) }.map { Entry(Icons.Outlined.Dashboard, L("لوحة التحكم"), "", it.url) } + listOf(Entry(Icons.Outlined.QueryStats, visits?.let { L("زوار اليوم: %1\$s · الآن: %2\$s").format(it.today, it.online) } ?: L("زوار اليوم"), "", "app:stats"), Entry(Icons.Outlined.NotificationsActive, L("تنبيه دخول الزوار"), "", "app:bell"), Entry(Icons.Outlined.HowToReg, L("دخول زوار التطبيق"), "", "app:gate"), Entry(Icons.Outlined.EmojiEmotions, L("إدارة المنتدى"), "", "app:mood-admin"), Entry(Icons.Outlined.CurrencyExchange, L("أسعار الصرف"), "", "app:rates"), Entry(Icons.Outlined.Translate, L("اللغة الإنكليزية"), "", "app:lang"), Entry(Icons.Outlined.TravelExplore, L("محركات البحث"), "", "app:seo")) +
                    admin.filter { !panelOf(it) }.map { Entry(if (it.url.contains("reports")) Icons.Outlined.Flag else if (it.url.contains("pending")) Icons.Outlined.HourglassEmpty else Icons.Outlined.AdminPanelSettings, it.lines.first(), it.badge.filter { c -> c.isDigit() }, it.url) } + Entry(Icons.Outlined.Key, L("إعداد الدخول عبر فيسبوك"), "", Net.BASE + "oauth-facebook.php?setup=1") + Entry(Icons.Outlined.Category, L("إضافة الأقسام الفرعية الجاهزة"), "", Net.BASE + "add-cats.php")
                item { Fold("top", Icons.Outlined.MilitaryTech, L("الأكثر استخداماً (إدارة)"), "", true, m1) { Grid(nav, top) } }
                item { Fold("panel", Icons.Outlined.Settings, L("لوحة التحكم والإدارة"), optCount(more.size), false, m1, more.sumOf { it.n.toIntOrNull() ?: 0 }) { Grid(nav, more) } } }
            item { Fold("set", Icons.Outlined.Lock, L("الإعدادات والأمان"), "", !boss, m1) { Grid(nav, listOf(Entry(Icons.Outlined.Person, L("الملف الشخصي"), "", "index.php?p=profile")) + rest.map { r -> val pg = Parse.page(r.url); Entry(when { r.url.contains("security") -> Icons.Outlined.Lock; pg.contains("delete") -> Icons.Outlined.DeleteOutline; pg.contains("store") -> Icons.Outlined.Storefront; pg.contains("verify") -> Icons.Outlined.VerifiedUser; else -> Icons.Outlined.Tune }, r.lines.first(), r.badge.filter { it.isDigit() }, r.url) }
                .sortedBy { it.url.contains("delete") } + Entry(Icons.Outlined.History, L("شاهدتها مؤخراً"), "", "app:recent") + Entry(Icons.Outlined.Settings, L("المظهر واللغة وإعدادات التطبيق"), "", "app:settings")) } }
            item { Fold("fav", Icons.Outlined.Search, L("المفضلة والبحث"), "", false, m1) { Grid(nav, listOf(Entry(Icons.Outlined.Search, L("البحوث المحفوظة"), "", "index.php?p=favorites&t=searches"), Entry(Icons.Outlined.Storefront, L("البائعون المفضلون"), "", "index.php?p=favorites&t=sellers"), Entry(Icons.Outlined.NotificationsActive, L("تنبيهات البحث"), if (Store.alarms.isEmpty()) "" else "${Store.alarms.size}", "app:alarms"))) } }
            item { Fold("help", Icons.Outlined.Forum, L("الدعم والمساعدة"), "", false, m1) { Grid(nav, listOf(Entry(Icons.Outlined.Forum, L("مركز الدعم وتواصل معنا"), "", "index.php?p=contact"), Entry(Icons.Outlined.Shield, L("نصائح الأمان"), "", "index.php?p=page&slug=safety"))) } }
            if (out != null) item { GoldBtn(L("تسجيل الخروج"), Icons.AutoMirrored.Filled.Logout, m1, false) { if (!s.busy) ask = true } }
            item { Row(m1.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { val g = Color(0xFFD9B25C); val y = remember { maxOf(2027, java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)) }; Box(Modifier.width(22.dp).height(1.dp).background(g)); Box(Modifier.weight(1f).padding(horizontal = 8.dp), Alignment.Center) { FitT("\u2066mazaj ${BuildConfig.VERSION_NAME} · © 2026–$y Kazzaz International\u2069", size = 13, w = FontWeight.Medium, c = pal.muted) }; Box(Modifier.width(22.dp).height(1.dp).background(g)) } }
        } }
    }
    if (ask && out != null) Confirm(L("هل أنت متأكد من تسجيل الخروج من حسابك؟"), { ask = false }) { ask = false; nav.send(s, out, out.hidden) }
}

/** رابط لوحة التحكم نفسها، لا البلاغات ولا الإعلانات المنتظرة */
private fun panelOf(r: Block.Row) = r.url.substringAfter("admin.php", "x").let { it.isEmpty() || it == "?" }
@Composable private fun GoldBtn(t: String, i: ImageVector, m: Modifier, gold: Boolean, tap: () -> Unit) { val sh = RoundedCornerShape(13.dp); val p = pal; val c = if (gold) Color(0xFF5E0A17) else Color(0xFFF6D98B)
    Row(m.fillMaxWidth().heightIn(min = 52.dp).shadow(6.dp, sh).clip(sh).background(if (gold) Brush.horizontalGradient(listOf(Color(0xFFC29A45), Color(0xFFF6DC93), Color(0xFFC29A45))) else Brush.verticalGradient(listOf(p.brand, p.brandDark))).border(2.5.dp, GoldLine, sh).clickable(onClick = tap).padding(horizontal = 12.dp), Arrangement.Center, Alignment.CenterVertically) { Icon(i, null, Modifier.size(24.dp), tint = c); Spacer(Modifier.width(9.dp)); FitT(t, size = 18, w = FontWeight.ExtraBold, c = c) } }
/** بطاقة العضو: عنابية بإطار ذهبي، والصورة في طوق ذهبي */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun MemberCard(m: Block.Member, page: String?, nav: Nav) { val sh = RoundedCornerShape(18.dp); val p = pal; val soft = Color(0xFFF1D9D5)
    fun v(vararg k: String) = m.rows.firstOrNull { r -> val l = Smart.norm(r.label); k.any { x -> val n = Smart.norm(x); if (n.length < 4) l == n || l.startsWith("$n ") else l.contains(n) } }?.value.orEmpty()
    val score = v("التقييم", "Puan", "Değerlendirme"); val rate = Regex("(\\d(?:[.,]\\d+)?)\\s*(?:من|/|üzerinden)\\s*5").find(score)?.groupValues?.get(1)?.replace(',', '.')?.toFloatOrNull(); val votes = Regex("\\((\\d+)").find(score)?.groupValues?.get(1)
    Column(Modifier.fillMaxWidth().shadow(9.dp, sh).clip(sh).background(Brush.linearGradient(listOf(if (p === Crimson) Color(0xFF9C2437) else p.brand, p.brand, p.brandDark))).drawBehind { stars(Color.White.copy(alpha = .05f), 58.dp); drawCircle(Color.White.copy(alpha = .05f), size.width * .5f, androidx.compose.ui.geometry.Offset.Zero) }.border(1.8.dp, GoldLine, sh).padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.clickable { nav.open("index.php?p=profile") }) {
                    Box(Modifier.shadow(8.dp, CircleShape, ambientColor = G, spotColor = G).clip(CircleShape).background(p.brandDark).border(4.dp, GoldLine, CircleShape).padding(8.dp).border(2.dp, GoldLine, CircleShape).padding(2.dp)) { Avatar(m.name, m.img, 84) }
                    val r = RoundedCornerShape(9.dp); Box(Modifier.align(Alignment.BottomStart).size(34.dp, 29.dp).clip(r).background(Brush.verticalGradient(listOf(Color(0xFFF6DC93), Color(0xFFC29A45)))).border(1.dp, Color(0xFFFBEBBB), r), Alignment.Center) { Icon(Icons.Filled.PhotoCamera, L("تغيير الصورة"), Modifier.size(19.dp), tint = Color(0xFF5E0A17)) } }
                if (m.verified) { val r = RoundedCornerShape(8.dp); Row(Modifier.clip(r).background(Color(0xFF2C7A3F)).border(1.dp, Color(0xFF6CC58A), r).padding(horizontal = 9.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.CheckCircle, null, Modifier.size(17.dp), tint = Color.White); Spacer(Modifier.width(5.dp)); T(L("موثّق"), size = 14, w = FontWeight.Bold, c = Color.White, max = 1) } } }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) { FitT(m.name, size = 26, w = FontWeight.ExtraBold, brush = GoldText); val r = RoundedCornerShape(8.dp)
                FlowRow(Modifier.clip(r).background(Color(0x33000000)).border(1.2.dp, Color(0x88D0566A), r).padding(horizontal = 9.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) { if (m.role.isNotBlank()) T(m.role, size = 15, w = FontWeight.Bold, c = Color(0xFFF6D98B), max = 1)
                    Row(Modifier.heightIn(min = 22.dp), verticalAlignment = Alignment.CenterVertically) { repeat(5) { i -> Icon(if (rate != null && i < Math.round(rate)) Icons.Filled.Star else Icons.Filled.StarBorder, null, Modifier.size(18.dp), tint = Color(0xFFF3CF7E)) }; if (votes != null) { Spacer(Modifier.width(6.dp)); T(L("(%s تقييم)").format(votes), size = 13, c = soft, max = 1) } } }
                listOf(v("رقم العضو", "Üye no", "Üye numarası", "Üyelik no").let { if (it.isBlank()) "" else L("رقم العضوية: %s").format(it) }, v("تاريخ التسجيل", "Kayıt", "Üyelik tarihi").let { if (it.isBlank()) "" else L("منذ %s").format(it.substringBefore("،").substringBefore(",").trim()) }).filter { it.isNotBlank() }.joinToString(" • ").let { if (it.isNotBlank()) T(it, size = 14, c = soft) }
                val clash = Geo.clash(v("البلد", "Ülke"), v("المحافظة", "İl", "Şehir", "Vilayet"))
                listOf(clash?.name ?: v("البلد", "Ülke"), v("المحافظة", "İl", "Şehir", "Vilayet")).filter { it.isNotBlank() }.joinToString(" - ").let { if (it.isNotBlank()) T("📍 $it", size = 15, c = soft) }
                if (clash != null) T(L("البلد المسجّل في ملفك «%s» لا يطابق مدينتك. اضغط لتصحيحه").format(v("البلد", "Ülke")), Modifier.clickable { nav.open("index.php?p=profile") }, 13, FontWeight.Medium, Color(0xFFFFD08A))
            } }
        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) { @Composable fun RowScope.B(i: ImageVector, t: String, u: String) { val b = RoundedCornerShape(12.dp); Row(Modifier.weight(1f).height(48.dp).shadow(4.dp, b).clip(b).background(Brush.verticalGradient(listOf(Color(0xFFE9D3D0), Color(0xFFFFFBF6)))).border(2.dp, GoldLine, b).clickable { nav.open(u) }.padding(horizontal = 6.dp), Arrangement.Center, Alignment.CenterVertically) { Icon(i, null, Modifier.size(22.dp), tint = Color(0xFF7E1020)); Spacer(Modifier.width(7.dp)); FitT(t, Modifier.weight(1f, false), 16, FontWeight.Bold, Color(0xFF2A1216)) } }
            if (page != null) B(Icons.Outlined.Visibility, L("عرض صفحتي"), page); B(Icons.Outlined.Edit, L("تعديل بياناتي"), "index.php?p=profile") } }
}
@Composable private fun RowScope.Stat(i: ImageVector, t: String, n: String, c: Color, onClick: () -> Unit) { val sh = RoundedCornerShape(12.dp)
    Column(Modifier.weight(1f).shadow(3.dp, sh).clip(sh).background(pal.card).border(1.dp, pal.line, sh).clickable(onClick = onClick).padding(vertical = 9.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(i, null, Modifier.size(25.dp), tint = c); FitT(t, size = 13, c = pal.muted); FitT(n, size = 22, w = FontWeight.ExtraBold, c = pal.accent) } }
@Composable private fun Group(t: String, m: Modifier, content: @Composable ColumnScope.() -> Unit) { val sh = RoundedCornerShape(16.dp); val dark = pal === Gold
    Column(m.fillMaxWidth().shadow(5.dp, sh, ambientColor = Color(0xFF8A6A3A), spotColor = Color(0xFF8A6A3A)).clip(sh).background(Brush.verticalGradient(if (dark) listOf(pal.card, pal.card) else listOf(Color(0xFFFDFBF6), Color(0xFFF7F1E6)))).border(1.2.dp, if (dark) pal.line else Color.White, sh)) { T(t, Modifier.padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 8.dp), 18, FontWeight.ExtraBold); content() } }
/** «11 خياراً» و«5 خيارات» */
fun optCount(n: Int): String = if (Lang.tr) L("(%s خيار)").format(n) else if (n in 3..10) "($n خيارات)" else L("(%s خيار)").format(n).let { if (n > 10) "($n خياراً)" else it }
/** قسم يُفتح ويُطوى، ويتذكر التطبيق حاله */
@Composable private fun Fold(key: String, icon: ImageVector, t: String, hint: String, first: Boolean, m: Modifier, n: Int = 0, body: @Composable ColumnScope.() -> Unit) { val sh = RoundedCornerShape(16.dp); val dark = pal === Gold; val gold = Color(0xFFF0D083)
    var open by remember(key) { mutableStateOf(Store.sp.getBoolean("fold_$key", first)) }
    Column(m.fillMaxWidth().shadow(6.dp, sh).clip(sh).background(Brush.verticalGradient(if (dark) listOf(pal.card, pal.card) else listOf(Color(0xFFFEFDFA), Color(0xFFF8F3E9)))).border(2.5.dp, GoldLine, sh)) {
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(pal.brand, pal.brandDark))).clickable { open = !open; Store.sp.edit().putBoolean("fold_$key", open).apply() }) { Box(Modifier.matchParentSize().padding(5.dp).border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(12.dp)))
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, Modifier.size(28.dp), tint = gold); Spacer(Modifier.width(12.dp)); FitT(t, Modifier.weight(1f), 19, FontWeight.ExtraBold, Color.White)
                if (hint.isNotBlank()) { Spacer(Modifier.width(6.dp)); T(hint, size = 13, w = FontWeight.Medium, c = Color(0xFFDDB871), max = 1) }; if (n > 0) { Spacer(Modifier.width(7.dp)); T(if (n > 99) "99+" else "$n", Modifier.clip(CircleShape).background(Color(0xFFD8202A)).padding(horizontal = 7.dp), 12, FontWeight.Bold, Color.White, 1) }; Spacer(Modifier.width(9.dp))
                val q = RoundedCornerShape(8.dp); Box(Modifier.size(31.dp).clip(q).background(Brush.verticalGradient(listOf(Color(0xFFFBE6A9), Color(0xFFD3A347)))).border(1.dp, Color(0xFFFBEBBB), q), Alignment.Center) { Icon(if (open) Icons.Filled.Remove else Icons.Filled.Add, if (open) L("طيّ القسم") else L("فتح القسم"), Modifier.size(23.dp), tint = Color(0xFF5E0A17)) } } }
        if (open) { Box(Modifier.fillMaxWidth().height(2.5.dp).background(GoldLine)); body() } } }
/** شبكة روابط: ثلاثة أعمدة على الجهاز العريض، واثنان على الهاتف، وواحد مع الخط الكبير */
@Composable private fun Grid(nav: Nav, l: List<Entry>) { val w = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp / it.fontScale.coerceIn(1f, 1.2f) }; val n = if (w >= 760 && l.size % 3 == 0) 3 else if (w >= 330) 2 else 1; val line = if (pal === Gold) pal.line else Color(0xFFE7DAC2)
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 5.dp, bottom = 7.dp)) { val rows = l.chunked(n); rows.forEachIndexed { k, r -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        r.forEach { e -> Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 5.dp)) { Row(Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)).clickable { nav.open(e.url) }.heightIn(min = 54.dp).padding(horizontal = 4.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Icon(e.icon, null, Modifier.size(25.dp), tint = Color(0xFFB98A2C)); Spacer(Modifier.width(9.dp)); T(e.label, Modifier.weight(1f), 15, FontWeight.Bold, max = 2)
            if (e.n.isNotBlank() && e.n != "0") T(e.n, Modifier.clip(CircleShape).background(Color(0xFFD8202A)).padding(horizontal = 7.dp), 12, FontWeight.Bold, Color.White, 1); Icon(Fwd, null, Modifier.size(20.dp), tint = Color(0xFFB98A2C)) }
            if (k < rows.size - 1) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.dp).background(line)) } }
        repeat(n - r.size) { Spacer(Modifier.weight(1f)) } } } } }
