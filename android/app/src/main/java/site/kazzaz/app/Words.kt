package site.kazzaz.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** المدير: تشغيل الإنكليزية وتعديل أي كلمة فيها. الكلمة التي لها نص عربي وتركي تُحفظ بالاثنين، لأن الموقع يعرفها بالتركية */
@Composable fun WordsScreen(nav: Nav) { val ctx = LocalContext.current; var q by remember { mutableStateOf("") }; var edit by remember { mutableStateOf<String?>(null) }; var fresh by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }; var rev by remember { mutableIntStateOf(0) }; var on by remember { mutableStateOf(En.on) }
    LaunchedEffect(Unit) { runCatching { En.load(ctx.assets.open("en.json").bufferedReader().use { it.readText() }) }; rev++; En.fetch(); on = En.on; rev++ }
    fun send(vararg f: Pair<String, String>) { if (busy) return; busy = true; nav.scope.launch { val e = En.save(*f); busy = false; on = En.on; rev++; nav.say(e ?: L("حُفظت الترجمة ✅"), e != null); if (e == null) { edit = null; fresh = false } } }
    val all = remember(rev) { val m = LinkedHashMap<String, String>(); En.source.forEach { (k, v) -> m[k] = En.mine[k] ?: v }; val own = TR.values.toSet(); En.words.forEach { (k, v) -> if (k !in m && k !in own) m[k] = En.mine[k] ?: v }; En.mine.forEach { (k, v) -> if (k !in own) m.putIfAbsent(k, v) }; m.toList() }
    val hits = remember(all, q) { val n = Smart.norm(q); if (n.isBlank()) all else all.filter { (k, v) -> Smart.norm(k).contains(n) || Smart.norm(v).contains(n) || Smart.norm(TR[k].orEmpty()).contains(n) } }; val mine = hits.filter { it.first in En.mine }
    Column { TitleBar(L("اللغة الإنكليزية"), nav); LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item { Panel(Modifier.fillMaxWidth(), { send("do" to "on", "on" to if (on) "0" else "1") }) { Row(verticalAlignment = Alignment.CenterVertically) { Emo("🇬🇧", 26); Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { T(L("الإنكليزية مفعّلة"), size = 17, w = FontWeight.ExtraBold); T(if (on) L("من لغة جهازه إنكليزية يرى الموقع والتطبيق بالإنكليزية") else L("متوقفة. يظهر الموقع والتطبيق بالعربية والتركية فقط"), size = 14, c = pal.muted) }; Spacer(Modifier.width(8.dp)); Switch(on, { send("do" to "on", "on" to if (on) "0" else "1") }, colors = SwitchDefaults.colors(checkedTrackColor = pal.accent)) } } }
        item { Field2(q, { q = it }, "", hint = L("ابحث عن كلمة لتعديلها"), trailing = { Icon(Icons.Filled.Search, null, tint = pal.muted) }) }
        item { Row(verticalAlignment = Alignment.CenterVertically) { T(L("اضغط على أي كلمة لتغيير ترجمتها، فتصل للجميع فوراً"), Modifier.weight(1f), 13, c = pal.muted); Spacer(Modifier.width(8.dp)); MainBtn(L("إضافة كلمة"), Modifier, Icons.Filled.Add, true) { fresh = true } } }
        if (mine.isNotEmpty()) { item { Head(L("كلمات عدّلتها (%s)").format(mine.size)) }; items(mine, { "m" + it.first }) { Word(it, true) { edit = it.first } } }
        item { Head(L("كل الكلمات (%s)").format(hits.size)) }; items(hits, { it.first }) { Word(it, it.first in En.mine) { edit = it.first } } } }
    if (edit != null || fresh) { var key by remember { mutableStateOf(edit.orEmpty()) }; var v by remember { mutableStateOf(edit?.let { e -> all.firstOrNull { it.first == e }?.second }.orEmpty()) }
        AlertDialog({ edit = null; fresh = false }, containerColor = pal.card, title = { if (fresh) T(L("كلمة جديدة من الموقع"), size = 18, w = FontWeight.ExtraBold) else Raw(key, FontWeight.Bold, pal.ink) }, text = { Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { if (fresh) Field2(key, { key = it.take(200) }, L("اكتبها كما تظهر في الموقع بالعربية أو التركية")); Field2(v, { v = it.take(300) }, L("الترجمة الإنكليزية")); T(L("اتركه فارغاً لتعود الترجمة الأصلية"), size = 13, c = pal.muted) } },
            confirmButton = { TextButton({ if (key.isNotBlank()) send("do" to "word", "k" to key.trim(), "k2" to TR[key].orEmpty(), "v" to v.trim()) }) { T(L("حفظ"), size = 16, w = FontWeight.ExtraBold, c = pal.accent) } }, dismissButton = { TextButton({ edit = null; fresh = false }) { T(L("إلغاء"), c = pal.muted) } }) } }
@Composable private fun Word(x: Pair<String, String>, mine: Boolean, tap: () -> Unit) = Panel(Modifier.fillMaxWidth(), tap) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Raw(x.second, FontWeight.Bold, pal.ink); Raw(x.first, FontWeight.Normal, pal.muted) }; if (mine) Icon(Icons.Filled.Check, null, tint = Color(0xFF1E8E4E)) else Icon(Icons.Filled.Edit, null, Modifier.size(19.dp), tint = pal.gold) } }
/** بلا ترجمة، ليرى المدير الأصل كما هو */
@Composable private fun Raw(s: String, w: FontWeight, c: Color) = Text(s, fontFamily = Tajawal, fontWeight = w, color = c, fontSize = androidx.compose.ui.unit.TextUnit(if (w == FontWeight.Bold) 16f else 14f, androidx.compose.ui.unit.TextUnitType.Sp))
