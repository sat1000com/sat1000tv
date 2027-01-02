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
}

/** صف القسم الفرعي: كبسولة بإطار ذهبي وأيقونة كبيرة وسهم دائري، كرسم المدير */
@Composable fun SubRow(c: Tile, nav: Nav, m: Modifier = Modifier) { val dark = pal === Gold; val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale; val slim = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / fs < 340   // هاتف صغير أو خط كبير
    Box(m.fillMaxWidth().heightIn(min = 76.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Brush.verticalGradient(if (dark) listOf(Color(0xFF2B2521), Color(0xFF1B1714)) else listOf(Color(0xFFFFFFFF), Color(0xFFF9EFE6)))).border(2.5.dp, Brush.verticalGradient(listOf(Color(0xFFF2B950), Color(0xFFD18F26))), CircleShape).clickable { nav.open(c.url) }, Alignment.Center) {
        Row(Modifier.fillMaxWidth().padding(start = if (slim) 15.dp else 20.dp, end = if (slim) 11.dp else 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(if (slim) Modifier.size(70.dp, 62.dp) else Modifier.size(92.dp, 72.dp), Alignment.Center) { Image(painterResource(Subs.pic(c.name)), null, Modifier.fillMaxSize().padding(vertical = 3.dp), contentScale = ContentScale.Fit) }
            Spacer(Modifier.width(if (slim) 10.dp else 14.dp)); val ink = if (dark) pal.ink else if (pal === Green) pal.brandDark else Color(0xFF5E0A17)
            T(if (c.name == "إكسسوارات موبايل") "إكسسوارات الموبايل" else c.name, Modifier.weight(1f).padding(vertical = 8.dp), if (slim) 17 else 21, FontWeight.ExtraBold, ink, 2); NewTag(c.url, Modifier.padding(horizontal = 8.dp))
            Box(Modifier.size(if (slim) 38.dp else 46.dp).clip(CircleShape).background(if (dark) Brush.verticalGradient(listOf(Color(0xFFE2BD63), Color(0xFFC0923A))) else if (pal === Green) Brush.verticalGradient(listOf(pal.brand, pal.brandDark)) else Brush.verticalGradient(listOf(Color(0xFFC80A26), Color(0xFF98061B)))), Alignment.Center) { Icon(Fwd, null, Modifier.size(30.dp), tint = if (dark) Color.Black else Color.White) } } } }
