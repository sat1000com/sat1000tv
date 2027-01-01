package site.kazzaz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.io.IOException

/** الإعلانات الأكثر مشاهدة ومن شاهدها. الموقع لا يعطيها إلا للمدير العام */
object Seen {
    /** people من سجّلناهم منذ تركيب التحديث، وviews عدّاد الموقع منذ نشر الإعلان */
    class Ad(val id: Int, val title: String, val views: Int, val img: String?, val people: Int, val members: Int, val inTime: Int, val born: Long)
    class Viewer(val uid: Int, val name: String, val app: Boolean, val model: String, val times: Int, val ago: Long)
    private fun ad(o: JSONObject) = Ad(o.getInt("id"), o.optString("t"), o.optInt("v"), if (o.isNull("i")) null else o.optString("i"), o.optInt("p"), o.optInt("m"), o.optInt("k"), o.optLong("d"))
    fun top(s: String): List<Ad>? = runCatching { val a = JSONObject(s).getJSONArray("items"); (0 until a.length()).map { ad(a.getJSONObject(it)) } }.getOrNull()
    fun one(s: String): Pair<Ad, List<Viewer>>? = runCatching { val j = JSONObject(s); val a = j.getJSONArray("list"); ad(j.getJSONObject("ad")) to (0 until a.length()).map { a.getJSONObject(it).let { o -> Viewer(o.optInt("u"), o.optString("n"), o.optString("s") == "app", o.optString("m"), o.optInt("c", 1), o.optLong("at")) } } }.getOrNull()
    suspend fun raw(q: String) = try { Net.raw("app-seen.php?$q") } catch (e: IOException) { "" }
}
private fun num(n: Int) = "%,d".format(java.util.Locale.US, n)
@Composable private fun Eye(a: Seen.Ad) = FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Visibility, null, Modifier.size(19.dp), tint = pal.accent); Spacer(Modifier.width(4.dp)); T(L("%s مشاهدة").format(num(a.views)), size = 15, w = FontWeight.Bold, c = pal.accent, max = 1) }
    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Group, null, Modifier.size(19.dp), tint = pal.muted); Spacer(Modifier.width(4.dp)); T(L("شاهده: %s").format(num(a.people)), size = 14, c = pal.muted, max = 1) } }

@Composable fun SeenScreen(s: Screen, nav: Nav) { val id = Parse.param(s.url.replace("app:seen", "x"), "ad"); if (id != null) SeenAd(id, nav) else SeenTop(nav) }
@Composable private fun SeenTop(nav: Nav) { var d by rememberSaveable { mutableIntStateOf(0) }; var l by remember { mutableStateOf<List<Seen.Ad>?>(null) }; var bad by remember { mutableStateOf(false) }
    LaunchedEffect(d) { l = null; bad = false; l = Seen.top(Seen.raw("top=$d")); bad = l == null }
    Column { TitleBar(L("الأكثر مشاهدة"), nav); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { val x = l
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { listOf(0 to L("كل الوقت"), 7 to L("آخر 7 أيام"), 1 to L("آخر 24 ساعة")).forEach { (n, t) -> Chip(t, d == n) { d = n } } } }
        if (x == null) { item { if (bad) EmptyBox(if (Store.admin) L("ركّب تحديث الموقع أولاً") else L("للمدير العام فقط"), Icons.Filled.VisibilityOff) else Box(Modifier.fillMaxWidth().padding(60.dp), Alignment.Center) { Loader() } }; return@LazyColumn }
        if (x.isEmpty()) item { EmptyBox(L("لم يُسجَّل مشاهدون في هذه المدة بعد"), Icons.Filled.Visibility) }
        itemsIndexed(x, key = { _, a -> a.id }) { i, a -> Panel(Modifier.fillMaxWidth(), { nav.open("app:seen?ad=${a.id}") }, 11.dp) { Row(verticalAlignment = Alignment.CenterVertically) {
            Box { Pic(a.img, Modifier.size(86.dp, 76.dp).clip(RoundedCornerShape(14.dp))); Box(Modifier.padding(4.dp).size(27.dp).clip(CircleShape).background(if (i < 3) Color(0xFFE4B04A) else Color(0xCC2A0A10)), Alignment.Center) { FitT("${i + 1}", size = 14, w = FontWeight.ExtraBold, c = if (i < 3) Color(0xFF4B050E) else Color.White) } }
            Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { T(a.title, size = 16, w = FontWeight.Bold, max = 2); Spacer(Modifier.height(3.dp)); Eye(a); if (a.born > 0) T(L("نُشر: %s").format(Born.full(a.born).substringBefore("،").substringBefore(",")), size = 13, c = pal.muted, max = 1); if (d > 0) T(L("في هذه المدة: %s").format(num(a.inTime)), size = 13, w = FontWeight.Bold, c = Color(0xFF157A3A), max = 1) }; Icon(Fwd, null, tint = pal.muted) } } } } } }
