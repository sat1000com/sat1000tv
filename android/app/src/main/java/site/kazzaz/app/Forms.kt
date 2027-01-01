package site.kazzaz.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

/** قيم النموذج: نص، أو مجموعة اختيارات، أو صور */
class FormState(val spec: FormSpec, keep: Map<String, String> = emptyMap()) {
    val text: SnapshotStateMap<String, String> = mutableStateMapOf(); val sets: SnapshotStateMap<String, Set<String>> = mutableStateMapOf(); val files: SnapshotStateMap<String, List<Uri>> = mutableStateMapOf()
    var error by mutableStateOf<String?>(null); val over: SnapshotStateMap<String, String> = mutableStateMapOf(); var place by mutableStateOf("")
    /** ما كتبه المستخدم، لنعيده بعد تغيير القسم */
    fun kept(): Map<String, String> = text.toMap().filterKeys { !it.startsWith("@") } + sets.map { (k, v) -> "☑$k" to v.joinToString("\u0001") } + over + ("📍" to place)
    init {
        for (f in spec.fields) when (f.type) {
            "check", "checks" -> sets[f.key] = keep["☑" + f.key]?.split("\u0001")?.filter { v -> f.options.any { it.value == v } }?.toSet() ?: f.options.filter { it.selected }.map { it.value }.toSet()
            "radio" -> text[f.key] = f.options.firstOrNull { it.selected }?.value.orEmpty()
            "file" -> files[f.key] = emptyList()
            else -> text[f.key] = (if (f.reload != null) null else keep[f.key]?.takeIf { it.isNotBlank() && (f.type != "select" || f.options.any { o -> o.value == it }) }) ?: f.value
        }
        listOf("lat", "lng").forEach { k -> keep[k]?.let { over[k] = it } }; place = keep["📍"].orEmpty()
    }
    fun missing(l: List<Field> = spec.fields): Field? = l.firstOrNull { f -> f.required && when (f.type) { "check", "checks" -> sets[f.key].isNullOrEmpty(); "file" -> files[f.key].isNullOrEmpty(); else -> text[f.key].isNullOrBlank() } }
    fun pairs(s: Submit?): List<Pair<String, String>> {
        val o = ArrayList(spec.hidden.map { (k, v) -> k to (over[k] ?: v) })
        for (f in spec.fields) { if (f.name.isEmpty()) continue; when (f.type) { "check", "checks" -> sets[f.key]?.forEach { o += f.name to it }; "file" -> {}; "radio" -> text[f.key]?.takeIf { it.isNotEmpty() }?.let { o += f.name to it }; else -> o += f.name to text[f.key].orEmpty() } }
        if (s != null && s.name.isNotEmpty()) o += s.name to s.value
        return o
    }
    fun uris(): List<Pair<String, Uri>> = files.flatMap { (k, l) -> l.map { k to it } }
}

@Composable fun Field2(v: String, on: (String) -> Unit, label: String, modifier: Modifier = Modifier, hint: String = "", type: String = "text", lines: Int = 1, trailing: @Composable (() -> Unit)? = null) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(v, on, modifier.fillMaxWidth(), label = if (label.isBlank()) null else ({ Text(if (Lang.en) En.t(label) else label, fontFamily = Tajawal) }), placeholder = if (hint.isBlank()) null else ({ Text(hint, fontFamily = Tajawal, fontSize = 13.sp, color = pal.muted) }),
        shape = RoundedCornerShape(14.dp), singleLine = lines == 1, minLines = lines, textStyle = TextStyle(fontFamily = Tajawal, fontSize = 16.sp, color = pal.ink),
        visualTransformation = if (type == "password" && !show) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (type == "password") ({ IconButton({ show = !show }) { Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, L("إظهار"), tint = pal.muted) } }) else trailing,
        keyboardOptions = KeyboardOptions(keyboardType = when (type) { "number" -> KeyboardType.Decimal; "email" -> KeyboardType.Email; "tel" -> KeyboardType.Phone; "password" -> KeyboardType.Password; "url" -> KeyboardType.Uri; else -> KeyboardType.Text }),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = pal.card, unfocusedContainerColor = pal.card, focusedBorderColor = pal.accent, unfocusedBorderColor = pal.line, focusedLabelColor = pal.accent, unfocusedLabelColor = pal.muted, cursorColor = pal.accent))
}

