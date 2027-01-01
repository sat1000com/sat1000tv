package site.kazzaz.app

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** أدوات المدير داخل التطبيق بدون فتح لوحة التحكم. الموقع نفسه يتحقق من الصلاحية في كل أمر */
object Manage {
    fun memberUrl(id: String) = "admin.php?s=users&edit=$id"
    /** نموذج تعديل العضو من صفحة الإدارة */
    fun form(p: Page): FormSpec? = Parse.main(p.doc).select("form").map { Parse.form(it) }.firstOrNull { f -> f.fields.any { it.name == "name" } && f.fields.any { it.name == "role" || it.name == "status" } }
    fun members(d: org.jsoup.nodes.Document): List<Pair<String, String>> = Parse.main(d).select("a[href*='edit=']").mapNotNull { a -> val id = Parse.param(a.attr("href"), "edit")?.takeIf { x -> x.isNotEmpty() && x.all { it.isDigit() } } ?: return@mapNotNull null
        val row = a.closest("tr, .row, .box, li"); val n = (a.selectFirst("b")?.text() ?: row?.selectFirst("b")?.text() ?: a.text()).replace("✔", "").trim(); if (n.isBlank()) null else id to n }.distinctBy { it.first }
    /** لم يقبلنا الموقع كمدير: عرض شاشة الدخول */
    fun denied(p: Page) = p.code == 403 || p.doc.selectFirst("input[type=password][name=password]") != null
    /** لمن الإعلان الآن، وهل سُلّم لصاحبه عبر رابط. null إن لم يُركّب ملف الموقع */
    class Owner(val name: String, val given: Boolean, val wait: Boolean)
    fun owner(s: String): Owner? = runCatching { val j = org.json.JSONObject(s); if (!j.optBoolean("ok")) null else Owner(j.optString("owner"), j.optBoolean("given"), j.optBoolean("wait")) }.getOrNull()
    suspend fun ownerOf(id: Int): Owner? = try { owner(Net.raw("app-claim.php?ad=$id")) } catch (e: java.io.IOException) { null }
    /** رابط التسليم أو سبب الرفض */
    suspend fun claim(id: Int, act: String): Pair<org.json.JSONObject?, String> = try { val j = runCatching { org.json.JSONObject(Net.postRaw("app-claim.php", listOf("_csrf" to Store.csrf, "do" to act, "ad" to "$id"))) }.getOrNull(); if (j?.optBoolean("ok") == true) j to "" else null to (j?.optString("err").orEmpty()) } catch (e: java.io.IOException) { null to L("لا يوجد اتصال بالإنترنت") }
    suspend fun ad(id: Int, act: String): Boolean { val r = Net.post("admin.php?s=ads", listOf("_csrf" to Store.csrf, "do" to act, "id" to "$id")); if (r.code >= 400 || denied(r)) return false
        if (act != "delete") return true; val c = Net.get("index.php?p=ad&id=$id", false); return Parse.dead(c.doc, c.code) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AdTools(id: Int, title: String, nav: Nav, close: () -> Unit) { var ask by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }; var own by remember { mutableStateOf<Manage.Owner?>(null) }; var undo by remember { mutableStateOf(false) }; LaunchedEffect(id) { own = Manage.ownerOf(id) }
    fun run(act: String) { if (busy) return; busy = true; nav.scope.launch { val ok = runCatching { Manage.ad(id, act) }.getOrDefault(false); busy = false; close()
        if (ok) { Store.drop(id); Net.clearPages(); Hub.reset(); Store.tick++; nav.back(); nav.say(if (act == "delete") L("تم حذف الإعلان نهائياً") else L("تم إخفاء الإعلان عن الزوار")) } else nav.say(L("لم يقبل الموقع الأمر. جرّب من لوحة التحكم."), true) } }
    ModalBottomSheet(close, containerColor = pal.bg) { Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        T(L("أدوات المدير"), size = 20, w = FontWeight.ExtraBold, c = pal.accent); T(title, size = 15, c = pal.muted, max = 1)
        Tool(Icons.Filled.Edit, L("تعديل الإعلان"), "", pal.accent) { close(); nav.open(Nav.POST + "&id=$id") }
        own?.let { o -> if (o.given) Tool(Icons.Filled.Undo, L("إرجاع الإعلان إليك"), L("استلمه %s").format(o.name), Color(0xFF2B5FA8)) { undo = true }
            else Tool(Icons.Filled.Share, L("تسليم الإعلان لصاحبه"), if (o.wait) L("أرسلت رابطاً ولم يستلمه بعد. رابط جديد يلغي القديم") else L("رابط ترسله له، يدخل بحسابه فيصبح الإعلان باسمه"), Color(0xFF1F7A52)) { if (!busy) { busy = true; nav.scope.launch { val (j, e) = Manage.claim(id, "new"); busy = false; if (j == null) nav.say(e.ifBlank { L("تعذّر الاتصال") }, true) else { close(); nav.share(L("مرحباً، نشرنا لك إعلان «%s» في بلدنا. افتح الرابط وادخل بحسابك ثم اضغط «استلام الإعلان» ليصبح باسمك وتصلك رسائل المهتمين. الرابط لك وحدك ويعمل مرة واحدة خلال 30 يوماً:").format(j.optString("title")), j.optString("link"), "\n\n" + L("ولتحميل تطبيق بلدنا مجاناً (أندرويد):") + "\n" + Net.abs("app-popup.php?dl=1")) } } } } }
        Tool(Icons.Filled.Visibility, L("من شاهد الإعلان"), L("الأعضاء بأسمائهم، ووقت المشاهدة"), Color(0xFF2B5FA8)) { close(); nav.open("app:seen?ad=$id") }
        Tool(Icons.Filled.VisibilityOff, L("إخفاء الإعلان"), L("يختفي عن الزوار ويبقى محفوظاً"), Color(0xFFA87414)) { ask = "reject" }
        Tool(Icons.Filled.DeleteForever, L("حذف نهائي"), L("لا يمكن استرجاعه"), Color(0xFFC4182C)) { ask = "delete" }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = pal.accent) } }
    if (undo) Confirm(L("إرجاع «%s» من %s إليك؟").format(title, own?.name.orEmpty()), { undo = false }) { undo = false; busy = true; nav.scope.launch { val (j, e) = Manage.claim(id, "undo"); busy = false; close(); if (j == null) nav.say(e.ifBlank { L("تعذّر الاتصال") }, true) else { Net.clearPages(); Store.tick++; nav.say(L("عاد الإعلان إلى حساب %s").format(j.optString("owner"))) } } }
    ask?.let { a -> Confirm((if (a == "delete") L("حذف «%s» نهائياً مع صوره؟ لا يمكن التراجع.") else L("إخفاء «%s» عن الزوار؟")).format(title), { ask = null }) { ask = null; run(a) } } }
