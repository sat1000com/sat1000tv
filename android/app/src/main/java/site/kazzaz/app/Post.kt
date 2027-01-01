@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package site.kazzaz.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

/** إضافة إعلان على أربع خطوات: الصور، القسم، التفاصيل، المكان. الحقول نفسها تأتي من الموقع */
object Wizard {
    /** نموذج الإعلان إن عرفنا حقوله، وإلا تبقى الصفحة المعتادة */
    fun form(l: List<Block>): FormSpec? = Parse.flat(l).filterIsInstance<Block.Form>().map { it.form }.firstOrNull { f -> f.fields.any { it.name == "title" } && f.fields.any { it.name == "description" } && f.fields.any { it.reload != null } }
    fun step(f: Field): Int = when { f.type == "file" || f.options.any { it.img != null } -> 0; f.reload != null -> 1; f.gps || f.name in setOf("city", "address", "phone") -> 3; else -> 2 }
    fun of(s: FormSpec, k: Int): List<Field> = s.fields.filter { step(it) == k }
    /** خيارات حقيقية بلا سطر «اختر» */
    fun real(f: Field): List<Opt> = f.options.filter { it.value.isNotBlank() && !it.label.trim().startsWith("—") && it.label.trim() != "-" }
    fun nego(f: Field) = f.type == "check" && (f.name.contains("nego") || f.label.contains("تفاوض") || f.label.contains("Pazarl", true))
    /** أرقام فقط، والأرقام العربية تتحول تلقائياً */
    fun digits(s: String): String = s.map { c -> when (c) { in '٠'..'٩' -> '0' + (c - '٠'); in '۰'..'۹' -> '0' + (c - '۰'); else -> c } }.filter { it.isDigit() }.joinToString("").take(13)
    /** عملة بلد المحافظة، وقبل اختيارها عملة الدولة التي يتصفحها المستخدم */
    fun unit(st: FormState): String { val f = st.spec.fields.firstOrNull { it.name == "price" } ?: return ""; return byCity(f, st.spec.fields, st.text["city"]).unit.ifBlank { val l = Geo.pick; if (l == null || !st.text["city"].isNullOrBlank()) "" else st.spec.fields.firstOrNull { it.name == "city" }?.options?.firstOrNull { it.cur.isNotBlank() && Geo.byName(it.group) === l }?.cur.orEmpty() } }
    /** عملة الموقع لهذا الإعلان إن كانت من عملاتنا الثلاث */
    fun code(st: FormState): String? = Money.code(unit(st))
    /** المبلغ بعد تحويل الليرة القديمة إلى جديدة */
    fun amount(st: FormState, cur: String?, old: Boolean): Double? = st.text["price"]?.toDoubleOrNull()?.let { if (cur == "SYP" && old) Math.floor(it / 100) else it }
    fun money(st: FormState, cur: String? = null, old: Boolean = false): String = amount(st, cur, old)?.let { a -> if (cur != null) Money.fmt(a, cur) else ("%,.0f".format(java.util.Locale.US, a) + " " + unit(st)).trim() }.orEmpty()
    /** ما نرسله للموقع بعملته. null = العملة لا تناسب بلد الإعلان */
    fun base(st: FormState, cur: String, old: Boolean): Long? { val a = amount(st, cur, old) ?: return null; val c = code(st) ?: return null; return Math.round(Money.convert(a, cur, c)).coerceAtLeast(1) }
    /** ما اختاره من المواصفات كما يظهر على البطاقة */
    fun specs(st: FormState): List<String> = st.spec.fields.filter { it.name.startsWith("attr") }.mapNotNull { f -> when (f.type) { "select", "radio" -> real(f).firstOrNull { it.value == st.text[f.key] }?.label; "check", "checks" -> null; "textarea" -> null; else -> st.text[f.key]?.trim()?.takeIf { it.isNotBlank() && it.length < 22 }?.let { v -> if (km(f)) v.toLongOrNull()?.let { "%,d".format(java.util.Locale.US, it) + " " + L("كم") } ?: v else if (f.unit.isBlank()) v else v + " " + f.unit } } }.take(4)
    fun cats(st: FormState): List<String> = st.spec.fields.filter { it.reload != null }.mapNotNull { f -> real(f).firstOrNull { it.value == st.text[f.key] }?.label }
    fun year(f: Field) = f.type in setOf("number", "text", "select") && (f.name.contains("year") || f.label.contains("سنة") || Smart.norm(f.label).let { it.contains("yili") || it == "yil" || it.startsWith("yil ") })
    fun km(f: Field) = f.type in setOf("number", "text") && f.options.isEmpty() && (f.name.contains("km]") || f.name.contains("mile") || listOf("المسافة", "كيلومتر", "الكيلو", "العداد", "الممشى", "Kilometre").any { f.label.contains(it, true) })
    fun years(f: Field, now: Int): List<Opt> = real(f).ifEmpty { (now + 1 downTo 1970).map { Opt("$it", "$it") } }
    /** عنوان من الماركة والموديل والسنة، للأقسام التي فيها سنة صنع، وللموبايلات */
    fun title(st: FormState): String { val c = cats(st); if (c.size < 3) return ""; val y = st.spec.fields.firstOrNull { year(it) }; val top = Smart.norm(c[0]); if (y == null && !(top.contains("موبايل") || top.contains("telefon"))) return ""
        val names = c.drop(2).filter { n -> val x = Smart.norm(n); listOf("اخر", "اقدم", "diger", "eski").none { x.contains(it) } }; if (names.isEmpty()) return ""
        return (names + listOfNotNull(y?.let { st.text[it.key] }?.takeIf { it.isNotBlank() })).joinToString(" ") }
    /** مثال للعنوان يناسب القسم */
    fun example(cat: String): String { val n = Smart.norm(cat); fun h(vararg k: String) = k.any { n.contains(it) }
        return when { h("مركبات", "arac", "vasita") -> L("مثال: هيونداي توسان 2019 أوتوماتيك"); h("عقار", "emlak") -> L("مثال: شقة 3 غرف للبيع في الفرقان"); h("اجهزه منزليه", "ev alet", "beyaz") -> L("مثال: ثلاجة بابين بحالة ممتازة"); h("موبايل", "telefon") -> L("مثال: آيفون 15 برو 256 غيغا")
            h("الكتروني", "elektronik") -> L("مثال: لابتوب لينوفو 16 غيغا رام"); h("اثاث", "mobilya") -> L("مثال: طقم كنب 7 مقاعد"); h("ازياء", "moda", "giyim") -> L("مثال: فستان سهرة مقاس 40"); h("غذاي", "gida") -> L("مثال: زيت زيتون بلدي 16 كيلو"); h("وظايف", "is ilan") -> L("مثال: مطلوب سائق بدوام كامل"); h("خدمات", "hizmet") -> L("مثال: صيانة مكيفات في المنزل"); h("معدات", "ekipman", "makine", "sanayi", "tarim") -> L("مثال: مولدة ديزل 20 كيلو واط"); else -> L("اكتب ما تعرضه باختصار") } }
}

