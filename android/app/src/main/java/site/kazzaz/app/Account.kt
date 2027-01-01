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
    val out = remember(p) { all.filterIsInstance<Block.Form>().firstOrNull { it.form.action.contains("p=logout") }?.form }
    fun row(pg: String, t: String? = null) = rows.firstOrNull { Parse.page(it.url) == pg && Parse.param(it.url, "t") == t }
    fun num(pg: String) = row(pg)?.badge?.filter { it.isDigit() }?.ifBlank { null }
    var ads by remember { mutableStateOf<List<MyAd>?>(null) }; var whole by remember { mutableStateOf(false) }; var open by rememberSaveable { mutableStateOf(true) }; var ask by remember { mutableStateOf(false) }
    LaunchedEffect(p, Store.tick) { runCatching { val d = Net.get("index.php?p=my-ads").doc; whole = Parse.nextPage(d) == null; ads = Parse.myAds(d); Money.ask(ads.orEmpty().mapNotNull { Parse.param(it.url, "id")?.toIntOrNull() }) } }
    val bell = num("notifications"); val nMsg = num("messages") ?: "0"; val nFav = num("favorites") ?: "0"; val nAds = if (whole && ads != null) "${ads!!.size}" else num("my-ads") ?: "${ads?.size ?: 0}"
    val admin = rows.filter { it.url.contains("admin.php") }.distinctBy { it.url }
    var visits by remember { mutableStateOf<Stats?>(null) }; LaunchedEffect(p, admin.isNotEmpty()) { if (admin.isNotEmpty()) visits = Stats.load() }
    val used = setOf("my-ads", "post", "favorites", "messages", "notifications", "seller", "contact", "account", "logout", "lang", "theme")
    val rest = rows.filter { r -> !r.url.contains("admin.php") && r.lines.firstOrNull()?.any { it.isLetter() } == true && !(Parse.page(r.url) in used) && !(Parse.page(r.url) == "profile" && Parse.param(r.url, "t") == null) && !(Parse.page(r.url) == "page") && Net.internal(r.url) && Parse.page(r.url).isNotBlank() }.distinctBy { it.url }
    Column {
        Column(Modifier.fillMaxWidth().brandBg().statusBarsPadding()) { Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp)) {
            if (nav.canBack) IconButton({ nav.back() }, Modifier.align(Alignment.CenterStart)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, L("رجوع"), tint = pal.onBrand) }
            T(L("حسابي"), Modifier.align(Alignment.Center), 20, FontWeight.ExtraBold, pal.onBrand)
            Box(Modifier.align(Alignment.CenterEnd)) { IconButton({ nav.open("index.php?p=notifications") }) { BadgedBox({ if (bell != null && bell != "0") Badge(containerColor = Color(0xFFD8202A), contentColor = Color.White) { Text(bell) } }) { Icon(Icons.Outlined.Notifications, L("الإشعارات"), tint = pal.onBrand) } } }
        }; Box(Modifier.fillMaxWidth().height(2.dp).background(GoldLine)) }
        Refresh(s, nav) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            all.filterIsInstance<Block.Alert>().filter { it.kind != "ok" }.forEach { a -> item { Note(a.text, a.kind) } }
            item { MemberCard(m, rows.firstOrNull { Parse.page(it.url) == "seller" }?.url, nav) }
            item { T(L("ملخص الحساب"), Modifier.padding(bottom = 7.dp), 17, FontWeight.ExtraBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat(Icons.Outlined.Visibility, L("المشاهدات"), ads?.let { l -> "%,d".format(java.util.Locale.US, l.sumOf { it.views }) } ?: "…", G) { nav.open("index.php?p=my-ads") }
                    Stat(Icons.Outlined.Sms, L("الرسائل"), nMsg, G) { nav.open(Nav.MESSAGES) }
                    Stat(Icons.Filled.Star, L("المفضلة"), nFav, G) { nav.open("index.php?p=favorites") }
                    Stat(Icons.Outlined.Sell, L("إعلاناتي"), nAds, pal.accent) { nav.open("index.php?p=my-ads") } } }
            item { Group(L("إدارة الإعلانات")) {
                Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.Description, null, tint = pal.ink); Spacer(Modifier.width(11.dp)); T(L("إعلاناتي (%s)").format(nAds), Modifier.weight(1f), 16, FontWeight.Medium); Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = pal.muted) }
                if (open) { ads?.take(3)?.forEach { a -> Row(Modifier.fillMaxWidth().clickable { nav.open(a.url) }.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Pic(a.img, Modifier.size(64.dp, 52.dp).clip(RoundedCornerShape(10.dp))); Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) { T(a.title, size = 15, w = FontWeight.Medium, max = 1); T(Money.show(Parse.param(a.url, "id")?.toIntOrNull() ?: 0, a.price, ""), size = 15, w = FontWeight.Bold, c = pal.accent, max = 1) }; if (a.status.isNotBlank()) Pill(a.status, if (a.live) Color(0xFF1E8E4E) else G) } }
                    if (ads?.isEmpty() == true) T(L("لم تنشر أي إعلان بعد"), Modifier.padding(horizontal = 14.dp, vertical = 8.dp), 14, c = pal.muted)
                    if ((ads?.size ?: 0) > 0) T(L("تعديل وإدارة كل إعلاناتي ‹"), Modifier.fillMaxWidth().clickable { nav.open("index.php?p=my-ads") }.padding(12.dp), 14, FontWeight.Bold, pal.accent, align = TextAlign.Center) }
                Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp).fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).background(GoldLine).clickable { nav.tab(Nav.POST) }, Arrangement.Center, Alignment.CenterVertically) { Icon(Icons.Filled.Add, null, tint = Color(0xFF1C1606)); Spacer(Modifier.width(8.dp)); T(L("إضافة إعلان جديد"), size = 16, w = FontWeight.Bold, c = Color(0xFF1C1606)) } } }
            item { Group(L("المفضلة والتواصل")) { Lines(nav, listOf(Entry(Icons.Outlined.FavoriteBorder, L("الإعلانات المفضلة"), nFav, "index.php?p=favorites"), Entry(Icons.Outlined.Sms, L("المحادثات والرسائل"), nMsg, Nav.MESSAGES),
                Entry(Icons.Outlined.Search, L("البحوث المحفوظة"), "", "index.php?p=favorites&t=searches"), Entry(Icons.Outlined.Storefront, L("البائعون المفضلون"), "", "index.php?p=favorites&t=sellers"), Entry(Icons.Outlined.NotificationsActive, L("تنبيهات البحث"), if (Store.alarms.isEmpty()) "" else "${Store.alarms.size}", "app:alarms"))) } }
            if (admin.isNotEmpty()) item { Group(L("إدارة الموقع")) { Lines(nav, listOfNotNull(visits?.apps?.let { Entry(Icons.Outlined.PhoneAndroid, L("مستخدمو التطبيق: %s").format("%,d".format(java.util.Locale.US, it.total)), "", "app:stats") }, Entry(Icons.Outlined.QueryStats, visits?.let { L("زوار اليوم: %1\$s · الآن: %2\$s").format(it.today, it.online) } ?: L("زوار اليوم"), "", "app:stats"), Entry(Icons.Outlined.NotificationsActive, L("تنبيه دخول الزوار"), "", "app:bell"), Entry(Icons.Outlined.Visibility, L("الأكثر مشاهدة ومن شاهدها"), "", "app:seen"), Entry(Icons.Outlined.SystemUpdateAlt, L("مركز التحديثات"), if (Center.now?.new != null) "1" else "", "app:center"), Entry(Icons.Outlined.MilitaryTech, L("صلاحيات الأعضاء"), "", "app:perms"), Entry(Icons.Outlined.CurrencyExchange, L("أسعار الصرف"), "", "app:rates"), Entry(Icons.Outlined.Translate, L("اللغة الإنكليزية"), "", "app:lang"), Entry(Icons.Outlined.TravelExplore, L("محركات البحث"), "", "app:seo"), Entry(Icons.Outlined.ManageAccounts, L("تعديل الأعضاء"), "", "app:members")) + admin.map { Entry(if (it.url.contains("reports")) Icons.Outlined.Flag else if (it.url.contains("pending")) Icons.Outlined.HourglassEmpty else Icons.Outlined.AdminPanelSettings, it.lines.first(), it.badge.filter { c -> c.isDigit() }, it.url) } + Entry(Icons.Outlined.Key, L("إعداد الدخول عبر فيسبوك"), "", Net.BASE + "oauth-facebook.php?setup=1") + Entry(Icons.Outlined.Category, L("إضافة الأقسام الفرعية الجاهزة"), "", Net.BASE + "add-cats.php")) } }
            item { Group(L("الإعدادات")) { Lines(nav, listOf(Entry(Icons.Outlined.Person, L("الملف الشخصي"), "", "index.php?p=profile")) + rest.map { r -> val pg = Parse.page(r.url); Entry(when { r.url.contains("security") -> Icons.Outlined.Lock; pg.contains("delete") -> Icons.Outlined.DeleteOutline; pg.contains("store") -> Icons.Outlined.Storefront; pg.contains("verify") -> Icons.Outlined.VerifiedUser; else -> Icons.Outlined.Tune }, r.lines.first(), r.badge.filter { it.isDigit() }, r.url) }
                .sortedBy { it.url.contains("delete") } + Entry(Icons.Outlined.History, L("شاهدتها مؤخراً"), "", "app:recent") + Entry(Icons.Outlined.Settings, L("المظهر واللغة وإعدادات التطبيق"), "", "app:settings")) } }
            item { Group(L("الدعم والمساعدة")) { Lines(nav, listOf(Entry(Icons.Outlined.HeadsetMic, L("مركز الدعم وتواصل معنا"), "", "index.php?p=contact"), Entry(Icons.Outlined.Shield, L("نصائح الأمان"), "", "index.php?p=page&slug=safety"))) } }
            if (out != null) item { Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), Alignment.Center) { Button({ ask = true }, enabled = !s.busy, shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC22A2E), contentColor = Color.White), contentPadding = PaddingValues(horizontal = 26.dp, vertical = 12.dp)) { Icon(Icons.AutoMirrored.Filled.Logout, null, Modifier.size(20.dp)); Spacer(Modifier.width(9.dp)); T(L("تسجيل الخروج"), size = 16, w = FontWeight.Bold, c = Color.White) } } }
        } }
    }
    if (ask && out != null) Confirm(L("هل أنت متأكد من تسجيل الخروج من حسابك؟"), { ask = false }) { ask = false; nav.send(s, out, out.hidden) }
}

