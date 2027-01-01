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
@Composable private fun PickPill(t: String, on: Boolean, mark: String? = null, dot: Color? = null, tick: Boolean = true, tap: () -> Unit) = Row(Modifier.shadow(if (on) 6.dp else 2.dp, CircleShape, ambientColor = pal.brandDark, spotColor = pal.brandDark).clip(CircleShape).background(if (on) Brush.verticalGradient(listOf(pal.brand, pal.brandDark)) else Brush.verticalGradient(listOf(pal.card, pal.card))).border(if (on) 2.dp else 1.2.dp, if (on) GoldLine else Brush.linearGradient(listOf(Edge, Edge)), CircleShape).clickable(onClick = tap).heightIn(min = 46.dp).padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
    if (on && tick) { Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = Color(0xFFF0CC78)); Spacer(Modifier.width(7.dp)) } else if (dot != null) { Box(Modifier.size(20.dp).clip(CircleShape).background(dot).border(1.dp, Color(0x33000000), CircleShape)); Spacer(Modifier.width(7.dp)) } else if (mark != null) { Emo(mark, 17); Spacer(Modifier.width(7.dp)) }
    T(t, size = 15, w = FontWeight.Bold, c = if (on) pal.onBrand else pal.ink, max = 1) }
@Composable private fun SetBox(body: @Composable ColumnScope.() -> Unit) { val r = RoundedCornerShape(20.dp); Column(Modifier.fillMaxWidth().shadow(5.dp, r, ambientColor = pal.brandDark, spotColor = pal.brandDark).clip(r).background(pal.card).border(1.2.dp, Edge, r), content = body) }
@Composable private fun SetLine() = HorizontalDivider(Modifier.padding(horizontal = 15.dp), color = Color(0x40D4AF37))
@Composable private fun SetRow(t: String, sub: String = "", tap: () -> Unit, end: @Composable () -> Unit = { Box(Modifier.size(34.dp).clip(CircleShape).background(pal.bg).border(1.6.dp, GoldLine, CircleShape), Alignment.Center) { Icon(Fwd, null, Modifier.size(22.dp), tint = pal.accent) } }, mark: (@Composable () -> Unit)? = null) = Row(Modifier.fillMaxWidth().clickable(onClick = tap).padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
    if (mark != null) { val r = RoundedCornerShape(13.dp); Box(Modifier.size(48.dp).shadow(2.dp, r).clip(r).background(pal.bg).border(1.dp, Edge, r), Alignment.Center) { mark() }; Spacer(Modifier.width(12.dp)) }
    Column(Modifier.weight(1f)) { T(t, size = 16, w = FontWeight.Bold); if (sub.isNotBlank()) T(sub, size = 14, c = pal.muted) }; Spacer(Modifier.width(8.dp)); end() }