private val Ok = Color(0xFF1E9E4F)
@Composable private fun WCard(icon: ImageVector, title: String, side: String = "", content: @Composable ColumnScope.() -> Unit) { val sh = RoundedCornerShape(22.dp)
    Column(Modifier.fillMaxWidth().shadow(2.dp, sh).clip(sh).background(pal.card).border(1.dp, pal.line, sh).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, Modifier.size(23.dp), tint = pal.accent); Spacer(Modifier.width(8.dp)); T(title, Modifier.weight(1f), 17, FontWeight.ExtraBold); if (side.isNotBlank()) T(side, size = 13, c = pal.muted, max = 1) }
        content() } }

@Composable fun PostScreen(s: Screen, p: Page, spec: FormSpec, rest: List<Block>, title: String, nav: Nav) {
    val st = remember(spec) { FormState(spec, s.keep).also { x -> if (s.photos.isNotEmpty()) spec.fields.firstOrNull { it.type == "file" }?.let { f -> x.files[f.key] = s.photos } } }
    SideEffect { Draft.form = st }
    LaunchedEffect(st) { if (s.year.isNotBlank()) spec.fields.firstOrNull { Wizard.year(it) }?.let { f -> if (st.text[f.key].isNullOrBlank()) st.text[f.key] = s.year; s.year = "" } }
    // السعر: عند التعديل نعرض ما كتبه البائع بعملته، وإن أعاد الموقع النموذج نرجع ما كُتب قبل التحويل
    val adId = Parse.param(p.url, "id")?.toIntOrNull() ?: 0
    LaunchedEffect(st) { s.typed?.let { st.text["price"] = it; s.typed = null }; if (!s.priced) { s.priced = true; val was = st.text["price"]; Money.ask(if (adId > 0) listOf(adId) else emptyList(), true); if (s.cur == null && st.text["price"] == was) Money.of(adId)?.let { (c, a) -> s.cur = c; st.text["price"] = "$a" } } }
    // العنوان يتكوّن وحده ما لم يكتب المستخدم عنوانه
    val auto = Wizard.title(st); LaunchedEffect(st, auto) { val t = spec.fields.first { it.name == "title" }; if (auto != st.text[t.key].orEmpty() && (st.text[t.key].isNullOrBlank() || st.text[t.key] == s.auto)) { st.text[t.key] = auto; s.auto = auto } }
    val gps = rememberGps(st, nav); val fm = LocalFocusManager.current; val names = listOf(L("الصور"), L("القسم"), L("التفاصيل"), L("المكان")); val k = s.step.coerceIn(0, 3)
    val alerts = remember(rest) { rest.filterIsInstance<Block.Alert>() }; val list = remember(k) { LazyListState() }; LaunchedEffect(p) { if (alerts.isNotEmpty()) list.scrollToItem(0) }
    fun lack(m: Field) { s.step = Wizard.step(m); st.error = L("أكمل الحقل: ") + m.label.trim(' ', '*').ifBlank { L("المطلوب") } }
    fun go(to: Int) { fm.clearFocus(); if (s.busy) return; if (to > k) (k until to).firstNotNullOfOrNull { st.missing(Wizard.of(spec, it)) }?.let { lack(it); return }; st.error = null; s.step = to }
    BackHandler(k > 0) { go(k - 1) }
    var ask by remember { mutableStateOf<Submit?>(null) }
    fun post(x: Submit) { val c = s.cur; val t = st.text["price"].orEmpty(); val b = if (c == null || t.isBlank()) null else Wizard.base(st, c, s.old); val a = Wizard.amount(st, c, s.old)?.toLong() ?: 0
        if (c == null || b == null || a < 1) { nav.send(s, spec, st.pairs(x), st.uris()); return }
        s.typed = t; val name = st.text["title"].orEmpty(); nav.send(s, spec, st.pairs(x).map { (k, v) -> if (k == "price") k to "$b" else k to v }, st.uris()) { nav.scope.launch { Money.save(adId, name, c, a, b) } } }
    fun send(x: Submit) { fm.clearFocus(); (0..3).firstNotNullOfOrNull { st.missing(Wizard.of(spec, it)) }?.let { lack(it); return }
        if (s.cur != null && !st.text["price"].isNullOrBlank() && Wizard.code(st) == null) { s.step = 2; st.error = L("هذه العملة غير متاحة لبلد إعلانك. المس العملة المختارة لإلغائها"); return }
        st.error = null; if (spec.confirm != null) ask = x else post(x) }
    val reload: (String) -> Unit = { u -> nav.refill(s, u, st.kept(), st.files.values.flatten()) }
    val lim by produceState<Perms.Mine?>(null) { if (adId == 0 && Store.logged && !Store.admin) value = Perms.me()?.takeIf { it.on } }
    Column(Modifier.fillMaxSize().imePadding()) {
        Steps(title, names, k, { i -> if (i < k) true else if (i == 0) st.files.values.any { it.isNotEmpty() } else i == 1 && Wizard.cats(st).isNotEmpty() && st.missing(Wizard.of(spec, 1)) == null }, if (k > 0) ({ go(k - 1) }) else if (nav.canBack) ({ nav.back() }) else null) { go(it) }
        LazyColumn(Modifier.weight(1f), list, PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(alerts) { Note(it.text, it.kind) }
            if (k == 0) lim?.let { m -> item { PermLeft(m) } }
            when (k) {
                0 -> { item { SmartFill(s, nav) }; items(Wizard.of(spec, 0)) { f -> if (f.type == "file") PhotoBoard(f, st) else WCard(Icons.Outlined.PhotoLibrary, f.label.trim(' ', '*').ifBlank { L("الصور") }) { FormField(f.copy(label = ""), st, s.busy, null) } }
                    items(rest.filter { it !is Block.Alert && it !is Block.Head }) { BlockView(it, s, p, nav) } }
                1 -> { item { Finder(st, s, nav, reload) }; item { Cats(st, s.busy, reload) } }
                2 -> details(st, s, nav)
                else -> { item { Preview(st, s) }; item { WCard(Icons.Outlined.LocationOn, L("أين الإعلان؟")) {
                    MainBtn("📍 " + if (st.over["lat"].isNullOrBlank()) L("حدّد موقعي تلقائياً (GPS)") else L("تحديث موقعي"), Modifier.fillMaxWidth(), ghost = true) { gps() }
                    T(st.place.ifBlank { L("يملأ المحافظة والعنوان، ويُظهر إعلانك لمن هم حولك") }, size = 13, c = if (st.place.startsWith("✅")) Ok else pal.muted)
                    Wizard.of(spec, 3).filter { it.name != "phone" }.forEach { FormField(it, st, s.busy, null) } } }
                    Wizard.of(spec, 3).firstOrNull { it.name == "phone" }?.let { f -> item { WCard(Icons.Outlined.Phone, L("كيف يتصل بك المشتري؟")) { FormField(f, st, s.busy, null) } } } }
            }
        }
        Column(Modifier.fillMaxWidth().background(pal.bg).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            st.error?.let { Note(it, "err") }
            if (k < 3) MainBtn(L("التالي: %s").format(names[k + 1]), Modifier.fillMaxWidth().heightIn(min = 52.dp), busy = s.busy) { go(k + 1) }
            else spec.submits.ifEmpty { listOf(Submit("", "", L("نشر الإعلان"), false)) }.forEachIndexed { i, x -> MainBtn(x.label.ifBlank { L("نشر الإعلان") }, Modifier.fillMaxWidth().heightIn(min = 52.dp), ghost = i > 0, danger = x.danger, busy = s.busy) { send(x) } } }
    }
    ask?.let { x -> Confirm(spec.confirm.orEmpty(), { ask = null }) { ask = null; post(x) } }
}

