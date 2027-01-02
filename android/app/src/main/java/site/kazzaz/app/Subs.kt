package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** أيقونات قسم «موبايلات وتابلت» من رسم المدير. بقية الأقسام على شكلها المعتاد */
object Subs {
    private val rules = listOf("ساعات,saat,watch" to R.drawable.sub_watch, "سماع,kulaklik" to R.drawable.sub_headset, "قطع,صيان,parca,tamir" to R.drawable.sub_tools, "اكسسوار,aksesuar" to R.drawable.sub_buds, "ارقام,numara" to R.drawable.sub_sim, "موبايل,telefon" to R.drawable.sub_phones, "تابلت,tablet" to R.drawable.sub_tablet)
    fun pic(name: String): Int { val n = Smart.norm(name); return rules.firstOrNull { (k, _) -> k.split(',').any { n.contains(it) } }?.second ?: R.drawable.sub_phones }

    /** صور بقية الأقسام الرئيسية، برقم ترتيبها: كلمات عربية وتركية ثم الصورة، والأدق أولاً. 0 = لا صورة بعد */
    private val arts: Map<Int, List<Pair<String, Int>>> = mapOf(
        1 to listOf("الماني,alman" to R.drawable.art_de, "كوري,kore" to R.drawable.art_kr, "امريك,اميرك,amerik" to R.drawable.art_us, "ياباني,japon" to R.drawable.art_jp, "صيني,cin " to R.drawable.art_cn, "فرنسي,اوروب,fransiz,avrupa" to R.drawable.art_fr, "ايراني,iran" to R.drawable.art_ir, "دراجات,motosiklet" to R.drawable.art_bike, "شاحنات,kamyon" to R.drawable.art_truck,
            "للقطع,hurda" to R.drawable.art_scrap, "صيان,خدم,servis,bakim" to R.drawable.art_serv, "قطع,yedek" to R.drawable.art_parts, "تاجير,kiralama" to R.drawable.art_rent, "قوارب,tekne" to R.drawable.art_boat, "لوحات,plaka" to R.drawable.art_plate),
        5 to listOf("ثلاج,buzdolab" to R.drawable.art_fridge, "نشاف,kurutma" to R.drawable.art_dryer, "جلاي,bulasik" to R.drawable.art_dish, "غسالات,camasir" to R.drawable.art_wash, "مكيف,klima" to R.drawable.art_ac, "ميكرو,mikro" to R.drawable.art_micro, "افران,firin" to R.drawable.art_oven, "مكانس,supurge" to R.drawable.art_vac, "مطبخ,mutfak,kucuk" to R.drawable.art_small, "برادات,sebil" to R.drawable.art_cooler, "فلاتر,aritma" to R.drawable.art_filter,
            "مداف,صوب,soba" to R.drawable.art_stove, "سخان,sofben,termosifon" to R.drawable.art_heater, "مراوح,vantilator" to R.drawable.art_fan, "مكاوي,utu" to R.drawable.art_iron, "قطع,yedek" to R.drawable.art_aparts),
        3 to listOf("قطع,parca" to 0, "مراقب,guvenlik" to 0, "ستالايت,uydu" to 0, "لابتوب,laptop,dizustu" to R.drawable.art_el_laptop, "تلفزيون,televizyon,شاشات" to R.drawable.art_el_tv, "كمبيوتر,bilgisayar,masaustu" to R.drawable.art_el_pc, "كاميرات,kamera" to R.drawable.art_el_cam, "العاب,oyun" to R.drawable.art_el_pad, "صوتيات,ses " to R.drawable.art_el_audio, "طابع,yazici" to R.drawable.art_el_print, "راوتر,modem" to R.drawable.art_el_router),
        4 to listOf("ستاير,perde" to R.drawable.art_de_curt, "ادوات مطبخ,mutfak gerec" to R.drawable.art_de_pots, "مستلزمات منزلي,ev gerec" to R.drawable.art_de_towel, "ادوات ديكور,dekorasyon" to R.drawable.art_de_deco, "اناره,اضاءه,aydinlat" to R.drawable.art_de_lamp, "ساعات,saat" to R.drawable.art_de_watch, "لوحات,tablo" to R.drawable.art_de_paint, "مرايا,ayna" to R.drawable.art_de_mirror, "اخري,diger" to R.drawable.art_de_gift))
    /** رسمة العنوان الذهبية، وصورة القسم الرئيسي لما لا صورة له بعد */
    fun line(rank: Int): Int? = when (rank) { 1 -> R.drawable.line_cars; 3 -> R.drawable.line_elec; 4 -> R.drawable.line_decor; 5 -> R.drawable.line_home; else -> null }
    fun styled(rank: Int) = rank == 0 || rank in arts
    fun artOf(rank: Int, name: String): Int? { val n = Smart.norm(name) + " "; return arts[rank]?.firstOrNull { (k, _) -> k.split(',').any { n.contains(it) } }?.second?.takeIf { it != 0 } }
}

