@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException

/** تعليق على إعلان */
class Remark(val id: Int, val parent: Int, val name: String, val text: String, val sec: Long, val likes: Int, val liked: Boolean, val owner: Boolean, val del: Boolean)
/** تفاعل الإعلان كما يرسله الموقع. لا يظهر شيء إن لم يكن ملف الموقع مركّباً بعد */
class Social(val me: Boolean, val own: Boolean, val likes: Int, val kind: Int, val kinds: List<Int>, val who: String, val rates: Int, val avg: Double, val mine: Int, val items: List<Remark>, val tok: String) {
    fun roots(): List<Remark> { val ids = items.map { it.id }.toSet(); return items.filter { it.parent == 0 || it.parent !in ids } }
    fun kids(r: Remark) = items.filter { it.parent == r.id }
    companion object {
        /** «أضحكني» أُلغي لأنه يُستعمل للاستهزاء */
        const val LAUGH = 3
        val FACES = listOf("👍", "❤️", "😂", "😮", "😢", "😡"); val SMILES = listOf("😀", "😍", "👍", "👏", "🙏", "🌹", "❤️", "🔥", "🤝", "😮", "😢", "😡", "💯", "✅")
        fun parse(s: String): Social? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return null; val a = j.getJSONArray("items"); val k = j.optJSONArray("kinds")
            Social(j.optInt("me") > 0, j.optBoolean("own"), j.optInt("likes"), j.optInt("kind"), (0 until (k?.length() ?: 0)).map { k!!.getJSONArray(it).getInt(0) }, j.optString("who"), j.optInt("rn"), j.optDouble("ra", 0.0), j.optInt("mine"),
                (0 until a.length()).map { i -> val o = a.getJSONObject(i); Remark(o.getInt("id"), o.optInt("p"), o.optString("u"), o.optString("t"), o.optLong("s"), o.optInt("n"), o.optBoolean("liked"), o.optBoolean("owner"), o.optBoolean("del")) }, j.optString("tok")) }.getOrNull()
        suspend fun of(ad: Int): Social? = try { val r = Net.raw("app-social.php?ad=$ad&v=" + Store.visitor()); Born.read(ad, r); parse(r) } catch (e: IOException) { null }
        /** يعيد الحالة الجديدة، أو سبب الرفض كما كتبه الموقع */
        suspend fun send(ad: Int, tok: String, vararg f: Pair<String, String>): Pair<Social?, String> { val r = Net.postRaw("app-social.php", listOf("ad" to "$ad", "_csrf" to tok) + f); return parse(r) to runCatching { JSONObject(r).optString("err") }.getOrDefault("") }
        fun ago(s: Long): String = when { s < 60 -> L("الآن"); s < 3600 -> L("قبل %s د").format(s / 60); s < 86400 -> L("قبل %s س").format(s / 3600); else -> L("قبل %s يوم").format(s / 86400) }
        fun face(k: Int) = FACES.getOrNull(if (k == LAUGH) 0 else k - 1)
    }
}

/** أقسام الإعلان وروابطها، تفتح القسم بلمسة حتى لمن دخل الإعلان من رابط خارجي */
@Composable fun Trail(l: List<Link>, nav: Nav, m: Modifier = Modifier, end: Boolean = false) = FlowRow(m, horizontalArrangement = Arrangement.spacedBy(6.dp, if (end) Alignment.End else Alignment.Start), verticalArrangement = Arrangement.spacedBy(6.dp)) { l.forEach { x ->
    Row(Modifier.clip(CircleShape).background(pal.soft).border(1.dp, Color(0xFFD9B25C), CircleShape).clickable { nav.open(x.url) }.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) { T(x.label, size = 14, w = FontWeight.Bold, c = pal.accent, max = 1); Icon(Fwd, null, Modifier.size(18.dp), tint = pal.accent) } } }

