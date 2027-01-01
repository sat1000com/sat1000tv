package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CurrencyExchange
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

/** الأسعار بثلاث عملات: ليرة سورية جديدة، ليرة تركية، دولار. السعر الأصلي ما كتبه البائع، والباقي تحويل تقريبي */
object Money {
    val ALL = listOf("SYP", "TRY", "USD")
    private val own = mutableStateMapOf<Int, Pair<String, Long>>(); private val asked = HashMap<Int, Long>(); private var ready = false; private var off = false
    var syp by mutableDoubleStateOf(142.0); var tl by mutableDoubleStateOf(51.6); var at by mutableLongStateOf(0L)
    /** عملة الزائر في كل الصفحات، يختارها مرة عند أول دخول. فارغة = كما كتبها البائع */
    var view by mutableStateOf(""); private set
    fun init() { val s = Store.sp; syp = s.getFloat("m_syp", 142f).toDouble(); tl = s.getFloat("m_try", 51.6f).toDouble(); view = s.getString("m_view", "")!!.let { if (it in ALL) it else "" }; answered = s.getBoolean("m_asked", false) }
    var answered by mutableStateOf(true); private set
    fun choose(c: String) = pick(if (view == c) "" else c)
    fun pick(c: String) { view = if (c in ALL) c else ""; answered = true; Store.sp.edit().putString("m_view", view).putBoolean("m_asked", true).apply() }
    /** اقتراح أولي حسب الدولة، والزائر يغيّره */
    fun guess(): String = when (Geo.pick?.iso?.uppercase() ?: if (Lang.tr) "TR" else "SY") { "TR" -> "TRY"; "SY" -> "SYP"; else -> "USD" }
    fun sym(c: String) = when (c) { "SYP" -> L("ل.س جديدة"); "TRY" -> "₺"; else -> "$" }
    fun code(u: String): String? { val x = u.trim(); return when { x == "$" || x.equals("USD", true) -> "USD"; x == "₺" || x.startsWith("ل.ت") || x.equals("TL", true) || x.equals("TRY", true) -> "TRY"; x.startsWith("ل.س") || x.equals("SYP", true) || x.endsWith("SYP") -> "SYP"; else -> null } }
    private fun per(c: String) = when (c) { "SYP" -> syp; "TRY" -> tl; else -> 1.0 }
    fun convert(a: Double, from: String, to: String): Double = if (from == to) a else a / per(from) * per(to)
    fun fmt(a: Double, c: String): String = (if (a < 10 && a % 1.0 != 0.0) "%,.2f" else "%,.0f").format(Locale.US, a) + " " + sym(c)
    /** «20,000 $» إلى رقم وعملة */
    fun parse(p: String): Pair<Double, String>? { val n = Regex("\\d[\\d,.]*").find(p) ?: return null; val c = code(p.removeRange(n.range).trim()) ?: return null; return n.value.trimEnd('.', ',').replace(",", "").toDoubleOrNull()?.takeIf { it > 0 }?.let { it to c } }
    fun of(id: Int): Pair<String, Long>? = own[id]
    /** السعر كما يظهر على البطاقة */
    fun show(id: Int, price: String, view: String = this.view): String { val o = own[id]; val (a, c) = o?.let { it.second.toDouble() to it.first } ?: parse(price) ?: return price; return if (view.isBlank() || view == c) (if (o == null) price else fmt(a, c)) else "≈ " + fmt(convert(a, c, view), view) }
    /** السعر الأصلي ثم ما يعادله بالعملات الأخرى */
    fun rows(id: Int, price: String, view: String = this.view): Pair<String, List<Pair<String, String>>> { val o = own[id]; val (a, c) = o?.let { it.second.toDouble() to it.first } ?: parse(price) ?: return price to emptyList()
        val l = ALL.filter { it != c && it != view }.map { (if (it == "SYP") L("بالليرة السورية") else if (it == "TRY") L("بالليرة التركية") else L("بالدولار")) to "≈ " + fmt(convert(a, c, it), it) }
        val first = if (o == null) price else fmt(a, c); val turned = view.isNotBlank() && view != c
        return (if (turned) "≈ " + fmt(convert(a, c, view), view) else first) to (if (turned) listOf(L("كتبه البائع") to first) else emptyList()) + (if (c == "SYP") listOf(L("بالليرة القديمة") to "%,.0f ".format(Locale.US, a * 100) + L("ل.س قديمة")) else emptyList()) + l }
    class Info(val syp: Double, val tl: Double, val at: Long, val ads: Map<Int, Pair<String, Long>>)
    fun read(s: String): Info? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return null; val r = j.getJSONObject("rates"); val a = j.optJSONObject("ads") ?: JSONObject(); Info(r.getDouble("SYP"), r.getDouble("TRY"), r.optLong("at"), a.keys().asSequence().associate { k -> k.toInt() to a.getJSONArray(k).let { it.getString(0) to it.getLong(1) } }) }.getOrNull()
    private fun put(i: Info) { if (i.syp > 0 && i.tl > 0) { syp = i.syp; tl = i.tl; at = i.at; Store.sp.edit().putFloat("m_syp", syp.toFloat()).putFloat("m_try", tl.toFloat()).apply() } }
    suspend fun ask(ids: List<Int>, force: Boolean = false) { val now = System.currentTimeMillis(); val l = ids.filter { it > 0 && (force || now - (asked[it] ?: 0) > 3 * 60_000) }.take(80); if (!force && (off || l.isEmpty() && ready)) return; l.forEach { asked[it] = now }
        try { val i = read(Net.raw("app-money.php?ids=" + l.joinToString(","))); off = i == null; if (i != null) { ready = true; put(i); l.forEach { k -> val v = i.ads[k]; if (v == null) own.remove(k) else own[k] = v } } } catch (e: IOException) { l.forEach { asked.remove(it) } } }
    /** بعد حفظ الإعلان في الموقع نحفظ ما كتبه البائع بعملته */
    suspend fun save(ad: Int, title: String, c: String, amount: Long, base: Long): Boolean = try { val j = JSONObject(Net.postRaw("app-money.php", listOf("_csrf" to Store.csrf, "do" to "save", "ad" to "$ad", "title" to title, "cur" to c, "amount" to "$amount", "base" to "$base"))); if (j.optBoolean("ok")) { own[j.optInt("id")] = c to amount; true } else false } catch (e: IOException) { false } catch (e: org.json.JSONException) { false }
    suspend fun rates(s: String, t: String): String? = try { val r = Net.postRaw("app-money.php", listOf("_csrf" to Store.csrf, "do" to "rates", "syp" to s, "try" to t)); val i = read(r); if (i != null) { put(i); null } else runCatching { JSONObject(r).optString("err") }.getOrDefault("").ifBlank { L("ركّب تحديث الموقع أولاً") } } catch (e: IOException) { L("لا يوجد اتصال بالإنترنت") }
}

