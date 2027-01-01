package site.kazzaz.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** التسجيل الصوتي وسماعه. صوت واحد فقط يعمل في اللحظة نفسها */
object Voice {
    const val MAX = 180; const val BYTES = 10_485_760L
    var now by mutableStateOf<String?>(null); private set; var wait by mutableStateOf<String?>(null); private set; var on by mutableStateOf(false); private set; var at by mutableFloatStateOf(0f); private set; private var mp: MediaPlayer? = null
    var rec by mutableStateOf(false); private set; private var mr: MediaRecorder? = null; private var out: File? = null; private var t0 = 0L
    fun clock(s: Int) = "%d:%02d".format(java.util.Locale.US, s / 60, s % 60)
    fun dir(c: Context) = File(c.cacheDir, "voice").apply { mkdirs() }

    /** يبدأ التسجيل. خطأ الجهاز لا يُسقط التطبيق */
    fun start(c: Context): Boolean { stop(); drop(); val f = File(dir(c), "rec-${System.currentTimeMillis()}.m4a")
        @Suppress("DEPRECATION") val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(c) else MediaRecorder()
        return try { r.setAudioSource(MediaRecorder.AudioSource.MIC); r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC); r.setAudioChannels(1); r.setAudioSamplingRate(44100); r.setAudioEncodingBitRate(64000); r.setOutputFile(f.path); r.prepare(); r.start(); mr = r; out = f; t0 = SystemClock.elapsedRealtime(); rec = true; true } catch (e: Exception) { runCatching { r.release() }; f.delete(); false } }
    fun secs() = if (rec) ((SystemClock.elapsedRealtime() - t0) / 1000).toInt() else 0
    /** الملف وطوله، أو null إن كان أقصر من ثانية */
    fun finish(): Pair<File, Int>? { val r = mr ?: return null; val s = secs(); val f = out; mr = null; out = null; rec = false; val ok = runCatching { r.stop() }.isSuccess; runCatching { r.release() }; return if (ok && f != null && s >= 1 && f.length() > 400) f to s else { f?.delete(); null } }
    fun drop() { if (mr != null) finish()?.first?.delete() }
    /** ملف من الجهاز: ننسخه إلينا ونقرأ طوله. النص رسالة خطأ */
    suspend fun import(c: Context, u: Uri): Any = withContext(Dispatchers.IO) { val f = File(dir(c), "pick-${System.currentTimeMillis()}"); try { var n = 0L; c.contentResolver.openInputStream(u)!!.use { i -> f.outputStream().use { o -> val b = ByteArray(65536); while (true) { val k = i.read(b); if (k < 0) break; n += k; if (n > BYTES) { f.delete(); return@withContext L("الملف الصوتي كبير، الحد 10 ميغابايت") }; o.write(b, 0, k) } } }
        val s = length(f); if (s <= 0) { f.delete(); L("تعذّرت قراءة الملف الصوتي") } else f to s } catch (e: Exception) { f.delete(); L("تعذّرت قراءة الملف الصوتي") } }
    private fun length(f: File): Int { val m = MediaMetadataRetriever(); return try { m.setDataSource(f.path); if (m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes") 0 else ((m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0) / 1000).toInt().coerceAtLeast(1) } catch (e: Exception) { 0 } finally { runCatching { m.release() } } }

    /** src: مسار في الموقع أو ملف في الجهاز. ننزّله كاملاً ثم نشغّله، فيعمل التقديم على كل الأجهزة */
    suspend fun toggle(c: Context, src: String): Boolean { if (now == src && mp != null) { runCatching { if (on) mp!!.pause() else mp!!.start(); on = !on }; return true }; if (wait == src) return true
        stop(); wait = src; try { val f = if (src.startsWith("/")) File(src) else fetch(c, src); if (wait != src) return true; if (f == null) return false
            val p = MediaPlayer(); return try { p.setDataSource(f.path); p.prepare(); p.setOnCompletionListener { on = false; at = 0f; runCatching { p.seekTo(0) } }; p.start(); mp = p; now = src; at = 0f; on = true; true } catch (e: Exception) { runCatching { p.release() }; f.takeIf { !src.startsWith("/") }?.delete(); false } } finally { if (wait == src) wait = null } }
    private suspend fun fetch(c: Context, src: String): File? = withContext(Dispatchers.IO) { val f = File(dir(c), "s-" + src.substringAfterLast('/').filter { it.isLetterOrDigit() || it == '.' }); if (f.length() > 0) return@withContext f; val t = File(f.path + ".part")
        try { if (Net.toFile(src, t, BYTES + 1024) && t.renameTo(f)) { dir(c).listFiles()?.sortedByDescending { it.lastModified() }?.drop(40)?.forEach { it.delete() }; f } else { t.delete(); null } } catch (e: IOException) { t.delete(); null } }
    fun tick() { val p = mp ?: return; runCatching { if (p.duration > 0) at = p.currentPosition.toFloat() / p.duration } }
    fun seek(x: Float) { val p = mp ?: return; runCatching { p.seekTo((p.duration * x.coerceIn(0f, 1f)).toInt()); at = x.coerceIn(0f, 1f) } }
    fun stop() { mp?.let { p -> runCatching { p.stop() }; runCatching { p.release() } }; mp = null; now = null; wait = null; on = false; at = 0f }
}

/** شريط الصوت: تشغيل وإيقاف، واضغط على الموجة لتنتقل */
@Composable fun VoiceBar(src: String, secs: Int, nav: Nav, m: Modifier = Modifier, end: @Composable () -> Unit = {}) { val c = LocalContext.current; val mine = Voice.now == src; val on = mine && Voice.on; val sh = RoundedCornerShape(16.dp); val bars = remember(src) { val r = java.util.Random(src.hashCode().toLong()); List(90) { .25f + r.nextFloat() * .75f } }
    LaunchedEffect(on) { while (on) { Voice.tick(); delay(120) } }
    Row(m.fillMaxWidth().clip(sh).background(pal.soft).border(1.dp, Color(0xFFE2C98C), sh).padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(pal.brand, pal.brandDark))).border(2.dp, GoldLine, CircleShape).clickable { nav.scope.launch { if (!Voice.toggle(c, src)) nav.say(L("تعذّر تشغيل الصوت"), true) } }, Alignment.Center) { if (Voice.wait == src) CircularProgressIndicator(Modifier.size(22.dp), Color(0xFFF6DC93), 2.dp) else Icon(if (on) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (on) L("إيقاف الصوت") else L("تشغيل الصوت"), Modifier.size(27.dp), tint = Color(0xFFF6DC93)) }
        // الزمن يجري من اليسار في كل اللغات
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { val full = pal.accent; val rest = pal.muted.copy(alpha = .4f); val x = if (mine) Voice.at else 0f
            Canvas(Modifier.padding(horizontal = 11.dp).weight(1f).height(36.dp).pointerInput(mine) { detectTapGestures { if (mine) Voice.seek(it.x / size.width) } }) { val n = (size.width / 7.dp.toPx()).toInt().coerceIn(16, bars.size); val w = size.width / n; bars.take(n).forEachIndexed { i, h -> val y = size.height * h; drawRoundRect(if ((i + .5f) / n <= x) full else rest, Offset(i * w + w * .2f, (size.height - y) / 2), Size(w * .6f, y), CornerRadius(w * .3f)) } } }
        T(if (secs <= 0) "🎧" else Voice.clock(if (mine && Voice.at > 0) (secs * Voice.at).toInt() else secs), size = 14, w = FontWeight.Bold, c = pal.muted, max = 1); end() } }