/** الرأس: العنوان وتحته الخطوات الأربع */
@Composable private fun Steps(title: String, names: List<String>, k: Int, done: (Int) -> Boolean, back: (() -> Unit)?, go: (Int) -> Unit) { val ic = listOf(Icons.Outlined.PhotoCamera, Icons.Outlined.GridView, Icons.Outlined.Edit, Icons.Outlined.LocationOn); val on = pal.onBrand
    Column(Modifier.fillMaxWidth().brandBg().statusBarsPadding().padding(bottom = 9.dp)) {
        Box(Modifier.fillMaxWidth().height(46.dp)) { if (back != null) IconButton(back, Modifier.align(Alignment.CenterStart)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, L("رجوع"), tint = on) }; T(title, Modifier.align(Alignment.Center), 19, FontWeight.ExtraBold, on, 1) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) { names.forEachIndexed { i, n -> val ok = i != k && done(i)
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { go(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { val line = on.copy(alpha = .3f)
                    Box(Modifier.weight(1f).height(2.dp).background(if (i > 0) line else Color.Transparent))
                    Box(Modifier.size(40.dp).clip(CircleShape).then(if (i == k) Modifier.background(GoldLine) else Modifier.background(if (ok) Ok else on.copy(alpha = .12f))).border(1.5.dp, if (i == k || ok) Color.White else on.copy(alpha = .4f), CircleShape), Alignment.Center) { Icon(if (ok) Icons.Filled.Check else ic[i], null, Modifier.size(21.dp), tint = if (i == k) Color(0xFF4B2C05) else if (ok) Color.White else on) }
                    Box(Modifier.weight(1f).height(2.dp).background(if (i < names.size - 1) line else Color.Transparent)) }
                T(n, size = 13, w = if (i == k) FontWeight.ExtraBold else FontWeight.Medium, c = if (i == k && pal !== Gold) Color(0xFFF6DC93) else on, max = 1) } } }
    }
    HorizontalDivider(color = Color(0xFFD9B25C), thickness = 2.dp) }