@Composable fun PickBox(label: String, shown: String, onClick: () -> Unit) {
    val sh = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().clip(sh).background(pal.card).border(1.dp, pal.line, sh).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { if (label.isNotBlank()) T(label, size = 12, c = pal.muted, max = 2); T(shown.ifBlank { L("— اختر —") }, size = 16, w = FontWeight.Medium, max = 1) }
        Icon(Icons.Filled.KeyboardArrowDown, null, tint = pal.accent)
    }
}
@Composable fun PickDialog(title: String, options: List<Opt>, selected: String, onClose: () -> Unit, onPick: (Opt) -> Unit) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
    var q by remember { mutableStateOf("") }
    // قائمة فيها محافظات أكثر من دولة: نختار الدولة أولاً
    val lands = remember(options) { options.map { it.group }.filter { it.isNotBlank() && Geo.byName(it) != null }.distinct().takeIf { it.size > 1 }.orEmpty() }
    var land by remember(options) { mutableStateOf(options.firstOrNull { it.value == selected && it.value.isNotBlank() }?.group?.takeIf { it in lands } ?: lands.firstOrNull { Geo.byName(it) === Geo.land } ?: lands.firstOrNull()) }
    val l = remember(q, options, land) { val n = Smart.norm(q); if (n.isNotBlank()) options.filter { Smart.norm(it.label).contains(n) || Lang.en && Smart.norm(En.t(it.label)).contains(n) } else if (land != null) options.filter { it.group == land || it.value.isBlank() } else options }
    Column(Modifier.fillMaxWidth(.92f).fillMaxHeight(if (options.size > 8) .85f else .6f).clip(RoundedCornerShape(22.dp)).background(pal.bg).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { T(title.ifBlank { L("اختر") }, Modifier.weight(1f), 18, FontWeight.ExtraBold, pal.accent); IconButton(onClose) { Icon(Icons.Filled.Close, L("إغلاق"), tint = pal.muted) } }
        if (options.size > 8) Field2(q, { q = it }, "", hint = L("ابحث في القائمة…"), trailing = { Icon(Icons.Filled.Search, null, tint = pal.muted) })
        if (lands.isNotEmpty() && q.isBlank()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { lands.sortedByDescending { it == land }.forEach { g -> Chip(g, g == land) { land = g } } }
        LazyColumn(Modifier.weight(1f)) {
            items(l) { o -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (o.value == selected) pal.soft else Color.Transparent).clickable { onPick(o) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                T(o.label.ifBlank { "—" }, Modifier.weight(1f), 16, if (o.value == selected) FontWeight.Bold else FontWeight.Normal); if (o.group.isNotBlank()) T(o.group, size = 12, c = pal.muted); if (o.value == selected) Icon(Icons.Filled.Check, null, tint = pal.accent) } }
        }
    }
}

@Composable fun FormView(st: FormState, busy: Boolean, onReload: ((String) -> Unit)? = null, onGps: (() -> Unit)? = null, onSubmit: (Submit?) -> Unit) {
    var ask by remember { mutableStateOf<Submit?>(null) }
    val conf = st.spec.confirm ?: if (st.spec.action.contains("p=logout")) L("هل أنت متأكد من تسجيل الخروج من حسابك؟") else null
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val cats = st.spec.fields.filter { it.reload != null }
        st.spec.fields.forEach { f ->
            if (f.gps && onGps != null) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) { MainBtn("📍 " + if (st.over["lat"].isNullOrBlank()) L("حدّد موقعي تلقائياً (GPS)") else L("تحديث موقعي"), Modifier.fillMaxWidth(), ghost = true) { onGps() }
                T(st.place.ifBlank { L("يملأ المحافظة والعنوان، ويُظهر إعلانك لمن هم حولك") }, size = 13, c = if (st.place.startsWith("✅")) Color(0xFF1E8E4E) else pal.muted) }
            // الأقسام الفرعية متدرجة بشريط جانبي كما في الموقع
            if (cats.indexOf(f) > 0) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) { Box(Modifier.width(4.dp).fillMaxHeight().clip(CircleShape).background(pal.accent)); Spacer(Modifier.width(12.dp)); Box(Modifier.weight(1f)) { FormField(f, st, busy, onReload) } }
            else FormField(f, st, busy, onReload)
            if (busy && f === cats.lastOrNull()) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape), color = pal.accent, trackColor = pal.soft)
        }
        st.error?.let { Note(it, "err") }
        fun go(s: Submit?) { val m = st.missing(); if (m != null) st.error = L("أكمل الحقل: ") + m.label.ifBlank { L("المطلوب") } else { st.error = null; if (conf != null) ask = s ?: Submit("", "", L("تأكيد"), false) else onSubmit(s) } }
        val subs = st.spec.submits.ifEmpty { listOf(Submit("", "", L("إرسال"), false)) }
        subs.forEachIndexed { i, s -> MainBtn(s.label.ifBlank { L("إرسال") }, Modifier.fillMaxWidth(), ghost = i > 0, danger = s.danger, busy = busy) { go(s) } }
    }
    ask?.let { s -> Confirm(conf ?: L("تأكيد؟"), { ask = null }) { ask = null; onSubmit(s) } }
}
@Composable fun Confirm(text: String, onNo: () -> Unit, onYes: () -> Unit) = AlertDialog(onNo, confirmButton = { TextButton(onYes) { T(L("نعم"), w = FontWeight.Bold, c = pal.accent) } }, dismissButton = { TextButton(onNo) { T(L("إلغاء"), c = pal.muted) } }, text = { T(text, size = 16) }, containerColor = pal.card)