@OptIn(ExperimentalLayoutApi::class)
@Composable fun SettingsScreen(nav: Nav) = Column { TitleBar(L("الإعدادات"), nav, L("المظهر واللغة والعملة وتحديث التطبيق")) { Icon(Icons.Filled.Settings, null, Modifier.padding(horizontal = 11.dp).size(29.dp), tint = Color(0xFFF0CC78)) }
    val gap = Arrangement.spacedBy(9.dp); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item { Head(L("المظهر")) }; item { FlowRow(horizontalArrangement = gap, verticalArrangement = gap) { PickPill(L("أخضر ملكي"), Store.theme == "green", dot = Color(0xFF12893B)) { Store.setTheme2("green") }; PickPill(L("قرمزي"), Store.theme == "crimson", dot = Color(0xFF8E1024)) { Store.setTheme2("crimson") }; PickPill(L("أسود وذهبي"), Store.theme == "gold", dot = Color(0xFF151515)) { Store.setTheme2("gold") } } }
    item { Head(L("الدولة واللغة")) }; item { SetBox { SetRow(L("الدولة"), Geo.pickName, { nav.open("app:land") }) { Emo(Geo.pick?.let { flagOf(it.iso) } ?: "🌍", 25) }; SetLine()
        FlowRow(Modifier.padding(13.dp), horizontalArrangement = gap, verticalArrangement = gap) { PickPill(L("حسب لغة الجهاز"), Lang.mode == "auto", "🌐", tick = false) { Lang.choose("auto") }; PickPill("العربية", Lang.mode == "ar", SY, tick = false) { Lang.choose("ar") }; PickPill("Türkçe", Lang.mode == "tr", "🇹🇷", tick = false) { Lang.choose("tr") }; if (En.on) PickPill("English", Lang.mode == "en", "🇬🇧", tick = false) { Lang.choose("en") } } } }
    item { Head(L("عملة الأسعار")) }; item { Column(verticalArrangement = gap) { val r = RoundedCornerShape(18.dp); val i = RoundedCornerShape(13.dp)
        Row(Modifier.fillMaxWidth().clip(r).background(pal.soft).border(1.dp, Edge, r).padding(5.dp), Arrangement.spacedBy(6.dp)) { listOf(Triple("SYP", SY, L("سوري")), Triple("TRY", "🇹🇷", L("تركي")), Triple("USD", "💵", L("دولار"))).forEach { (c, e, t) -> val on = Money.view == c
            Row(Modifier.weight(1f).height(50.dp).clip(i).background(if (on) Brush.verticalGradient(listOf(pal.brand, pal.brandDark)) else Brush.verticalGradient(listOf(pal.card, pal.card))).border(if (on) 2.dp else 1.dp, if (on) GoldLine else Brush.linearGradient(listOf(Edge, Edge)), i).clickable { Money.pick(c) }.padding(horizontal = 4.dp), Arrangement.Center, Alignment.CenterVertically) { Emo(e, 17); Spacer(Modifier.width(6.dp)); T(t, size = 15, w = FontWeight.Bold, c = if (on) pal.onBrand else pal.ink, max = 1); if (on) { Spacer(Modifier.width(4.dp)); Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = Color(0xFFF0CC78)) } } } }
        PickPill(L("كما كتبها البائع"), Money.view.isBlank(), "🏷️") { Money.pick("") }
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Outlined.WarningAmber, null, Modifier.size(21.dp), tint = Color(0xFFC79A3C)); Spacer(Modifier.width(7.dp)); T(L("التحويل تقريبي حسب سعر الصرف في الموقع"), size = 14, c = pal.muted) } } }
    if (BuildConfig.SELF_UPDATE) { item { Head(L("التحديث")) }; item { val ctx = LocalContext.current; val sc = rememberCoroutineScope(); val on = Updater.phase != Updater.Phase.OFF; val flip = { if (on) Updater.stop(ctx) else Updater.start(ctx, sc) { t, e -> nav.say(t, e) } }
        SetBox { SetRow(L("تحديث التطبيق"), if (on) L("يبحث عن نسخة جديدة…") else L("متوقف · الإصدار %s").format(BuildConfig.VERSION_NAME), flip, { Switch(on, { flip() }, colors = SwitchDefaults.colors(checkedTrackColor = pal.accent, uncheckedTrackColor = pal.soft, uncheckedBorderColor = Color(0xFFD9B25C), uncheckedThumbColor = Color(0xFFC79A3C))) }) } } }
    item { Head(L("ذكاء التطبيق")) }; item { SetBox { SetRow(L("تنبيهات البحث"), "", { nav.open("app:alarms") }) { Emo("🔔", 24) }; SetLine()
        SetRow(L("مسح سجل المشاهدة والاهتمامات"), L("اقتراحاتك تُحسب داخل هاتفك فقط ولا تُرسل لأحد"), { Store.forgetMe(); nav.say(L("مُسح ما يعرفه التطبيق عن اهتماماتك")) }, { Icon(Icons.Filled.Close, null, Modifier.padding(5.dp).size(24.dp), tint = Color(0xFFB98A2C)) }) { Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(28.dp), tint = pal.accent) } } }
    item { Head(L("عن بلدنا")) }; item { SetBox { listOf(Triple("about", "ℹ️", L("من نحن")), Triple("safety", "🛡️", L("نصائح الأمان")), Triple("terms", "📜", L("شروط الاستخدام")), Triple("privacy", "🔒", L("سياسة الخصوصية"))).forEach { (k, e, v) -> SetRow(v, "", { nav.open("index.php?p=page&slug=$k") }) { Emo(e, 23) }; SetLine() }
        SetRow(L("اتصل بنا"), "", { nav.open("index.php?p=contact") }) { Emo("✉️", 23) } } }
    item { T(L("بلدنا — الإصدار %s").format(BuildConfig.VERSION_NAME), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center) } } }