@Composable private fun PhotoBoard(f: Field, st: FormState) { val cur = st.files[f.key].orEmpty(); val max = f.max.coerceAtLeast(1)
    val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(max.coerceAtLeast(2))) { l -> if (l.isNotEmpty()) st.files[f.key] = (st.files[f.key].orEmpty() + l).distinct().take(max) }
    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) st.files[f.key] = listOf(u) }
    val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly); val gold = Color(0xFFD9B25C)
    @Composable fun Add(m: Modifier, big: Boolean) = Column(m.clip(RoundedCornerShape(18.dp)).background(pal.soft).drawBehind { drawRoundRect(gold, cornerRadius = CornerRadius(18.dp.toPx()), style = Stroke(2.dp.toPx() * 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 6.dp.toPx())))) }.clickable { if (max > 1) many.launch(req) else one.launch(req) }.padding(8.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(Icons.Outlined.AddAPhoto, null, Modifier.size(if (big) 46.dp else 32.dp), tint = pal.accent); T(if (big) L("أضف صور الإعلان") else L("أضف"), size = if (big) 17 else 15, w = FontWeight.Bold, c = pal.accent, align = TextAlign.Center); if (big) T(L("الإعلان بصور يلفت الانتباه أكثر"), size = 13, c = pal.muted, align = TextAlign.Center) }
    @Composable fun One(u: Uri, m: Modifier, cover: Boolean) = Box(m.clip(RoundedCornerShape(18.dp)).background(pal.soft).clickable(enabled = !cover) { st.files[f.key] = listOf(u) + (cur - u) }) {
        AsyncImage(u, if (cover) L("الغلاف") else L("اجعلها الغلاف"), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (max > 1 && Store.stamp) Image(painterResource(R.drawable.st_logo), null, Modifier.align(AbsoluteAlignment.BottomLeft).padding(6.dp).width(if (cover) 52.dp else 28.dp), alpha = .75f)
        if (cover) T(L("الغلاف"), Modifier.align(Alignment.TopStart).padding(8.dp).clip(CircleShape).background(GoldLine).padding(horizontal = 12.dp, vertical = 2.dp), 13, FontWeight.Bold, Color(0xFF4B2C05), 1)
        Icon(Icons.Filled.Close, L("إزالة"), Modifier.align(Alignment.TopEnd).padding(5.dp).size(27.dp).clip(CircleShape).background(Color(0xAA000000)).clickable { st.files[f.key] = cur - u }.padding(5.dp), tint = Color.White) }
    WCard(Icons.Outlined.PhotoCamera, L("صور الإعلان"), "${cur.size}/$max") {
        if (cur.isEmpty()) Add(Modifier.fillMaxWidth().height(172.dp), true)
        else { Row(Modifier.fillMaxWidth().height(172.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) { One(cur[0], Modifier.weight(1.6f).fillMaxHeight(), true); if (cur.size < max) Add(Modifier.weight(1f).fillMaxHeight(), false) }
            if (cur.size > 1) { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) { cur.drop(1).forEach { One(it, Modifier.size(92.dp), false) } }; T(L("المس أي صورة لتصبح الغلاف"), size = 13, c = pal.muted) } }
        if (max > 1) StampSwitch() } }