/** سوري · تركي · دولار */
@Composable fun MoneyBar(sel: String?, on: (String) -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(pal.soft).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    listOf("SYP" to ("ل.س" to L("سوري")), "TRY" to ("₺" to L("تركي")), "USD" to ("$" to L("دولار"))).forEach { (c, x) -> val me = c == sel; val fg = if (!me) pal.ink else if (pal === Gold) Color.Black else Color.White
        Row(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(13.dp)).background(if (me) pal.accent else Color.Transparent).clickable { on(c) }, Arrangement.Center, Alignment.CenterVertically) { T(x.first, Modifier.clip(RoundedCornerShape(8.dp)).background(if (me) Color(0xFFF6DC93) else pal.card).padding(horizontal = 8.dp), 14, FontWeight.ExtraBold, if (me) Color(0xFF6B0A1A) else pal.accent, 1); Spacer(Modifier.width(7.dp)); T(x.second, size = 15, w = FontWeight.Bold, c = fg, max = 1) } } }

/** سؤال أول دخول: بأي عملة تريد الأسعار؟ يظهر مرة واحدة، ثم يتغيّر من الإعدادات */
@Composable fun MoneyAsk() { if (Money.answered) return; var sel by remember { mutableStateOf(Money.guess()) }; LaunchedEffect(Unit) { Money.ask(emptyList()) }
    androidx.compose.ui.window.Dialog({ Money.pick("") }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) { Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
        val sh = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp); Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().clip(sh).background(pal.bg).border(2.dp, GoldLine, sh).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            FitT(L("بأي عملة تريد الأسعار؟"), size = 23, w = FontWeight.ExtraBold, c = pal.accent); T(L("نسألك مرة واحدة فقط، وتظهر بها كل الإعلانات"), size = 14, c = pal.muted, align = TextAlign.Center)
            listOf(Triple("SYP", "ل.س", L("ليرة سورية جديدة")), Triple("TRY", "₺", L("ليرة تركية")), Triple("USD", "$", L("دولار أمريكي"))).forEach { (c, g, t) -> val me = sel == c; val r = RoundedCornerShape(18.dp)
                Row(Modifier.fillMaxWidth().clip(r).background(if (me) pal.soft else pal.card).border(if (me) 2.5.dp else 1.dp, if (me) pal.accent else pal.line, r).clickable { sel = c }.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).clip(androidx.compose.foundation.shape.CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFFF0C2), Color(0xFFE2B252), Color(0xFFB98528)))), Alignment.Center) { FitT(g, size = if (g.length > 1) 18 else 27, w = FontWeight.ExtraBold, c = Color(0xFF6B0A17)) }
                    Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { FitT(t, size = 18, w = FontWeight.ExtraBold); FitT(L("مثال: %s").format(Money.fmt(Money.convert(10000.0, "USD", c), c)), size = 14, w = FontWeight.Medium, c = pal.muted) }
                    androidx.compose.material3.RadioButton(me, { sel = c }, colors = androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = pal.accent)) } }
            MainBtn(L("متابعة"), Modifier.fillMaxWidth()) { Money.pick(sel) }
            T(L("اعرضها كما كتبها البائع"), Modifier.clip(RoundedCornerShape(12.dp)).clickable { Money.pick("") }.padding(horizontal = 16.dp, vertical = 9.dp), 15, FontWeight.Bold, pal.accent, align = TextAlign.Center) } } } }