/** صف القسم الفرعي: كبسولة بإطار ذهبي وأيقونة كبيرة وسهم دائري، كرسم المدير */
@Composable fun SubRow(c: Tile, nav: Nav, m: Modifier = Modifier) { val dark = pal === Gold; val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale; val slim = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / fs < 340   // هاتف صغير أو خط كبير
    Box(m.fillMaxWidth().heightIn(min = 76.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Brush.verticalGradient(if (dark) listOf(Color(0xFF2B2521), Color(0xFF1B1714)) else listOf(Color(0xFFFFFFFF), Color(0xFFF9EFE6)))).border(2.5.dp, Brush.verticalGradient(listOf(Color(0xFFF2B950), Color(0xFFD18F26))), CircleShape).clickable { nav.open(c.url) }, Alignment.Center) {
        Row(Modifier.fillMaxWidth().padding(start = if (slim) 15.dp else 20.dp, end = if (slim) 11.dp else 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(if (slim) Modifier.size(70.dp, 62.dp) else Modifier.size(92.dp, 72.dp), Alignment.Center) { Image(painterResource(Subs.pic(c.name)), null, Modifier.fillMaxSize().padding(vertical = 3.dp), contentScale = ContentScale.Fit) }
            Spacer(Modifier.width(if (slim) 10.dp else 14.dp)); val ink = if (dark) pal.ink else if (pal === Green) pal.brandDark else Color(0xFF5E0A17)
            T(if (c.name == "إكسسوارات موبايل") "إكسسوارات الموبايل" else c.name, Modifier.weight(1f).padding(vertical = 8.dp), if (slim) 17 else 21, FontWeight.ExtraBold, ink, 2); NewTag(c.url, Modifier.padding(horizontal = 8.dp))
            Box(Modifier.size(if (slim) 38.dp else 46.dp).clip(CircleShape).background(if (dark) Brush.verticalGradient(listOf(Color(0xFFE2BD63), Color(0xFFC0923A))) else if (pal === Green) Brush.verticalGradient(listOf(pal.brand, pal.brandDark)) else Brush.verticalGradient(listOf(Color(0xFFC80A26), Color(0xFF98061B)))), Alignment.Center) { Icon(Fwd, null, Modifier.size(30.dp), tint = if (dark) Color.Black else Color.White) } } } }

/** صف بصورة كاملة في طرفه: الصورة لا تُقلب في التركية لأن فيها أعلاماً وكتابة، فتبقى يميناً ويبدأ الاسم من اليسار */
@Composable fun ArtRow(c: Tile, rank: Int, nav: Nav, m: Modifier = Modifier) { val n = adCount(c.sub); val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale; val slim = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / fs < 340
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl; val h = if (slim) 70.dp else 76.dp; val pic = remember(c.name, rank) { Subs.artOf(rank, c.name) }; val green = pal === Green
    @Composable fun Num() { if (n > 0) T(if (n > 999) "+999" else "$n", Modifier.clip(CircleShape).background(if (green) Color(0xFFE0EFE6) else Color(0xFFF5E6E2)).padding(horizontal = if (slim) 8.dp else 12.dp, vertical = 1.dp), if (slim) 12 else 15, FontWeight.Bold, if (green) pal.brand else Color(0xFF8E1024), 1) }
    @Composable fun Go() = Box(Modifier.size(if (slim) 38.dp else 46.dp).clip(CircleShape).background(Brush.verticalGradient(if (green) listOf(pal.brand, pal.brandDark) else listOf(Color(0xFFA30C24), Color(0xFF5E0613)))), Alignment.Center) { Icon(Fwd, null, Modifier.size(28.dp), tint = Color.White) }
    @Composable fun Art() { if (pic != null) { val p = painterResource(pic); val w = h * (p.intrinsicSize.width / p.intrinsicSize.height); Image(p, null, Modifier.height(h).width(if (slim) minOf(w, 142.dp) else w), contentScale = ContentScale.FillHeight, alignment = androidx.compose.ui.AbsoluteAlignment.CenterRight) }
        else art(rankName(rank)).pic?.let { Image(painterResource(it), null, Modifier.padding(horizontal = if (slim) 16.dp else 26.dp).size(if (slim) 84.dp else 104.dp, h - 12.dp), contentScale = ContentScale.Fit) } }
    Box(m.fillMaxWidth().height(h).shadow(3.dp, CircleShape).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFCF1E4)))).clickable { nav.open(c.url) }) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) { if (rtl) Art() else Spacer(Modifier.width(if (slim) 18.dp else 24.dp))
            Column(Modifier.weight(1f).padding(horizontal = if (slim) 5.dp else 8.dp)) { T(c.name, size = if (slim) 15 else if (c.name.length > 24) 17 else 20, w = FontWeight.ExtraBold, c = if (green) pal.brandDark else Color(0xFF5E0A17), max = 2) }
            if (slim) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) { NewTag(c.url); Num() } else { NewTag(c.url, Modifier.padding(horizontal = 8.dp)); Num() }
            Spacer(Modifier.width(if (slim) 6.dp else 10.dp)); Go(); if (rtl) Spacer(Modifier.width(if (slim) 11.dp else 15.dp)) else { Spacer(Modifier.width(2.dp)); Art() } }
        Box(Modifier.matchParentSize().border(3.5.dp, Brush.verticalGradient(listOf(Color(0xFFF0B648), Color(0xFFD99A2C))), CircleShape)) } }
private fun rankName(r: Int) = when (r) { 1 -> "مركبات"; 3 -> "إلكترونيات"; 4 -> "أثاث"; else -> "أجهزة منزلية" }