@Composable private fun Cats(st: FormState, busy: Boolean, reload: (String) -> Unit) { val l = st.spec.fields.filter { it.reload != null }; val wide = LocalConfiguration.current.screenWidthDp >= 520; val n = if (wide) 5 else 3
    fun pick(f: Field, o: Opt) { if (busy || st.text[f.key] == o.value) return; st.text[f.key] = o.value; st.error = null; val u = f.reload ?: return; reload(u + (if (u.contains("?")) "&" else "?") + "cat=" + Uri.encode(o.value)) }
    WCard(Icons.Outlined.GridView, L("ماذا تعرض؟"), Wizard.cats(st).drop(1).joinToString(" ‹ ")) {
        l.firstOrNull()?.let { f -> val sh = RoundedCornerShape(18.dp); Wizard.real(f).chunked(n).forEach { r -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            r.forEach { o -> val on = st.text[f.key] == o.value; Box(Modifier.weight(1f)) { Column(Modifier.fillMaxWidth().clip(sh).background(if (on) Color(0xFFFFF6DF) else Color(0xFFFDFBF6)).border(if (on) 2.5.dp else 1.2.dp, if (on) Color(0xFFD9A93F) else Color(0xFFEDE3D3), sh).clickable { pick(f, o) }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CatPic(Tile(o.label, "", null, "", ""), Modifier.fillMaxWidth().height(if (wide) 70.dp else 58.dp)); Box(Modifier.height(36.dp), Alignment.Center) { FitT(o.label, Modifier.fillMaxWidth(), 14, FontWeight.ExtraBold, Color(0xFF12181A), if (o.label.trim().contains(' ')) 2 else 1, TextAlign.Center) } }
                if (on) Icon(Icons.Filled.Check, L("مختارة"), Modifier.align(Alignment.TopEnd).padding(5.dp).size(25.dp).clip(CircleShape).background(Ok).padding(4.dp), tint = Color.White) } }
            repeat(n - r.size) { Spacer(Modifier.weight(1f)) } } } }
        l.drop(1).forEachIndexed { i, f -> HorizontalDivider(color = pal.line); T(Wizard.cats(st).getOrNull(i).orEmpty().ifBlank { f.label.trim(' ', '*') }, size = 14, w = FontWeight.Bold, c = pal.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Wizard.real(f).forEach { o -> Chip(o.label, st.text[f.key] == o.value) { pick(f, o) } } } }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape), color = pal.accent, trackColor = pal.soft)
    } }

