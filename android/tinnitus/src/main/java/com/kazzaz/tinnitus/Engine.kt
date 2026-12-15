package com.kazzaz.tinnitus

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Simple biquad (RBJ cookbook). */
class Biquad {
    private var b0 = 1.0; private var b1 = 0.0; private var b2 = 0.0; private var a1 = 0.0; private var a2 = 0.0
    private var x1 = 0.0; private var x2 = 0.0; private var y1 = 0.0; private var y2 = 0.0
    fun set(type: String, f: Double, q: Double, sr: Double) {
        val w = 2 * PI * f.coerceIn(20.0, sr * 0.45) / sr; val al = sin(w) / (2 * q); val c = cos(w)
        val a0: Double
        when (type) {
            "notch" -> { b0 = 1.0; b1 = -2 * c; b2 = 1.0; a0 = 1 + al; a1 = -2 * c; a2 = 1 - al }
            "band" -> { b0 = al; b1 = 0.0; b2 = -al; a0 = 1 + al; a1 = -2 * c; a2 = 1 - al }
            "low" -> { b0 = (1 - c) / 2; b1 = 1 - c; b2 = (1 - c) / 2; a0 = 1 + al; a1 = -2 * c; a2 = 1 - al }
            else -> { b0 = (1 + c) / 2; b1 = -(1 + c); b2 = (1 + c) / 2; a0 = 1 + al; a1 = -2 * c; a2 = 1 - al } // high
        }
        b0 /= a0; b1 /= a0; b2 /= a0; a1 /= a0; a2 /= a0
    }
    fun run(x: Double): Double { val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2; x2 = x1; x1 = x; y2 = y1; y1 = y; return y }
}

/** Pink noise (Paul Kellet). */
class Pink {
    private val b = DoubleArray(7)
    fun next(w: Double): Double {
        b[0] = .99886 * b[0] + w * .0555179; b[1] = .99332 * b[1] + w * .0750759; b[2] = .969 * b[2] + w * .153852
        b[3] = .8665 * b[3] + w * .3104856; b[4] = .55 * b[4] + w * .5329522; b[5] = -.7616 * b[5] - w * .016898
        val o = (b[0] + b[1] + b[2] + b[3] + b[4] + b[5] + b[6] + w * .5362) * .11; b[6] = w * .115926; return o
    }
}

/**
 * Real-time sound generator. All settings are read live by the audio thread.
 * Modes: off, tone, notch (pink), notchw (white), cr (coordinated tones), ri (residual inhibition), rain, sea.
 */
object Engine {
    const val SR = 44100
    @Volatile var mode = "off"
    @Volatile var freq = 4000.0
    @Volatile var pan = 0.0          // -1 left .. +1 right
    @Volatile var volume = 0.3       // 0..1 (user slider)
    @Volatile var toneDb = -20.0     // tone level (matching / hearing test)
    @Volatile var pulse = false      // hearing test: 400 ms on/off
    @Volatile var riOn = true        // read by UI: in RI sound phase
    @Volatile private var dirty = true
    fun refresh() { dirty = true }

    private var th: Thread? = null
    @Volatile private var running = false

    fun start() {
        if (running) return
        running = true
        th = Thread({ loop() }, "engine").apply { priority = Thread.MAX_PRIORITY; start() }
    }
    fun stop() { running = false; th?.join(500); th = null }

