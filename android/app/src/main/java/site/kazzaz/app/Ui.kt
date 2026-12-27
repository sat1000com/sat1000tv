package site.kazzaz.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

val Tajawal = FontFamily(Font(R.font.readex_regular), Font(R.font.readex_medium, FontWeight.Medium), Font(R.font.readex_bold, FontWeight.Bold), Font(R.font.readex_black, FontWeight.ExtraBold))

class Pal(val bg: Color, val card: Color, val ink: Color, val muted: Color, val line: Color, val brand: Color, val brandDark: Color, val onBrand: Color, val accent: Color, val gold: Color, val soft: Color)
val Crimson = Pal(Color(0xFFF4F1EF), Color.White, Color(0xFF241313), Color(0xFF776868), Color(0xFFE6DEDB), Color(0xFF8E0B12), Color(0xFF2A0304), Color.White, Color(0xFF8E0B12), Color(0xFFB98A2C), Color(0xFFFBEDED))
val Green = Pal(Color(0xFFF1F5F2), Color(0xFFFEFDF9), Color(0xFF14201A), Color(0xFF66736B), Color(0xFFDFE5DD), Color(0xFF0E5230), Color(0xFF04301B), Color(0xFFF9EBC4), Color(0xFF0B4A2B), Color(0xFFB9902F), Color(0xFFE9F1EB))
val GoldLine = Brush.linearGradient(listOf(Color(0xFF9C7626), Color(0xFFF3DC93), Color(0xFFB98F37), Color(0xFFF3DC93), Color(0xFF9C7626)))
val GoldText = Brush.verticalGradient(listOf(Color(0xFFF8E6A6), Color(0xFFD9AF4F), Color(0xFFBF9034)))
val Gold = Pal(Color(0xFF0E0D0B), Color(0xFF1B1916), Color(0xFFF5EEDF), Color(0xFFA79C88), Color(0xFF332E26), Color(0xFF2A241A), Color(0xFF000000), Color(0xFFE9C876), Color(0xFFE2BD63), Color(0xFFE2BD63), Color(0xFF2A251C))
val LocalPal = staticCompositionLocalOf { Green }
val pal: Pal @Composable get() = LocalPal.current

@Composable fun AppTheme(content: @Composable () -> Unit) {
    val p = when (Store.theme) { "gold" -> Gold; "crimson" -> Crimson; else -> Green }
    val base = Typography()
    fun TextStyle.t() = copy(fontFamily = Tajawal)
    val scheme = if (p === Gold) darkColorScheme(primary = p.accent, onPrimary = Color.Black, background = p.bg, surface = p.card, onSurface = p.ink, onBackground = p.ink, surfaceVariant = p.soft, onSurfaceVariant = p.muted, outline = p.line, surfaceContainer = p.card, surfaceContainerHigh = p.card, surfaceContainerLow = p.card, surfaceContainerHighest = p.soft, surfaceTint = p.card)
    else lightColorScheme(primary = p.accent, onPrimary = Color.White, background = p.bg, surface = p.card, onSurface = p.ink, onBackground = p.ink, surfaceVariant = p.soft, onSurfaceVariant = p.muted, outline = p.line, surfaceContainer = p.card, surfaceContainerHigh = p.card, surfaceContainerLow = p.card, surfaceContainerHighest = p.soft, surfaceTint = p.card)
    CompositionLocalProvider(LocalPal provides p) {
        MaterialTheme(colorScheme = scheme, typography = Typography(bodyLarge = base.bodyLarge.t(), bodyMedium = base.bodyMedium.t(), bodySmall = base.bodySmall.t(), labelLarge = base.labelLarge.t(), labelMedium = base.labelMedium.t(), labelSmall = base.labelSmall.t(),
            titleLarge = base.titleLarge.t(), titleMedium = base.titleMedium.t(), titleSmall = base.titleSmall.t(), headlineSmall = base.headlineSmall.t())) {
            ProvideTextStyle(TextStyle(fontFamily = Tajawal, color = p.ink, fontSize = 15.sp, lineHeight = 22.sp), content)
        }
    }
}

