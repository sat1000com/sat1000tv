package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

/** عملة: رمزها بالعربية، واسمها القصير والكامل، ودولتها، وكم يساوي الدولار منها إلى أن يصل سعر اليوم من الموقع */
class Cur(val code: String, val ar: String, val short: String, val full: String, val iso: String, val rate: Double)
/** الأسعار بعملة كل دولة في الموقع والدولار. السعر الأصلي ما كتبه البائع، والباقي تحويل تقريبي */
object Money {
    val LIST = listOf(Cur("SYP", "ل.س", "سوري", "ليرة سورية جديدة", "SY", 142.0), Cur("TRY", "ل.ت", "تركي", "ليرة تركية", "TR", 51.6), Cur("USD", "$", "دولار", "دولار أمريكي", "", 1.0), Cur("EUR", "€", "يورو", "يورو", "DE", .9486), Cur("SAR", "ر.س", "سعودي", "ريال سعودي", "SA", 3.75), Cur("AED", "د.إ", "إماراتي", "درهم إماراتي", "AE", 3.6725), Cur("KWD", "د.ك", "كويتي", "دينار كويتي", "KW", .3116), Cur("QAR", "ر.ق", "قطري", "ريال قطري", "QA", 3.64),
        Cur("JOD", "د.أ", "أردني", "دينار أردني", "JO", .709), Cur("LBP", "ل.ل", "لبناني", "ليرة لبنانية", "LB", 88565.0), Cur("IQD", "د.ع", "عراقي", "دينار عراقي", "IQ", 1516.0), Cur("EGP", "ج.م", "مصري", "جنيه مصري", "EG", 53.31), Cur("LYD", "د.ل", "ليبي", "دينار ليبي", "LY", 6.566), Cur("TND", "د.ت", "تونسي", "دينار تونسي", "TN", 3.137), Cur("DZD", "د.ج", "جزائري", "دينار جزائري", "DZ", 140.47), Cur("MAD", "د.م", "مغربي", "درهم مغربي", "MA", 10.3))
    private val by = LIST.associateBy { it.code }; val ALL = LIST.map { it.code }; fun cur(c: String) = by[c]
    private val own = mutableStateMapOf<Int, Pair<String, Long>>(); private val asked = HashMap<Int, Long>(); private var ready = false; private var off = false
    private val rate = mutableStateMapOf<String, Double>().apply { LIST.forEach { put(it.code, it.rate) } }
    val syp get() = per("SYP"); val tl get() = per("TRY"); var at by mutableLongStateOf(0L)
    /** ما اختاره الزائر: فارغ = تلقائي حسب البلد الذي هو فيه، raw = كما كتبها البائع، أو رمز عملة */
    var want by mutableStateOf(""); private set
    /** عملة البلد الذي فيه الهاتف الآن، يعرفها الموقع من عنوان الإنترنت */
    private var net by mutableStateOf("")
    val mine: String get() = net.ifBlank { Geo.land?.let { l -> LIST.firstOrNull { it.iso == l.iso }?.code }.orEmpty() }
    /** العملة التي تظهر بها كل الأسعار. فارغة = كما كتبها البائع */
    val view: String get() = if (want == "raw") "" else want.ifBlank { mine }
    fun init() { val s = Store.sp; runCatching { val j = JSONObject(s.getString("m_rates", "{}")!!); j.keys().forEach { k -> if (k in by && j.getDouble(k) > 0) rate[k] = j.getDouble(k) } }; want = s.getString("m_pick", "")!!.let { if (it == "raw" || it in by) it else "" }; net = s.getString("m_net", "")!!.let { if (it in by) it else "" } }
    fun choose(c: String) = pick(if (view == c) "raw" else c)
    fun pick(c: String) { want = if (c == "raw" || c in by) c else ""; Store.sp.edit().putString("m_pick", want).apply() }
    /** ثلاث عملات في الشريط: المختارة، وعملة بلده، ثم المعتادة */
    fun few(sel: String?): List<String> = listOf(sel.orEmpty(), mine, "SYP", "USD", "TRY").filter { it in by }.distinct().take(3).sortedBy { ALL.indexOf(it) }
    fun flag(c: String) = by[c]?.iso?.let { if (it.isEmpty()) "💵" else if (c == "EUR") "🇪🇺" else flagOf(it) } ?: "💵"
    fun sym(c: String) = when (c) { "SYP" -> L("ل.س جديدة"); "TRY" -> "₺"; "USD" -> "$"; "EUR" -> "€"; else -> if (Lang.tr) c else by[c]?.ar ?: c }
    /** الرمز داخل الأزرار الصغيرة */
    fun sign(c: String) = if (c == "SYP") "ل.س" else sym(c)
    fun code(u: String): String? { val x = u.trim(); return when { x == "₺" || x.startsWith("ل.ت") || x.equals("TL", true) -> "TRY"; x.startsWith("ل.س") || x.endsWith("SYP", true) -> "SYP"; x == "د.ا" -> "JOD"; x.startsWith("د.م") -> "MAD"; else -> LIST.firstOrNull { it.code.equals(x, true) || it.ar == x.trimEnd('.') }?.code } }
    private fun per(c: String): Double = rate[c] ?: 1.0
    fun convert(a: Double, from: String, to: String): Double = if (from == to) a else a / per(from) * per(to)
    fun fmt(a: Double, c: String): String = (if (a < 10 && a % 1.0 != 0.0) "%,.2f" else "%,.0f").format(Locale.US, a) + " " + sym(c)
    /** «20,000 $» إلى رقم وعملة */
    fun parse(p: String): Pair<Double, String>? { val n = Regex("\\d[\\d,.]*").find(p) ?: return null; val c = code(p.removeRange(n.range).trim()) ?: return null; return n.value.trimEnd('.', ',').replace(",", "").toDoubleOrNull()?.takeIf { it > 0 }?.let { it to c } }
    fun of(id: Int): Pair<String, Long>? = own[id]
    /** السعر كما يظهر على البطاقة */
    fun show(id: Int, price: String, view: String = this.view): String { val o = own[id]; val (a, c) = o?.let { it.second.toDouble() to it.first } ?: parse(price) ?: return price; return if (view.isBlank() || view == c) (if (o == null) price else fmt(a, c)) else "≈ " + fmt(convert(a, c, view), view) }
    /** العملات التي نعرض بها المقابل: المعتادة وعملة بلد الزائر */
    fun near(but: String) = listOf("SYP", "TRY", "USD", mine).filter { it in by && it != but }.distinct()
    /** السعر الأصلي ثم ما يعادله بالعملات الأخرى */
    fun rows(id: Int, price: String, view: String = this.view): Pair<String, List<Pair<String, String>>> { val o = own[id]; val (a, c) = o?.let { it.second.toDouble() to it.first } ?: parse(price) ?: return price to emptyList()
        val l = near(c).filter { it != view }.map { (if (it == "SYP") L("بالليرة السورية") else if (it == "TRY") L("بالليرة التركية") else if (it == "USD") L("بالدولار") else L(by[it]!!.full)) to "≈ " + fmt(convert(a, c, it), it) }
        val first = if (o == null) price else fmt(a, c); val turned = view.isNotBlank() && view != c
        return (if (turned) "≈ " + fmt(convert(a, c, view), view) else first) to (if (turned) listOf(L("كتبه البائع") to first) else emptyList()) + (if (c == "SYP") listOf(L("بالليرة القديمة") to "%,.0f ".format(Locale.US, a * 100) + L("ل.س قديمة")) else emptyList()) + l }
    class Info(val rates: Map<String, Double>, val at: Long, val ads: Map<Int, Pair<String, Long>>, val mine: String = "", val own: Set<String> = emptySet())
    fun read(s: String): Info? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return null; val r = j.getJSONObject("rates"); val a = j.optJSONObject("ads") ?: JSONObject(); Info(ALL.associateWith { r.optDouble(it, 0.0) }.filterValues { it > 0 }, r.optLong("at"), a.keys().asSequence().associate { k -> k.toInt() to a.getJSONArray(k).let { it.getString(0) to it.getLong(1) } }, j.optString("mine").let { if (it in by) it else "" }, j.optJSONArray("own")?.let { o -> (0 until o.length()).map { o.getString(it) }.toSet() } ?: emptySet()) }.getOrNull()
    private fun put(i: Info) { rate.putAll(i.rates); rate["USD"] = 1.0; at = i.at; if (i.mine.isNotEmpty()) net = i.mine; if (i.own.isNotEmpty()) own1 = i.own; Store.sp.edit().putString("m_rates", JSONObject(rate.toMap() as Map<*, *>).toString()).putString("m_net", net).apply() }
    suspend fun ask(ids: List<Int>, force: Boolean = false) { val now = System.currentTimeMillis(); val l = ids.filter { it > 0 && (force || now - (asked[it] ?: 0) > 3 * 60_000) }.take(80); if (!force && (off || l.isEmpty() && ready)) return; l.forEach { asked[it] = now }
        try { val i = read(Net.raw("app-money.php?v=2&ids=" + l.joinToString(","))); off = i == null; if (i != null) { ready = true; put(i); l.forEach { k -> val v = i.ads[k]; if (v == null) own.remove(k) else own[k] = v } } } catch (e: IOException) { l.forEach { asked.remove(it) } } }
    /** بعد حفظ الإعلان في الموقع نحفظ ما كتبه البائع بعملته */
    suspend fun save(ad: Int, title: String, c: String, amount: Long, base: Long): Boolean = try { val j = JSONObject(Net.postRaw("app-money.php", listOf("_csrf" to Store.csrf, "do" to "save", "ad" to "$ad", "title" to title, "cur" to c, "amount" to "$amount", "base" to "$base"))); if (j.optBoolean("ok")) { own[j.optInt("id")] = c to amount; true } else false } catch (e: IOException) { false } catch (e: org.json.JSONException) { false }
    /** العملات التي كتب المدير سعرها بنفسه */
    var own1 by mutableStateOf(setOf("SYP")); private set
    fun rateOf(c: String) = per(c)
    suspend fun setRate(c: String, v: String): String? = try { val r = Net.postRaw("app-money.php", listOf("_csrf" to Store.csrf, "do" to "rate", "cur" to c, "val" to v.trimEnd('.'))); val i = read(r); if (i != null) { put(i); null } else runCatching { JSONObject(r).optString("err") }.getOrDefault("").ifBlank { L("ركّب تحديث الموقع أولاً") } } catch (e: IOException) { L("لا يوجد اتصال بالإنترنت") }
}