/** تسجيل أو اختيار ملف. يعيد الملف وطوله */
@Composable fun VoicePick(nav: Nav, auto: Boolean, got: (File, Int) -> Unit) { val c = LocalContext.current; var s by remember { mutableIntStateOf(0) }; var busy by remember { mutableStateOf(false) }
    fun begin() { if (Voice.start(c)) s = 0 else nav.say(L("الميكروفون مشغول أو غير متاح"), true) }
    fun done() { Voice.finish()?.let { got(it.first, it.second) } ?: nav.say(L("التسجيل قصير جداً"), true) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) begin() else nav.say(L("اسمح باستخدام الميكروفون من إعدادات الجهاز لتسجّل صوتك"), true) }
    fun rec() { if (c.checkPermission(Manifest.permission.RECORD_AUDIO, android.os.Process.myPid(), android.os.Process.myUid()) == PackageManager.PERMISSION_GRANTED) begin() else ask.launch(Manifest.permission.RECORD_AUDIO) }
    val file = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> if (u != null) { busy = true; nav.scope.launch { when (val x = Voice.import(c, u)) { is Pair<*, *> -> got(x.first as File, x.second as Int); is String -> nav.say(x, true) }; busy = false } } }
    LaunchedEffect(Unit) { if (auto && !Voice.rec) rec() }; DisposableEffect(Unit) { onDispose { Voice.drop() } }
    LaunchedEffect(Voice.rec) { while (Voice.rec) { s = Voice.secs(); if (s >= Voice.MAX) { done(); break }; delay(250) } }
    val sh = RoundedCornerShape(14.dp)
    if (Voice.rec) Row(Modifier.fillMaxWidth().clip(sh).background(Color(0xFFFDECEC)).border(1.5.dp, Color(0xFFD7263D), sh).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(13.dp).clip(CircleShape).background(if (s % 2 == 0) Color(0xFFD7263D) else Color(0x55D7263D))); Spacer(Modifier.width(9.dp)); Box(Modifier.weight(1f)) { FitT(L("يسجّل الآن") + "  " + Voice.clock(s) + " / " + Voice.clock(Voice.MAX), size = 15, w = FontWeight.Bold, c = Color(0xFF8E1420)) }
        IconButton({ Voice.drop() }) { Icon(Icons.Filled.Delete, L("إلغاء التسجيل"), tint = Color(0xFF8E1420)) }; Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFD7263D)).clickable { done() }, Alignment.Center) { Icon(Icons.Filled.Stop, L("إنهاء التسجيل"), tint = Color.White) } }
    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { @Composable fun RowScope.B(t: String, tap: () -> Unit) = Box(Modifier.weight(1f).heightIn(min = 42.dp).clip(sh).background(pal.soft).clickable(enabled = !busy, onClick = tap).padding(9.dp), Alignment.Center) { FitT(t, size = 14, w = FontWeight.Bold, c = pal.ink) }
        B("🎙️ " + L("تسجيل صوتي")) { rec() }; B("🎵 " + if (busy) L("لحظة...") else L("ملف صوتي")) { runCatching { file.launch("audio/*") }.onFailure { nav.say(L("لا تطبيق ملفات في الجهاز"), true) } } } }
