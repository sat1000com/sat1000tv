package site.kazzaz.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.io.IOException

/** ما يضيفه العضو إلى بطاقته: شركته وعمله ومنطقته، وعدد من زار ملفه */
class MemberInfo(val views: Int, val rank: String, val f: Map<String, String>) {
    companion object { val KEYS = listOf("company", "craft", "trade", "work", "area")
        fun label(k: String) = when (k) { "company" -> L("صاحب شركة"); "craft" -> L("المهنة"); "trade" -> L("تاجر"); "work" -> L("نوع العمل"); else -> L("المنطقة") }
        fun hint(k: String) = when (k) { "company" -> L("مثال: مجموعة قزاز"); "craft" -> L("مثال: مصمم واجهات"); "trade" -> L("مثال: تاجر سيارات"); "work" -> L("مثال: تجارة واستشارات"); else -> L("مثال: حلب الجديدة") }
        fun icon(k: String) = when (k) { "company" -> "🏢"; "craft" -> "🎨"; "trade" -> "🤝"; "work" -> "💼"; else -> "🏠" }
        fun read(s: String): MemberInfo? = runCatching { val j = JSONObject(s); if (!j.optBoolean("ok")) null else MemberInfo(j.optInt("views"), j.optString("rank"), KEYS.associateWith { j.optString(it) }) }.getOrNull()
        suspend fun of(id: String): MemberInfo? = try { read(Net.raw("app-member.php?id=$id")) } catch (e: IOException) { null }
        suspend fun see(id: String) { try { Net.postRaw("app-member.php", listOf("do" to "see", "id" to id)) } catch (e: IOException) { } }
        suspend fun save(f: Map<String, String>): String? = try { val j = Stay.read(Net.postRaw("app-member.php", listOf("do" to "save", "_csrf" to Store.csrf) + f.toList())); if (j?.optBoolean("ok") == true) null else j?.optString("err")?.ifBlank { null } ?: L("ركّب تحديث الموقع أولاً") } catch (e: IOException) { L("لا يوجد اتصال بالإنترنت") } } }

private val Edge = Color(0xFFD9B25C)
@Composable fun CardBox(t: String, m: Modifier = Modifier, body: @Composable ColumnScope.() -> Unit) { val sh = RoundedCornerShape(18.dp); val dark = pal === Gold
    Column(m.fillMaxWidth().shadow(4.dp, sh).clip(sh).background(Brush.verticalGradient(if (dark) listOf(pal.card, pal.card) else listOf(Color(0xFFFEFCF8), Color(0xFFF8F1E5)))).border(1.5.dp, Edge, sh).padding(14.dp)) { T(t, size = 19, w = FontWeight.ExtraBold); Spacer(Modifier.height(8.dp)); body() } }
@Composable private fun Line(e: String, k: String, v: String, last: Boolean = false, flag: String = "") { Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { Emo(e, 18); Spacer(Modifier.width(8.dp)); T(k, size = 15, w = FontWeight.Medium); Spacer(Modifier.width(10.dp)); Row(Modifier.weight(1f), Arrangement.End, Alignment.CenterVertically) { if (flag.isNotEmpty()) { Emo(flag, 17); Spacer(Modifier.width(7.dp)) }; T(v, size = 15, w = FontWeight.Medium, c = pal.accent, align = TextAlign.End) } }; if (!last) HorizontalDivider(color = Color(0x59D9B25C)) }