@Composable private fun Tool(i: ImageVector, t: String, d: String, c: Color, onClick: () -> Unit) { val sh = RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().clip(sh).background(pal.card).border(1.dp, pal.line, sh).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(44.dp).clip(CircleShape).background(c.copy(alpha = .12f)), Alignment.Center) { Icon(i, null, tint = c) }; Spacer(Modifier.width(13.dp)); Column { T(t, size = 17, w = FontWeight.Bold, c = c); if (d.isNotBlank()) T(d, size = 13, c = pal.muted) } } }

/** بحث الأعضاء ثم تعديل من نريد */
@Composable fun MembersScreen(nav: Nav) { var q by rememberSaveable { mutableStateOf("") }; var l by remember { mutableStateOf<List<Pair<String, String>>?>(null) }; var bad by remember { mutableStateOf(false) }
    LaunchedEffect(q, Store.tick) { delay(if (q.isBlank()) 0 else 450); val r = runCatching { Net.get("admin.php?s=users" + if (q.isBlank()) "" else "&q=" + Uri.encode(q.trim()), false) }.getOrNull(); bad = r == null || Manage.denied(r); l = r?.let { Manage.members(it.doc) }.orEmpty() }
    Column { TitleBar(L("تعديل الأعضاء"), nav); LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item { Field2(q, { q = it }, "", hint = L("ابحث بالاسم أو الرقم أو البريد"), trailing = { Icon(Icons.Filled.Search, null, tint = pal.muted) }) }
        items(l.orEmpty(), key = { it.first }) { (id, n) -> Panel(Modifier.fillMaxWidth(), { nav.open("app:member?id=$id") }, 11.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Avatar(n, size = 48); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { T(n, size = 17, w = FontWeight.Bold, max = 1); T(L("رقم العضوية: %s").format(id), size = 13, c = pal.muted) }; Icon(Icons.Filled.Edit, null, tint = pal.accent) } } }
        if (l == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), Alignment.Center) { Loader() } } else if (l!!.isEmpty()) item { EmptyBox(if (bad) L("لم يقبل الموقع الأمر. جرّب من لوحة التحكم.") else L("لا عضو بهذا الاسم"), Icons.Filled.PersonSearch) } } } }