    private fun loop() {
        val minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(maxOf(minBuf, 4096 * 4)).setTransferMode(AudioTrack.MODE_STREAM).build()
        track.play()
        val n = 1024; val buf = ShortArray(n * 2)
        val pk = arrayOf(Pink(), Pink())
        val notch = Array(2) { Array(3) { Biquad() } }
        val bp = Array(2) { Biquad() }; val hp = Array(2) { Biquad() }; val lp = Array(2) { Biquad() }
        val rnd = Random(System.nanoTime())
        var t = 0L                     // sample clock
        var ph = 0.0                   // tone phase
        var g = 0.0                    // smoothed master gain
        var gl = 0.0; var gr = 0.0     // smoothed pan gains
        // CR state
        val crFreq = DoubleArray(4); var crStart = 0L; val crSeq = IntArray(4) { it }; val crPh = DoubleArray(4)
        var lastMode = ""
        while (running) {
            val m = mode; val f = freq
            if (dirty || m != lastMode) {
                dirty = false; lastMode = m
                for (c in 0..1) {
                    notch[c][0].set("notch", f, 1.2, SR.toDouble()); notch[c][1].set("notch", f, 1.2, SR.toDouble()); notch[c][2].set("notch", f, 2.5, SR.toDouble())
                    bp[c].set("band", f, 3.0, SR.toDouble())
                    if (m == "sea") lp[c].set("low", 900.0, 0.7, SR.toDouble()) else lp[c].set("low", 7000.0, 0.7, SR.toDouble())
                    hp[c].set("high", 400.0, 0.7, SR.toDouble())
                }
                doubleArrayOf(.773, .916, 1.11, 1.4).forEachIndexed { i, r -> crFreq[i] = (f * r).coerceAtMost(16000.0) }
            }
            val p = pan.coerceIn(-1.0, 1.0); val a = (p + 1) * PI / 4
            val tl = cos(a) * 1.414; val tr = sin(a) * 1.414
            val target = when (m) { "off" -> 0.0; "tone" -> 10.0.pow(toneDb / 20); else -> (volume * volume) * 0.9 }
            for (i in 0 until n) {
                g += (target - g) * 0.0005; gl += (tl.coerceAtMost(1.0) - gl) * 0.001; gr += (tr.coerceAtMost(1.0) - gr) * 0.001
                var l = 0.0; var r = 0.0
                when (m) {
                    "tone" -> {
                        ph += 2 * PI * f / SR; if (ph > 2 * PI) ph -= 2 * PI
                        val on = if (pulse) ((t / (SR * 0.4).toLong()) % 2 == 0L) else true
                        val s = if (on) sin(ph) else 0.0; l = s; r = s
                    }
                    "notch", "notchw" -> {
                        for (c in 0..1) {
                            val w = rnd.nextDouble() * 2 - 1
                            var x = if (m == "notch") pk[c].next(w) else w * .35
                            for (q in notch[c]) x = q.run(x)
                            if (c == 0) l = x else r = x
                        }
                    }
                    "ri" -> {
                        val sec = (t / SR) % 90; riOn = sec < 60
                        val env = if (riOn) 1.0 else 0.0
                        for (c in 0..1) { val x = bp[c].run(pk[c].next(rnd.nextDouble() * 2 - 1)) * 3.0 * env; if (c == 0) l = x else r = x }
                    }
                    "rain" -> for (c in 0..1) { val x = lp[c].run(hp[c].run(rnd.nextDouble() * .7 - .35)); if (c == 0) l = x else r = x }
                    "sea" -> {
                        val wave = 0.55 + 0.45 * sin(2 * PI * 0.09 * t / SR)
                        for (c in 0..1) { val x = lp[c].run(pk[c].next(rnd.nextDouble() * 2 - 1)) * wave * 1.6; if (c == 0) l = x else r = x }
                    }
                    "cr" -> {
                        val cyc = (SR * 0.6).toLong(); val k = (t - crStart) / cyc
                        val inCyc = (t - crStart) % cyc
                        if (inCyc == 0L) { crSeq.shuffle(rnd) }
                        var s = 0.0
                        if (k % 5 < 3) {
                            val slot = (inCyc / (SR * 0.15).toLong()).toInt()
                            if (slot in 0..3) {
                                val within = inCyc - slot * (SR * 0.15).toLong(); val dur = (SR * 0.13).toLong()
                                if (within < dur) {
                                    val fi = crSeq[slot]; crPh[fi] += 2 * PI * crFreq[fi] / SR
                                    val ramp = (SR * 0.02)
                                    val env = minOf(1.0, within / ramp, (dur - within) / ramp)
                                    s = sin(crPh[fi]) * env * 0.35
                                }
                            }
                        }
                        l = s; r = s
                    }
                }
                val L = (l * g * gl).coerceIn(-1.0, 1.0); val R = (r * g * gr).coerceIn(-1.0, 1.0)
                buf[i * 2] = (L * 32767).toInt().toShort(); buf[i * 2 + 1] = (R * 32767).toInt().toShort()
                t++
            }
            track.write(buf, 0, buf.size)
        }
        try { track.stop() } catch (_: Exception) {}
        track.release()
    }
}
