package site.kazzaz.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** تكبير صورة واحدة: مقدارها وإزاحتها، ولا تخرج الصورة عن حدود الإطار */
class Zoom {
    var k by mutableFloatStateOf(1f); private set; var at by mutableStateOf(Offset.Zero); private set; var box = IntSize.Zero
    val on get() = k > 1.01f
    private fun hold(o: Offset, z: Float): Offset { val x = box.width * (z - 1) / 2; val y = box.height * (z - 1) / 2; return Offset(o.x.coerceIn(-x, x), o.y.coerceIn(-y, y)) }
    /** التكبير حول موضع الإصبعين. يرجع false إن لم يتحرك شيء (وصلنا الحافة) */
    fun by(f: Float, mid: Offset, pan: Offset): Boolean { val z = (k * f).coerceIn(1f, MAX); val c = mid - Offset(box.width / 2f, box.height / 2f); val o = hold((at - c) * (z / k) + c + pan, z); val moved = z != k || (o - at).getDistance() > .5f; k = z; at = o; return moved }
    fun reset() { k = 1f; at = Offset.Zero }
    suspend fun to(z: Float, mid: Offset = Offset(box.width / 2f, box.height / 2f)) { val a = Animatable(k); a.animateTo(z.coerceIn(1f, MAX), tween(220)) { if (k > 0f) by(value / k, mid, Offset.Zero) } }
    companion object { const val MAX = 5f }
}
/** إصبعان للتكبير، وإصبع لتحريك الصورة المكبّرة. وعند حافتها تنتقل الحركة إلى الصورة التالية. back: ترجع لحجمها عند رفع الأصابع */
private fun Modifier.zooming(z: Zoom, back: Boolean, done: () -> Unit = {}) = pointerInput(z) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false); z.box = size; var sum = Offset.Zero; var two = false
    do { val e = awaitPointerEvent(); val n = e.changes.count { it.pressed }
        if (n > 1) { two = true; val mid = e.calculateCentroid(useCurrent = false); if (mid != Offset.Unspecified) z.by(e.calculateZoom(), mid, e.calculatePan()); e.changes.forEach { if (it.positionChanged()) it.consume() } }
        else if (n == 1 && (z.on || two) && e.changes.none { it.isConsumed }) { val c = e.changes.first { it.pressed }; val d = c.positionChange(); sum += d
            if (two && back) c.consume() else if (two || sum.getDistance() > viewConfiguration.touchSlop) { if (z.on && z.by(1f, Offset(size.width / 2f, size.height / 2f), d) || two) c.consume() } }
    } while (e.changes.any { it.pressed })
    if (two && back) done() } }
@Composable private fun Shot(url: String, z: Zoom, m: Modifier, fit: Boolean) { val cx = LocalContext.current
    val r = remember(url, fit) { coil.request.ImageRequest.Builder(cx).data(Net.abs(url)).apply { if (fit) size(2200, 2200) }.build() }
    if (fit) { coil.compose.AsyncImage(r, null, m.graphicsLayer { scaleX = z.k; scaleY = z.k; translationX = z.at.x; translationY = z.at.y }, contentScale = ContentScale.Fit); return }
    // الصورة كاملة بلا قص في الإطار نفسه، وخلفها نسخة صغيرة جداً منها تملأ الفراغ فتبدو ضبابية
    val back = remember(url) { coil.request.ImageRequest.Builder(cx).data(Net.abs(url)).size(28, 28).scale(coil.size.Scale.FILL).build() }
    Box(m) { coil.compose.AsyncImage(back, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop); Box(Modifier.fillMaxSize().background(Color(0x66180408)))
        coil.compose.AsyncImage(r, null, Modifier.fillMaxSize().graphicsLayer { scaleX = z.k; scaleY = z.k; translationX = z.at.x; translationY = z.at.y }, contentScale = ContentScale.Fit) } }