@Composable fun SocialBox(ad: Int, so: Social, nav: Nav, write: (Remark?) -> Unit, on: (Social) -> Unit) {
    var busy by remember { mutableStateOf(false) }; var faces by remember { mutableStateOf(false) }; var stars by remember { mutableStateOf(false) }; var all by remember { mutableStateOf(false) }; var del by remember { mutableStateOf<Remark?>(null) }; val sh = RoundedCornerShape(20.dp); val red = Color(0xFFE0245E)
    fun member(f: () -> Unit) { if (so.me) f() else nav.open("index.php?p=login") }
    fun send(vararg f: Pair<String, String>, ok: () -> Unit = {}) = member { if (!busy) { busy = true; nav.scope.launch { try { val (n, e) = Social.send(ad, so.tok, *f); if (n != null) { on(n); ok() } else { nav.say(e.ifBlank { L("تعذّر التنفيذ، حدّث الصفحة وحاول ثانية") }, true); Social.of(ad)?.let(on) } } catch (e: IOException) { nav.say(L("لا يوجد اتصال بالإنترنت"), true) } finally { busy = false } } } }
    @Composable fun Btn(m: Modifier, face: String?, icon: androidx.compose.ui.graphics.vector.ImageVector, t: String, c: Color, f: () -> Unit) = Row(m.clickable(onClick = f).padding(vertical = 12.dp), Arrangement.Center, Alignment.CenterVertically) { if (face != null) T(face, size = 18) else Icon(icon, null, Modifier.size(21.dp), tint = c); Spacer(Modifier.width(6.dp)); T(t, size = 15, w = FontWeight.Bold, c = c, max = 1) }
    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Column(Modifier.fillMaxWidth().shadow(2.dp, sh).clip(sh).background(pal.card).border(1.dp, pal.line, sh)) {
            if (so.likes > 0 || so.items.isNotEmpty()) { Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                T(if (so.likes == 0) "" else so.kinds.take(3).mapNotNull { Social.face(it) }.joinToString("") + " " + if (so.who.isBlank()) "${so.likes}" else if (so.likes == 1) so.who else L("%1\$s و%2\$s آخرون").format(so.who, so.likes - 1), Modifier.weight(1f), 14, c = pal.muted, max = 1)
                if (so.items.isNotEmpty()) T(L("%s تعليق").format(so.items.size), size = 14, c = pal.muted, max = 1) }; HorizontalDivider(color = pal.line) }
            if (faces) { Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceEvenly) { Social.FACES.forEachIndexed { i, f -> if (i + 1 != Social.LAUGH) Box(Modifier.size(46.dp).clip(CircleShape).background(if (so.kind == i + 1) pal.soft else Color.Transparent).clickable { faces = false; send("do" to "like", "kind" to "${i + 1}") }, Alignment.Center) { T(f, size = 28, max = 1) } } }; HorizontalDivider(color = pal.line) }
            if (stars) { Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.Center) { (1..5).forEach { i -> Icon(if (i <= so.mine) Icons.Filled.Star else Icons.Outlined.StarBorder, "$i / 5", Modifier.size(48.dp).clip(CircleShape).clickable { stars = false; send("do" to "rate", "stars" to "$i") { nav.say(L("شكراً لتقييمك")) } }.padding(4.dp), tint = Color(0xFFE2A62B)) } }; HorizontalDivider(color = pal.line) }
            Row(Modifier.height(IntrinsicSize.Min)) {
                Btn(Modifier.weight(1f), Social.face(so.kind), Icons.Outlined.ThumbUp, L("أعجبني"), if (so.kind > 0) red else pal.ink) { member { faces = !faces; stars = false } }
                VerticalDivider(color = pal.line); Btn(Modifier.weight(1f), null, Icons.Outlined.ChatBubbleOutline, L("تعليق"), pal.ink) { member { write(null) } }
                if (!so.own) { VerticalDivider(color = pal.line); Btn(Modifier.weight(1f), null, if (so.mine > 0) Icons.Filled.Star else Icons.Outlined.StarBorder, if (so.mine > 0) L("تقييمك %s").format(so.mine) else L("قيّم"), Color(0xFFA9741A)) { member { stars = !stars; faces = false } } } } }
        Column(Modifier.fillMaxWidth().shadow(2.dp, sh).clip(sh).background(pal.card).border(1.dp, pal.line, sh).padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            T(L("التعليقات"), size = 18, w = FontWeight.ExtraBold, c = pal.accent); val roots = so.roots(); val cut = if (all) 0 else (roots.size - 4).coerceAtLeast(0)
            if (roots.isEmpty()) T(L("كن أول من يعلّق على هذا الإعلان"), size = 14, c = pal.muted)
            if (cut > 0) T(L("عرض التعليقات السابقة (%s)").format(cut), Modifier.clickable { all = true }.padding(vertical = 4.dp), 14, FontWeight.Bold, pal.accent)
            @Composable fun One(r: Remark, kid: Boolean) = Row(Modifier.fillMaxWidth().padding(start = if (kid) 38.dp else 0.dp)) { val av = if (kid) 34.dp else 40.dp; val tint = listOf(Color(0xFF7E1020), Color(0xFFA9741A), Color(0xFF1D6A44), Color(0xFF2C4A7A), Color(0xFF6B3A78))[(r.name.hashCode() and 0xFFFF) % 5]
                Box(Modifier.size(av).clip(CircleShape).background(tint).border(1.5.dp, Color(0xFFD9B25C), CircleShape), Alignment.Center) { T(r.name.trim().take(1).ifBlank { "؟" }, size = 16, w = FontWeight.ExtraBold, c = Color.White) }; Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp)).background(if (r.owner && pal !== Gold) Color(0xFFFAF0DF) else pal.soft).padding(horizontal = 12.dp, vertical = 7.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { T(r.name, Modifier.weight(1f, false), 15, FontWeight.Bold, max = 1); if (r.owner) { Spacer(Modifier.width(6.dp)); T(L("صاحب الإعلان"), Modifier.clip(CircleShape).background(pal.brand).padding(horizontal = 9.dp, vertical = 1.dp), 11, FontWeight.Bold, Color(0xFFF6DC93), 1) } }; T(r.text, size = 15) }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) { @Composable fun A(t: String, c: Color, f: () -> Unit) = T(t, Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = f).padding(horizontal = 7.dp, vertical = 5.dp), 13, FontWeight.Bold, c, 1)
                        T(Social.ago(r.sec), Modifier.padding(end = 3.dp), 12, c = pal.muted, max = 1); A(L("أعجبني"), if (r.liked) red else pal.muted) { send("do" to "clike", "id" to "${r.id}") }; A(L("رد"), pal.muted) { member { write(r) } }
                        if (r.del) A(L("حذف"), pal.muted) { del = r } else A(L("إبلاغ"), pal.muted) { send("do" to "report", "id" to "${r.id}") { nav.say(L("وصل بلاغك، شكراً لك")) } }
                        Spacer(Modifier.weight(1f)); if (r.likes > 0) T("❤️ ${r.likes}", size = 13, c = pal.muted, max = 1) } } }
            roots.drop(cut).forEach { r -> key(r.id) { One(r, false); so.kids(r).forEach { k -> key(k.id) { One(k, true) } } } }
            if (!so.me) MainBtn(L("سجّل الدخول لتعلّق"), Modifier.fillMaxWidth(), ghost = true) { nav.open("index.php?p=login") }
            else Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape).background(pal.bg).border(1.5.dp, Color(0xFFD9B25C), CircleShape).clickable { write(null) }.padding(horizontal = 17.dp), Alignment.CenterStart) { T(L("اكتب تعليقاً..."), size = 15, c = pal.muted, max = 1) }; Spacer(Modifier.width(8.dp)); T("😀", Modifier.clip(CircleShape).clickable { write(null) }.padding(6.dp), 25, max = 1) } } }
    del?.let { r -> Confirm(L("حذف هذا التعليق؟"), { del = null }) { del = null; send("do" to "del", "id" to "${r.id}") } }
}