/** المدير يكتب سعر الصرف بنفسه */
@Composable fun RatesScreen(nav: Nav) { LaunchedEffect(Unit) { Money.ask(emptyList(), true) }; var a by remember(Money.syp) { mutableStateOf(plain(Money.syp)) }; var b by remember(Money.tl) { mutableStateOf(plain(Money.tl)) }; var busy by remember { mutableStateOf(false) }
    fun num(s: String) = s.map { c -> if (c in '٠'..'٩') '0' + (c - '٠') else if (c == ',' || c == '٫') '.' else c }.filter { it.isDigit() || it == '.' }.joinToString("").take(10)
    Column { TitleBar(L("أسعار الصرف"), nav); Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) { T(L("1 دولار يساوي"), size = 18, w = FontWeight.ExtraBold, c = pal.accent); Spacer(Modifier.height(9.dp)); Field2(a, { a = num(it) }, L("ليرة سورية جديدة"), type = "number"); Spacer(Modifier.height(9.dp)); Field2(b, { b = num(it) }, L("ليرة تركية"), type = "number"); Spacer(Modifier.height(13.dp))
            MainBtn(L("حفظ سعر الصرف"), Modifier.fillMaxWidth(), busy = busy) { if (!busy) { busy = true; nav.scope.launch { val e = Money.rates(a, b); busy = false; nav.say(e ?: L("تم حفظ سعر الصرف ✅"), e != null) } } } }
        if (Money.at > 0) T(L("آخر تعديل: %s").format(java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(java.util.Date(Money.at * 1000))), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center)
        T(L("يُستعمل للتحويل التقريبي فقط. السعر الذي كتبه البائع لا يتغير."), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center) } } }
private fun plain(d: Double) = "%.2f".format(Locale.US, d).trimEnd('0').trimEnd('.')