/** عنوان الحقل فوقه كما في الموقع */
@Composable private fun Labeled(lb: String, hint: String = "", content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { if (lb.isNotBlank()) T(lb, size = 15, w = FontWeight.Bold); if (hint.isNotBlank()) T(hint, size = 13, c = pal.muted); content() }
/** العملة ورمز الهاتف يتبعان بلد المحافظة المختارة كما يفعل الموقع عند الحفظ */
fun byCity(f: Field, fields: List<Field>, city: String?): Field { val o = fields.firstOrNull { it.name == "city" }?.options.orEmpty(); val c = o.firstOrNull { it.value == city && it.value.isNotBlank() }; val dial = Regex("\\+\\d{1,4}")
    return when { f.unit.isNotBlank() && o.map { it.cur }.filter { it.isNotBlank() }.distinct().size > 1 -> f.copy(unit = c?.cur.orEmpty())
        f.name == "phone" && o.map { it.dial }.filter { it.isNotBlank() }.distinct().size > 1 -> f.copy(hint = dial.replace(f.hint) { c?.dial?.takeIf { d -> d.isNotBlank() }?.let { d -> "+" + d.trimStart('+') } ?: "" }.replace(Regex("\\s{2,}"), " ").trim())
        else -> f } }
@Composable fun FormField(f0: Field, st: FormState, busy: Boolean, onReload: ((String) -> Unit)?) { val f = byCity(f0, st.spec.fields, st.text["city"])
    val lb = f.label.trimEnd('*', ' ') + if (f.required || f.label.trimEnd().endsWith("*")) " *" else ""
    when (f.type) {
        "select" -> {
            var open by remember { mutableStateOf(false) }
            Labeled(lb, f.hint) { PickBox("", f.options.firstOrNull { it.value == st.text[f.key] }?.label.orEmpty()) { if (!(busy && f.reload != null)) open = true } }
            if (open) PickDialog(f.label, f.options, st.text[f.key].orEmpty(), { open = false }) { o -> open = false; st.text[f.key] = o.value; f.reload?.let { u -> onReload?.invoke(u + (if (u.contains("?")) "&" else "?") + "cat=" + Uri.encode(o.value)) } }
        }
        "check" -> f.options.first().let { o ->
            val on = o.value in st.sets[f.key].orEmpty()
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { st.sets[f.key] = if (on) emptySet() else setOf(o.value) }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(on, { st.sets[f.key] = if (on) emptySet() else setOf(o.value) }, colors = CheckboxDefaults.colors(checkedColor = pal.accent)); T(lb.ifBlank { o.label }, size = 15)
            }
        }
        "checks", "radio" -> Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (lb.isNotBlank()) T(lb, size = 14, w = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                f.options.forEach { o ->
                    val cur = st.sets[f.key].orEmpty(); val on = if (f.type == "radio") st.text[f.key] == o.value else o.value in cur
                    val tap: () -> Unit = { if (f.type == "radio") st.text[f.key] = o.value else st.sets[f.key] = if (on) cur - o.value else cur + o.value }
                    if (o.img != null) Box(Modifier.size(if (f.type == "radio") 62.dp else 92.dp).clip(RoundedCornerShape(12.dp)).clickable { tap() }) { Pic(o.img, Modifier.fillMaxSize()); if (on && f.type == "radio") Box(Modifier.fillMaxSize().border(3.dp, pal.accent, RoundedCornerShape(12.dp)), Alignment.BottomEnd) { Icon(Icons.Filled.CheckCircle, L("مختارة"), Modifier.size(22.dp), tint = pal.accent) } else if (on) Box(Modifier.fillMaxSize().background(Color(0xAAB3261E)), Alignment.Center) { Icon(Icons.Filled.Delete, L("حذف"), tint = Color.White) } }
                    else Chip(o.label, on) { tap() }
                }
            }
        }
        "file" -> Photos(f, st)
        "textarea" -> Labeled(lb, f.hint) { Field2(st.text[f.key].orEmpty(), { st.text[f.key] = if (f.max > 0) it.take(f.max) else it }, "", hint = f.ph, lines = 5) }
        else -> {
            if (f.options.isNotEmpty()) {
                var open by remember { mutableStateOf(false) }
                Labeled(lb, f.hint) { PickBox("", st.text[f.key].orEmpty()) { open = true } }
                if (open) PickDialog(f.label, f.options, st.text[f.key].orEmpty(), { open = false }) { open = false; st.text[f.key] = it.value }
            } else Labeled(lb, f.hint) { Field2(st.text[f.key].orEmpty(), { st.text[f.key] = if (f.max > 0) it.take(f.max) else it }, "", hint = f.ph, type = if (f.name == "phone") "tel" else f.type,
                trailing = if (f.unit.isBlank()) null else ({ T(f.unit, Modifier.padding(end = 8.dp).clip(RoundedCornerShape(10.dp)).background(pal.soft).padding(horizontal = 10.dp, vertical = 3.dp), 15, FontWeight.ExtraBold, pal.accent, 1) }))
                if (f.unit.isNotBlank()) st.text[f.key]?.toDoubleOrNull()?.takeIf { it >= 1000 }?.let { T("= " + "%,.0f".format(java.util.Locale.US, it) + " " + f.unit, size = 14, w = FontWeight.Bold, c = pal.accent) } }
        }
    }
}
@Composable fun StampSwitch() = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.soft).border(1.5.dp, Color(0xFFDDB866), RoundedCornerShape(16.dp)).clickable { Store.setStamp2(!Store.stamp) }.padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.VerifiedUser, null, Modifier.size(28.dp), tint = pal.accent); Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) { T(L("ختم الصور بشعار بلدنا"), size = 16, w = FontWeight.Bold); T(L("ختم صغير شفاف في الزاوية يحمي صورك"), size = 13, c = pal.muted) }
            Switch(Store.stamp, { Store.setStamp2(it) }, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF1E9E4F), checkedThumbColor = Color.White)) }