/** زخرفة النجمة الثمانية كما في الموقع */
fun DrawScope.stars(c: Color, step: Dp = 64.dp) {
    val s = step.toPx(); val r = s * .2f; var y = 0f; var row = 0
    while (y < size.height + s) {
        var x = if (row % 2 == 0) 0f else s / 2
        while (x < size.width + s) {
            val o = Offset(x - r, y - r); val z = Size(r * 2, r * 2)
            drawRect(c, o, z, style = Stroke(1.2f)); rotate(45f, Offset(x, y)) { drawRect(c, o, z, style = Stroke(1.2f)) }
            x += s
        }
        y += s / 2; row++
    }
}
@Composable fun Modifier.brandBg(): Modifier { val p = pal; return this.background(Brush.linearGradient(listOf(p.brandDark, p.brand, p.brandDark))).drawBehind { stars(p.onBrand.copy(alpha = .07f)) } }

@Composable fun T(s: String, modifier: Modifier = Modifier, size: Int = 15, w: FontWeight = FontWeight.Normal, c: Color = Color.Unspecified, max: Int = Int.MAX_VALUE, align: TextAlign? = null) =
    Text(s, modifier, fontSize = size.sp, fontWeight = w, color = if (c == Color.Unspecified) pal.ink else c, maxLines = max, overflow = TextOverflow.Ellipsis, textAlign = align, lineHeight = (size * 1.5).sp, fontFamily = Tajawal)