/** أقرب ثلاث عملات، ثم «المزيد» لكل العملات. form: عملة سعر الإعلان الذي يكتبه البائع */
@Composable fun MoneyBar(sel: String?, form: Boolean = false, on: (String) -> Unit) { var all by remember { mutableStateOf(false) }; if (all) MoneyPick(sel, form, { all = false }) { all = false; on(it) }
    // على الهاتف الضيق أو الخط الكبير يكفي الرمز، والاسم كاملاً في «المزيد»
    val wide = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp / it.fontScale } >= (if (Lang.tr) 480 else 340)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(pal.soft).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Money.few(sel).forEach { c -> val me = c == sel; val fg = if (!me) pal.ink else if (pal === Gold) Color.Black else Color.White; val a = Money.sign(c); val b = L(Money.cur(c)!!.short)
            Row(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(13.dp)).background(if (me) pal.accent else Color.Transparent).clickable { on(c) }.padding(horizontal = 3.dp), Arrangement.Center, Alignment.CenterVertically) { T(a, Modifier.clip(RoundedCornerShape(8.dp)).background(if (me) Color(0xFFF6DC93) else pal.card).padding(horizontal = 6.dp), 13, FontWeight.ExtraBold, if (me) Color(0xFF6B0A1A) else pal.accent, 1); if (wide) { Spacer(Modifier.width(5.dp)); FitT(b, Modifier.weight(1f, false), 14, FontWeight.Bold, fg) } } }
        Row(Modifier.height(44.dp).clip(RoundedCornerShape(13.dp)).clickable { all = true }.padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) { T(L("المزيد") + " ▾", size = 14, w = FontWeight.Bold, c = pal.accent, max = 1) } } }