/** الهوية: صورة في طوق ذهبي، والاسم واللقب، وشعار بلدنا بين زخرفتين */
@Composable fun MemberHero(m: Block.Member, num: String, on: Boolean?, place: String, iso: String, rank: String, admin: Boolean) { val sh = RoundedCornerShape(20.dp); val a = pal.brand; val b = pal.brandDark; val dark = pal === Gold; val wide = LocalConfiguration.current.screenWidthDp >= 560; val n = num.filter { it.isDigit() }.toIntOrNull()
    Box(Modifier.fillMaxWidth().drawnOnce { val h = size.height * .55f; val c = 26.dp.toPx(); drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, h - c); quadraticBezierTo(size.width, h, size.width - c, h); lineTo(c, h); quadraticBezierTo(0f, h, 0f, h - c); close() }, Brush.verticalGradient(listOf(b, a), 0f, h)) }.padding(start = 14.dp, end = 14.dp, top = 16.dp)) {
        Row(Modifier.fillMaxWidth().shadow(8.dp, sh).clip(sh).background(if (dark) Brush.verticalGradient(listOf(pal.card, pal.card)) else Brush.verticalGradient(if (pal === Green) listOf(Color(0xFF86B598), Color(0xFFD9E8DB), Color(0xFFF8F4E6)) else listOf(Color(0xFFB98089), Color(0xFFE9D5CB), Color(0xFFF8EFE2)))).border(2.dp, GoldLine, sh).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Box(contentAlignment = Alignment.BottomCenter) { Box(Modifier.padding(bottom = 13.dp).clip(CircleShape).background(b).border(4.dp, GoldLine, CircleShape).padding(8.dp).border(2.dp, GoldLine, CircleShape).padding(2.dp)) { Avatar(m.name, m.img, 88) }
                    if (m.verified) Row(Modifier.clip(CircleShape).background(Color(0xFF1E8E45)).border(1.dp, Color(0xFF7FE0A0), CircleShape).padding(horizontal = 10.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Verified, null, Modifier.size(17.dp), tint = Color.White); Spacer(Modifier.width(5.dp)); T(L("موثّق رسمياً"), size = 13, w = FontWeight.Bold, c = Color.White, max = 1) } }
                if (on != null) { val c = if (on) Color(0xFF1E8E45) else Color(0xFF7A706E); Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(9.dp).clip(CircleShape).background(if (on) Color(0xFF25B457) else c)); Spacer(Modifier.width(6.dp)); T(if (on) L("متصل الآن") else L("غير متصل"), size = 14, w = FontWeight.Medium, c = c, max = 1) } } }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) { val ink = if (dark) pal.ink else if (pal === Green) Color(0xFF0B3320) else Color(0xFF3A1016)
                FitT(m.name, size = 26, w = FontWeight.ExtraBold, c = if (dark) pal.gold else if (pal === Green) Color(0xFF06301B) else Color(0xFF5E0A17))
                if (n != null) { val r = RoundedCornerShape(7.dp); Row(Modifier.clip(r).background(Brush.horizontalGradient(listOf(Color(0xFFF6DC93), Color(0xFFC9A04A)))).border(1.dp, Color(0xFFFBEBBB), r).padding(horizontal = 9.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { T("🎖️", size = 15, max = 1); Spacer(Modifier.width(5.dp)); FitT(if (n == 1) L("العضو الأول • مؤسس") else L("العضو رقم %s").format("$n"), size = 15, w = FontWeight.Bold, c = Color(0xFF5E0A17)) } }
                listOf(if (admin) L("المدير العام") else m.role, rank).filter { it.isNotBlank() && it !in setOf("عضو", "Üye", m.name) }.distinct().joinToString(" • ").let { if (it.isNotBlank()) T(it, size = 15, w = FontWeight.Medium, c = ink) }
                if (place.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Place, null, Modifier.size(20.dp), tint = pal.accent); Spacer(Modifier.width(5.dp)); FitT(place, Modifier.weight(1f, false), 16, FontWeight.Medium, ink); if (iso.isNotEmpty()) { Spacer(Modifier.width(7.dp)); Emo(flagOf(iso), 17) } }
                if (n != null) FitT(L("رقم العضوية: %s").format("\u2066#%06d\u2069".format(java.util.Locale.US, n)), size = 14, c = if (dark) pal.muted else Color(0xFF6E5A55)) }
            if (wide) { Spacer(Modifier.width(10.dp)); Box(Modifier.size(136.dp).drawBehind { stars(Color(0xFFC9A04A).copy(alpha = .5f), 34.dp) }.border(1.5.dp, GoldLine, RoundedCornerShape(30.dp)), Alignment.Center) { Image(painterResource(R.drawable.st_mark), null, Modifier.size(96.dp)) } } } } }

@Composable fun MemberStats(now: Int, sold: Int?, rate: String?, votes: Int, m: Modifier) = CardBox(L("إحصائيات العضو"), m) { Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
    @Composable fun RowScope.S(e: String, t: String, v: String, small: Boolean = false) { val r = RoundedCornerShape(13.dp); Column(Modifier.weight(1f).fillMaxHeight().clip(r).background(if (pal === Gold) pal.soft else Color(0xFFFFFAEE)).border(1.3.dp, Color(0xB3E8C878), r).padding(horizontal = 6.dp, vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) { T(e, size = 23, max = 1); FitT(t, size = 13, c = pal.muted); FitT(v, size = if (small) 14 else 22, w = FontWeight.ExtraBold, c = pal.accent) } }
    S("📣", L("معروض الآن"), "$now"); if (sold != null) S("🤝", L("المبيعات"), "$sold"); S("⭐", L("التقييم"), rate?.let { if (votes > 0) "$it ($votes)" else it } ?: "—") } }

