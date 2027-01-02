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
import androidx.compose.runtime.saveable.rememberSaveable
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
    /** وجوه من تصميم المدير */
    val drawn = (0..20).map { "file:///android_asset/av/c%02d.webp".format(java.util.Locale.US, it) }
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

private fun iconOf(f: Field): ImageVector { val n = f.name.lowercase(); return when { "pass" in n -> Icons.Outlined.Lock; "whats" in n -> Icons.Outlined.Chat; "phone" in n || "tel" in n -> Icons.Outlined.Phone; "mail" in n -> Icons.Outlined.Email; "city" in n || "country" in n || "address" in n -> Icons.Outlined.Place; "flag" in n -> Icons.Outlined.Flag; "bio" in n || "about" in n -> Icons.Outlined.Edit; "name" in n -> Icons.Outlined.Person; "birth" in n -> Icons.Outlined.Cake; "url" in n || "site" in n || "link" in n -> Icons.Outlined.Link; else -> Icons.Outlined.Tune } }
/** زر الحفظ العائم فوق الصفحة: يضعه نموذج الملف، وترسمه الصفحة */
object ProfileSave { var go by mutableStateOf<(() -> Unit)?>(null); var busy by mutableStateOf(false); var mine by mutableStateOf("") }
private val Edge = Color(0xFFCDA75A)
@Composable fun SaveFloat(m: Modifier) { val go = ProfileSave.go ?: return; val sh = RoundedCornerShape(15.dp)
    Row(m.padding(bottom = 12.dp).shadow(10.dp, sh).clip(sh).background(Brush.verticalGradient(if (pal === Green) listOf(Color(0xFF17693F), pal.brandDark) else listOf(Color(0xFF9C1A30), Color(0xFF5A0814)))).border(2.5.dp, GoldLine, sh).clickable(enabled = !ProfileSave.busy, onClick = go).heightIn(min = 54.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        if (ProfileSave.busy) CircularProgressIndicator(Modifier.size(24.dp), color = Color(0xFFF6D98B), strokeWidth = 2.5.dp) else Icon(Icons.Outlined.Save, null, Modifier.size(26.dp), tint = Color(0xFFF6D98B)); Spacer(Modifier.width(10.dp)); FitT(L("حفظ ومتابعة التغييرات"), size = 18, w = FontWeight.ExtraBold, c = Color(0xFFF6D98B)) } }

/** تعديل بيانات العضو: رفع صورة، ثم الوجوه والأعلام، ثم البيانات في مكانها، وزر حفظ واحد للكل */
@Composable fun ProfileForm(spec: FormSpec, s: Screen, p: Page, nav: Nav) = FaceForm(spec, nav, null, s.busy, { x -> nav.send(s, spec, FormState(spec).pairs(x)) }) { l, u -> nav.send(s, spec, l, u) { s.photos = emptyList() } }
/** النموذج نفسه للعضو في ملفه، وللمدير حين يعدّل عضواً (uid) */
@Composable fun FaceForm(spec: FormSpec, nav: Nav, uid: String?, busy: Boolean, other: (Submit) -> Unit, submit: (List<Pair<String, String>>, List<Pair<String, Uri>>) -> Unit) {
    val st = remember(spec) { FormState(spec) }; val pic = Faces.field(spec); val file = spec.fields.firstOrNull { it.type == "file" }; val wipe = Faces.wipe(spec); val rows = spec.fields.filter { it !== pic && it !== file && it !== wipe }
    var me by remember { mutableStateOf(if (uid == null) Store.sp.getString("me_img", "").orEmpty() else "") }; var sel by remember(spec) { mutableStateOf<Any?>(null) }; var del by remember(spec) { mutableStateOf(false) }
    LaunchedEffect(spec) { if (uid != null) { runCatching { me = withContext(Dispatchers.Default) { Parse.flat(Parse.blocks(Parse.main(Net.get("index.php?p=seller&id=$uid", false).doc))) }.filterIsInstance<Block.Member>().firstOrNull()?.img.orEmpty() }; return@LaunchedEffect }; runCatching { withContext(Dispatchers.Default) { Parse.flat(Parse.blocks(Parse.main(Net.get(Nav.ACCOUNT, false).doc))) }.also { l -> ProfileSave.mine = (l.filterIsInstance<Block.Row>().map { it.url } + l.filterIsInstance<Block.Btn>().map { it.url }).firstOrNull { Parse.page(it) == "seller" }.orEmpty() }.let { l -> l.filterIsInstance<Block.Member>().firstOrNull()?.img ?: l.filterIsInstance<Block.User>().firstOrNull()?.img } }.onSuccess { me = it.orEmpty(); Store.sp.edit().putString("me_img", me).apply() } }
    val more = remember { mutableStateMapOf<String, String>() }; var was by remember { mutableStateOf<MemberInfo?>(null) }; LaunchedEffect(ProfileSave.mine) { if (was == null) (uid ?: Parse.param(ProfileSave.mine, "id"))?.let { i -> MemberInfo.of(i)?.let { m -> was = m; more.putAll(m.f) } } }
    fun save() { if (busy) return; nav.scope.launch { val x = sel; if (file != null) st.files.remove(file.key)
        if (del && wipe != null) { st.sets[wipe.key] = wipe.options.map { it.value }.toSet(); pic?.let { st.text[it.key] = "" } } else { wipe?.let { st.sets[it.key] = emptySet() }
            if (x != null) { val u = x as? Uri ?: if (file != null) Faces.file(nav.ctx, if (x is Opt) x.img!! else x as String, x is Opt) else null
                if (u != null && file != null) { st.files[file.key] = listOf(u); pic?.let { st.text[it.key] = "" } } else if (x is Opt && pic != null) st.text[pic.key] = x.value else { nav.say(L("تعذّر تجهيز الصورة"), true); return@launch } } }
        val m = st.missing(); if (m != null) { nav.say(L("أكمل الحقل: ") + m.label.trimEnd('*', ' '), true); return@launch }
        if (was != null && MemberInfo.KEYS.any { more[it].orEmpty().trim() != was!!.f[it].orEmpty() }) MemberInfo.save(more.toMap() + if (uid != null) mapOf("id" to uid) else emptyMap())?.let { nav.say(it, true); return@launch }
        submit(st.pairs(spec.submits.firstOrNull { !it.danger }), st.uris()) } }
    // الزر يُوضع مرة واحدة: لو تغيّر مع كل رسم لأعاد رسم الصفحة بلا نهاية
    val act by rememberUpdatedState({ save() }); DisposableEffect(Unit) { ProfileSave.go = { act() }; onDispose { ProfileSave.go = null } }; LaunchedEffect(busy) { ProfileSave.busy = busy }
    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) { sel = u; del = false } }; fun pick() = one.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    val sh = RoundedCornerShape(18.dp); val dark = pal === Gold; val paper = if (dark) Brush.verticalGradient(listOf(pal.card, pal.card)) else Brush.verticalGradient(listOf(Color.White, Color(0xFFFAF4E8)))
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxWidth().shadow(7.dp, sh).clip(sh).background(paper).border(2.2.dp, GoldLine, sh)) {
            Box(Modifier.fillMaxWidth().height(38.dp).brandBg()); Box(Modifier.fillMaxWidth().height(2.5.dp).background(GoldLine))
            val roomy = LocalConfiguration.current.screenWidthDp >= 430; val tell = L("اختر صورة مخصصة من جهازك أو حدّد رمزاً من المجموعة أدناه")
            Row(Modifier.fillMaxWidth().clickable { if (file != null) pick() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { val u = sel
                Box(Modifier.size(126.dp).shadow(9.dp, CircleShape, ambientColor = Edge, spotColor = Edge).clip(CircleShape).background(paper).border(3.dp, GoldLine, CircleShape), Alignment.Center) {
                    val now: Any? = if (del) null else when (u) { is Uri -> u; is Opt -> Net.abs(u.img!!); is String -> u; else -> me.ifBlank { null }?.let { Net.abs(it) } }
                    if (now != null) AsyncImage(now, null, Modifier.fillMaxSize().padding(6.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    Column(Modifier.then(if (now != null) Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xB32A0A0D)).padding(top = 3.dp, bottom = 9.dp) else Modifier), horizontalAlignment = Alignment.CenterHorizontally) { val c = if (now != null) Color(0xFFF6DC93) else Edge
                        Icon(Icons.Filled.PhotoCamera, null, Modifier.size(if (now != null) 22.dp else 42.dp), tint = c); if (now == null) T(if (u is Uri) "1/1" else "0/1", Modifier.clip(CircleShape).background(Edge).padding(horizontal = 11.dp), 13, FontWeight.Bold, Color.White, 1)
                        FitT("📂 " + L("رفع صورة"), size = 13, w = FontWeight.Medium, c = if (now != null) Color.White else pal.ink) } }
                Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { T(L("رفع صورة رمزية"), size = 20, w = FontWeight.ExtraBold, c = pal.accent); if (roomy) T(tell, size = 15, c = pal.ink) } }; if (!roomy) T(tell, Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp), 14, c = pal.ink)
            if (wipe != null) { val r = RoundedCornerShape(12.dp); Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp).fillMaxWidth().clip(r).background(pal.card).border(1.5.dp, Edge, r).clickable { del = !del; if (del) sel = null }.padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) { Checkbox(del, { del = it; if (it) sel = null }, colors = CheckboxDefaults.colors(checkedColor = pal.accent, uncheckedColor = Edge)); Icon(Icons.Filled.Warning, null, Modifier.size(24.dp), tint = Edge); Spacer(Modifier.width(8.dp)); T(L("حذف الصورة الرمزية الحالية"), Modifier.weight(1f), 16) } } }
        Column { T(L("اختر صورة رمزية أو علم بلدك"), size = 20, w = FontWeight.ExtraBold, c = pal.accent); T(L("تخصيص الهوية والتمثيل البصري للحساب"), size = 14, c = pal.muted) }
        val conf = LocalConfiguration.current; val n = if (conf.screenWidthDp >= 820) 10 else if (conf.screenWidthDp >= 560) 7 else if (conf.screenWidthDp >= 350) 5 else 4; val flags = remember(pic) { pic?.let { Faces.flags(it) }.orEmpty() }; var all by rememberSaveable { mutableStateOf(false) }
        val l: List<Any> = remember(pic, all) { if (file == null) pic?.options?.filter { it.img != null }.orEmpty() else Faces.drawn + flags + if (all) Faces.people + Faces.medals else emptyList() }
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { l.chunked(n).forEach { r -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(9.dp)) { r.forEach { x -> FaceTile(x, x is Opt && x in flags, sel == x, Modifier.weight(1f)) { sel = if (sel == x) null else x; del = false } }; repeat(n - r.size) { Spacer(Modifier.weight(1f)) } } } }
        if (file != null && !all) MainBtn(L("شخصيات وميداليات أخرى"), Modifier.fillMaxWidth(), ghost = true) { all = true }
        rows.forEach { f -> if (f.type in setOf("text", "tel", "email", "number", "url", "textarea")) { val r = RoundedCornerShape(13.dp); Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { T(f.label.trimEnd('*', ' ') + if (f.required || f.label.trimEnd().endsWith("*")) " *" else "", size = 16, w = FontWeight.ExtraBold, c = pal.accent)
                OutlinedTextField(st.text[f.key].orEmpty(), { v -> st.text[f.key] = if (f.max > 0) v.take(f.max) else v }, Modifier.fillMaxWidth(), singleLine = f.type != "textarea", minLines = if (f.type == "textarea") 3 else 1, shape = r, leadingIcon = { Icon(iconOf(f), null, tint = Edge) }, trailingIcon = { Icon(Icons.Filled.Edit, null, Modifier.size(20.dp), tint = Edge) }, placeholder = if (f.ph.isBlank()) null else ({ T(f.ph, size = 14, c = pal.muted) }),
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = Tajawal, fontSize = androidx.compose.ui.unit.TextUnit(17f, androidx.compose.ui.unit.TextUnitType.Sp), color = pal.ink, textDirection = if (f.type in setOf("tel", "email", "url") || f.name == "phone") androidx.compose.ui.text.style.TextDirection.Ltr else androidx.compose.ui.text.style.TextDirection.Content),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = when { f.type == "tel" || f.name == "phone" -> androidx.compose.ui.text.input.KeyboardType.Phone; f.type == "email" -> androidx.compose.ui.text.input.KeyboardType.Email; f.type == "number" -> androidx.compose.ui.text.input.KeyboardType.Number; else -> androidx.compose.ui.text.input.KeyboardType.Text }),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = pal.card, unfocusedContainerColor = pal.card, focusedBorderColor = pal.accent, unfocusedBorderColor = Edge, cursorColor = pal.accent)); if (f.hint.isNotBlank()) T(f.hint, size = 13, c = pal.muted) } }
            else FormField(f, st, busy, null) }
        if (was != null) { Column { T(L("النشاط المهني والتجاري"), size = 20, w = FontWeight.ExtraBold, c = pal.accent); T(L("يظهر في بطاقتك أمام الزوار. اترك الفارغ فارغاً"), size = 14, c = pal.muted) }
            MemberInfo.KEYS.forEach { k -> val r = RoundedCornerShape(13.dp); Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { T(MemberInfo.label(k), size = 16, w = FontWeight.ExtraBold, c = pal.accent); OutlinedTextField(more[k].orEmpty(), { more[k] = it.take(80) }, Modifier.fillMaxWidth(), singleLine = true, shape = r, leadingIcon = { Emo(MemberInfo.icon(k), 19) }, placeholder = { T(MemberInfo.hint(k), size = 14, c = pal.muted) }, textStyle = androidx.compose.ui.text.TextStyle(fontFamily = Tajawal, fontSize = androidx.compose.ui.unit.TextUnit(17f, androidx.compose.ui.unit.TextUnitType.Sp), color = pal.ink), colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = pal.card, unfocusedContainerColor = pal.card, focusedBorderColor = pal.accent, unfocusedBorderColor = Edge, cursorColor = pal.accent)) } } }
        spec.submits.filter { it.danger }.forEach { x -> MainBtn(x.label, Modifier.fillMaxWidth(), danger = true, ghost = true, busy = busy) { other(x) } }
        Spacer(Modifier.height(66.dp)) }
}
@Composable private fun FaceTile(x: Any, flag: Boolean, on: Boolean, m: Modifier, tap: () -> Unit) { val sh = RoundedCornerShape(13.dp); Box(m.aspectRatio(1f).clip(sh).background(if (on) Brush.verticalGradient(listOf(Color(0xFFF6DC93), Color(0xFFC29A45))) else Brush.verticalGradient(listOf(Color.White, Color(0xFFF3EADA)))).border(if (on) 3.dp else 1.8.dp, GoldLine, sh).clickable(onClick = tap), Alignment.Center) {
    if (flag) { val r = RoundedCornerShape(6.dp); Box(Modifier.fillMaxWidth(.8f).aspectRatio(1.45f).clip(r)) { AsyncImage(Net.abs((x as Opt).img!!), x.label, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.3f; scaleY = 1.3f }, contentScale = ContentScale.Crop); Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x66FFFFFF), .45f to Color(0x10FFFFFF), 1f to Color(0x40000000)))) } }
    else AsyncImage(if (x is Opt) Net.abs(x.img!!) else x, (x as? Opt)?.label, Modifier.fillMaxSize().padding(2.dp).clip(RoundedCornerShape(11.dp)), contentScale = ContentScale.Crop)
    if (on) Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(23.dp).clip(CircleShape).background(Color(0xFFA9812F)).border(1.5.dp, Color.White, CircleShape), Alignment.Center) { Icon(Icons.Filled.Check, L("مختارة"), Modifier.size(15.dp), tint = Color.White) } } }