/** شريط الكتابة ملتصق فوق لوحة المفاتيح، فيبقى ما تكتبه ظاهراً */
@Composable fun Composer(ad: Int, so: Social, reply: Remark?, nav: Nav, done: () -> Unit, on: (Social) -> Unit) { var text by androidx.compose.runtime.saveable.rememberSaveable(ad) { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; val focus = remember { FocusRequester() }; val fm = LocalFocusManager.current
    LaunchedEffect(reply) { kotlinx.coroutines.delay(60); runCatching { focus.requestFocus() } }; androidx.activity.compose.BackHandler { fm.clearFocus(); done() }
    fun send() { if (busy || text.isBlank()) return; busy = true; nav.scope.launch { try { val (n, e) = Social.send(ad, so.tok, "do" to "comment", "text" to text, "parent" to "${reply?.id ?: 0}"); if (n != null) { on(n); text = ""; fm.clearFocus(); nav.say(L("نُشر تعليقك")); done() } else nav.say(e.ifBlank { L("تعذّر التنفيذ، حدّث الصفحة وحاول ثانية") }, true) } catch (e: IOException) { nav.say(L("لا يوجد اتصال بالإنترنت"), true) } finally { busy = false } } }
    Column(Modifier.fillMaxWidth().background(pal.card)) { HorizontalDivider(color = Color(0xFFD9B25C), thickness = 1.5.dp)
        Row(Modifier.fillMaxWidth().background(pal.soft).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) { T(reply?.let { L("رد على %s").format(it.name) } ?: L("تعليق"), Modifier.weight(1f), 14, FontWeight.Bold, pal.accent, 1); IconButton({ fm.clearFocus(); done() }, Modifier.size(38.dp)) { Icon(Icons.Filled.Close, L("إلغاء"), Modifier.size(19.dp), tint = pal.accent) } }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp)) { Social.SMILES.forEach { e -> Box(Modifier.size(43.dp).clip(CircleShape).clickable { if (text.length + e.length <= 500) text += e }, Alignment.Center) { T(e, size = 24, max = 1) } } }
        Row(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) { Field2(text, { text = it.take(500) }, "", Modifier.weight(1f).focusRequester(focus), hint = L("اكتب تعليقاً..."), lines = if (text.length > 34 || text.contains('\n')) 3 else 1); Spacer(Modifier.width(8.dp))
            Box(Modifier.size(50.dp).clip(CircleShape).background(if (text.isBlank()) pal.muted else pal.brand).clickable(enabled = text.isNotBlank() && !busy) { send() }, Alignment.Center) { if (busy) CircularProgressIndicator(Modifier.size(22.dp), Color.White, 2.dp) else Icon(Icons.AutoMirrored.Filled.Send, L("إرسال"), tint = Color.White) } } } }