/** كل العملات. التلقائي أولاً: عملة البلد الذي فيه الزائر */
@Composable fun MoneyPick(sel: String?, form: Boolean, close: () -> Unit, on: (String) -> Unit) = Full(close) { Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { close() }.statusBarsPadding(), Alignment.BottomCenter) {
    val sh = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp); Column(Modifier.widthIn(max = 620.dp).fillMaxWidth().clip(sh).background(pal.bg).border(2.dp, GoldLine, sh).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { }.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FitT(L("عملة الأسعار"), size = 22, w = FontWeight.ExtraBold, c = pal.accent)
        @Composable fun item(v: String, e: String, t: String, sub: String, me: Boolean, m: Modifier) { val r = RoundedCornerShape(16.dp); Row(m.clip(r).background(if (me) pal.soft else pal.card).border(if (me) 2.5.dp else 1.dp, if (me) pal.accent else pal.line, r).clickable { on(v) }.heightIn(min = 52.dp).padding(horizontal = 11.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Emo(e, 20); Spacer(Modifier.width(9.dp)); Column(Modifier.weight(1f)) { FitT(t, size = 15, w = FontWeight.Bold); if (sub.isNotBlank()) FitT(sub, size = 13, c = pal.muted) } } }
        if (!form) { T(L("تظهر كل الإعلانات بالعملة التي تختارها"), size = 14, c = pal.muted, align = TextAlign.Center); item("", "📍", L("تلقائي حسب البلد الذي أنت فيه"), Money.cur(Money.mine)?.let { L(it.full) }.orEmpty(), Money.want.isBlank(), Modifier.fillMaxWidth()); item("raw", "🏷️", L("كما كتبها البائع"), "", Money.want == "raw", Modifier.fillMaxWidth()) }
        Money.LIST.chunked(2).forEach { two -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { two.forEach { c -> item(c.code, Money.flag(c.code), L(c.full), Money.sign(c.code), if (form) sel == c.code else Money.want == c.code, Modifier.weight(1f)) } } }
        T(L("إغلاق"), Modifier.clip(RoundedCornerShape(12.dp)).clickable { close() }.padding(horizontal = 22.dp, vertical = 9.dp), 15, FontWeight.Bold, pal.accent) } } }