/** جهاز صاحب الملف يظهر له وحده، وللمدير أجهزة الجميع */
@Composable fun MyDevice(m: Modifier) { val ctx = LocalContext.current; val x by produceState(Stats.model) { Phones.load(ctx); value = Phones.name(Stats.model).ifBlank { Stats.model } }
    CardBox(L("حالة النشاط والجهاز"), m) { Row(verticalAlignment = Alignment.CenterVertically) { val r = RoundedCornerShape(13.dp); Box(Modifier.size(50.dp).clip(r).background(if (pal === Gold) pal.soft else Color(0xFFFFFAEE)).border(1.3.dp, Color(0xB3E8C878), r), Alignment.Center) { T("📱", size = 23, max = 1) }; Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) { FitT(x, size = 17, w = FontWeight.ExtraBold); Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF25B457))); Spacer(Modifier.width(6.dp)); FitT(L("متصل الآن") + " • Android " + android.os.Build.VERSION.RELEASE, size = 14, w = FontWeight.Medium, c = Color(0xFF1E8E45)) } } }
        FitT(L("كشف تلقائي، يظهر لك وللإدارة فقط"), Modifier.fillMaxWidth().padding(top = 8.dp), 13, c = pal.muted) } }

@Composable fun MemberFacts(rows: List<MRow>, land: String, iso: String, prov: String, num: String, since: String, bio: String, x: MemberInfo?, mine: Boolean, nav: Nav, m: Modifier) {
    val one: @Composable (Modifier) -> Unit = { mm -> CardBox(L("الموقع وبيانات العضوية"), mm) { val l = ArrayList<Array<String>>(); fun add(e: String, k: String, v: String, f: String = "") { if (v.isNotBlank()) l += arrayOf(e, k, v, f) }
        add("🗺️", L("الدولة"), land, if (iso.isEmpty()) "" else flagOf(iso)); add("📍", L("المحافظة"), prov); add("🏠", L("المنطقة"), x?.f?.get("area").orEmpty()); add("🔢", L("رقم العضو"), if (num.isBlank()) "" else "\u2066#${num.trim('#', ' ')}\u2069" + if (num.trim('#', ' ') == "1") " (" + L("العضو الأول") + ")" else ""); add("🗓️", L("عضو منذ"), since); rows.forEach { add("🔸", it.label, it.value) }; if (x != null) add("👁️", L("زيارات الملف"), L("%s زيارة").format("%,d".format(java.util.Locale.US, x.views)))
        l.forEachIndexed { i, a -> Line(a[0], a[1], a[2], i == l.size - 1, a[3]) } } }
    val work = MemberInfo.KEYS.filter { it != "area" && x?.f?.get(it).orEmpty().isNotBlank() }; val has = work.isNotEmpty() || bio.isNotBlank() || mine && x != null
    val two: @Composable (Modifier) -> Unit = { mm -> CardBox(L("النشاط المهني والتجاري"), mm) { work.forEachIndexed { i, k -> Line(MemberInfo.icon(k), MemberInfo.label(k), x!!.f[k]!!, i == work.size - 1 && bio.isBlank()) }
        if (bio.isNotBlank()) { Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) { T("📝", size = 18, max = 1); Spacer(Modifier.width(8.dp)); T(L("النبذة التعريفية"), size = 15, w = FontWeight.Medium) }; T("« $bio »", Modifier.fillMaxWidth().padding(top = 6.dp), 15, FontWeight.Medium, Color(0xFF9A6F1E), align = TextAlign.Center) }
        if (mine && work.isEmpty()) T(L("أضف شركتك ومهنتك ليعرفك الزوار ‹"), Modifier.fillMaxWidth().clickable { nav.open("index.php?p=profile") }.padding(vertical = 8.dp), 15, FontWeight.Bold, pal.accent, align = TextAlign.Center) } }
    if (LocalConfiguration.current.screenWidthDp >= 640 && has) Row(m.height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) { one(Modifier.weight(1f).fillMaxHeight()); two(Modifier.weight(1f).fillMaxHeight()) } else Column(m, Arrangement.spacedBy(12.dp)) { one(Modifier); if (has) two(Modifier) } }

/** معروض الآن · مبيعاته السابقة */
@Composable fun MemberTabs(l: List<String>, at: Int, m: Modifier, on: (Int) -> Unit) = Row(m.fillMaxWidth().clip(CircleShape).background(pal.soft).border(1.5.dp, Edge, CircleShape).padding(5.dp), Arrangement.spacedBy(5.dp)) { l.forEachIndexed { i, t -> val me = i == at
    Box(Modifier.weight(1f).height(44.dp).clip(CircleShape).then(if (me) Modifier.background(Brush.verticalGradient(listOf(pal.brand, pal.brandDark))).border(2.dp, GoldLine, CircleShape) else Modifier.background(pal.card)).clickable { on(i) }.padding(horizontal = 8.dp), Alignment.Center) { FitT(t, size = 16, w = FontWeight.Bold, c = if (me) pal.onBrand else pal.ink) } } }
