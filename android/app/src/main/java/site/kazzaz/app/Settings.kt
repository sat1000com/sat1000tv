package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

private val Edge = Color(0x73D4AF37)
/** الرموز التعبيرية. علم سوريا نرسمه بأنفسنا لأن هواتف كثيرة ما زالت تعرض العلم القديم */
@Composable fun Emo(e: String, size: Int = 18) { if (e != SY) { T(e, size = size, max = 1); return }
    Canvas(Modifier.size((size * 1.35f).dp, (size * .92f).dp).clip(RoundedCornerShape(3.dp))) { val h = this.size.height / 3; val w = this.size.width; drawRect(Color(0xFF007A3D), size = Size(w, h)); drawRect(Color.White, Offset(0f, h), Size(w, h)); drawRect(Color.Black, Offset(0f, h * 2), Size(w, h))
        listOf(.25f, .5f, .75f).forEach { x -> val p = Path(); val r = h * .46f; for (i in 0 until 10) { val a = Math.PI * i / 5 - Math.PI / 2; val q = if (i % 2 == 0) r else r * .4f; val px = w * x + (q * cos(a)).toFloat(); val py = h * 1.5f + (q * sin(a)).toFloat(); if (i == 0) p.moveTo(px, py) else p.lineTo(px, py) }; p.close(); drawPath(p, Color(0xFFCE1126)) } } }
const val SY = "\uD83C\uDDF8\uD83C\uDDFE"
/** علم الدولة من رمزها */
fun flagOf(cc: String) = if (cc.length != 2 || !cc.all { it in 'A'..'Z' }) "🌍" else cc.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")
fun landName(cc: String): String = Geo.ALL.firstOrNull { it.iso == cc }?.name ?: runCatching { java.util.Locale("", cc).getDisplayCountry(java.util.Locale(Lang.key)) }.getOrDefault(cc)

/** خيار بشكل حبّة: المختار عنابي بإطار ذهبي */
@Composable fun PickPill(t: String, on: Boolean, mark: String? = null, dot: Color? = null, tick: Boolean = true, tap: () -> Unit) = Row(Modifier.shadow(if (on) 6.dp else 2.dp, CircleShape, ambientColor = pal.brandDark, spotColor = pal.brandDark).clip(CircleShape).background(if (on) Brush.verticalGradient(listOf(pal.brand, pal.brandDark)) else Brush.verticalGradient(listOf(pal.card, pal.card))).border(if (on) 2.dp else 1.2.dp, if (on) GoldLine else Brush.linearGradient(listOf(Edge, Edge)), CircleShape).clickable(onClick = tap).heightIn(min = 46.dp).padding(horizontal = 15.dp), Arrangement.Center, Alignment.CenterVertically) {
    if (on && tick) { Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = Color(0xFFF0CC78)); Spacer(Modifier.width(7.dp)) } else if (dot != null) { Box(Modifier.size(20.dp).clip(CircleShape).background(dot).border(1.dp, Color(0x33000000), CircleShape)); Spacer(Modifier.width(7.dp)) } else if (mark != null) { Emo(mark, 17); Spacer(Modifier.width(7.dp)) }
    T(t, size = 15, w = FontWeight.Bold, c = if (on) pal.onBrand else pal.ink, max = 1) }
class Opt2(val t: String, val on: Boolean, val mark: String? = null, val dot: Color? = null, val wide: Boolean = false, val tap: () -> Unit)
/** خيارات في خانات متساوية على أي شاشة. الخانة الأخيرة وحدها تملأ صفها، و[wide] صف كامل */
@Composable fun OptGrid(l: List<Opt2>, tall: Boolean = false) { val w = LocalConfiguration.current.screenWidthDp; val n = if (tall) l.size else if (w >= 820 || w >= 560 && l.count { !it.wide } == 4) 4 else if (w >= 560) 3 else 2; val gap = 9.dp
    Column(Modifier.padding(12.dp), Arrangement.spacedBy(gap)) { val rows = l.filter { it.wide }.map { listOf(it) } + l.filter { !it.wide }.chunked(n); rows.forEach { r -> Row(horizontalArrangement = Arrangement.spacedBy(gap)) { r.forEach { o -> OptCell(o, tall, Modifier.weight(1f)) } } } } }