/** يكتب الموديل أو يقوله، فنختار القسم كله عنه */
@Composable private fun Finder(st: FormState, s: Screen, nav: Nav, reload: (String) -> Unit) { val f = st.spec.fields.first { it.reload != null }; var q by remember { mutableStateOf("") }; var ix by remember { mutableStateOf<SmartIndex?>(null) }; LaunchedEffect(Unit) { ix = Hub.index() }; val fm = LocalFocusManager.current
    val hits = remember(q, ix) { ix?.let { Smart.find(q, it) }.orEmpty() }; val now = st.spec.fields.filter { it.reload != null }.mapNotNull { x -> st.text[x.key]?.takeIf { it.isNotBlank() } }.lastOrNull()
    fun take(c: CatNode) { if (s.busy) return; fm.clearFocus(); st.error = null; s.year = Smart.norm(q).split(' ').firstOrNull { it.matches(Smart.YEAR) }.orEmpty(); q = ""; if (c.id != now) f.reload?.let { u -> reload(u + (if (u.contains("?")) "&" else "?") + "cat=" + Uri.encode(c.id)) } }
    val speak = rememberVoice(nav) { q = it }
    WCard(Icons.Outlined.Search, L("ماذا ستبيع؟"), L("اكتب الموديل فقط")) {
        Field2(q, { q = it }, "", hint = L("مثال: توسان 2019، آيفون 15، غسالة"), trailing = { IconButton({ speak() }) { Icon(Icons.Outlined.Mic, L("تحدث"), tint = pal.accent) } })
        hits.forEach { c -> val sh = RoundedCornerShape(16.dp); Row(Modifier.fillMaxWidth().clip(sh).background(Ok.copy(alpha = .1f)).border(1.5.dp, Ok, sh).clickable { take(c) }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Check, null, Modifier.size(30.dp).clip(CircleShape).background(Ok).padding(5.dp), tint = Color.White); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { T(c.path.takeLast(2).joinToString(" ‹ "), size = 16, w = FontWeight.Bold, max = 1); if (c.path.size > 2) T(c.path.dropLast(2).joinToString(" ‹ "), size = 13, c = pal.muted, max = 1) } } }
        if (q.trim().length > 2 && ix != null && hits.isEmpty()) T(L("لم نجده، اختر القسم من الصور"), size = 13, c = pal.muted) } }
@Composable fun rememberVoice(nav: Nav, on: (String) -> Unit): () -> Unit { val v = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == Activity.RESULT_OK) r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(on) }; val ask = L("ماذا تريد؟"); val no = L("البحث الصوتي غير متاح على هذا الجهاز")
    return { runCatching { v.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (Lang.en) "en-US" else if (Lang.tr) "tr-TR" else "ar-SY").putExtra(RecognizerIntent.EXTRA_PROMPT, ask)) }.onFailure { nav.say(no, true) }; Unit } }

@Composable private fun YearStrip(f: Field, st: FormState) { val l = remember(f) { Wizard.years(f, java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)) }; val v = st.text[f.key].orEmpty(); val at = l.indexOfFirst { it.value == v }; val ls = remember { LazyListState((if (at < 0) 0 else at - 1).coerceAtLeast(0)) }
    LaunchedEffect(at >= 0) { if (at >= 0) ls.scrollToItem((at - 1).coerceAtLeast(0)) }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) { Row { T(f.label.trim(' ', '*') + if (f.required) " *" else "", Modifier.weight(1f), 15, FontWeight.Bold); T(L("اسحب للسنوات الأقدم"), size = 13, c = pal.muted) }
        LazyRow(Modifier.fillMaxWidth(), ls, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { items(l) { o -> val on = o.value == v; Box(Modifier.width(if (on) 90.dp else 72.dp).height(if (on) 52.dp else 44.dp).clip(RoundedCornerShape(15.dp)).background(if (on) pal.accent else pal.soft).clickable { st.text[f.key] = if (on) "" else o.value }, Alignment.Center) { T(o.label, size = if (on) 21 else 16, w = FontWeight.ExtraBold, c = if (!on) pal.muted else if (pal === Gold) Color.Black else Color(0xFFF6DC93), max = 1) } } } } }
