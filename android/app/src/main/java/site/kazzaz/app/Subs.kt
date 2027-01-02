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
    private val flags = mapOf(R.drawable.art_de to "🇩🇪", R.drawable.art_kr to "🇰🇷", R.drawable.art_us to "🇺🇸", R.drawable.art_jp to "🇯🇵", R.drawable.art_cn to "🇨🇳", R.drawable.art_fr to "🇫🇷", R.drawable.art_ir to "🇮🇷")
    fun flag(pic: Int?): String? = flags[pic]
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

/** حجم اسم القسم: أكبر ما يتسع له العرض في سطرين دون كسر كلمة. العرض والارتفاع بوحدة dp */
fun nameSize(name: String, wide: Float, high: Float, fs: Float): Float { val word = name.split(' ').maxOf { it.length }.coerceAtLeast(1); val em = .58f; val one = name.length * em * 17f * fs <= wide
    val top = if (one) 20f else 18f; return minOf(top, wide / (word * em) / fs, if (one) 99f else wide * 1.72f / (name.length * em) / fs, if (one && name.length * em * 20f * fs <= wide) 99f else high / 2.9f / fs).coerceAtLeast(10f) }
/** صف بصورة كاملة في طرفه: الصورة لا تُقلب في التركية لأن فيها أعلاماً وكتابة، فتبقى يميناً ويبدأ الاسم من اليسار */
@Composable fun ArtRow(c: Tile, rank: Int, nav: Nav, m: Modifier = Modifier) { val n = adCount(c.sub); val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl; val pic = remember(c.name, rank) { Subs.artOf(rank, c.name) }; val green = pal === Green
    BoxWithConstraints(m.fillMaxWidth()) { val w = maxWidth; val slim = w < 400.dp; val h = if (slim) 70.dp else 76.dp; val go = if (slim) 38.dp else 46.dp; val arrow = rtl || !slim; val num = if (n > 0 || Hot.isNew(c.url)) (if (slim) 32.dp else if (Hot.isNew(c.url)) 96.dp else 52.dp) else 0.dp
        val image = pic?.let { painterResource(it) }; val full = if (image != null) h * (image.intrinsicSize.width / image.intrinsicSize.height) else if (slim) 112.dp else 150.dp; val aw = minOf(full, w * .41f)
        val room = w - aw - num - (if (arrow) go + (if (slim) 17.dp else 27.dp) else 8.dp) - (if (rtl) 0.dp else 16.dp) - 14.dp
        @Composable fun Num() { if (n > 0) T(if (n > 999) "+999" else "$n", Modifier.clip(CircleShape).background(if (green) Color(0xFFE0EFE6) else Color(0xFFF5E6E2)).padding(horizontal = if (slim) 8.dp else 12.dp, vertical = 1.dp), if (slim) 12 else 15, FontWeight.Bold, if (green) pal.brand else Color(0xFF8E1024), 1) }
        @Composable fun Go() = Box(Modifier.size(go).clip(CircleShape).background(Brush.verticalGradient(if (green) listOf(pal.brand, pal.brandDark) else listOf(Color(0xFFA30C24), Color(0xFF5E0613)))), Alignment.Center) { Icon(Fwd, null, Modifier.size(28.dp), tint = Color.White) }
        @Composable fun Art() { if (image != null) Box(Modifier.size(aw, h)) { Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillHeight, alignment = androidx.compose.ui.AbsoluteAlignment.CenterRight)
                // الصورة المقصوصة تذوب في الصف بدل حافة حادة
                if (full > aw) Box(Modifier.align(androidx.compose.ui.AbsoluteAlignment.CenterLeft).width(26.dp).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFFFEF8F1), Color(0x00FEF8F1)))))
                // العلم يغيب مع القص على الهاتف الضيق، فيُكتب صغيراً بجانب السيارة
                if (full > aw + 24.dp) Subs.flag(pic)?.let { Box(Modifier.align(androidx.compose.ui.AbsoluteAlignment.TopLeft).padding(top = 7.dp)) { T(it, size = (17 / fs).toInt()) } } }
            else art(rankName(rank)).pic?.let { Image(painterResource(it), null, Modifier.width(aw).height(h).padding(horizontal = 14.dp, vertical = 6.dp), contentScale = ContentScale.Fit) } }
        Box(Modifier.fillMaxWidth().height(h).shadow(3.dp, CircleShape).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFCF1E4)))).clickable { nav.open(c.url) }) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) { if (rtl) Art() else Spacer(Modifier.width(16.dp))
                Box(Modifier.weight(1f).padding(horizontal = 6.dp)) { T(c.name, size = nameSize(c.name, room.value, h.value - 10, fs).toInt(), w = FontWeight.ExtraBold, c = if (green) pal.brandDark else Color(0xFF5E0A17), max = 2) }
                if (slim) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) { NewTag(c.url); Num() } else { NewTag(c.url, Modifier.padding(horizontal = 8.dp)); Num() }
                Spacer(Modifier.width(if (slim) 6.dp else 10.dp)); if (arrow) Go(); if (rtl) Spacer(Modifier.width(if (slim) 11.dp else 15.dp)) else { Spacer(Modifier.width(2.dp)); Art() } }
            Box(Modifier.matchParentSize().border(3.5.dp, Brush.verticalGradient(listOf(Color(0xFFF0B648), Color(0xFFD99A2C))), CircleShape)) } } }
private fun rankName(r: Int) = when (r) { 1 -> "مركبات"; 3 -> "إلكترونيات"; 4 -> "أثاث"; else -> "أجهزة منزلية" }
