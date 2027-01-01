package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.net.Uri
import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

/** البيع العاجل: صاحب الإعلان أو المدير يفعّله ثلاثة أيام، ثم ينتهي وحده */
object Urgent {
    class One(val until: Long, val can: Boolean) { val on get() = until * 1000 > System.currentTimeMillis() }
    /** null حتى يُركّب ملف الموقع */
    var list by mutableStateOf<List<AdCard>?>(null); private set; private var key = ""
    fun parse(s: String): List<AdCard>? = runCatching { val a = JSONObject(s).getJSONArray("items"); (0 until a.length()).map { i -> val o = a.getJSONObject(i); val land = Geo.ALL.firstOrNull { it.iso.equals(o.optString("cc"), true) }
        AdCard(o.getInt("id"), o.optString("t"), o.optString("p"), "", listOf(land?.name.orEmpty(), o.optString("c")).filter { it.isNotBlank() }.joinToString(" "), "", o.optString("i").ifBlank { null }) } }.getOrNull()
    /** متى ينتهي كل إعلان بساعة الجهاز الداخلية، فلا يتأثر العدّاد بضبط وقت الهاتف */
    var ends by mutableStateOf<Map<Int, Long>>(emptyMap()); private set
    /** عدد إعلانات آخر 24 و48 ساعة، أو null قبل تحديث الموقع */
    var fresh by mutableStateOf<Pair<Int, Int>?>(null); private set
    fun lefts(s: String): Map<Int, Long> = runCatching { val a = JSONObject(s).getJSONArray("items"); (0 until a.length()).map { a.getJSONObject(it) }.filter { it.has("left") }.associate { it.getInt("id") to it.getLong("left") } }.getOrDefault(emptyMap())
    fun counts(s: String): Pair<Int, Int>? = runCatching { val j = JSONObject(s); if (j.has("n24") && j.has("n48")) j.getInt("n24") to j.getInt("n48") else null }.getOrNull()
    /** الساعات والدقائق والثواني الباقية */
    fun clock(sec: Long): List<String> { val x = sec.coerceAtLeast(0); return listOf(x / 3600, x / 60 % 60, x % 60).map { "$it".padStart(2, '0') } }
    fun one(s: String): One? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) null else One(j.optLong("until"), j.optBoolean("can")) }.getOrNull()
    suspend fun load() { val k = Geo.pick?.iso.orEmpty(); if (k != key) { list = null; fresh = null; key = k }; try { val r = Net.raw("app-urgent.php?list=1&cc=$k"); val t = SystemClock.elapsedRealtime(); if (k == key) { ends = lefts(r).mapValues { t + it.value * 1000 }; fresh = counts(r); list = parse(r) } } catch (e: IOException) { } }
    suspend fun of(id: Int): One? = try { one(Net.raw("app-urgent.php?id=$id")) } catch (e: IOException) { null }
    /** الحالة الجديدة، أو سبب الرفض */
    suspend fun set(id: Int, on: Boolean): Pair<One?, String> = try { val r = Net.postRaw("app-urgent.php", listOf("_csrf" to Store.csrf, "id" to "$id", "do" to if (on) "on" else "off")); one(r) to runCatching { JSONObject(r).optString("err") }.getOrDefault("") } catch (e: IOException) { null to L("لا يوجد اتصال بالإنترنت") }
}
private val Hot1 = Brush.linearGradient(listOf(Color(0xFFE23A2E), Color(0xFF9E0F1C)))

/** في أعلى الأقسام: العاجل وآخر 24 و48 ساعة، ثم محافظات الدولة */
@Composable fun QuickBar(nav: Nav) { val land = Geo.pick ?: Geo.land; val towns by produceState(emptyList<Region>(), land) { value = emptyList(); val x = land ?: return@produceState; val u = "index.php?p=region&c=" + x.iso.lowercase()
        suspend fun read(d: org.jsoup.nodes.Document) = withContext(Dispatchers.Default) { Parse.regions(d).filter { it.value.isNotBlank() }.sortedByDescending { it.n } }
        Net.saved(u)?.let { value = read(it.first.doc) }; runCatching { read(Net.get(u).doc) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { value = it } }
    LaunchedEffect(Geo.pick) { Urgent.load() }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Deals(nav)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp)) { Town("📍 " + L("كل المحافظات"), 0, true) { if (land == null) nav.open("app:land") else nav.open("index.php?p=region&c=" + land.iso.lowercase()) }; towns.forEach { r -> Town(r.name, r.n, false) { nav.open("index.php?p=search&city=" + Uri.encode(r.value)) } } } } }
