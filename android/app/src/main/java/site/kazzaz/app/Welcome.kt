package site.kazzaz.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** صفحة الترحيب: رأس بلون التطبيق وشعاره، ولوح أبيض بالفوائد والأزرار. تملأ أي شاشة وتُمرّر إن ضاقت */
@Composable fun Welcome(title: String, sub: String, ticks: List<String>, nav: Nav, body: @Composable ColumnScope.() -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().brandBg()) {
    val low = maxHeight < 480.dp; val full = maxHeight; var top by remember { mutableIntStateOf(0) }; val sh = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp); val gold = Color(0xFFF6DC93)
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().onSizeChanged { top = it.height }.statusBarsPadding()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 52.dp).padding(top = if (low) 4.dp else 12.dp, bottom = if (low) 9.dp else 17.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!low) { Box(Modifier.size(108.dp).clip(CircleShape).border(2.5.dp, GoldLine, CircleShape), Alignment.Center) { Image(painterResource(R.drawable.st_mark), null, Modifier.size(72.dp)) }; Spacer(Modifier.height(9.dp)) }
                FitT(title, size = 25, w = FontWeight.ExtraBold, c = gold, align = TextAlign.Center); T(sub, size = 16, w = FontWeight.Medium, c = Color(0xFFF3E6C0), align = TextAlign.Center) }
            if (nav.canBack) IconButton({ nav.back() }, Modifier.align(Alignment.TopStart).padding(6.dp)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, L("رجوع"), tint = pal.onBrand) } }
        Box(Modifier.fillMaxWidth().heightIn(min = full - with(LocalDensity.current) { top.toDp() }).clip(sh).background(pal.card).border(2.dp, GoldLine, sh), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 500.dp).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 21.dp, bottom = 26.dp), Arrangement.spacedBy(13.dp)) {
                ticks.forEach { t -> Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(27.dp).clip(CircleShape).background(pal.brand), Alignment.Center) { Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = gold) }; Spacer(Modifier.width(11.dp)); T(t, Modifier.weight(1f), 17, FontWeight.Medium) } }
                body() } } } }

/** زر كبير بإطار رفيع */
@Composable fun WideBtn(t: String, i: ImageVector, tap: () -> Unit) { val r = RoundedCornerShape(17.dp); Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(r).border(1.6.dp, pal.accent.copy(alpha = .45f), r).clickable(onClick = tap).padding(horizontal = 14.dp), Arrangement.Center, Alignment.CenterVertically) { Icon(i, null, Modifier.size(25.dp), tint = pal.accent); Spacer(Modifier.width(10.dp)); FitT(t, Modifier.weight(1f, false), 18, FontWeight.Bold, pal.accent) } }
@Composable fun NewHere(nav: Nav) = FlowLine { T(L("ليس لديك حساب؟"), Modifier.padding(vertical = 9.dp), 17, c = pal.muted); Box(Modifier.clip(RoundedCornerShape(12.dp)).clickable { nav.open("index.php?p=register") }.padding(horizontal = 9.dp, vertical = 9.dp)) { T(L("حساب جديد"), size = 17, w = FontWeight.ExtraBold, c = pal.accent); Box(Modifier.matchParentSize(), Alignment.BottomCenter) { Box(Modifier.fillMaxWidth().height(1.5.dp).background(pal.accent)) } } }
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun FlowLine(body: @Composable () -> Unit) = FlowRow(Modifier.fillMaxWidth(), Arrangement.Center, Arrangement.Center) { body() }

/** صفحة الدخول: Google أولاً، والبريد يُفتح عند طلبه */
@Composable fun LoginPage(s: Screen, p: Page, bl: List<Block>, google: Boolean, fb: Boolean, nav: Nav) { var mail by rememberSaveable(s.id) { mutableStateOf(!google && !fb || Parse.param(s.url, "mail") != null) }
    Welcome(L("أهلاً بك في بلدنا"), L("سجّل الدخول لتنشر وتراسل وتحفظ مفضلتك"), if (mail) emptyList() else listOf(L("تنشر إعلاناتك بسهولة"), L("تراسل البائع وتحفظ المفضلة"), L("مجاني، وتبقى داخلاً دائماً")), nav) {
        if (google) GoogleBtn("login", nav); if (fb) FacebookBtn("login", nav)
        if (mail) bl.forEach { BlockView(it, s, p, nav) } else { WideBtn(L("الدخول بالبريد"), Icons.Outlined.Email) { mail = true }; NewHere(nav) }
        RowItem(Block.Row("app:settings", listOf(L("المظهر واللغة وإعدادات التطبيق")), "", null, "⚙️"), nav) } }