@Composable private fun Knob(i: ImageVector, t: String, m: Modifier = Modifier, tap: () -> Unit) = Box(m.size(42.dp).clip(CircleShape).background(Color(0xCC2A0A10)).border(1.dp, Color(0xFFE2BD6B), CircleShape).clickable(onClick = tap), Alignment.Center) { Icon(i, t, Modifier.size(23.dp), tint = Color(0xFFFFE9B8)) }
/** تقليب الصور وحده كل 3 ثوانٍ، ويتوقف إن سحب الزائر بيده */
@Composable private fun Auto(on: Boolean, ps: PagerState, busy: Boolean, stop: () -> Unit) { val drag by ps.interactionSource.collectIsDraggedAsState(); LaunchedEffect(drag, busy) { if (on && (drag || busy)) stop() }
    LaunchedEffect(on) { while (on && ps.pageCount > 1) { delay(3000); ps.animateScrollToPage((ps.currentPage + 1) % ps.pageCount) } } }
@Composable private fun Count(ps: PagerState, big: Int) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Row(verticalAlignment = Alignment.Bottom) { FitT("${ps.currentPage + 1}".padStart(2, '0'), size = big, w = FontWeight.ExtraBold, c = Color.White); FitT(" / " + "${ps.pageCount}".padStart(2, '0'), Modifier.padding(bottom = 2.dp), 14, FontWeight.Bold, Color(0xFFFFE3A1)) } }

/** صور الإعلان: صورة كبيرة، وتحتها شريط الصور. السعر والعنوان في البطاقة تحتها، لا فوق الصورة */
@Composable fun Photos(l: List<String>, ratio: Float, ps: PagerState, open: (Int) -> Unit) { val go = rememberCoroutineScope(); var play by remember { mutableStateOf(false) }; val zs = remember(l) { List(l.size) { Zoom() } }; val busy = zs.any { it.on }; val sh = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)
    Auto(play, ps, busy) { play = false }
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(pal.brand, pal.brandDark)))) {
        Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(sh).background(pal.brandDark)) {
            Pages(ps, Modifier.fillMaxSize()) { i -> val z = zs[i]; Shot(l[i], z, Modifier.fillMaxSize().clipToBounds().clickable { open(i) }.zooming(z, true) { go.launch { z.to(1f) } }, false) }
            if (!busy) { if (l.size > 1) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.28f).background(Brush.verticalGradient(listOf(Color(0x001C0307), Color(0xB31C0307)))))
                Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    if (l.size > 1) Row(Modifier.clip(CircleShape).background(Color(0xCC2A0A10)).border(1.dp, Color(0xFFE2BD6B), CircleShape).clickable { play = !play }.padding(start = 9.dp, end = 14.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) { Icon(if (play) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, Modifier.size(22.dp), tint = Color(0xFFFFE9B8)); Spacer(Modifier.width(4.dp)); FitT(if (play) L("إيقاف") else L("عرض تلقائي"), size = 13, w = FontWeight.Bold, c = Color(0xFFFFE9B8)) } else Spacer(Modifier.width(1.dp))
                    Knob(Icons.Filled.ZoomIn, L("تكبير")) { open(ps.currentPage) } }
                if (l.size > 1) Box(Modifier.align(Alignment.BottomEnd).padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) { Count(ps, 31) } }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(GoldLine)) }
        if (l.size > 1) Thumbs(l, ps, Modifier.padding(vertical = 10.dp)) { play = false; go.launch { ps.animateScrollToPage(it) } } } }
