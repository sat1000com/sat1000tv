package site.kazzaz.app

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** صورة الملف الشخصي: ميداليات وشخصيات من التطبيق، وأعلام من الموقع بشكل زجاجي، أو صورة من الهاتف */
object Faces {
    val medals = (0..11).map { "file:///android_asset/av/m%02d.webp".format(java.util.Locale.US, it) }
    val people = (0..11).map { "file:///android_asset/av/p%02d.webp".format(java.util.Locale.US, it) }
    /** اختيار الصورة الجاهزة في نموذج الموقع */
    fun field(f: FormSpec): Field? = f.fields.firstOrNull { it.type == "radio" && it.options.count { o -> o.img != null } >= 6 }
    /** الأعلام: ما سُمّي علماً، وإلا فما بعد الشخصيات العشرين كما يرتبها الموقع */
    fun flags(f: Field): List<Opt> { val l = f.options.filter { it.img != null }; val n = l.filter { Regex("flag", RegexOption.IGNORE_CASE).containsMatchIn(it.value + " " + it.img) }; return if (n.size in 5 until l.size) n else l.drop(20) }
    fun wipe(f: FormSpec): Field? = f.fields.firstOrNull { it.type == "check" && Regex("حذف|sil", RegexOption.IGNORE_CASE).containsMatchIn(it.label + it.options.firstOrNull()?.label.orEmpty() + it.name) }
    /** كم اكتمل من الملف: الصورة وكل بيان مكتوب */
    fun done(photo: Boolean, vals: List<String>): Int = (vals.count { it.isNotBlank() } + if (photo) 1 else 0) * 100 / (vals.size + 1)
    /** نرسمها مربعة ونحفظها مؤقتاً لترفع كصورة */
    suspend fun file(c: Context, src: String, flag: Boolean): Uri? = withContext(Dispatchers.IO) { runCatching {
        val d = c.imageLoader.execute(ImageRequest.Builder(c).data(if (flag) Net.abs(src) else src).size(if (flag) 900 else 512).allowHardware(false).build()).drawable ?: return@runCatching null
        val b = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888); val k = android.graphics.Canvas(b); val h = if (flag) 456 else 256; d.setBounds(256 - h, 256 - h, 256 + h, 256 + h); k.drawColor(-1); d.draw(k)
        if (flag) { val p = android.graphics.Paint(3); p.shader = android.graphics.LinearGradient(0f, 0f, 0f, 512f, intArrayOf(0x66FFFFFF, 0x14FFFFFF, 0x00FFFFFF, 0x59000000), floatArrayOf(0f, .42f, .6f, 1f), android.graphics.Shader.TileMode.CLAMP); k.drawRect(0f, 0f, 512f, 512f, p) }
        c.cacheDir.listFiles()?.filter { it.name.startsWith("face-") }?.forEach { it.delete() }
        val f = File(c.cacheDir, "face-${System.currentTimeMillis()}.jpg"); f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it) }; Uri.fromFile(f) }.getOrNull() }
}