@Composable private fun SeenAd(id: String, nav: Nav) { val c = LocalContext.current; var x by remember { mutableStateOf<Pair<Seen.Ad, List<Seen.Viewer>>?>(null) }; var bad by remember { mutableStateOf(false) }
    LaunchedEffect(id) { Phones.load(c); x = Seen.one(Seen.raw("ad=" + id.filter { it.isDigit() })); bad = x == null }
    Column { TitleBar(L("من شاهد الإعلان"), nav); val p = x
        if (p == null) { Box(Modifier.fillMaxSize(), Alignment.Center) { if (bad) EmptyBox(if (Store.admin) L("ركّب تحديث الموقع أولاً") else L("للمدير العام فقط"), Icons.Filled.VisibilityOff) else Loader() }; return@Column }
        val (a, l) = p; val m = l.filter { it.uid > 0 }; val g = l.filter { it.uid == 0 }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            item { Panel(Modifier.fillMaxWidth(), { nav.open("index.php?p=ad&id=${a.id}") }, 11.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Pic(a.img, Modifier.size(86.dp, 76.dp).clip(RoundedCornerShape(14.dp))); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { T(a.title, size = 17, w = FontWeight.ExtraBold, max = 2); Spacer(Modifier.height(3.dp)); Eye(a); if (a.born > 0) T(L("نُشر: %s").format(Born.full(a.born)), Modifier.padding(top = 3.dp), 14, c = pal.muted, max = 2) } } } }
            item { Panel(Modifier.fillMaxWidth()) { T(L("الأعضاء") + " (${a.members})", size = 17, w = FontWeight.ExtraBold, c = pal.accent); if (m.isEmpty()) T(L("لم يشاهده عضو مسجّل بعد"), Modifier.padding(top = 6.dp), 15, c = pal.muted); m.forEachIndexed { i, v -> if (i > 0) HorizontalDivider(color = pal.line); ViewerRow(v) { nav.open("app:member?id=${v.uid}") } } } }
            if (g.isNotEmpty()) item { Panel(Modifier.fillMaxWidth()) { T(L("زوار بدون تسجيل") + " (${a.people - a.members})", size = 17, w = FontWeight.ExtraBold, c = pal.accent); g.forEachIndexed { i, v -> if (i > 0) HorizontalDivider(color = pal.line); ViewerRow(v, null) } } }
            item { T(L("تُسجَّل الأسماء منذ تركيب التحديث فقط، لذلك تكون أقل من عدد المشاهدات. لا تُحسب مشاهداتك ولا مشاهدات صاحب الإعلان."), size = 13, c = pal.muted) } } } }
@Composable private fun ViewerRow(v: Seen.Viewer, tap: (() -> Unit)?) = Row(Modifier.fillMaxWidth().then(if (tap != null) Modifier.clickable(onClick = tap) else Modifier).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
    if (v.uid > 0) Avatar(v.name.ifBlank { "؟" }, size = 42) else Box(Modifier.size(42.dp).clip(CircleShape).background(pal.soft), Alignment.Center) { Icon(if (v.app) Icons.Outlined.PhoneAndroid else Icons.Outlined.Language, null, Modifier.size(24.dp), tint = pal.accent) }
    Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { T(if (v.uid > 0) v.name.ifBlank { L("عضو محذوف") } else L("زائر"), size = 16, w = FontWeight.Bold, max = 1); T((if (v.app) Phones.name(v.model).ifBlank { v.model }.ifBlank { L("من التطبيق") } else L("من المتصفح")) + if (v.times > 1) " · " + L("شاهده %s مرات").format(v.times) else "", size = 14, c = pal.muted, max = 2) }
    T(Stats.ago(v.ago), size = 13, c = if (v.ago < 420) Color(0xFF157A3A) else pal.muted, max = 1) }