@Composable private fun Km(f: Field, st: FormState) { val v = st.text[f.key].orEmpty(); Column(verticalArrangement = Arrangement.spacedBy(7.dp)) { T(f.label.trim(' ', '*') + if (f.required) " *" else "", size = 15, w = FontWeight.Bold)
    Row(verticalAlignment = Alignment.CenterVertically) { Field2(v, { st.text[f.key] = Wizard.digits(it).take(7) }, "", Modifier.weight(1f), hint = f.ph, type = "number", trailing = { T(f.unit.ifBlank { L("كم") }, Modifier.padding(horizontal = 12.dp), 15, FontWeight.Bold, pal.accent, 1) }); Spacer(Modifier.width(9.dp)); Chip(L("زيرو"), v == "0") { st.text[f.key] = if (v == "0") "" else "0" } }
    v.toLongOrNull()?.takeIf { it >= 1000 }?.let { T("= " + "%,d".format(java.util.Locale.US, it) + " " + L("كم"), size = 14, w = FontWeight.Bold, c = pal.accent) } } }

private fun androidx.compose.foundation.lazy.LazyListScope.details(st: FormState, s: Screen, nav: Nav) { val l = Wizard.of(st.spec, 2); val title = l.firstOrNull { it.name == "title" }; val price = l.firstOrNull { it.name == "price" }; val nego = l.firstOrNull { Wizard.nego(it) }; val attrs = l.filter { it.name.startsWith("attr") }; val desc = l.firstOrNull { it.name == "description" }; val more = l - listOfNotNull(title, price, nego, desc).toSet() - attrs.toSet()
    item { Preview(st, s) }
    title?.let { f -> item { val v = st.text[f.key].orEmpty(); WCard(Icons.Outlined.Edit, L("عنوان الإعلان"), if (f.max > 0) "${v.length} / ${f.max}" else "") { Field2(v, { st.text[f.key] = if (f.max > 0) it.take(f.max) else it }, "", hint = Wizard.example(Wizard.cats(st).firstOrNull().orEmpty())) } } }
    if (price != null || nego != null) item { WCard(Icons.Outlined.Sell, L("السعر")) { val site = Wizard.unit(st); val code = Money.code(site); val cur = s.cur ?: code; val u = when (s.cur) { null -> site; "SYP" -> if (s.old) L("قديمة") else L("جديدة"); else -> Money.sym(s.cur!!) }
        if (price != null && (site.isBlank() || code != null)) { MoneyBar(cur) { c -> s.cur = if (s.cur == c && c != code) null else c; if (c != "SYP") s.old = false }
            if (cur == "SYP") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip(L("ليرة جديدة"), !s.old) { s.cur = "SYP"; s.old = false }; Chip(L("ليرة قديمة"), s.old) { s.cur = "SYP"; s.old = true } } }
        price?.let { f -> OutlinedTextField(st.text[f.key].orEmpty(), { st.text[f.key] = Wizard.digits(it) }, Modifier.fillMaxWidth(), placeholder = { T("0", size = 26, c = pal.muted) }, singleLine = true, shape = RoundedCornerShape(18.dp), textStyle = TextStyle(fontFamily = Tajawal, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = pal.ink), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            trailingIcon = if (u.isBlank()) null else ({ T(u, Modifier.padding(horizontal = 12.dp).clip(RoundedCornerShape(12.dp)).background(pal.soft).padding(horizontal = 13.dp, vertical = 5.dp), 20, FontWeight.ExtraBold, pal.accent, 1) }), colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = pal.card, unfocusedContainerColor = pal.card, focusedBorderColor = pal.accent, unfocusedBorderColor = Color(0xFFD9B25C), cursorColor = pal.accent))
            val a = Wizard.amount(st, cur, s.old) ?: 0.0; if (a >= 1 && (a >= 1000 || s.old)) T("= " + Wizard.money(st, s.cur, s.old), size = 16, w = FontWeight.Bold, c = pal.accent)
            if (a >= 1 && cur != null) T(Money.ALL.filter { it != cur }.joinToString("   ") { "≈ " + Money.fmt(Money.convert(a, cur, it), it) }, size = 14, c = pal.muted)
            if (u.isBlank() && s.cur == null) T(L("العملة تتبع بلد المحافظة التي تختارها في الخطوة الأخيرة"), size = 13, c = pal.muted) }
        nego?.let { f -> val o = f.options.first(); val on = o.value in st.sets[f.key].orEmpty(); fun flip() { st.sets[f.key] = if (on) emptySet() else setOf(o.value) }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.soft).clickable { flip() }.padding(horizontal = 13.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { T(f.label.trim(' ', '*').ifBlank { o.label }, Modifier.weight(1f), 16, FontWeight.Bold); Switch(on, { flip() }, colors = SwitchDefaults.colors(checkedTrackColor = Ok, checkedThumbColor = Color.White)) } } } }
    if (attrs.isNotEmpty()) item { WCard(Icons.Outlined.Tune, L("المواصفات"), Wizard.cats(st).lastOrNull().orEmpty()) { attrs.forEach { if (Wizard.year(it)) YearStrip(it, st) else if (Wizard.km(it)) Km(it, st) else Spec(it, st, s.busy) } } }
    desc?.let { f -> item { WCard(Icons.Outlined.Description, L("الوصف"), if (f.required) L("المطلوب") else "") { Field2(st.text[f.key].orEmpty(), { st.text[f.key] = if (f.max > 0) it.take(f.max) else it }, "", hint = f.ph.ifBlank { L("اكتب حالة المعروض وما يميّزه") }, lines = 5)
        if (attrs.isNotEmpty()) MainBtn(L("✨ اكتب الوصف من المواصفات"), Modifier.fillMaxWidth(), ghost = true) { Draft.describe(st)?.let { st.text[f.key] = it } ?: nav.say(L("املأ العنوان وبعض المواصفات أولاً"), true) } } } }
    if (more.isNotEmpty()) item { WCard(Icons.Outlined.Tune, L("المزيد")) { more.forEach { Spec(it, st, s.busy) } } }
}
/** القوائم القصيرة أزرار بلمسة، والطويلة تبقى قائمة بحث */
@Composable private fun Spec(f: Field, st: FormState, busy: Boolean) { val o = Wizard.real(f)
    if (f.type != "select" || o.isEmpty() || o.size > 12) FormField(f, st, busy, null)
    else Column(verticalArrangement = Arrangement.spacedBy(7.dp)) { T(f.label.trim(' ', '*') + if (f.required) " *" else "", size = 15, w = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { o.forEach { x -> val on = st.text[f.key] == x.value; Chip(x.label, on) { st.text[f.key] = if (on) f.options.firstOrNull { it !in o }?.value.orEmpty() else x.value } } } } }

/** البطاقة كما ستظهر للمشتري، تتغير مع الكتابة */
@Composable private fun Preview(st: FormState, s: Screen) { val sh = RoundedCornerShape(20.dp); val t = st.text["title"].orEmpty(); val m = Wizard.money(st, s.cur, s.old); val city = st.text["city"].orEmpty(); val land = st.spec.fields.firstOrNull { it.name == "city" }?.options?.firstOrNull { it.value == city && city.isNotBlank() }; val pic = st.spec.fields.firstOrNull { it.type == "file" }?.let { st.files[it.key]?.firstOrNull() }; val old = st.spec.fields.firstNotNullOfOrNull { f -> f.options.firstOrNull { it.img != null }?.img }
    val nego = st.spec.fields.firstOrNull { Wizard.nego(it) }?.let { !st.sets[it.key].isNullOrEmpty() } == true
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(top = 13.dp).fillMaxWidth().shadow(3.dp, sh).clip(sh).background(pal.card).border(2.dp, Color(0xFFD9B25C), sh).padding(10.dp).heightIn(min = 112.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 10.dp, top = 7.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                T(t.ifBlank { L("عنوان إعلانك هنا") }, size = 16, w = FontWeight.Bold, c = if (t.isBlank()) pal.muted else pal.ink, max = 2)
                val sp = Wizard.specs(st) + if (nego) listOf(L("قابل للتفاوض")) else emptyList(); if (sp.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { sp.forEach { T(it, Modifier.clip(RoundedCornerShape(9.dp)).background(pal.soft).padding(horizontal = 9.dp, vertical = 1.dp), 12, max = 1) } }
                if (m.isNotBlank()) FitT(m, size = 21, w = FontWeight.ExtraBold, c = pal.accent)
                if (land != null) T("📍 " + listOf(land.label, land.group).filter { it.isNotBlank() }.joinToString("، "), size = 13, w = FontWeight.Bold, c = pal.accent, max = 1) }
            Box(Modifier.width(126.dp).height(98.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFF6EFE4)), Alignment.Center) { if (pic != null) AsyncImage(pic, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else if (old != null) Pic(old, Modifier.fillMaxSize()) else CatPic(Tile(Wizard.cats(st).firstOrNull().orEmpty(), "", null, "", ""), Modifier.fillMaxSize().padding(8.dp))
                if (Store.stamp && pic != null) Image(painterResource(R.drawable.st_logo), null, Modifier.align(AbsoluteAlignment.BottomLeft).padding(5.dp).width(34.dp), alpha = .75f) } }
        T(L("هكذا يراه المشتري"), Modifier.padding(start = 18.dp).clip(CircleShape).background(GoldLine).padding(horizontal = 14.dp, vertical = 2.dp), 13, FontWeight.Bold, Color(0xFF4B2C05), 1) } }
