package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.net.Uri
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
    fun one(s: String): One? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) null else One(j.optLong("until"), j.optBoolean("can")) }.getOrNull()
    suspend fun load() { val k = Geo.pick?.iso.orEmpty(); if (k != key) { list = null; key = k }; try { list = parse(Net.raw("app-urgent.php?list=1&cc=$k")) } catch (e: IOException) { } }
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
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { if (Urgent.list != null || Store.admin) Big(L("بيع عاجل"), Icons.Filled.Bolt, Hot1, Urgent.list?.size ?: 0) { nav.open("app:urgent") }
            Big(L("آخر 24 ساعة"), Icons.Filled.Schedule, Brush.linearGradient(listOf(Color(0xFF1F7A52), Color(0xFF0A3B26)))) { nav.open("index.php?p=search&hrs=24") }; Big(L("آخر 48 ساعة"), Icons.Filled.Update, Brush.linearGradient(listOf(Color(0xFF2B5FA8), Color(0xFF0F2A5A)))) { nav.open("index.php?p=search&hrs=48") } }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp)) { Town("📍 " + L("كل المحافظات"), 0, true) { if (land == null) nav.open("app:land") else nav.open("index.php?p=region&c=" + land.iso.lowercase()) }; towns.forEach { r -> Town(r.name, r.n, false) { nav.open("index.php?p=search&city=" + Uri.encode(r.value)) } } } } }
@Composable private fun RowScope.Big(t: String, i: ImageVector, b: Brush, n: Int = 0, tap: () -> Unit) = Column(Modifier.weight(1f).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(b).border(1.3.dp, Color(0xFFE8C878), androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).clickable(onClick = tap).padding(horizontal = 6.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Row(verticalAlignment = Alignment.CenterVertically) { Icon(i, null, Modifier.size(25.dp), tint = Color(0xFFFFE9AD)); if (n > 0) { Spacer(Modifier.width(5.dp)); T("$n", Modifier.clip(CircleShape).background(Color.White).padding(horizontal = 8.dp), 13, FontWeight.ExtraBold, Color(0xFF9E0F1C), 1) } }; FitT(t, size = 15, w = FontWeight.ExtraBold, c = Color.White) }
@Composable private fun Town(t: String, n: Int, on: Boolean, tap: () -> Unit) = Row(Modifier.clip(CircleShape).background(if (on) pal.accent else pal.card).border(1.2.dp, Color(0xFFD9B25C), CircleShape).clickable(onClick = tap).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { T(t, size = 14, w = FontWeight.Bold, c = if (!on) pal.ink else if (pal === Gold) Color.Black else Color.White, max = 1); if (n > 0) { Spacer(Modifier.width(6.dp)); T("$n", size = 13, w = FontWeight.Bold, c = pal.accent, max = 1) } }

@Composable fun UrgentScreen(nav: Nav) { LaunchedEffect(Geo.pick) { Urgent.load() }; val l = Urgent.list
    Column { TitleBar("⚡ " + L("بيع عاجل"), nav); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(l.orEmpty().chunked(2)) { CardGrid(it, nav) }
        if (l.isNullOrEmpty()) item { EmptyBox(if (l == null) L("ركّب تحديث الموقع أولاً") else L("لا إعلانات عاجلة الآن. افتح إعلانك واضغط «بيع عاجل» ليظهر هنا."), Icons.Filled.Bolt) } } } }

/** داخل الإعلان: شارة للجميع، وزر لصاحب الإعلان والمدير */
@Composable fun UrgentRow(id: Int, nav: Nav) { var x by remember(id) { mutableStateOf<Urgent.One?>(null) }; var busy by remember { mutableStateOf(false) }; LaunchedEffect(id, Store.logged) { if (id > 0) x = Urgent.of(id) }; val o = x ?: return
    if (o.on) T("⚡ " + L("بيع عاجل"), Modifier.padding(top = 7.dp).clip(CircleShape).background(Hot1).padding(horizontal = 15.dp, vertical = 4.dp), 15, FontWeight.ExtraBold, Color.White, 1)
    if (o.can) { Spacer(Modifier.height(9.dp)); MainBtn(if (o.on) L("إيقاف البيع العاجل") else L("⚡ اجعله بيعاً عاجلاً لمدة 3 أيام"), Modifier.fillMaxWidth(), ghost = true, busy = busy) { if (!busy) { busy = true; nav.scope.launch { val (n, e) = Urgent.set(id, !o.on); busy = false; if (n != null) { x = n; nav.say(if (n.on) L("إعلانك الآن في البيع العاجل ⚡") else L("توقف البيع العاجل")) } else nav.say(e.ifBlank { L("تعذّر الاتصال") }, true) } } } } }