@Composable fun MemberScreen(s: Screen, nav: Nav) { val id = Parse.param(s.url.replace("app:member", "x"), "id").orEmpty(); val url = Manage.memberUrl(id); var f by remember { mutableStateOf<FormSpec?>(null) }; var err by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }; val sc = nav.scope
    LaunchedEffect(Unit) { f = runCatching { Manage.form(Net.get(url, false)) }.getOrNull(); err = f == null }
    Column { TitleBar(L("تعديل بيانات العضو"), nav, L("تغيير الصورة الرمزية وتحديث الملف الشخصي")) { BarIcon(Icons.Filled.Visibility, L("عرض صفحته")) { nav.open("index.php?p=seller&id=$id") } }
        val x = f; if (x == null) Box(Modifier.fillMaxSize(), Alignment.Center) { if (err) EmptyBox(L("تعذّر فتح بيانات العضو هنا"), Icons.Filled.PersonOff, L("افتح لوحة التحكم")) { nav.back(); nav.open(url) } else Loader() }
        else { fun send(l: List<Pair<String, String>>, u: List<Pair<String, Uri>>) { if (busy) return; busy = true; sc.launch {
                val r = runCatching { Net.post(x.action.ifBlank { url }, l, u) }.getOrNull(); busy = false; val fl = r?.let { Parse.flash(it.doc) }
                if (r == null || r.code >= 400 || Manage.denied(r) || fl?.second == true) nav.say(fl?.first ?: L("لم يصل الطلب. تحقق من الإنترنت ثم أعد المحاولة."), true) else { Net.clearPages(); Store.tick++; nav.back(); nav.say(fl?.first ?: L("تم حفظ بيانات العضو ✅")) } } }
            Box(Modifier.fillMaxSize()) { Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(14.dp), Arrangement.spacedBy(12.dp)) { FaceForm(x, nav, id, busy, { send(FormState(x).pairs(it), emptyList()) }) { l, u -> send(l, u) }; PermRow(id, nav); MemberDevices(id); Spacer(Modifier.height(60.dp)) }; SaveFloat(Modifier.align(Alignment.BottomCenter).imePadding()) } } } }

/** تقييم من خمس نجوم في صف واحد */
fun isRate(f: FormSpec) = f.fields.isEmpty() && f.submits.size == 5 && f.submits.all { it.label.trim() == "★" && it.value.toIntOrNull() in 1..5 }
fun myRate(t: String): Int = Regex("(?:تقييمك|[Pp]uanınız)\\D{0,4}(\\d)").find(t)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..5 } ?: 0
@Composable fun RateBox(f: FormSpec, saved: Int, busy: Boolean, on: (Submit) -> Unit) { var n by remember(saved) { mutableIntStateOf(saved) }; val sh = RoundedCornerShape(22.dp); val gold = Color(0xFFE9AE2E)
    val names = listOf(L("سيئ"), L("مقبول"), L("جيد"), L("جيد جداً"), L("ممتاز"))
    Column(Modifier.fillMaxWidth().clip(sh).background(pal.card).border(1.5.dp, Color(0xFFDDB866), sh).padding(horizontal = 10.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T(L("تقييمك لهذا البائع"), size = 19, w = FontWeight.ExtraBold); T(if (n == 0) L("اضغط على عدد النجوم") else L("اضغط نجمة لتغييره"), size = 13, c = pal.muted); Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) { (1..5).forEach { i -> val last = i == n
            Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(enabled = !busy) { n = i; f.submits.first { it.value == "$i" }.let(on) }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(58.dp).then(if (last) Modifier.clip(CircleShape).background(Color.White).border(2.5.dp, GoldLine, CircleShape) else Modifier), Alignment.Center) { Icon(if (i <= n) Icons.Filled.Star else Icons.Outlined.StarBorder, "$i", Modifier.size(if (last) 38.dp else 42.dp), tint = if (i <= n) gold else Color(0xFFCFC3B4)) }
                FitT(names[i - 1], size = 13, w = FontWeight.Bold, c = if (last) pal.accent else pal.muted, align = TextAlign.Center) } } }
        if (saved > 0) { Spacer(Modifier.height(10.dp)); T("✓ " + L("تقييمك المحفوظ: %s من 5").format("$saved"), Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFEAF7EE)).padding(9.dp), 15, FontWeight.Bold, Color(0xFF1E8E4E), align = TextAlign.Center) }
        if (busy) { Spacer(Modifier.height(8.dp)); LinearProgressIndicator(Modifier.fillMaxWidth(.5f), color = gold) } } }
