package site.kazzaz.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.IOException

/** البقاء داخلاً: الاستضافة تمسح الجلسة الخاملة، فيعيدها التطبيق بمفتاح محفوظ فيه، ولا يبطل إلا بتسجيل الخروج */
object Stay {
    private val sp get() = Store.sp; private val key get() = sp.getString("stay", "")!!; private val one = Mutex()
    /** يزيد مع كل إعادة جلسة، فلا تعيدها عدة صفحات معاً */
    @Volatile var gen = 0; private set
    @Volatile private var good = 0L; private var tried = 0L
    val on get() = key.isNotEmpty()
    fun ok() { good = System.currentTimeMillis() }
    fun read(s: String): JSONObject? = runCatching { JSONObject(s) }.getOrNull()
    /** بعد الدخول بأي طريقة، ثم مرة كل أسبوع */
    suspend fun keep() { if (!Store.logged || Store.csrf.isBlank() || on && System.currentTimeMillis() - sp.getLong("stay_at", 0) < 7 * 86400_000L) return
        try { val j = read(Net.postRaw("app-stay.php", listOf("do" to "keep", "key" to key, "_csrf" to Store.csrf))) ?: return; if (!j.optBoolean("ok")) return
            val e = sp.edit().putLong("stay_at", System.currentTimeMillis()); j.optString("key").let { if (it.length == 64) e.putString("stay", it) }; e.apply() } catch (e: IOException) { } }
    suspend fun back(from: Int): Boolean = one.withLock { if (from != gen) return true; if (!on || System.currentTimeMillis() - tried < 15_000) return false; tried = System.currentTimeMillis()
        try { val j = read(Net.postRaw("app-stay.php", listOf("do" to "back", "key" to key))) ?: return false
            if (j.optBoolean("gone")) { clear(); return false }; if (!j.optBoolean("ok")) return false
            j.optString("csrf").let { if (it.isNotBlank()) Store.csrf = it }; gen++; tried = 0; ok(); true } catch (e: IOException) { tried = 0; false } }
    private fun clear() = sp.edit().remove("stay").remove("stay_at").apply()
    /** خرج العضو بنفسه */
    suspend fun drop(all: Boolean = false) { val k = key; if (k.isEmpty()) return; clear(); try { Net.postRaw("app-stay.php", if (all) listOf("do" to "dropall", "_csrf" to Store.csrf) else listOf("do" to "drop", "key" to k)) } catch (e: IOException) { } }
    /** نموذج بقي مفتوحاً طويلاً قبل إرساله: نتأكد من الجلسة أولاً ونجدّد رمز الحماية */
    suspend fun fresh(l: List<Pair<String, String>>): List<Pair<String, String>> { if (!on || !Store.logged || l.none { it.first == "_csrf" } || System.currentTimeMillis() - good < 8 * 60_000) return l
        return if (back(gen)) l.map { if (it.first == "_csrf") "_csrf" to Store.csrf else it } else l }
}

/** الزائر يشاهد عدة إعلانات ثم يُطلب منه الدخول. في التطبيق فقط، والمدير يغيّر العدد */
object Gate {
    var max by mutableIntStateOf(3); private set
    private val seen = mutableStateListOf<Int>()
    /** الإعلان الذي توقف عنده، نفتحه له بعد الدخول */
    var wait: Int? = null
    fun init() { max = Store.sp.getInt("gate", 3); seen += Store.sp.getString("gate_seen", "")!!.split(",").mapNotNull { it.toIntOrNull() } }
    fun set(n: Int) { max = n; Store.sp.edit().putInt("gate", n).apply() }
    suspend fun fetch() { try { Stay.read(Net.raw("app-stay.php?cfg=1"))?.let { if (it.optBoolean("ok")) set(it.optInt("gate", 3)) } } catch (e: IOException) { } }
    fun saw(id: Int) { if (Store.logged || id < 1 || id in seen) return; seen += id; while (seen.size > 60) seen.removeAt(0); Store.sp.edit().putString("gate_seen", seen.joinToString(",")).apply() }
    fun shut(id: Int?): Boolean = id != null && shut(id, Store.logged, max, seen)
    fun shut(id: Int, logged: Boolean, max: Int, seen: List<Int>) = !logged && max > 0 && id !in seen && seen.size >= max
    suspend fun save(n: Int): String? = try { val j = Stay.read(Net.postRaw("app-stay.php", listOf("do" to "gate", "n" to "$n", "_csrf" to Store.csrf))); if (j?.optBoolean("ok") == true) { set(n); null } else j?.optString("err")?.ifBlank { null } ?: L("ركّب تحديث الموقع أولاً") } catch (e: IOException) { L("لا يوجد اتصال بالإنترنت") }
}

@Composable fun GateScreen(id: Int, nav: Nav) { LaunchedEffect(id) { Gate.wait = id }; var fb by remember { mutableStateOf(Store.sp.getBoolean("fb", false)) }
    LaunchedEffect(Unit) { runCatching { fb = Net.raw("oauth-facebook.php?ping=1").trim() == "baladna-fb-1" } }
    Column { TitleBar(L("تفاصيل الإعلان"), nav); Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), Arrangement.Center, Alignment.CenterHorizontally) { val sh = RoundedCornerShape(24.dp)
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().shadow(8.dp, sh).clip(sh).background(pal.card).border(2.dp, GoldLine, sh).padding(20.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Box(Modifier.size(96.dp).clip(CircleShape).brandBg().border(2.5.dp, GoldLine, CircleShape), Alignment.Center) { Image(painterResource(R.drawable.st_mark), null, Modifier.size(62.dp)) }
            T(L("سجّل الدخول لتتابع التصفح"), size = 21, w = FontWeight.ExtraBold, c = pal.accent, align = TextAlign.Center)
            T(L("شاهدت عدة إعلانات كزائر. الدخول مجاني وبضغطة واحدة، ونعيدك إلى هذا الإعلان مباشرة."), size = 15, c = pal.muted, align = TextAlign.Center)
            GoogleBtn("login", nav); if (fb) FacebookBtn("login", nav)
            MainBtn(L("الدخول بالبريد الإلكتروني"), Modifier.fillMaxWidth(), Icons.Outlined.Email, ghost = true) { nav.open("index.php?p=login") }
            MainBtn(L("حساب جديد"), Modifier.fillMaxWidth(), ghost = true) { nav.open("index.php?p=register") } } } } }

@OptIn(ExperimentalLayoutApi::class)
@Composable fun GateSetScreen(nav: Nav) { LaunchedEffect(Unit) { Gate.fetch() }; Column { TitleBar(L("دخول زوار التطبيق"), nav); Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), Arrangement.spacedBy(12.dp)) {
    Panel(Modifier.fillMaxWidth()) { T(L("بعد كم إعلان يُطلب تسجيل الدخول؟"), size = 18, w = FontWeight.ExtraBold, c = pal.accent); T(L("للتطبيق فقط. الموقع يبقى مفتوحاً للجميع ولمحركات البحث."), size = 14, c = pal.muted); Spacer(Modifier.height(11.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { listOf(1, 2, 3, 5, 10, 0).forEach { n -> PickPill(if (n == 0) L("بلا طلب") else "$n", Gate.max == n) { nav.scope.launch { val e = Gate.save(n); nav.say(e ?: L("تم الحفظ ✅"), e != null) } } } } } } } }
