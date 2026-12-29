package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.IOException

/** الزوار الفعليون. يرسل كل جهاز رقماً عشوائياً لا يدل على صاحبه، والأرقام لا يعطيها الموقع إلا للمدير */
class Stats(val today: Int, val yesterday: Int, val week: Int, val month: Int, val online: Int, val since: Int, val site: Boolean, val days: List<Pair<Int, Int>>) {
    companion object {
        fun parse(s: String): Stats? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) return null; val a = j.getJSONArray("days"); fun n(k: String) = j.optInt(k)
            Stats(n("today"), n("yesterday"), n("week"), n("month"), n("online"), n("since"), j.optBoolean("site"), (0 until a.length()).map { a.getJSONObject(it).let { d -> d.getInt("d") to d.getInt("n") } }) }.getOrNull()
        suspend fun load(): Stats? = try { parse(Net.raw("app-stats.php")) } catch (e: IOException) { null }
        suspend fun ping() { try { Net.postRaw("app-stats.php", listOf("v" to Store.visitor(), "s" to "app")) } catch (e: IOException) { } }
        /** 20261229 تصبح 12/29 */
        fun date(d: Int) = "${d % 100}/${d / 100 % 100}"
    }
}

@Composable fun StatsScreen(nav: Nav) { var x by remember { mutableStateOf<Stats?>(null) }; var bad by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { val n = Stats.load(); if (n != null) x = n; bad = n == null && x == null; delay(30_000) } }
    Column { TitleBar(L("زوار بلدنا"), nav); val s = x
        if (s == null) Box(Modifier.fillMaxSize(), Alignment.Center) { if (bad) EmptyBox(L("الأرقام تظهر للمدير العام بعد تركيب تحديث الموقع"), Icons.Filled.QueryStats) else Loader() }
        else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { val sh = RoundedCornerShape(24.dp); Column(Modifier.fillMaxWidth().clip(sh).brandBg().border(2.dp, GoldLine, sh).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                T(L("زوار اليوم"), size = 17, w = FontWeight.Bold, c = pal.onBrand); T("%,d".format(java.util.Locale.US, s.today), size = 54, w = FontWeight.ExtraBold, c = Color(0xFFF6DC93), max = 1)
                val d = s.today - s.yesterday; T(if (s.since >= (s.days.lastOrNull()?.first ?: 0)) L("بدأ العد اليوم") else if (d == 0) L("مثل أمس") else if (d > 0) L("أكثر من أمس بـ %s").format(d) else L("أقل من أمس بـ %s حتى الآن").format(-d), size = 14, c = pal.onBrand)
                Spacer(Modifier.height(9.dp)); Row(Modifier.clip(CircleShape).background(Color(0x33FFFFFF)).padding(horizontal = 15.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF3ED36B))); Spacer(Modifier.width(8.dp)); T(L("متواجدون الآن: %s").format(s.online), size = 15, w = FontWeight.Bold, c = pal.onBrand, max = 1) } } }
            item { Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { Num(L("أمس"), s.yesterday, Icons.Outlined.History); Num(L("آخر 7 أيام"), s.week, Icons.Outlined.DateRange); Num(L("آخر 30 يوماً"), s.month, Icons.Outlined.CalendarMonth) } }
            item { Panel(Modifier.fillMaxWidth()) { T(L("آخر 14 يوماً"), size = 17, w = FontWeight.ExtraBold, c = pal.accent); Spacer(Modifier.height(10.dp)); val top = s.days.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
                Row(Modifier.fillMaxWidth().height(150.dp), Arrangement.spacedBy(4.dp), Alignment.Bottom) { s.days.forEachIndexed { i, (d, n) -> val now = i == s.days.size - 1; Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.Bottom, Alignment.CenterHorizontally) {
                    if (n > 0) FitT("$n", size = 11, w = FontWeight.Bold, c = if (now) pal.accent else pal.muted); Box(Modifier.fillMaxWidth().height((3 + 100 * n / top).dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(if (now) pal.accent else Color(0xFFD9B25C)))
                    T(if (i % 2 == 1) "${d % 100}" else " ", size = 11, c = pal.muted, max = 1) } } } } }
            if (!s.site) item { Note(L("زوار المتصفح لا يُحسبون الآن، لأن بطاقة تحميل التطبيق متوقفة في الموقع"), "err") }
            item { T(L("كل جهاز يُحسب مرة واحدة في اليوم. لا تُحسب زياراتك أنت ولا محركات البحث."), Modifier.fillMaxWidth(), 13, c = pal.muted, align = TextAlign.Center) } } } }
@Composable private fun RowScope.Num(t: String, n: Int, i: ImageVector) { val sh = RoundedCornerShape(18.dp); Column(Modifier.weight(1f).clip(sh).background(pal.card).border(1.2.dp, Color(0xFFD9B25C), sh).padding(horizontal = 5.dp, vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(i, null, Modifier.size(25.dp), tint = pal.accent); FitT("%,d".format(java.util.Locale.US, n), size = 23, w = FontWeight.ExtraBold); FitT(t, size = 13, c = pal.muted) } }