private val Edge = Color(0xFFE2B95F)
private val Cream = Color(0xFFFFE3A1)
/** حجم ثابت لا يكسر البطاقة مع الخط الكبير */
@Composable private fun Num(t: String, size: Int, c: Color) { val fs = LocalDensity.current.fontScale; Text(t, color = c, fontFamily = Tajawal, fontWeight = FontWeight.ExtraBold, fontSize = (size * minOf(fs, 1.1f) / fs).sp, lineHeight = (size * 1.2f * minOf(fs, 1.1f) / fs).sp, maxLines = 1, softWrap = false) }

/** بطاقة العاجل بعدّادها، وبجانبها عدد إعلانات 24 و48 ساعة */
@Composable private fun Deals(nav: Nav) = Row(Modifier.fillMaxWidth().height(182.dp), Arrangement.spacedBy(9.dp)) {
    Hot(nav, Modifier.weight(2.35f).fillMaxHeight())
    Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(9.dp)) { val f = Urgent.fresh
        Side(f?.first ?: 0, 24, Icons.Filled.Schedule, Brush.linearGradient(listOf(Color(0xFF1F7A52), Color(0xFF0B432C))), nav); Side(f?.second ?: 0, 48, Icons.Filled.Update, Brush.linearGradient(listOf(Color(0xFF2B5FA8), Color(0xFF10305F))), nav) } }
@Composable private fun ColumnScope.Side(n: Int, h: Int, i: ImageVector, b: Brush, nav: Nav) { val sh = RoundedCornerShape(18.dp)
    Column(Modifier.weight(1f).fillMaxWidth().clip(sh).background(b).border(1.3.dp, Color(0xFFE7C67C), sh).clickable { nav.open("index.php?p=search&hrs=$h") }.padding(horizontal = 6.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        if (n > 0) Num("$n", 30, Color(0xFFFFE9B5)) else Icon(i, null, Modifier.size(29.dp), tint = Color(0xFFFFE9B5))
        FitT(if (n > 0) L("خلال %s ساعة").format(h) else L("آخر %s ساعة").format(h), size = 14, w = FontWeight.Bold, c = Color.White) } }
@Composable private fun Hot(nav: Nav, m: Modifier) { val sh = RoundedCornerShape(21.dp); val ends = Urgent.ends; val raw = Urgent.list; var gone by remember(raw) { mutableStateOf(emptySet<Int>()) }
    val l = raw.orEmpty().filter { it.id !in gone }; var at by remember(raw) { mutableIntStateOf(0) }
    LaunchedEffect(raw, l.size) { while (l.size > 1) { delay(6000); at++ } }
    Box(m.clip(sh).background(Brush.linearGradient(listOf(Color(0xFF7A0710), Color(0xFFC31822), Color(0xFF8E0912)))).border(1.6.dp, Edge, sh)) {
        if (l.isEmpty()) Column(Modifier.fillMaxSize().drawBehind { stars(Color(0x22FFDF94)) }.clickable { nav.open("app:urgent") }.padding(14.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Box(Modifier.size(58.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFFFF3C4), Color(0xFFE4B04A)))), Alignment.Center) { Icon(Icons.Filled.Bolt, null, Modifier.size(38.dp), tint = Color(0xFF9E0F1C)) }
            FitT(L("بيع عاجل"), Modifier.padding(top = 5.dp), 23, FontWeight.ExtraBold, Color.White); if (raw != null) FitT(L("كن أول من يعرض هنا"), size = 14, w = FontWeight.Medium, c = Color(0xFFFFE3B8)) }
        else { l[at % l.size].let { a -> Box(Modifier.fillMaxSize().clickable { nav.open("index.php?p=ad&id=${a.id}") }) {
                Pic(a.img, Modifier.fillMaxSize()); Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x226D0815), Color(0xA85C0712), Color(0xFF4B050E)))))
                FlagOn(a.city, Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 47.dp), 19)
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 9.dp)) { T(a.title, size = 14, w = FontWeight.Medium, c = Color.White, max = 1)
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { val pr = Money.show(a.id, a.price); FitT(pr, Modifier.weight(1f), if (pr.length > 11) 17 else 22, FontWeight.ExtraBold, Cream, if (pr.length > 11) 2 else 1); ends[a.id]?.let { e -> key(a.id) { Timer(e) { gone = gone + a.id } } } } } } }
            Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row(Modifier.clip(CircleShape).background(Color(0xFFE0262C)).clickable { nav.open("app:urgent") }.padding(start = 7.dp, end = 12.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Bolt, null, Modifier.size(21.dp), tint = Color(0xFFFFE9A8)); Num(L("بيع عاجل"), 15, Color.White) }
                if (l.size > 1) Box(Modifier.clip(CircleShape).background(Color(0xCCFFF6DF)).clickable { nav.open("app:urgent") }.padding(horizontal = 11.dp, vertical = 4.dp)) { Num(L("الكل %s").format(l.size), 13, Color(0xFF7A0710)) } } } } }
