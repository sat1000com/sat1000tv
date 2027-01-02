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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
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
import androidx.compose.ui.graphics.graphicsLayer

val Tajawal = FontFamily(Font(R.font.readex_regular), Font(R.font.readex_medium, FontWeight.Medium), Font(R.font.readex_bold, FontWeight.Bold), Font(R.font.readex_black, FontWeight.ExtraBold))

class Pal(val bg: Color, val card: Color, val ink: Color, val muted: Color, val line: Color, val brand: Color, val brandDark: Color, val onBrand: Color, val accent: Color, val gold: Color, val soft: Color)
val Crimson = Pal(Color(0xFFFAF7F1), Color.White, Color(0xFF1C1214), Color(0xFF756A69), Color(0xFFECE4DC), Color(0xFF7E1020), Color(0xFF480610), Color.White, Color(0xFF7A0C1A), Color(0xFFB98A2C), Color(0xFFF6ECE8))
val Green = Pal(Color(0xFFF1F5F2), Color(0xFFFEFDF9), Color(0xFF14201A), Color(0xFF66736B), Color(0xFFDFE5DD), Color(0xFF0E5230), Color(0xFF04301B), Color(0xFFF9EBC4), Color(0xFF0B4A2B), Color(0xFFB9902F), Color(0xFFE9F1EB))
/** ثلاثة ألوان فقط: أربعة فأكثر في حدود مع ظل أوقفت معالج الرسوميات في المحاكي (جُرّب 20 مرة) */
val GoldLine = Brush.linearGradient(listOf(Color(0xFF9C7626), Color(0xFFF3DC93), Color(0xFF9C7626)))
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

/** يرسم الشكل الحر مرة واحدة في صورة محفوظة، ثم يعرضها كما هي: أخف على الهواتف القديمة من رسم المنحنيات في كل لقطة */
fun Modifier.drawnOnce(paint: DrawScope.() -> Unit): Modifier = this.then(Modifier.drawWithCache { val w = size.width.toInt(); val h = size.height.toInt(); val img = if (w > 0 && h > 0) androidx.compose.ui.graphics.ImageBitmap(w, h) else null
    if (img != null) androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(img), size, paint); onDrawBehind { if (img != null) drawImage(img) } })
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

/** رمز ₺ يظهر في الخط كحرف t، فنكتب اسم العملة */
fun lira(s: String) = if (s.contains('₺')) s.replace("₺", L("ل.ت")) else s
/** ما يُعرض: اسم الليرة، وترجمة نصوص الموقع في الواجهة الإنكليزية */
private fun show(s: String) = lira(s).let { if (Lang.en && it != "Türkçe") En.t(it) else it }
@Composable fun T(s: String, modifier: Modifier = Modifier, size: Int = 15, w: FontWeight = FontWeight.Normal, c: Color = Color.Unspecified, max: Int = Int.MAX_VALUE, align: TextAlign? = null) =
    Text(show(s), modifier, fontSize = size.sp, fontWeight = w, color = if (c == Color.Unspecified) pal.ink else c, maxLines = max, overflow = TextOverflow.Ellipsis, textAlign = align, lineHeight = (size * 1.5).sp, fontFamily = Tajawal)