@Composable private fun Thumbs(l: List<String>, ps: PagerState, m: Modifier, pick: (Int) -> Unit) { val st = rememberLazyListState(); LaunchedEffect(ps.currentPage) { st.animateScrollToItem((ps.currentPage - 1).coerceAtLeast(0)) }
    LazyRow(m.fillMaxWidth().height(60.dp), st, contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { itemsIndexed(l) { i, u -> val me = i == ps.currentPage; val sh = RoundedCornerShape(12.dp)
        Box(Modifier.size(if (me) 80.dp else 66.dp, if (me) 58.dp else 48.dp).clip(sh).clickable { pick(i) }) { Pic(u, Modifier.fillMaxSize()); if (!me) Box(Modifier.fillMaxSize().background(Color(0x55200408))); Box(Modifier.fillMaxSize().border(if (me) 2.5.dp else 1.dp, if (me) Color(0xFFF0CC78) else Color(0x66FFFFFF), sh)) } } } }

/** ملء الشاشة: تكبير حتى خمس مرات بالإصبعين أو بضغطتين أو بالزرين، والضغط على الجانب ينتقل */
@Composable fun Gallery(l: List<String>, at: Int, title: String, tel: (() -> Unit)?, wa: (() -> Unit)?, close: (Int) -> Unit) { val ps = rememberPagerState(at) { l.size }; Full({ close(ps.currentPage) }) {
    val go = rememberCoroutineScope(); val zs = remember(l) { List(l.size) { Zoom() } }; val z = zs[ps.currentPage.coerceIn(l.indices)]; var play by remember { mutableStateOf(false) }; var bars by remember { mutableStateOf(true) }; val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Auto(play, ps, z.on) { play = false }; LaunchedEffect(ps.settledPage) { zs.forEachIndexed { i, x -> if (i != ps.settledPage) x.reset() } }
    fun move(d: Int) { val t = ps.currentPage + d; if (t in l.indices) go.launch { ps.animateScrollToPage(t) } }
    Box(Modifier.fillMaxSize().background(Color(0xFF12040A))) {
        Pages(ps, Modifier.fillMaxSize()) { i -> val x = zs[i]; Box(Modifier.fillMaxSize().clipToBounds().pointerInput(x, rtl) { detectTapGestures(onDoubleTap = { p -> x.box = size; go.launch { if (x.on) x.to(1f) else x.to(2.6f, p) } }) { p -> when { x.on -> bars = !bars; p.x < size.width * .28f -> move(if (rtl) 1 else -1); p.x > size.width * .72f -> move(if (rtl) -1 else 1); else -> bars = !bars } } }.zooming(x, false)) { Shot(l[i], x, Modifier.fillMaxSize(), true) } }
        if (bars) { Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xCC12040A), Color(0x0012040A)))).systemBarsPadding().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 22.dp)) {
                if (l.size > 1) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(if (l.size > 14) 2.dp else 4.dp)) { l.indices.forEach { i -> Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (i <= ps.currentPage) Color(0xFFF0CC78) else Color(0x4DFFFFFF))) } }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { T(title, Modifier.weight(1f), 16, FontWeight.Bold, Color.White, 1); if (l.size > 1) Knob(if (play) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (play) L("إيقاف") else L("عرض تلقائي")) { play = !play }; Knob(Icons.Filled.Close, L("إغلاق")) { close(ps.currentPage) } } }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().systemBarsPadding().padding(12.dp), Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) { Knob(Icons.Filled.ZoomIn, L("تكبير")) { play = false; go.launch { z.to(z.k * 1.6f) } }; Knob(Icons.Filled.ZoomOut, L("تصغير")) { go.launch { z.to(z.k / 1.6f) } }; if (z.on) T("${(z.k * 100).toInt()}%", size = 14, w = FontWeight.Bold, c = Color(0xFFFFE3A1), max = 1) else FitT(L("إصبعان أو ضغطتان للتكبير"), Modifier.weight(1f), 13, FontWeight.Medium, Color(0xCCFFFFFF)) }
                val sh = RoundedCornerShape(22.dp); if (l.size > 1 || wa != null || tel != null) Row(Modifier.fillMaxWidth().clip(sh).background(Color(0xE62A0A10)).border(1.4.dp, Color(0xFFE2BD6B), sh).padding(horizontal = 14.dp, vertical = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    if (l.size > 1) FitT(L("الصورة %s من %s").format(ps.currentPage + 1, l.size), Modifier.weight(1f), 16, FontWeight.Bold, Color(0xFFFFE3A1)) else Spacer(Modifier.weight(1f))
                    wa?.let { Act(L("واتساب"), Brush.verticalGradient(listOf(Color(0xFF25B562), Color(0xFF168A47))), Color.White, it) }; tel?.let { Act(L("اتصال"), Brush.verticalGradient(listOf(Color(0xFFF6DA92), Color(0xFFD6A243))), Color(0xFF5A0713), it) } } } } } } }
@Composable private fun Act(t: String, b: Brush, c: Color, tap: () -> Unit) = Box(Modifier.width(88.dp).height(46.dp).clip(RoundedCornerShape(16.dp)).background(b).clickable(onClick = tap).padding(horizontal = 6.dp), Alignment.Center) { FitT(t, size = 15, w = FontWeight.ExtraBold, c = c) }
