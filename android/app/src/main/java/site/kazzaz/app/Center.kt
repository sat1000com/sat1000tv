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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException

/** تحديث الموقع من التطبيق، للمدير وحده. الموقع يجلب الملف ويتحقق من توقيعه ويثبّته، والتطبيق يطلب فقط */
class Center(val cur: String, val csrf: String, val err: String, val new: New?, val old: List<Old>) {
    class New(val v: String, val date: String, val size: Long, val notes: List<String>)
    /** نسخة يمكن الرجوع إليها */
    class Old(val id: String, val v: String, val ago: Long)
    companion object {
        var now by mutableStateOf<Center?>(null); private set
        var busy by mutableStateOf(""); private set
        /** أخفاه المدير بزر «لاحقاً» */
        var hush by mutableStateOf(false)
        fun parse(s: String): Center? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return null; val n = j.optJSONObject("new"); val o = j.optJSONArray("old")
            Center(j.getString("cur"), j.optString("csrf"), j.optString("err"), n?.let { x -> New(x.getString("v"), x.optString("date"), x.optLong("size"), x.optJSONArray("notes").let { a -> if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) } }) },
                if (o == null) emptyList() else (0 until o.length()).map { i -> o.getJSONObject(i).let { Old(it.getString("id"), it.getString("v"), it.optLong("at")) } }) }.getOrNull()
        fun why(s: String) = runCatching { JSONObject(s).optString("err") }.getOrDefault("")
        /** نص الخطأ، أو فارغ إن وصل الجواب */
        suspend fun load(fresh: Boolean = false): String = try { val r = Net.raw("app-update.php?state=1" + if (fresh) "&fresh=1" else ""); val c = parse(r); if (c != null) { now = c; "" } else why(r).ifBlank { L("ثبّت أول تحديث من لوحة التحكم، وبعده يعمل هذا الزر") } } catch (e: IOException) { L("تعذّر الاتصال") }
        /** التثبيت أو الرجوع. قد يأخذ دقيقة، وإن انقطع الاتصال نسأل الموقع ماذا حدث */
        suspend fun act(v: String, vararg f: Pair<String, String>): Pair<Boolean, String> { val c = now ?: return false to L("تعذّر الاتصال"); if (busy.isNotEmpty()) return false to ""; busy = v
            try { val r = try { Net.postRaw("app-update.php", listOf("_csrf" to c.csrf) + f, 280) } catch (e: IOException) { delay(4000); load(); return if (now?.cur == v) true to L("تم التحديث إلى %s").format(v) else false to L("انقطع الاتصال قبل أن نعرف النتيجة. افتح الصفحة بعد دقيقة.") }
                val n = parse(r); if (n == null) { val e = why(r); load(); return false to e.ifBlank { L("تعذّر التنفيذ الآن") } }; now = n; Net.clearPages(); Store.tick++; return true to runCatching { JSONObject(r).optString("msg") }.getOrDefault("") } finally { busy = "" } }
        suspend fun install(v: String) = act(v, "do" to "install", "v" to v)
        suspend fun back(o: Old) = act(o.v, "do" to "back", "id" to o.id)
    }
}
@Composable private fun Notes(l: List<String>) = l.forEach { Row(Modifier.padding(top = 6.dp)) { T("•", size = 16, w = FontWeight.Bold, c = pal.gold); Spacer(Modifier.width(8.dp)); T(it, size = 15) } }

/** يسأل المدير مرة عند فتح التطبيق إن وُجد تحديث للموقع */
@Composable fun CenterAsk(nav: Nav) { if (!Store.admin) return
    LaunchedEffect(Unit) { delay(5000); Center.load() }
    val n = Center.now?.new ?: return; val key = "uc_later"; var ask by remember(n.v) { mutableStateOf(Store.sp.getString(key, "") != n.v + "|" + System.currentTimeMillis() / 43_200_000) }
    if (!ask || Center.hush || nav.top.url.startsWith("app:center") || Center.busy.isNotEmpty()) return
    fun later() { ask = false; Store.sp.edit().putString(key, n.v + "|" + System.currentTimeMillis() / 43_200_000).apply() }
    AlertDialog({ later() }, containerColor = pal.card, icon = { Icon(Icons.Filled.CloudDownload, null, Modifier.size(38.dp), tint = pal.gold) },
        title = { T(L("تحديث جديد للموقع %s").format(n.v), size = 19, w = FontWeight.ExtraBold, align = TextAlign.Center) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Notes(n.notes); T(L("يأخذ الموقع نسخة احتياطية قبل التثبيت."), Modifier.padding(top = 10.dp), 13, c = pal.muted) } },
        confirmButton = { TextButton({ ask = false; nav.open("app:center?go=1") }) { T(L("تحديث الآن"), size = 16, w = FontWeight.ExtraBold, c = pal.accent) } }, dismissButton = { TextButton({ later() }) { T(L("لاحقاً"), c = pal.muted) } }) }