private val Tints = listOf(Color(0xFFB3283F) to Color(0xFF4A0511), Color(0xFF1F7A52) to Color(0xFF06311F), Color(0xFF2B5FA8) to Color(0xFF0A1F45), Color(0xFF6D3FB0) to Color(0xFF26104D), Color(0xFF0F7F86) to Color(0xFF043236), Color(0xFFA8691C) to Color(0xFF4A2A05))
private fun iconOf(f: Field): ImageVector { val n = f.name.lowercase(); return when { "pass" in n -> Icons.Outlined.Lock; "whats" in n -> Icons.Outlined.Chat; "phone" in n || "tel" in n -> Icons.Outlined.Phone; "mail" in n -> Icons.Outlined.Email; "city" in n || "country" in n || "address" in n -> Icons.Outlined.Place; "flag" in n -> Icons.Outlined.Flag; "bio" in n || "about" in n -> Icons.Outlined.Edit; "name" in n -> Icons.Outlined.Person; "birth" in n -> Icons.Outlined.Cake; "url" in n || "site" in n || "link" in n -> Icons.Outlined.Link; else -> Icons.Outlined.Tune } }
private fun shown(f: Field, st: FormState): String = when (f.type) { "select", "radio" -> st.text[f.key].orEmpty().let { v -> if (v.isBlank()) "" else f.options.firstOrNull { it.value == v }?.label.orEmpty() }; "check" -> if (st.sets[f.key].isNullOrEmpty()) L("لا") else L("نعم"); "checks" -> f.options.filter { it.value in st.sets[f.key].orEmpty() }.joinToString("، ") { it.label }; else -> st.text[f.key].orEmpty().trim() }
/** ما ينقص الملف ليكتمل لا يشمل كلمات المرور ومربعات الاختيار */
private fun counts(f: Field) = f.type !in setOf("password", "check", "checks")

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ProfileForm(spec: FormSpec, s: Screen, p: Page, nav: Nav) {
    val st = remember(spec) { FormState(spec) }; val pic = Faces.field(spec)!!; val file = spec.fields.firstOrNull { it.type == "file" }; val wipe = Faces.wipe(spec); val rows = spec.fields.filter { it !== pic && it !== file && it !== wipe }
    var me by remember { mutableStateOf(Store.sp.getString("me_img", "").orEmpty()) }; var edit by remember { mutableStateOf<Field?>(null) }; var choose by remember { mutableStateOf(false) }
    LaunchedEffect(p) { runCatching { withContext(Dispatchers.Default) { Parse.flat(Parse.blocks(Parse.main(Net.get(Nav.ACCOUNT, false).doc))) }.let { l -> l.filterIsInstance<Block.Member>().firstOrNull()?.img ?: l.filterIsInstance<Block.User>().firstOrNull()?.img } }.onSuccess { me = it.orEmpty(); Store.sp.edit().putString("me_img", me).apply() } }
    val name = st.spec.fields.firstOrNull { it.name == "name" }?.value.orEmpty(); val full = Faces.done(me.isNotBlank(), rows.filter { counts(it) }.map { shown(it, st) }); val sh = RoundedCornerShape(24.dp)
    fun save(x: FormState, done: () -> Unit) { val m = x.missing(); if (m != null) { nav.say(L("أكمل الحقل: ") + m.label.trimEnd('*', ' '), true); return }; nav.send(s, spec, x.pairs(spec.submits.firstOrNull { !it.danger }), x.uris()) { s.photos = emptyList(); done() } }
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Row(Modifier.fillMaxWidth().shadow(5.dp, sh).clip(sh).brandBg().border(1.5.dp, GoldLine, sh).clickable { choose = true }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(112.dp)) { CircularProgressIndicator(progress = { full / 100f }, Modifier.fillMaxSize(), color = Color(0xFFF6C95E), strokeWidth = 5.dp, trackColor = Color(0x33FFFFFF)); Box(Modifier.align(Alignment.Center)) { Avatar(name, me.ifBlank { null }, 94) }
                Box(Modifier.align(Alignment.BottomEnd).size(36.dp).clip(CircleShape).background(Color.White).border(1.5.dp, Color(0xFFD9B25C), CircleShape), Alignment.Center) { Icon(Icons.Filled.PhotoCamera, L("غيّر صورتك"), Modifier.size(20.dp), tint = Color(0xFF7E1020)) } }
            Spacer(Modifier.width(16.dp)); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) { FitT(name, size = 23, w = FontWeight.ExtraBold, c = pal.onBrand); T(if (full >= 100) L("ملفك مكتمل ✓") else L("ملفك مكتمل %s").format("$full%"), size = 14, c = pal.onBrand.copy(alpha = .85f)); T(L("غيّر صورتك"), Modifier.clip(CircleShape).background(Color(0xFFF6DC93)).padding(horizontal = 14.dp, vertical = 3.dp), 14, FontWeight.Bold, Color(0xFF6B0A1A), 1) } }
        Panel(Modifier.fillMaxWidth(), pad = 6.dp) { rows.forEachIndexed { i, f -> val v = shown(f, st); val (a, b) = Tints[i % Tints.size]; if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 10.dp), color = pal.line)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { edit = f }.padding(horizontal = 9.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(a, b))).border(1.5.dp, Color(0xFFE8C878), RoundedCornerShape(15.dp)), Alignment.Center) { Icon(iconOf(f), null, Modifier.size(24.dp), tint = Color(0xFFFFE9AD)) }
                Spacer(Modifier.width(13.dp)); Column(Modifier.weight(1f)) { T(f.label.trimEnd('*', ' ').ifBlank { f.options.firstOrNull()?.label.orEmpty() }, size = 13, c = pal.muted, max = 2)
                    if (f.type == "password") T(L("تغيير"), size = 16, w = FontWeight.Bold) else if (v.isBlank()) T(L("أضفها الآن"), size = 16, w = FontWeight.Medium, c = Color(0xFFB58A2E)) else T(if (f.name == "phone") "\u2066$v\u2069" else v, size = 16, w = FontWeight.Bold, max = 2) }
                Icon(Fwd, null, Modifier.size(24.dp), tint = Color(0xFFC79A3F)) } } }
        spec.submits.filter { it.danger }.forEach { x -> MainBtn(x.label, Modifier.fillMaxWidth(), danger = true, ghost = true, busy = s.busy) { nav.send(s, spec, st.pairs(x)) } }
    }
    edit?.let { f -> val x = remember(f) { FormState(spec) }
        ModalBottomSheet({ edit = null }, sheetState = rememberModalBottomSheetState(true), containerColor = pal.bg) { Column(Modifier.imePadding().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FormField(f, x, s.busy, null); MainBtn(L("حفظ"), Modifier.fillMaxWidth(), busy = s.busy) { if (!s.busy) save(x) { edit = null } } } } }
    if (choose) FaceSheet(pic, file != null, wipe != null, s.busy, { choose = false }, { save(FormState(spec).also { x -> x.sets[wipe!!.key] = wipe.options.map { it.value }.toSet(); x.text[pic.key] = "" }) { choose = false } }) { src, opt, uri ->
        nav.scope.launch { val c = nav.ctx; val x = FormState(spec); val u = uri ?: src?.let { Faces.file(c, it, opt != null) }
            if (u != null && file != null) { x.files[file.key] = listOf(u); x.text[pic.key] = "" } else if (opt != null) x.text[pic.key] = opt.value else { nav.say(L("تعذّر تجهيز الصورة"), true); return@launch }
            save(x) { choose = false } } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun FaceSheet(pic: Field, up: Boolean, del: Boolean, busy: Boolean, close: () -> Unit, wipe: () -> Unit, ok: (String?, Opt?, Uri?) -> Unit) {
    val flags = remember(pic) { Faces.flags(pic) }; val old = remember(pic) { pic.options.filter { it.img != null && it !in flags } }; var tab by remember { mutableIntStateOf(0) }; var sel by remember { mutableStateOf<Any?>(null) }; val conf = LocalConfiguration.current; val n = ((conf.screenWidthDp - 36) / 84).coerceIn(3, 8)
    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) { sel = u; tab = 3 } }; fun pick() = one.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(true), containerColor = pal.bg) { Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 26.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        T(L("غيّر صورتك"), size = 21, w = FontWeight.ExtraBold, c = pal.accent)
        if (up) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(pal.soft).padding(4.dp), Arrangement.spacedBy(3.dp)) { listOf(L("ميداليات") to Icons.Outlined.WorkspacePremium, L("شخصيات") to Icons.Outlined.Person, L("أعلام") to Icons.Outlined.Flag, L("من هاتفي") to Icons.Outlined.PhotoCamera).forEachIndexed { i, (t, ic) -> val on = i == tab; val c = if (!on) pal.ink else if (pal === Gold) Color.Black else Color.White
            Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(if (on) pal.accent else Color.Transparent).clickable { tab = i; if (i == 3 && sel !is Uri) pick() }.padding(vertical = 7.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(ic, null, Modifier.size(22.dp), tint = c); FitT(t, size = 13, w = FontWeight.Bold, c = c, align = TextAlign.Center) } } }
        Column(Modifier.fillMaxWidth().heightIn(max = (conf.screenHeightDp * .48f).dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            if (up && tab == 3) Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), Alignment.Center) { val u = sel as? Uri; Box(Modifier.size(170.dp).clip(CircleShape).background(pal.soft).border(3.dp, GoldLine, CircleShape).clickable { pick() }, Alignment.Center) { if (u != null) AsyncImage(u, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Icon(Icons.Filled.AddAPhoto, L("اختر صورة"), Modifier.size(46.dp), tint = pal.accent) } }
            else { val l: List<Any> = if (!up) pic.options.filter { it.img != null } else when (tab) { 0 -> Faces.medals; 1 -> Faces.people; else -> flags }
                l.chunked(n).forEach { r -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(9.dp)) { r.forEach { x -> FaceCell(x, x is Opt && x !in old, sel == x, Modifier.weight(1f)) { sel = x } }; repeat(n - r.size) { Spacer(Modifier.weight(1f)) } } } } }
        MainBtn(if (sel == null) L("اختر صورة") else L("اعتماد الصورة"), Modifier.fillMaxWidth().alpha(if (sel == null) .5f else 1f), busy = busy) { val x = sel; if (!busy && x != null) when (x) { is Uri -> ok(null, null, x); is Opt -> ok(x.img, x, null); else -> ok(x as String, null, null) } }
        if (del) MainBtn(L("حذف الصورة"), Modifier.fillMaxWidth(), ghost = true) { if (!busy) wipe() } } }
}
@Composable private fun FaceCell(x: Any, flag: Boolean, on: Boolean, m: Modifier, tap: () -> Unit) = Box(m.aspectRatio(1f).clickable(onClick = tap)) {
    Box(Modifier.fillMaxSize().padding(2.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White)) {
        AsyncImage(if (x is Opt) Net.abs(x.img!!) else x, (x as? Opt)?.label, Modifier.fillMaxSize().graphicsLayer { if (flag) { scaleX = 1.78f; scaleY = 1.78f } }, contentScale = ContentScale.Crop)
        if (flag) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x73FFFFFF), .42f to Color(0x14FFFFFF), .6f to Color.Transparent, 1f to Color(0x66000000))))
        Box(Modifier.fillMaxSize().border(if (on) 4.dp else 2.5.dp, GoldLine, CircleShape)) }
    if (on) Box(Modifier.align(Alignment.BottomEnd).size(27.dp).clip(CircleShape).background(Color(0xFF1E9E4F)).border(2.dp, Color.White, CircleShape), Alignment.Center) { Icon(Icons.Filled.Check, L("مختارة"), Modifier.size(17.dp), tint = Color.White) } }