/** نص في مساحة ثابتة: يصغر حتى يظهر كاملاً، ولا تنكسر الكلمة في وسطها ولا تُقصّ بنقاط */
@Composable fun FitT(s: String, modifier: Modifier = Modifier, size: Int = 15, w: FontWeight = FontWeight.Normal, c: Color = Color.Unspecified, max: Int = 1, align: TextAlign? = null, brush: Brush? = null) {
    val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale; val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    var k by remember(s, size, fs, cfg.screenWidthDp) { mutableStateOf(1f) }; var ok by remember(s, size, fs, cfg.screenWidthDp) { mutableStateOf(false) }
    val z = size * k * minOf(fs, 1.1f) / fs
    Text(show(s), modifier.drawWithContent { if (ok) drawContent() }, style = TextStyle(brush = brush, fontFamily = Tajawal, fontSize = z.sp, fontWeight = w, lineHeight = (z * 1.4f).sp, textAlign = align ?: TextAlign.Unspecified).let { if (brush == null) it.copy(color = if (c == Color.Unspecified) pal.ink else c) else it },
        maxLines = max, softWrap = max > 1, overflow = TextOverflow.Clip, onTextLayout = { r ->
            val broken = (0 until r.lineCount - 1).any { i -> val e = r.getLineEnd(i); val z2 = r.layoutInput.text; e in 1 until z2.length && !z2[e - 1].isWhitespace() && !z2[e].isWhitespace() }
            if ((r.hasVisualOverflow || r.didOverflowWidth || broken) && k > .46f) k *= .93f else ok = true })
}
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
        else { if (icon != null) { Icon(icon, null, Modifier.size(19.dp)); Spacer(Modifier.width(7.dp)) }; FitT(label, size = 15, w = FontWeight.Bold, c = fg) }
    }
}
/** سهم «التالي» يتبع اتجاه اللغة */
val Fwd: ImageVector get() = if (Lang.tr) Icons.Filled.ChevronRight else Icons.Filled.ChevronLeft
val Back: ImageVector get() = if (Lang.tr) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight
@Composable fun Head(s: String, action: String? = null, onAction: () -> Unit = {}) = Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(9.dp).drawBehind { rotate(45f) { drawRect(Color(0xFFB98A2C)) } }); Spacer(Modifier.width(9.dp))
    FitT(s, Modifier.weight(1f), 18, FontWeight.ExtraBold, if (pal === Green) pal.ink else pal.accent)
    if (action != null) Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(6.dp), verticalAlignment = Alignment.CenterVertically) { FitT(action, size = 15, w = FontWeight.Bold, c = if (pal === Green) pal.ink else pal.gold); Icon(Fwd, null, tint = Color(0xFFC79A3C)) }
}
/** خيارات متساوية العرض في صفوف كاملة، والأعمدة بقدر ما تتسع له الشاشة. الصف الأخير الناقص يتمدد إن كانت الخيارات قليلة */
@Composable fun Even(m: Modifier = Modifier, gap: Dp = 8.dp, body: @Composable () -> Unit) = androidx.compose.ui.layout.Layout(body, m.fillMaxWidth()) { ms, c -> if (ms.isEmpty()) return@Layout layout(c.minWidth, 0) { }
    val g = gap.roundToPx(); val w = c.maxWidth; val need = ms.maxOf { it.maxIntrinsicWidth(androidx.compose.ui.unit.Constraints.Infinity) }; val n = evenCols(w, need, g, ms.size); val rows = ms.chunked(n).map { r -> val k = if (ms.size <= 8) r.size else n; val cell = (w - g * (k - 1)) / k; r.map { it.measure(androidx.compose.ui.unit.Constraints.fixedWidth(cell)) } }
    layout(w, rows.sumOf { r -> r.maxOf { it.height } } + g * (rows.size - 1)) { var y = 0; rows.forEach { r -> val h = r.maxOf { it.height }; var x = 0; r.forEach { it.placeRelative(x, y + (h - it.height) / 2); x += it.width + g }; y += h + g } } }