@Composable fun CenterScreen(s: Screen, nav: Nav) { var bad by remember { mutableStateOf("") }; var ask by remember { mutableStateOf<Center.Old?>(null) }; var look by remember { mutableStateOf(false) }; val c = Center.now; val busy = Center.busy
    fun run(f: suspend () -> Pair<Boolean, String>) { nav.scope.launch { val (ok, m) = f(); if (m.isNotBlank()) nav.say(m, !ok); bad = if (ok) "" else m } }
    fun check() { if (!look) nav.scope.launch { look = true; bad = Center.load(true); look = false } }
    LaunchedEffect(Unit) { look = true; bad = Center.load(true); look = false; val n = Center.now?.new; if (n != null && bad.isEmpty() && s.url.endsWith("go=1")) { s.url = "app:center"; run { Center.install(n.v) } } }
    ask?.let { o -> Confirm(L("إرجاع الموقع إلى النسخة %s؟ الإعلانات والأعضاء يبقون كما هم.").format(o.v), { ask = null }) { ask = null; run { Center.back(o) } } }
    Column { TitleBar(L("مركز التحديثات"), nav) { BarIcon(Icons.Filled.Refresh, L("بحث عن تحديث")) { check() } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (c == null) { item { if (bad.isBlank()) Box(Modifier.fillMaxWidth().padding(60.dp), Alignment.Center) { Loader() } else EmptyBox(bad, Icons.Filled.CloudOff, L("حاول مجدداً")) { check() } }; return@LazyColumn }
            item { val sh = RoundedCornerShape(24.dp); Column(Modifier.fillMaxWidth().clip(sh).brandBg().border(2.dp, GoldLine, sh).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                T(L("نسخة الموقع الآن"), size = 16, w = FontWeight.Bold, c = pal.onBrand); T("\u2066${c.cur}\u2069", size = 38, w = FontWeight.ExtraBold, c = Color(0xFFF6DC93), max = 1)
                if (busy.isNotEmpty()) { Spacer(Modifier.height(10.dp)); LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFFF6DC93), trackColor = Color(0x33FFFFFF)); T(L("جارٍ التنفيذ… قد يأخذ دقيقة. لا تغلق التطبيق."), Modifier.padding(top = 8.dp), 14, c = pal.onBrand, align = TextAlign.Center) }
                else if (c.new == null && c.err.isBlank()) T("✓ " + L("لديك أحدث نسخة"), Modifier.padding(top = 4.dp).clip(CircleShape).background(Color(0xFFE2F5E8)).padding(horizontal = 14.dp, vertical = 4.dp), 15, FontWeight.Bold, Color(0xFF157A3A)) } }
            val e = bad.ifBlank { c.err }; if (e.isNotBlank()) item { Note(e, "warn") }
            c.new?.let { n -> item { Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.NewReleases, null, Modifier.size(30.dp), tint = pal.gold); Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { T(L("تحديث جديد للموقع %s").format("\u2066${n.v}\u2069"), size = 18, w = FontWeight.ExtraBold, c = pal.accent); T("\u2066${n.date} · %.1f MB\u2069".format(java.util.Locale.US, n.size / 1048576f), size = 13, c = pal.muted) } }
                Notes(n.notes); Spacer(Modifier.height(14.dp)); MainBtn(L("تحديث الآن"), Modifier.fillMaxWidth(), Icons.Filled.CloudDownload, busy = busy.isNotEmpty()) { run { Center.install(n.v) } } } } }
            item { Head(L("نسخ قديمة للرجوع")) }
            if (c.old.isEmpty()) item { T(L("بعد أول تحديث من هنا تظهر النسخ القديمة. نحتفظ بآخر 3 فقط."), size = 15, c = pal.muted) }
            items(c.old, key = { it.id }) { o -> Panel(Modifier.fillMaxWidth(), pad = 12.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.History, null, tint = pal.gold); Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { T("\u2066${o.v}\u2069", size = 18, w = FontWeight.Bold); T(L("حُفظت: %s").format(Stats.ago(o.ago)), size = 13, c = pal.muted) }
                MainBtn(L("رجوع"), ghost = true, busy = busy.isNotEmpty()) { ask = o } } } }
            item { T("🔒 " + L("كل تحديث موقّع، ولا يقبل الموقع ملفاً من غير المبرمج. وإن توقف الموقع بعد التحديث يرجع وحده إلى النسخة السابقة."), Modifier.padding(top = 6.dp), 13, c = pal.muted) } } } }