/** يتحرك وحده كل ثانية دون إعادة رسم الصفحة، والساعات يساراً دائماً */
@Composable private fun Timer(end: Long, done: () -> Unit) { var left by remember(end) { mutableLongStateOf((end - SystemClock.elapsedRealtime() + 999) / 1000) }
    LaunchedEffect(end) { while (left > 0) { delay(1000); left = (end - SystemClock.elapsedRealtime() + 999) / 1000 }; done() }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { Urgent.clock(left).zip(listOf(L("ساعة"), L("دقيقة"), L("ثانية"))).forEach { (n, u) -> Column(horizontalAlignment = Alignment.CenterHorizontally) { val sh = RoundedCornerShape(8.dp)
        Box(Modifier.size(35.dp, 36.dp).clip(sh).background(Color(0xFF3A0A11)).drawBehind { drawRect(Color(0xFF24060B), Offset(0f, size.height / 2)) }.border(1.dp, Color(0xFFD9AE55), sh), Alignment.Center) { Num(n, 20, Cream) }; Num(u, 10, Color(0xFFFFE3B8)) } } } } }
@Composable private fun Town(t: String, n: Int, on: Boolean, tap: () -> Unit) = Row(Modifier.clip(CircleShape).background(if (on) pal.accent else pal.card).border(1.2.dp, Color(0xFFD9B25C), CircleShape).clickable(onClick = tap).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { T(t, size = 14, w = FontWeight.Bold, c = if (!on) pal.ink else if (pal === Gold) Color.Black else Color.White, max = 1); if (n > 0) { Spacer(Modifier.width(6.dp)); T("$n", size = 13, w = FontWeight.Bold, c = pal.accent, max = 1) } }

@Composable fun UrgentScreen(nav: Nav) { LaunchedEffect(Geo.pick) { Urgent.load() }; val l = Urgent.list
    Column { TitleBar("⚡ " + L("بيع عاجل"), nav); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(l.orEmpty().chunked(2)) { CardGrid(it, nav) }
        if (l.isNullOrEmpty()) item { EmptyBox(if (l == null) L("ركّب تحديث الموقع أولاً") else L("لا إعلانات عاجلة الآن. افتح إعلانك واضغط «بيع عاجل» ليظهر هنا."), Icons.Filled.Bolt) } } } }

/** داخل الإعلان: شارة للجميع، وزر لصاحب الإعلان والمدير */
@Composable fun UrgentRow(id: Int, nav: Nav) { var x by remember(id) { mutableStateOf<Urgent.One?>(null) }; var busy by remember { mutableStateOf(false) }; LaunchedEffect(id, Store.logged) { if (id > 0) x = Urgent.of(id) }; val o = x ?: return
    if (o.on) T("⚡ " + L("بيع عاجل"), Modifier.padding(top = 7.dp).clip(CircleShape).background(Hot1).padding(horizontal = 15.dp, vertical = 4.dp), 15, FontWeight.ExtraBold, Color.White, 1)
    if (o.can) { Spacer(Modifier.height(9.dp)); Box(Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFFFFFDF7), Color(0xFFF7E9BE)))).border(1.5.dp, Color(0xFFD4AF37), CircleShape).clickable { if (!busy) { busy = true; nav.scope.launch { val (n, e) = Urgent.set(id, !o.on); busy = false; if (n != null) { x = n; nav.say(if (n.on) L("إعلانك الآن في البيع العاجل ⚡") else L("توقف البيع العاجل")) } else nav.say(e.ifBlank { L("تعذّر الاتصال") }, true) } } }.padding(horizontal = 16.dp), Alignment.Center) { if (busy) CircularProgressIndicator(Modifier.size(22.dp), Color(0xFF6E0D1B), strokeWidth = 2.dp) else FitT(if (o.on) L("إيقاف البيع العاجل") else L("⚡ اجعله بيعاً عاجلاً لمدة 3 أيام"), size = 15, w = FontWeight.ExtraBold, c = Color(0xFF6E0D1B)) } } }