fun evenCols(w: Int, need: Int, gap: Int, count: Int): Int { var n = ((w + gap) / (need + gap)).coerceIn(1, count); while (n > 2 && count % n == 1) n--; return n }
/** أسماء قصيرة: خانات متساوية. أسماء طويلة: تتابع عادي */
@OptIn(ExperimentalLayoutApi::class) @Composable fun Choices(short: Boolean, body: @Composable () -> Unit) { if (short) Even(body = body) else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { body() } }
@Composable fun Chip(s: String, on: Boolean = false, icon: ImageVector? = null, onClick: () -> Unit) {
    val p = pal; val fg = if (on) (if (p === Gold) Color.Black else Color.White) else p.ink
    Row(Modifier.clip(CircleShape).background(if (on) p.accent else p.card).border(1.dp, if (on) p.accent else p.line, CircleShape).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp), Arrangement.Center, Alignment.CenterVertically) {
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

/** علم دولة الإعلان فوق صورته. لا يظهر إن لم نعرف الدولة */
@Composable fun FlagOn(place: String, m: Modifier, size: Int = 21) { val c = Geo.startOf(place)?.iso ?: return; val r = RoundedCornerShape(7.dp); Box(m.shadow(4.dp, r).clip(r).background(Color.White).padding(horizontal = if (c == "SY") 2.5.dp else 3.dp, vertical = if (c == "SY") 2.5.dp else 0.dp), Alignment.Center) { Emo(flagOf(c), size) } }
/** «سوريا حلب» ← «حلب، سوريا» */
fun placeOf(s: String): String { val l = Geo.startOf(s) ?: return s; val c = listOf(l.ar, l.tr).firstOrNull { s.startsWith(it) }?.let { s.removePrefix(it).trim() } ?: return s; return if (c.isBlank()) l.name else c + (if (Lang.tr) ", " else "، ") + l.name }
@Composable private fun Round(i: ImageVector, d: String, tint: Color, m: Modifier, big: Boolean, onClick: () -> Unit) = Box(m.padding(if (big) 8.dp else 6.dp).size(if (big) 38.dp else 32.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color(0xF2FFFFFF)).clickable(onClick = onClick), Alignment.Center) { Icon(i, d, Modifier.size(if (big) 23.dp else 19.dp), tint = tint) }
@Composable private fun Tag(s: String, bg: Color, m: Modifier = Modifier, fg: Color = pal.ink) = T(s, m.clip(RoundedCornerShape(7.dp)).background(bg).padding(horizontal = 7.dp, vertical = 2.dp), 12, FontWeight.Medium, fg, 1)

private val COND = listOf("مستعمل", "جديد", "كالجديد", "مجدد", "kullanilmis", "ikinci el", "sifir", "yeni", "yenilenmis")
/** بطاقة الإعلان في كل القوائم: النص أولاً والصورة في الطرف الآخر. الأرقام حقيقية من الموقع، وما لا يصلنا لا نعرضه */
@Composable fun AdWide(a: AdCard, nav: Nav, sold: Boolean = false) {
    val sh = RoundedCornerShape(18.dp); val p = pal; val x = Extra.of(a.id); val fav = a.id in Favs.ids; val sw = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp; val wide = sw >= 520
    val all = a.spec.split("·", "•", "|").map { it.trim() }.filter { it.isNotBlank() }; val cond = all.firstOrNull { s -> val n = Smart.norm(s); n.length < 24 && COND.any { n.contains(it) } }
    val white = Color(0xF2FFFFFF); val specs = all.filter { it != cond || a.badge.isNotBlank() || x?.ok == true || sold }
    Row(Modifier.fillMaxWidth().shadow(3.dp, sh).clip(sh).background(p.card).border(1.dp, p.line, sh).clickable { nav.open(a.url) }.height(IntrinsicSize.Min).heightIn(min = if (wide) 186.dp else 158.dp).padding(if (wide) 10.dp else 7.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 4.dp, end = if (wide) 14.dp else 10.dp, top = 3.dp, bottom = 1.dp), verticalArrangement = Arrangement.SpaceBetween) {
            T(a.title, size = if (wide) 18 else 15, w = FontWeight.Bold, max = 2)
            Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (specs.isNotEmpty()) @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) { specs.take(if (wide) 4 else 3).forEach { Tag(it, p.soft) } }
                if (a.nego) Tag(L("قابل للتفاوض"), Color(0xFFFBE6CF), fg = Color(0xFF4A2F10)) }
            if (a.price.isNotBlank()) FitT(Money.show(a.id, a.price), size = if (wide) 22 else 18, w = FontWeight.ExtraBold, c = p.accent)
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) { if (a.city.isNotBlank()) { Icon(Icons.Filled.LocationOn, null, Modifier.size(16.dp), tint = p.muted); Spacer(Modifier.width(3.dp)) }; if (Geo.pick == null && a.city.isNotBlank()) { FitT(placeOf(a.city), Modifier.weight(1f, false), if (wide) 14 else 12, FontWeight.Bold, p.accent); if (a.date.isNotBlank()) T(" • " + a.date, size = if (wide) 13 else 12, c = p.muted, max = 1) }
                else T(listOf(placeOf(a.city).let { if (wide || a.date.isBlank()) it else it.substringBefore("،").substringBefore(",") }, a.date).filter { it.isNotBlank() }.joinToString(" • "), size = if (wide) 13 else 12, c = p.muted, max = 1) }
            if (x != null && !sold) Column { HorizontalDivider(Modifier.padding(vertical = 5.dp), color = p.line); Row(verticalAlignment = Alignment.CenterVertically) {
                if (x.n > 0) { Icon(Icons.Filled.Star, null, Modifier.size(17.dp), tint = Color(0xFFF2A52B)); Spacer(Modifier.width(3.dp)); T("${x.avg}", size = 13, w = FontWeight.Bold); Spacer(Modifier.width(3.dp)); T(if (Lang.tr) "(${x.n})" else L("(%s تقييم)").format(x.n), Modifier.weight(1f), 12, c = p.muted, max = 1) } else Spacer(Modifier.weight(1f))
                T("%,d".format(java.util.Locale.US, x.views), size = 12, c = p.muted); Spacer(Modifier.width(4.dp)); Icon(Icons.Filled.Visibility, L("المشاهدات"), Modifier.size(17.dp), tint = p.muted) } } }
        Box(Modifier.width((sw * .345f).dp.coerceIn(118.dp, 250.dp)).fillMaxHeight().clip(RoundedCornerShape(13.dp))) { Pic(a.img, Modifier.fillMaxSize()); FlagOn(a.city, Modifier.align(if (wide || sold) Alignment.BottomStart else Alignment.TopEnd).padding(if (wide) 9.dp else 7.dp), if (wide) 25 else 21)
            if (!sold) Round(if (fav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, L("المفضلة"), if (fav) Color(0xFFB4141F) else Color(0xFF6B5C5C), Modifier.align(Alignment.TopStart), wide) { Favs.toggle(a.id, nav) }
            Row(Modifier.align(if (wide || sold) Alignment.TopEnd else Alignment.BottomEnd).padding(if (wide) 9.dp else 6.dp)) {
                if (sold) T(L("✓ تم البيع"), Modifier.clip(CircleShape).background(Color(0xFF2F7D4A)).padding(horizontal = 10.dp, vertical = 3.dp), 12, FontWeight.Bold, Color.White, 1)
                else if (a.badge.isNotBlank()) T(a.badge, Modifier.clip(CircleShape).background(p.gold).padding(horizontal = 10.dp, vertical = 3.dp), 12, FontWeight.Bold, Color(0xFF1C1606), 1)
                else if (x?.ok == true) Row(Modifier.clip(CircleShape).background(white).padding(horizontal = 9.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Verified, null, Modifier.size(16.dp), tint = Color(0xFF1E9E4F)); Spacer(Modifier.width(4.dp)); T(L("موثّق"), size = 12, w = FontWeight.Medium, c = Color(0xFF1C1214), max = 1) }
                else if (cond != null) FitT(cond, Modifier.clip(CircleShape).background(white).padding(horizontal = 9.dp, vertical = 3.dp), 12, FontWeight.Medium, Color(0xFF1C1214)) } }
    }
}
/** سطر مختصر: العنوان والمكان، والسعر، والصورة */
@Composable private fun AdLine(a: AdCard, nav: Nav) { val sh = RoundedCornerShape(16.dp); val p = pal; val fav = a.id in Favs.ids; val sw = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp; val wide = sw >= 520
    Row(Modifier.fillMaxWidth().shadow(2.dp, sh).clip(sh).background(p.card).border(1.dp, p.line, sh).clickable { nav.open(a.url) }.height(if (wide) 118.dp else 96.dp).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable fun Place() = Row(verticalAlignment = Alignment.CenterVertically) { if (a.city.isNotBlank()) { Icon(Icons.Filled.LocationOn, null, Modifier.size(15.dp), tint = p.muted); Spacer(Modifier.width(3.dp)); if (Geo.pick == null) FitT(placeOf(a.city), size = 13, w = FontWeight.Medium, c = p.accent) else T(placeOf(a.city).substringBefore("،").substringBefore(","), size = 13, c = p.muted, max = 1) } }
        Column(Modifier.weight(1f).padding(horizontal = 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { T(a.title, size = if (wide) 17 else 15, w = FontWeight.Bold, max = if (wide) 2 else 1); if (!wide) FitT(Money.show(a.id, a.price), size = 16, w = FontWeight.ExtraBold, c = p.accent); Place() }
        if (wide) FitT(Money.show(a.id, a.price), Modifier.widthIn(max = 150.dp).padding(horizontal = 10.dp), 18, FontWeight.ExtraBold, p.accent)
        Box(Modifier.width((sw * .3f).dp.coerceIn(108.dp, 210.dp)).fillMaxHeight().clip(RoundedCornerShape(12.dp))) { Pic(a.img, Modifier.fillMaxSize()); FlagOn(a.city, Modifier.align(Alignment.BottomStart).padding(5.dp), 18); Round(if (fav) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, L("المفضلة"), if (fav) p.accent else Color(0xFF7A5C4A), Modifier.align(Alignment.TopStart), false) { Favs.toggle(a.id, nav) } } } }
@Composable fun CardGrid(cards: List<AdCard>, nav: Nav) { SideEffect { Known.add(cards) }; LaunchedEffect(cards.map { it.id }) { Extra.ask(cards.map { it.id }); Favs.load() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { cards.forEach { AdWide(it, nav) } } }
/** أول أربعة، والبقية خلف «الكل» */
@Composable fun CardStrip(cards: List<AdCard>, nav: Nav) { SideEffect { Known.add(cards) }; LaunchedEffect(Unit) { Favs.load() }
    Column(Modifier.padding(top = 5.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { cards.take(4).forEach { AdLine(it, nav) } } }

@Composable fun TitleBar(title: String, nav: Nav, sub: String = "", gold: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) = Column(Modifier.fillMaxWidth().brandBg().statusBarsPadding()) { Row(Modifier.fillMaxWidth().height(if (sub.isBlank()) 56.dp else 66.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    if (nav.canBack) IconButton({ nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, L("رجوع"), tint = pal.onBrand) } else Spacer(Modifier.width(12.dp))
    if (sub.isBlank()) { if (title.length < 24) FitT(title, Modifier.weight(1f), if (gold) 22 else 19, FontWeight.ExtraBold, if (gold) Color(0xFFF2C76E) else pal.onBrand) else T(title, Modifier.weight(1f), 19, FontWeight.ExtraBold, pal.onBrand, 1) } else Column(Modifier.weight(1f)) { FitT(title, size = 20, w = FontWeight.ExtraBold, c = Color(0xFFF6DC93)); FitT(sub, size = 13, w = FontWeight.Medium, c = Color(0xFFE9CF98)) }; actions()
}; Box(Modifier.fillMaxWidth().height(2.dp).background(GoldLine)) }
@Composable fun BarIcon(i: ImageVector, d: String, tint: Color = pal.onBrand, onClick: () -> Unit) = IconButton(onClick) { Icon(i, d, tint = tint) }

/** شارة صغيرة فوق زاوية القسم. لا تأخذ مكاناً من محتواه */
@Composable fun NewTag(url: String, m: Modifier = Modifier) { if (!Hot.isNew(url)) return; val r = RoundedCornerShape(7.dp); val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
    Text("NEW", m.clip(r).background(Brush.verticalGradient(listOf(Color(0xFFF0304E), Color(0xFFB80F2B)))).border(1.dp, Color(0xFFF6DC93), r).padding(horizontal = 5.dp, vertical = 1.dp), fontSize = (9 / fs).sp, lineHeight = (12 / fs).sp, fontWeight = FontWeight.ExtraBold, color = Color.White, fontFamily = Tajawal, maxLines = 1) }

/** الأقسام الفرعية التي وصلها إعلان جديد */
@Composable fun SubStrip(l: List<Hot.Sub>, nav: Nav) = Row(Modifier.fillMaxWidth().padding(top = 4.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) { l.forEach { c -> Row(Modifier.clip(CircleShape).background(pal.card).border(1.2.dp, Color(0xFFD9B25C), CircleShape).clickable { nav.open("index.php?p=search&cat=" + c.id) }.padding(horizontal = 13.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFE0245E))); Spacer(Modifier.width(7.dp)); T(c.name, size = 14, w = FontWeight.Bold, c = pal.accent, max = 1); if (c.up.isNotBlank()) { Spacer(Modifier.width(6.dp)); T(c.up, size = 12, c = pal.muted, max = 1) } } } }
/** الإعلانات الجديدة تنزلق أفقياً، فتبقى الأقسام ظاهرة تحتها */
@Composable fun NewStrip(l: List<AdCard>, nav: Nav) { SideEffect { Known.add(l) }; LaunchedEffect(l.map { it.id }) { Money.ask(l.map { it.id }) }; val sh = RoundedCornerShape(16.dp)
    Row(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 3.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) { l.forEach { a -> Column(Modifier.width(136.dp).shadow(2.dp, sh).clip(sh).background(pal.card).border(1.dp, pal.line, sh).clickable { nav.open(a.url) }) { Box { Pic(a.img, Modifier.fillMaxWidth().height(84.dp)); FlagOn(a.city, Modifier.align(Alignment.BottomStart).padding(5.dp), 18) }; Column(Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) { T(a.title, size = 13, w = FontWeight.Bold, max = 1); FitT(Money.show(a.id, a.price), size = 15, w = FontWeight.ExtraBold, c = pal.accent) } } } } }

/** في هذه النسخة من Compose لا يقلّب السحب الصفحة في الاتجاه العربي ولا المعكوس. نرتب الصفحات من اليسار، ثم نقلب الإطار كالمرآة ونقلب كل صفحة مرة ثانية فتعود سليمة، واللمس ينقلب معها */
@Composable fun Pages(ps: androidx.compose.foundation.pager.PagerState, m: Modifier = Modifier, pad: PaddingValues = PaddingValues(0.dp), gap: Dp = 0.dp, page: @Composable (Int) -> Unit) { val way = androidx.compose.ui.platform.LocalLayoutDirection; val dir = way.current; val flip = if (dir == androidx.compose.ui.unit.LayoutDirection.Rtl) Modifier.graphicsLayer { scaleX = -1f } else Modifier
    CompositionLocalProvider(way provides androidx.compose.ui.unit.LayoutDirection.Ltr) { androidx.compose.foundation.pager.HorizontalPager(ps, m.then(flip), contentPadding = pad, pageSpacing = gap) { i -> Box(flip, propagateMinConstraints = true) { CompositionLocalProvider(way provides dir) { page(i) } } } } }