@Composable private fun Photos(f: Field, st: FormState) {
    val cur = st.files[f.key].orEmpty(); val max = f.max.coerceAtLeast(1)
    val many = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(max.coerceAtLeast(2))) { l -> if (l.isNotEmpty()) st.files[f.key] = (st.files[f.key].orEmpty() + l).distinct().take(max) }
    val one = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) st.files[f.key] = listOf(u) }
    val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        T(f.label.ifBlank { L("الصور") }, size = 14, w = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (cur.size < max) Column(Modifier.size(96.dp).clip(RoundedCornerShape(14.dp)).background(pal.soft).border(1.dp, pal.accent.copy(alpha = .4f), RoundedCornerShape(14.dp)).clickable { if (max > 1) many.launch(req) else one.launch(req) }, Arrangement.Center, Alignment.CenterHorizontally) { Icon(Icons.Filled.AddAPhoto, null, tint = pal.accent); T("${cur.size}/$max", size = 13, c = pal.muted) }
            cur.forEach { u -> Box(Modifier.size(96.dp)) { AsyncImage(u, null, Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
                if (max > 1 && Store.stamp) androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.st_logo), null, Modifier.align(androidx.compose.ui.AbsoluteAlignment.BottomLeft).padding(5.dp).width(34.dp), alpha = .75f)
                Icon(Icons.Filled.Close, L("إزالة"), Modifier.padding(4.dp).size(26.dp).clip(CircleShape).background(Color(0xAA000000)).clickable { st.files[f.key] = cur - u }.padding(4.dp), tint = Color.White) } }
        }
        if (max > 1) StampSwitch()
    }
}