/** تاريخ نشر الإعلان كاملاً. صفحة الموقع تكتب «قبل 3 أيام» فقط */
object Born {
    val at = androidx.compose.runtime.mutableStateMapOf<Int, Long>()
    fun read(ad: Int, s: String) { runCatching { JSONObject(s).optLong("born") }.getOrDefault(0L).let { if (it > 0) at[ad] = it } }
    private val EN = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"); private val AR = listOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"); private val TR = listOf("Pazar", "Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi")
    /** بتوقيت الهاتف: الخميس 31/12/2026، الساعة 21:40 */
    fun full(sec: Long, tr: Boolean = Lang.tr, z: java.util.TimeZone = java.util.TimeZone.getDefault()): String { if (sec <= 0) return ""; val c = java.util.Calendar.getInstance(z, java.util.Locale.US).apply { timeInMillis = sec * 1000 }
        fun g(f: Int) = c.get(f)
        fun p(n: Int) = "$n".padStart(2, '0')
        val day = (if (tr && Lang.en) EN else if (tr) TR else AR)[g(java.util.Calendar.DAY_OF_WEEK) - 1]; val d = "${g(java.util.Calendar.DAY_OF_MONTH)}/${g(java.util.Calendar.MONTH) + 1}/${g(java.util.Calendar.YEAR)}"; val t = p(g(java.util.Calendar.HOUR_OF_DAY)) + ":" + p(g(java.util.Calendar.MINUTE)); return if (tr) "$day $d, $t" else "$day $d، الساعة $t" }
}
