package site.kazzaz.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException

/** المدير: إبلاغ محركات البحث بالإعلانات */
class Seo(val n: Int, val ago: Long, val code: Int, val wait: Int, val ads: Int, val map: String, val csrf: String) { companion object {
    fun parse(s: String): Seo? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return null; Seo(j.optInt("n"), j.optLong("at", -1), j.optInt("code"), j.optInt("wait"), j.optInt("ads"), j.optString("map"), j.optString("csrf")) }.getOrNull() } }
@Composable fun SeoScreen(nav: Nav) { var x by remember { mutableStateOf<Seo?>(null) }; var bad by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }; val clip = LocalClipboardManager.current
    LaunchedEffect(Unit) { x = try { Seo.parse(Net.raw("app-seo.php")) } catch (e: IOException) { null }; bad = x == null }
    fun send(all: Boolean) { val c = x?.csrf ?: return; if (busy) return; busy = true; nav.scope.launch { val r = try { Net.postRaw("app-seo.php", listOf("_csrf" to c, "do" to if (all) "all" else "new"), 30) } catch (e: IOException) { "" }; busy = false; val n = Seo.parse(r); if (n == null) nav.say(Center.why(r).ifBlank { L("تعذّر الاتصال") }, true) else { x = n; val ok = n.code == 200 || n.code == 202; nav.say(if (ok) L("وصل البلاغ إلى محركات البحث ✅") else L("لم يُقبل البلاغ الآن، سيُعاد تلقائياً"), !ok) } } }
    Column { TitleBar(L("محركات البحث"), nav); val s = x
        if (s == null) Box(Modifier.fillMaxSize(), Alignment.Center) { if (bad) EmptyBox(L("ثبّت تحديث الموقع أولاً"), Icons.Filled.TravelExplore) else Loader() }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Emo("🔎", 26); Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { T(L("إبلاغ تلقائي بكل إعلان جديد"), size = 17, w = FontWeight.ExtraBold); T(L("خلال عشر دقائق من النشر يصل رابط الإعلان إلى بينغ وياندكس ومن معهما"), size = 14, c = pal.muted) } }
                Spacer(Modifier.height(12.dp)); SpecRows(listOf(L("إعلانات معروضة") to "%,d".format(java.util.Locale.US, s.ads), L("روابط أُرسلت") to "%,d".format(java.util.Locale.US, s.n), L("بانتظار الإرسال") to "%,d".format(java.util.Locale.US, s.wait), L("آخر إرسال") to if (s.ago < 0) "—" else Stats.ago(s.ago), L("النتيجة") to when (s.code) { 0 -> "—"; 200, 202 -> L("مقبول ✅"); else -> L("لم يُقبل (%s)").format(s.code) }))
                Spacer(Modifier.height(12.dp)); MainBtn(L("أرسل الموقع كله الآن"), Modifier.fillMaxWidth(), Icons.Filled.RocketLaunch, busy = busy) { send(true) } } }
            item { Panel(Modifier.fillMaxWidth()) { T(L("جوجل: مرة واحدة منك"), size = 17, w = FontWeight.ExtraBold, c = pal.accent); Spacer(Modifier.height(6.dp)); T(L("جوجل لا يقبل البلاغ من المواقع، بل يقرأ خريطتها. افتح Search Console بحساب جوجل، أضف kazzaz.site، ثم الصق رابط الخريطة في خانة Sitemaps."), size = 15); Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MainBtn(L("انسخ رابط الخريطة"), Modifier.weight(1f), Icons.Filled.ContentCopy, true) { clip.setText(AnnotatedString(s.map)); nav.say(L("نُسخ الرابط ✅")) }; MainBtn("Search Console", Modifier.weight(1f), Icons.Filled.OpenInNew) { nav.external("https://search.google.com/search-console") } } } }
            item { Note(L("لا أحد يضمن المرتبة الأولى. يرفعها: إعلانات كثيرة بعناوين واضحة ووصف حقيقي وصور خاصة بك، ومواقع وصفحات تضع رابط موقعك.")) } } } }