@Composable fun Pic(url: String?, modifier: Modifier, scale: ContentScale = ContentScale.Crop) {
    val p = pal
    var bad by remember(url) { mutableStateOf(false) }
    if (url == null || bad) Box(modifier.clipToBounds().background(p.soft).drawBehind { stars(p.gold.copy(alpha = .35f), 46.dp) }, Alignment.Center) { Image(androidx.compose.ui.res.painterResource(R.drawable.st_icon), null, Modifier.fillMaxSize(.55f).sizeIn(maxWidth = 92.dp, maxHeight = 92.dp)) }
    else AsyncImage(Net.abs(url), null, modifier.background(p.soft), contentScale = scale, onError = { bad = true })
}
@Composable fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, pad: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    val sh = RoundedCornerShape(16.dp)
    Column(modifier.clip(sh).background(pal.card).border(1.dp, pal.line, sh).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(pad), content = content)
}
@Composable fun MainBtn(label: String, modifier: Modifier = Modifier, icon: ImageVector? = null, ghost: Boolean = false, danger: Boolean = false, busy: Boolean = false, onClick: () -> Unit) {
    val p = pal; val bg = if (danger) Color(0xFFB3261E) else p.accent; val fg = if (ghost) (if (danger) Color(0xFFD0362D) else p.accent) else if (p === Gold && !danger) Color.Black else Color.White
    Button(onClick, modifier.heightIn(min = 46.dp), enabled = !busy, shape = RoundedCornerShape(14.dp), border = if (ghost) BorderStroke(1.dp, fg.copy(alpha = .5f)) else null, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (ghost) Color.Transparent else bg, contentColor = fg, disabledContainerColor = bg.copy(alpha = .5f), disabledContentColor = fg)) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = fg, strokeWidth = 2.dp)
        else { if (icon != null) { Icon(icon, null, Modifier.size(19.dp)); Spacer(Modifier.width(7.dp)) }; T(label, size = 15, w = FontWeight.Bold, c = fg, max = 1) }
    }
}
/** سهم «التالي» يتبع اتجاه اللغة */
val Fwd: ImageVector get() = if (Lang.tr) Icons.Filled.ChevronRight else Icons.Filled.ChevronLeft
val Back: ImageVector get() = if (Lang.tr) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight
@Composable fun Head(s: String, action: String? = null, onAction: () -> Unit = {}) = Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(9.dp).drawBehind { rotate(45f) { drawRect(Color(0xFFB98A2C)) } }); Spacer(Modifier.width(9.dp))
    T(s, Modifier.weight(1f), 18, FontWeight.ExtraBold, if (pal === Green) pal.ink else pal.accent)
    if (action != null) Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(6.dp), verticalAlignment = Alignment.CenterVertically) { T(action, size = 15, w = FontWeight.Bold, c = if (pal === Green) pal.ink else pal.gold); Icon(Fwd, null, tint = Color(0xFFC79A3C)) }
}
@Composable fun Chip(s: String, on: Boolean = false, icon: ImageVector? = null, onClick: () -> Unit) {
    val p = pal; val fg = if (on) (if (p === Gold) Color.Black else Color.White) else p.ink
    Row(Modifier.clip(CircleShape).background(if (on) p.accent else p.card).border(1.dp, if (on) p.accent else p.line, CircleShape).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, Modifier.size(16.dp), tint = fg); Spacer(Modifier.width(6.dp)) }
        T(s, size = 14, w = FontWeight.Medium, c = fg, max = 1)
    }
}
@Composable fun Pill(s: String, c: Color = pal.accent) = T(s, Modifier.clip(CircleShape).background(c.copy(alpha = .13f)).padding(horizontal = 9.dp, vertical = 2.dp), 12, FontWeight.Bold, c, 1)
@Composable fun Note(s: String, kind: String = "info") {
    val c = when (kind) { "err" -> Color(0xFFC8372D); "ok" -> Color(0xFF1E8E4E); "warn" -> Color(0xFFB7791F); else -> pal.gold }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.copy(alpha = .12f)).border(1.dp, c.copy(alpha = .35f), RoundedCornerShape(14.dp)).padding(12.dp)) {
        Icon(when (kind) { "err" -> Icons.Filled.ErrorOutline; "ok" -> Icons.Filled.CheckCircle; "warn" -> Icons.Filled.Shield; else -> Icons.Filled.Info }, null, Modifier.size(20.dp), tint = c); Spacer(Modifier.width(9.dp)); T(s, size = 14)
    }
}
@Composable fun EmptyBox(s: String, icon: ImageVector = Icons.Outlined.Inbox, btn: String? = null, onBtn: () -> Unit = {}) = Column(Modifier.fillMaxWidth().padding(vertical = 34.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Box(Modifier.size(84.dp).clip(CircleShape).background(pal.soft), Alignment.Center) { Icon(icon, null, Modifier.size(38.dp), tint = pal.accent) }
    T(s, size = 16, c = pal.muted, align = TextAlign.Center); if (btn != null) MainBtn(btn, onClick = onBtn)
}

@Composable fun AdGridCard(a: AdCard, modifier: Modifier, onClick: () -> Unit) {
    val sh = RoundedCornerShape(16.dp); val p = pal
    Column(modifier.clip(sh).background(p.card).border(1.dp, p.line, sh).clickable(onClick = onClick)) {
        Box { Pic(a.img, Modifier.fillMaxWidth().aspectRatio(1.25f)); if (a.badge.isNotBlank()) T(a.badge, Modifier.padding(8.dp).clip(CircleShape).background(p.gold).padding(horizontal = 9.dp, vertical = 1.dp), 12, FontWeight.Bold, Color.Black) }
        Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            T(a.title, size = 15, w = FontWeight.Bold, max = 2); if (a.spec.isNotBlank()) T(a.spec, size = 12, c = p.muted, max = 1)
            T(a.price, size = 16, w = FontWeight.ExtraBold, c = p.accent, max = 1)
            T(listOf(a.city, a.date).filter { it.isNotBlank() }.joinToString(" · "), size = 12, c = p.muted, max = 1)
        }
    }
}
@Composable fun CardGrid(cards: List<AdCard>, nav: Nav) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    cards.chunked(2).forEach { r -> Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) { r.forEach { c -> AdGridCard(c, Modifier.weight(1f).fillMaxHeight()) { nav.open(c.url) } }; if (r.size == 1) Spacer(Modifier.weight(1f)) } }
}
@Composable fun CardStrip(cards: List<AdCard>, nav: Nav) = Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) { cards.forEach { c -> AdGridCard(c, Modifier.width(168.dp)) { nav.open(c.url) } } }

@Composable fun TitleBar(title: String, nav: Nav, actions: @Composable RowScope.() -> Unit = {}) = Column(Modifier.fillMaxWidth().brandBg().statusBarsPadding()) { Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    if (nav.canBack) IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, L("رجوع"), tint = pal.onBrand) } else Spacer(Modifier.width(12.dp))
    T(title, Modifier.weight(1f), 19, FontWeight.ExtraBold, pal.onBrand, 1); actions()
}; Box(Modifier.fillMaxWidth().height(2.dp).background(GoldLine)) }
@Composable fun BarIcon(i: ImageVector, d: String, tint: Color = pal.onBrand, onClick: () -> Unit) = IconButton(onClick) { Icon(i, d, tint = tint) }