/** المدير يختار عملة من القائمة ويكتب سعرها، أو يتركها تلقائية */
@Composable fun RatesScreen(nav: Nav) { LaunchedEffect(Unit) { Money.ask(emptyList(), true) }; var c by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("SYP") }; var open by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }
    val own = c in Money.own1; var hand by remember(c, own) { mutableStateOf(own) }; var v by remember(c, Money.at, Money.rateOf(c)) { mutableStateOf(plain(Money.rateOf(c))) }; val cur = Money.cur(c)!!; val name = L(cur.full)
    fun num(s: String) = s.map { x -> if (x in '٠'..'٩') '0' + (x - '٠') else if (x == ',' || x == '٫') '.' else x }.filter { it.isDigit() || it == '.' }.joinToString("").take(12)
    Column { TitleBar(L("أسعار الصرف"), nav, L("سعر كل عملة مقابل الدولار")); Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) { T(L("اختر العملة"), size = 17, w = FontWeight.ExtraBold, c = pal.accent); Spacer(Modifier.height(8.dp)); val r = RoundedCornerShape(14.dp)
            Box { Row(Modifier.fillMaxWidth().clip(r).background(pal.card).border(2.dp, GoldLine, r).clickable { open = true }.heightIn(min = 58.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) { Emo(Money.flag(c), 24); Spacer(Modifier.width(11.dp)); FitT(name, Modifier.weight(1f), 18, FontWeight.ExtraBold); T(Money.sign(c), size = 16, w = FontWeight.Bold, c = pal.accent, max = 1); androidx.compose.material3.Icon(Icons.Filled.ArrowDropDown, null, Modifier.size(32.dp), tint = Color(0xFFB98A2C)) }
                androidx.compose.material3.DropdownMenu(open, { open = false }, Modifier.widthIn(min = 290.dp).heightIn(max = 460.dp).background(pal.card)) { Money.LIST.filter { it.code != "USD" }.forEach { x -> androidx.compose.material3.DropdownMenuItem({ Row(verticalAlignment = Alignment.CenterVertically) { Emo(Money.flag(x.code), 20); Spacer(Modifier.width(10.dp)); T(L(x.full), Modifier.weight(1f), 16, if (x.code == c) FontWeight.ExtraBold else FontWeight.Medium, if (x.code == c) pal.accent else pal.ink); Spacer(Modifier.width(14.dp)); T(plain(Money.rateOf(x.code)), size = 14, c = pal.muted, max = 1) } }, { c = x.code; open = false }) } } }
            Spacer(Modifier.height(14.dp)); if (c != "SYP") { Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { PickPill(L("تلقائي كل يوم"), !hand) { hand = false }; PickPill(L("أحدده بنفسي"), hand) { hand = true } }; Spacer(Modifier.height(13.dp)) }
            T(L("1 دولار يساوي"), size = 16, w = FontWeight.Bold); Spacer(Modifier.height(6.dp)); if (hand || c == "SYP") Field2(v, { v = num(it) }, name, type = "number") else T("${plain(Money.rateOf(c))} ${Money.sym(c)}", size = 22, w = FontWeight.ExtraBold, c = pal.accent)
            v.toDoubleOrNull()?.takeIf { it > 0 }?.let { x -> Spacer(Modifier.height(8.dp)); T(L("إعلان بسعر %1\$s يظهر: %2\$s").format("10,000 $", Money.fmt(10000 * x, c)), size = 15, w = FontWeight.Medium, c = pal.muted) }
            Spacer(Modifier.height(13.dp)); MainBtn(L("حفظ سعر الصرف"), Modifier.fillMaxWidth(), busy = busy) { if (!busy) { busy = true; nav.scope.launch { val e = Money.setRate(c, if (hand || c == "SYP") v else ""); busy = false; nav.say(e ?: L("تم حفظ سعر الصرف ✅"), e != null) } } } }
        Panel(Modifier.fillMaxWidth(), pad = 8.dp) { Money.LIST.filter { it.code != "USD" }.forEachIndexed { i, x -> if (i > 0) androidx.compose.material3.HorizontalDivider(color = pal.line); Row(Modifier.fillMaxWidth().clickable { c = x.code }.padding(horizontal = 7.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) { Emo(Money.flag(x.code), 19); Spacer(Modifier.width(10.dp)); T(L(x.full), Modifier.weight(1f), 15, FontWeight.Medium); T(if (x.code in Money.own1) L("سعرك") else L("تلقائي"), Modifier.clip(androidx.compose.foundation.shape.CircleShape).background(pal.soft).padding(horizontal = 9.dp, vertical = 1.dp), 12, FontWeight.Bold, if (x.code in Money.own1) pal.accent else pal.muted, 1); Spacer(Modifier.width(9.dp)); T(plain(Money.rateOf(x.code)), size = 15, w = FontWeight.Bold, max = 1) } } }
        T(L("يُستعمل للتحويل التقريبي فقط. السعر الذي كتبه البائع لا يتغير."), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center) } } }
private fun plain(d: Double) = (if (d < 10) "%.4f" else "%.2f").format(Locale.US, d).trimEnd('0').trimEnd('.')
