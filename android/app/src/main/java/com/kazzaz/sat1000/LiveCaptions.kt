package com.kazzaz.sat1000

import android.content.Context
import androidx.media3.common.C
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.LinkedBlockingQueue
import java.util.zip.ZipInputStream

/**
 * Live English speech -> Arabic subtitles, fully on device:
 * ExoPlayer PCM (TeeAudioProcessor) -> 16 kHz mono -> Vosk ASR -> ML Kit EN->AR -> callback.
 */
object LiveCaptions {
    val LANGS = linkedMapOf("en" to "الإنجليزية", "de" to "الألمانية")
    private val MODEL_URLS = mapOf("en" to "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip", "de" to "https://alphacephei.com/vosk/models/vosk-model-small-de-0.15.zip")
    fun lang(c: Context) = Repo.getStr(c, "liveTrLang").ifEmpty { "en" }
    private fun dir(c: Context, l: String = lang(c)) = File(c.filesDir, "vosk-$l")
    private var modelLang = ""
    @Volatile var running = false
    private var model: Model? = null
    private var worker: Thread? = null
    private val queue = LinkedBlockingQueue<ShortArray>(200)
    private var inRate = 44100; private var inCh = 2; private var pcm16 = true
    private var tr: com.google.mlkit.nl.translate.Translator? = null

    fun enabled(c: Context) = Repo.sp(c).getString("liveTr", "false") == "true" && Repo.sp(c).getString("liveTrPaid", "false") == "true"
    fun modelReady(c: Context, l: String = lang(c)) = File(dir(c, l), "am").exists() || File(dir(c, l), "conf").exists()

    /** Download + unzip the speech model (~40 MB) and the EN->AR translation model. Blocking. */
    fun install(c: Context, progress: (Int) -> Unit): Boolean = try {
        val l = lang(c); val dst = dir(c, l); val tmp = File(c.cacheDir, "vosk.zip")
        if (!modelReady(c, l)) {
            val con = URL(MODEL_URLS[l]).openConnection(); con.connectTimeout = 15000; con.readTimeout = 30000
            val total = con.contentLengthLong; var done = 0L
            con.getInputStream().use { inp -> tmp.outputStream().use { out -> val b = ByteArray(65536)
                while (true) { val n = inp.read(b); if (n < 0) break; out.write(b, 0, n); done += n; if (total > 0) progress((done * 80 / total).toInt()) } } }
            dst.deleteRecursively(); dst.mkdirs()
            ZipInputStream(tmp.inputStream()).use { z -> var e = z.nextEntry
                while (e != null) { val rel = e.name.substringAfter('/'); if (rel.isNotEmpty()) { val f = File(dst, rel); if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { z.copyTo(it) } } }; e = z.nextEntry } }
            tmp.delete()
        }
        progress(85)
        val t = translator(l); com.google.android.gms.tasks.Tasks.await(t.downloadModelIfNeeded()); progress(100)
        modelReady(c)
    } catch (_: Exception) { false }

    private var trLang = ""
    private fun translator(l: String): com.google.mlkit.nl.translate.Translator {
        if (tr != null && trLang == l) return tr!!
        tr?.close(); trLang = l
        return Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(if (l == "de") TranslateLanguage.GERMAN else TranslateLanguage.ENGLISH).setTargetLanguage(TranslateLanguage.ARABIC).build()).also { tr = it }
    }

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
                if (model == null || modelLang != l) { model?.close(); model = Model(dir(c, l).path); modelLang = l }
                val rec = Recognizer(model, 16000f)
                var lastPartial = ""; var lastT = 0L
                while (running) {
                    val chunk = queue.poll(500, java.util.concurrent.TimeUnit.MILLISECONDS) ?: continue
                    if (rec.acceptWaveForm(chunk, chunk.size)) {
                        val t = JSONObject(rec.result).optString("text"); if (t.isNotBlank()) emit(l, t, onText); lastPartial = ""
                    } else {
                        val p = JSONObject(rec.partialResult).optString("partial")
                        // show long partials every ~2.5 s so captions don't lag behind long sentences
                        if (p.length > 60 && p != lastPartial && System.currentTimeMillis() - lastT > 2500) { lastPartial = p; lastT = System.currentTimeMillis(); emit(l, p.takeLast(140), onText) }
                    }
                }
                rec.close()
            } catch (_: Exception) { running = false }
        }.apply { isDaemon = true; priority = Thread.MIN_PRIORITY + 1; start() }
    }

    private fun emit(l: String, en: String, onText: (String) -> Unit) {
        translator(l).translate(en).addOnSuccessListener { onText(it) }.addOnFailureListener { onText(en) }
    }

    fun stop() { running = false; worker?.interrupt(); worker = null; queue.clear() }
}
