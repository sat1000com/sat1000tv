package com.kazzaz.sat1000

import android.content.Context
import androidx.media3.common.C
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.LinkedBlockingQueue
import java.util.zip.ZipInputStream

/**
 * Live English speech -> Arabic subtitles, fully on device:
 * ExoPlayer PCM (TeeAudioProcessor) -> 16 kHz mono -> Vosk ASR -> translate -> callback.
 * The speech engine is NOT inside the APK: it is a paid add-on (classes.dex + .so) downloaded
 * into the app on demand from GitHub Releases and loaded with DexClassLoader.
 */
object LiveCaptions {
    val LANGS = linkedMapOf("en" to "الإنجليزية", "de" to "الألمانية")
    private val MODEL_URLS = mapOf("en" to "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip", "de" to "https://alphacephei.com/vosk/models/vosk-model-small-de-0.15.zip")
    fun lang(c: Context) = Repo.getStr(c, "liveTrLang").ifEmpty { "en" }
    private fun dir(c: Context, l: String = lang(c)) = File(c.filesDir, "vosk-$l")
    private var modelLang = ""
    @Volatile var running = false
    private var model: Any? = null
    private var loader: ClassLoader? = null
    private const val ADDON = "https://github.com/sat1000com/sat1000tv/releases/download/addon-trans/"
    private fun addonDir(c: Context) = File(c.filesDir, "trans-addon")
    fun addonReady(c: Context) = File(addonDir(c), "classes.dex").exists() && File(addonDir(c), "libvosk.so").exists()
    private fun abi() = if (android.os.Build.SUPPORTED_ABIS.any { it == "arm64-v8a" }) "arm64-v8a" else "armeabi-v7a"
    private fun cls(c: Context, n: String): Class<*> {
        if (loader == null) {
            val d = addonDir(c); System.setProperty("jna.library.path", d.path)
            loader = dalvik.system.DexClassLoader(File(d, "classes.dex").path, c.codeCacheDir.path, d.path, c.classLoader)
            System.load(File(d, "libjnidispatch.so").path)
        }
        return Class.forName(n, true, loader)
    }
    private fun download(url: String, to: File, progress: (Int) -> Unit, from: Int, span: Int) {
        val con = URL(url).openConnection(); con.connectTimeout = 15000; con.readTimeout = 30000
        val total = con.contentLengthLong; var done = 0L
        con.getInputStream().use { inp -> to.outputStream().use { out -> val b = ByteArray(65536)
            while (true) { val n = inp.read(b); if (n < 0) break; out.write(b, 0, n); done += n; if (total > 0) progress(from + (done * span / total).toInt()) } } }
    }
    private fun unzip(zip: File, dst: File, strip: Boolean) = ZipInputStream(zip.inputStream()).use { z -> var e = z.nextEntry
        while (e != null) { val rel = if (strip) e.name.substringAfter('/') else e.name; if (rel.isNotEmpty() && !rel.contains("..")) { val f = File(dst, rel); if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { z.copyTo(it) } } }; e = z.nextEntry } }
    private var worker: Thread? = null
    private val queue = LinkedBlockingQueue<ShortArray>(200)
    private var inRate = 44100; private var inCh = 2; private var pcm16 = true

    fun enabled(c: Context) = Repo.sp(c).getString("liveTr", "false") == "true" && Repo.sp(c).getString("liveTrPaid", "false") == "true"
    fun modelReady(c: Context, l: String = lang(c)) = addonReady(c) && (File(dir(c, l), "am").exists() || File(dir(c, l), "conf").exists())

    /** Download the engine add-on (~8 MB, once) and the language model (~40 MB). Blocking. */
    fun install(c: Context, progress: (Int) -> Unit): Boolean = try {
        val l = lang(c); val tmp = File(c.cacheDir, "dl.zip")
        if (!addonReady(c)) {
            download(ADDON + "trans-" + abi() + ".zip", tmp, progress, 0, 20)
            val d = addonDir(c); d.deleteRecursively(); d.mkdirs(); unzip(tmp, d, false)
            File(d, "classes.dex").setReadOnly()   // Android 14+: loaded code must be read-only
            tmp.delete()
        }
        if (!modelReady(c, l)) {
            download(MODEL_URLS[l]!!, tmp, progress, 20, 80)
            val dst = dir(c, l); dst.deleteRecursively(); dst.mkdirs(); unzip(tmp, dst, true); tmp.delete()
        }
        progress(100); modelReady(c, l)
    } catch (_: Exception) { false }

    /** Free online translation (no library inside the APK). */
    private fun translate(src: String, text: String): String = try {
        val u = URL("https://translate.googleapis.com/translate_a/single?client=gtx&sl=$src&tl=ar&dt=t&q=" + java.net.URLEncoder.encode(text, "UTF-8"))
        val con = u.openConnection(); con.connectTimeout = 6000; con.readTimeout = 6000
        val arr = org.json.JSONArray(con.getInputStream().bufferedReader().readText()).getJSONArray(0)
        (0 until arr.length()).joinToString("") { arr.getJSONArray(it).optString(0) }
    } catch (_: Exception) { text }

    /** Audio tap to add to the ExoPlayer audio sink. */
    val sink = object : TeeAudioProcessor.AudioBufferSink {
        override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) { inRate = sampleRateHz; inCh = maxOf(1, channelCount); pcm16 = encoding == C.ENCODING_PCM_16BIT }
        override fun handleBuffer(buffer: ByteBuffer) {
            if (!running || !pcm16) return
            val b = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN); val frames = b.remaining() / 2 / inCh
            if (frames <= 0) return
            val step = inRate / 16000.0; val outN = (frames / step).toInt(); val out = ShortArray(outN)
            val s = b.asShortBuffer()
            for (i in 0 until outN) { val f = (i * step).toInt(); var acc = 0; for (ch in 0 until inCh) acc += s.get(f * inCh + ch); out[i] = (acc / inCh).toShort() }
            queue.offer(out)
        }
    }

    fun start(c: Context, onText: (String) -> Unit) {
        if (running || !modelReady(c)) return
        running = true; queue.clear()
        worker = Thread {
            try {
                val l = lang(c)
                val mC = cls(c, "org.vosk.Model"); val rC = cls(c, "org.vosk.Recognizer")
                if (model == null || modelLang != l) { (model as? AutoCloseable)?.close(); model = mC.getConstructor(String::class.java).newInstance(dir(c, l).path); modelLang = l }
                val rec = rC.getConstructor(mC, Float::class.javaPrimitiveType).newInstance(model, 16000f)
                val accept = rC.getMethod("acceptWaveForm", ShortArray::class.java, Int::class.javaPrimitiveType)
                val res = rC.getMethod("getResult"); val part = rC.getMethod("getPartialResult")
                var lastPartial = ""; var lastT = 0L
                while (running) {
                    val chunk = queue.poll(500, java.util.concurrent.TimeUnit.MILLISECONDS) ?: continue
                    if (accept.invoke(rec, chunk, chunk.size) as Boolean) {
                        val t = JSONObject(res.invoke(rec) as String).optString("text"); if (t.isNotBlank()) emit(l, t, onText); lastPartial = ""
                    } else {
                        val p = JSONObject(part.invoke(rec) as String).optString("partial")
                        // show long partials every ~2.5 s so captions don't lag behind long sentences
                        if (p.length > 60 && p != lastPartial && System.currentTimeMillis() - lastT > 2500) { lastPartial = p; lastT = System.currentTimeMillis(); emit(l, p.takeLast(140), onText) }
                    }
                }
                (rec as? AutoCloseable)?.close()
            } catch (_: Exception) { running = false }
        }.apply { isDaemon = true; priority = Thread.MIN_PRIORITY + 1; start() }
    }

    private val trPool = java.util.concurrent.Executors.newSingleThreadExecutor()
    private fun emit(l: String, t: String, onText: (String) -> Unit) { trPool.execute { if (running) onText(translate(l, t)) } }

    fun stop() { running = false; worker?.interrupt(); worker = null; queue.clear() }
}