@Composable private fun OptCell(o: Opt2, tall: Boolean, m: Modifier) { val r = RoundedCornerShape(15.dp); val ink = if (o.on) pal.onBrand else pal.ink
    val box = m.clip(r).background(if (o.on) Brush.verticalGradient(listOf(pal.brand, pal.brandDark)) else Brush.verticalGradient(listOf(pal.bg, pal.bg))).border(if (o.on) 2.dp else 1.2.dp, if (o.on) GoldLine else Brush.linearGradient(listOf(Edge, Edge)), r).clickable(onClick = o.tap)
    @Composable fun Mark(z: Int) { if (o.dot != null) Box(Modifier.size((z + 6).dp).clip(CircleShape).background(o.dot).border(1.5.dp, Color(0xFFE2C98C), CircleShape), Alignment.Center) { if (o.on) Icon(Icons.Filled.Check, null, Modifier.size(z.dp), tint = Color.White) } else if (o.mark != null) Emo(o.mark, z) }
    if (tall) Column(box.padding(horizontal = 5.dp, vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) { Mark(24); Spacer(Modifier.height(6.dp)); FitT(o.t, size = 15, w = FontWeight.Bold, c = ink, align = TextAlign.Center) }
    else Row(box.heightIn(min = 52.dp).padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically) { Mark(18); Spacer(Modifier.width(8.dp)); FitT(o.t, Modifier.weight(1f), 15, FontWeight.Bold, ink); if (o.on && o.dot == null) Icon(Icons.Filled.Check, null, Modifier.size(19.dp), tint = Color(0xFFF0CC78)) } }
@Composable private fun SetBox(body: @Composable ColumnScope.() -> Unit) { val r = RoundedCornerShape(20.dp); Column(Modifier.fillMaxWidth().shadow(5.dp, r, ambientColor = pal.brandDark, spotColor = pal.brandDark).clip(r).background(pal.card).border(1.2.dp, Edge, r), content = body) }
@Composable private fun SetLine() = HorizontalDivider(Modifier.padding(horizontal = 15.dp), color = Color(0x40D4AF37))
@Composable private fun SetRow(t: String, sub: String = "", tap: () -> Unit, end: @Composable () -> Unit = { Box(Modifier.size(34.dp).clip(CircleShape).background(pal.bg).border(1.6.dp, GoldLine, CircleShape), Alignment.Center) { Icon(Fwd, null, Modifier.size(22.dp), tint = pal.accent) } }, mark: (@Composable () -> Unit)? = null) = Row(Modifier.fillMaxWidth().clickable(onClick = tap).padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
    if (mark != null) { val r = RoundedCornerShape(13.dp); Box(Modifier.size(48.dp).shadow(2.dp, r).clip(r).background(pal.bg).border(1.dp, Edge, r), Alignment.Center) { mark() }; Spacer(Modifier.width(12.dp)) }
    Column(Modifier.weight(1f)) { T(t, size = 16, w = FontWeight.Bold); if (sub.isNotBlank()) T(sub, size = 14, c = pal.muted) }; Spacer(Modifier.width(8.dp)); end() }

@OptIn(ExperimentalLayoutApi::class)
@Composable fun SettingsScreen(nav: Nav) = Column { TitleBar(L("الإعدادات"), nav, L("المظهر واللغة والعملة وتحديث التطبيق")) { Icon(Icons.Filled.Settings, null, Modifier.padding(horizontal = 11.dp).size(29.dp), tint = Color(0xFFF0CC78)) }
    val gap = Arrangement.spacedBy(9.dp); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item { Head(L("المظهر")) }; item { SetBox { OptGrid(listOf(Opt2(L("أخضر ملكي"), Store.theme == "green", dot = Color(0xFF12893B)) { Store.setTheme2("green") }, Opt2(L("قرمزي"), Store.theme == "crimson", dot = Color(0xFF8E1024)) { Store.setTheme2("crimson") }, Opt2(L("أسود وذهبي"), Store.theme == "gold", dot = Color(0xFF151515)) { Store.setTheme2("gold") }), true) } }
    if (Store.admin) { item { Head(L("شكل الأقسام الفرعية")) }; item { SetBox { OptGrid(listOf(Opt2(L("الشكل الجديد"), Store.subs, "✨") { Store.setSubs2(true) }, Opt2(L("الشكل السابق"), !Store.subs, "↩️") { Store.setSubs2(false) })) } } }
    item { Head(L("الدولة واللغة")) }; item { SetBox { SetRow(L("الدولة"), Geo.pickName, { nav.open("app:land") }) { Emo(Geo.pick?.let { flagOf(it.iso) } ?: "🌍", 25) }; SetLine()
        OptGrid(listOfNotNull(Opt2(L("حسب لغة الجهاز"), Lang.mode == "auto", "🌐", wide = !En.on) { Lang.choose("auto") }, Opt2("العربية", Lang.mode == "ar", SY) { Lang.choose("ar") }, Opt2("Türkçe", Lang.mode == "tr", "🇹🇷") { Lang.choose("tr") }, if (En.on) Opt2("English", Lang.mode == "en", "🇬🇧") { Lang.choose("en") } else null)) } }
    item { Head(L("عملة الأسعار")) }; item { Column(verticalArrangement = gap) {
        var all by remember { mutableStateOf(false) }; if (all) MoneyPick(null, false, { all = false }) { all = false; Money.pick(it) }
        SetBox { OptGrid(listOf(Opt2(L("تلقائي") + (Money.cur(Money.mine)?.let { " · " + L(it.full) } ?: ""), Money.want.isBlank(), "📍", wide = true) { Money.pick("") }) +
            Money.few(Money.want).filter { it != Money.mine || it == Money.want }.map { c -> Opt2(L(Money.cur(c)!!.full), Money.want == c, Money.flag(c)) { Money.pick(c) } } +
            listOf(Opt2(L("كما كتبها البائع"), Money.want == "raw", "🏷️") { Money.pick("raw") }, Opt2(L("كل العملات") + " ▾", false, "💱") { all = true })) }
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.WarningAmber, null, Modifier.size(21.dp), tint = Color(0xFFC79A3C)); Spacer(Modifier.width(7.dp)); T(L("التحويل تقريبي حسب سعر الصرف في الموقع"), size = 14, c = pal.muted) } } }
    if (BuildConfig.SELF_UPDATE) { item { Head(L("التحديث")) }; item { val ctx = LocalContext.current; val sc = rememberCoroutineScope(); val on = Updater.phase != Updater.Phase.OFF; val flip = { if (on) Updater.stop(ctx) else Updater.start(ctx, sc) { t, e -> nav.say(t, e) } }
        SetBox { SetRow(L("تحديث التطبيق"), if (on) L("يبحث عن نسخة جديدة…") else L("متوقف · الإصدار %s").format(BuildConfig.VERSION_NAME), flip, { Switch(on, { flip() }, colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, uncheckedTrackColor = pal.soft, uncheckedBorderColor = Color(0xFFD9B25C), uncheckedThumbColor = Color(0xFFC79A3C))) }) } } }
    item { Head(L("ذكاء التطبيق")) }; item { SetBox { SetRow(L("تنبيهات البحث"), "", { nav.open("app:alarms") }) { Emo("🔔", 24) }; SetLine()
        SetRow(L("مسح سجل المشاهدة والاهتمامات"), L("اقتراحاتك تُحسب داخل هاتفك فقط ولا تُرسل لأحد"), { Store.forgetMe(); nav.say(L("مُسح ما يعرفه التطبيق عن اهتماماتك")) }, { Icon(Icons.Filled.Close, null, Modifier.padding(5.dp).size(24.dp), tint = Color(0xFFB98A2C)) }) { Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(28.dp), tint = pal.accent) } } }
    item { Head(L("عن بلدنا")) }; item { SetBox { listOf(Triple("about", "ℹ️", L("من نحن")), Triple("safety", "🛡️", L("نصائح الأمان")), Triple("terms", "📜", L("شروط الاستخدام")), Triple("privacy", "🔒", L("سياسة الخصوصية"))).forEach { (k, e, v) -> SetRow(v, "", { nav.open("index.php?p=page&slug=$k") }) { Emo(e, 23) }; SetLine() }
        SetRow(L("اتصل بنا"), "", { nav.open("index.php?p=contact") }) { Emo("✉️", 23) } } }
    item { T(L("بلدنا — الإصدار %s").format(BuildConfig.VERSION_NAME), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center) } } }