@Composable private fun MemberCard(m: Block.Member, page: String?, nav: Nav) { val sh = RoundedCornerShape(18.dp); val p = pal
    fun v(vararg k: String) = m.rows.firstOrNull { r -> val l = Smart.norm(r.label); k.any { x -> val n = Smart.norm(x); if (n.length < 4) l == n || l.startsWith("$n ") else l.contains(n) } }?.value.orEmpty()
    val rate = Regex("(\\d(?:[.,]\\d+)?)\\s*(?:من|/|üzerinden)\\s*5").find(v("التقييم", "Puan", "Değerlendirme"))?.groupValues?.get(1)?.replace(',', '.')?.toFloatOrNull()
    Column(Modifier.fillMaxWidth().shadow(4.dp, sh).clip(sh).background(p.card).drawBehind { stars(G.copy(alpha = .16f), 58.dp) }.border(2.dp, GoldLine, sh).padding(14.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Row { Box { Box(Modifier.border(2.5.dp, GoldLine, CircleShape).padding(4.dp)) { Avatar(m.name, m.img, 74) }
                Box(Modifier.align(Alignment.TopStart).padding(5.dp).size(16.dp).clip(CircleShape).background(p.card).padding(2.5.dp).clip(CircleShape).background(Color(0xFF2FB457)))
                if (m.verified) Icon(Icons.Filled.Verified, L("موثّق"), Modifier.align(Alignment.BottomStart).size(25.dp).clip(CircleShape).background(p.card), tint = G) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) { T(m.name, size = 20, w = FontWeight.ExtraBold, max = 2)
                Row(verticalAlignment = Alignment.CenterVertically) { repeat(5) { i -> Icon(if (rate != null && i < Math.round(rate)) Icons.Filled.Star else Icons.Filled.StarBorder, null, Modifier.size(19.dp), tint = G) }; Spacer(Modifier.width(6.dp)); T(if (rate == null) L("لا تقييمات بعد") else "$rate", size = 12, c = p.muted) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { if (m.verified) Pill(L("✔ عضو موثّق"), p.gold); if (m.role.isNotBlank() && m.role !in setOf("عضو", "Üye")) Pill(m.role, p.accent) }
                listOf(v("رقم العضو", "Üye no", "Üye numarası", "Üyelik no").let { if (it.isBlank()) "" else L("رقم العضوية: %s").format(it) }, v("تاريخ التسجيل", "Kayıt", "Üyelik tarihi").let { if (it.isBlank()) "" else L("منذ %s").format(it.substringBefore("،").substringBefore(",").trim()) }).filter { it.isNotBlank() }.joinToString(" · ").let { if (it.isNotBlank()) T(it, size = 13, c = p.muted) }
                val clash = Geo.clash(v("البلد", "Ülke"), v("المحافظة", "İl", "Şehir", "Vilayet"))
                listOf(clash?.name ?: v("البلد", "Ülke"), v("المحافظة", "İl", "Şehir", "Vilayet")).filter { it.isNotBlank() }.joinToString(" · ").let { if (it.isNotBlank()) T("📍 $it", size = 13, c = p.muted) }
                if (clash != null) T(L("البلد المسجّل في ملفك «%s» لا يطابق مدينتك. اضغط لتصحيحه").format(v("البلد", "Ülke")), Modifier.clickable { nav.open("index.php?p=profile") }, 12, FontWeight.Medium, Color(0xFFB3261E))
                v("اسم الدخول", "Kullanıcı", "Giriş adı", "E-posta").let { if (it.isNotBlank()) T(it, size = 12, c = p.muted, max = 1) } } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { @Composable fun RowScope.B(i: ImageVector, t: String, u: String) { val b = RoundedCornerShape(12.dp); Row(Modifier.weight(1f).height(44.dp).clip(b).background(p.card).border(1.2.dp, G, b).clickable { nav.open(u) }, Arrangement.Center, Alignment.CenterVertically) { Icon(i, null, Modifier.size(20.dp), tint = G); Spacer(Modifier.width(8.dp)); FitT(t, size = 14, w = FontWeight.Bold) } }
            if (page != null) B(Icons.Outlined.Visibility, L("عرض صفحتي"), page); B(Icons.Outlined.Edit, L("تعديل بياناتي"), "index.php?p=profile") } }
}
@Composable private fun RowScope.Stat(i: ImageVector, t: String, n: String, c: Color, onClick: () -> Unit) { val sh = RoundedCornerShape(14.dp)
    Column(Modifier.weight(1f).clip(sh).background(pal.card).border(1.2.dp, G, sh).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(i, null, Modifier.size(26.dp), tint = c); FitT(t, size = 12, c = pal.muted); FitT(n, size = 18, w = FontWeight.ExtraBold, c = pal.accent) } }
@Composable private fun Group(t: String, content: @Composable ColumnScope.() -> Unit) { val sh = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(sh).background(pal.card).border(1.2.dp, G, sh)) {
        Box(Modifier.fillMaxWidth().clipToBounds().background(Brush.horizontalGradient(listOf(G.copy(alpha = .34f), G.copy(alpha = .14f)))).drawBehind { stars(G.copy(alpha = .28f), 40.dp) }.padding(horizontal = 14.dp, vertical = 9.dp)) { T(t, size = 16, w = FontWeight.ExtraBold) }
        HorizontalDivider(color = G.copy(alpha = .7f)); content() } }
@Composable private fun Lines(nav: Nav, l: List<Entry>) = l.forEachIndexed { i, e -> if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = G.copy(alpha = .3f))
    Row(Modifier.fillMaxWidth().clickable { nav.open(e.url) }.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) { Icon(e.icon, null, Modifier.size(24.dp), tint = pal.ink); Spacer(Modifier.width(12.dp)); T(e.label + if (e.n.isNotBlank() && e.n != "0") " (${e.n})" else "", Modifier.weight(1f), 16, FontWeight.Medium); Icon(Fwd, null, tint = pal.muted) } }
