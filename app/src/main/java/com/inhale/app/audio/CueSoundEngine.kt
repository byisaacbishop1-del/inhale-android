package com.inhale.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.inhale.app.engine.Cue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Soft, synthesised breath cues. No audio files: every cue is rendered once at start-up, then played from
 * memory with almost no latency.
 *
 * Sound design (all in A major pentatonic so cues never clash with each other):
 *  - INHALE   a warm glide up a fifth, A3 → E4, with a breath of filtered "air" under it.
 *  - EXHALE   the mirror: E4 → A3, slower, darker, the air falling away.
 *  - HOLD     one soft mallet note (E5), short and quiet: "stay still".
 *  - COMPLETE a gentle A–C♯–E arpeggio over a low pad: "well done", without fanfare.
 *
 * Playback mixes with the person's own music (no audio focus request) and follows the media volume.
 */
class CueSoundEngine(context: Context) {

    private val lock = Any()
    private val tracks = HashMap<Cue, AudioTrack>()

    @Volatile private var prepared = false
    @Volatile private var released = false

    @Suppress("unused")
    private val appContext = context.applicationContext

    /** Renders every cue and creates its AudioTrack. Safe to call more than once and from any thread. */
    fun prepare() {
        if (prepared || released) return
        val sampleRate = nativeSampleRate()
        // Synthesis is pure maths: do it outside the lock so play() is never blocked by it.
        val buffers = Cue.values().associateWith { CueSynth.render(it, sampleRate) }
        synchronized(lock) {
            if (prepared || released) return
            for ((cue, pcm) in buffers) {
                val track = buildTrack(pcm, sampleRate) ?: continue
                tracks[cue] = track
            }
            prepared = true
        }
    }

    /** Plays a cue from the start. Never blocks, never throws. */
    fun play(cue: Cue) {
        if (!prepared || released) return
        synchronized(lock) {
            if (released) return
            try {
                val track = tracks[cue] ?: return
                if (track.state != AudioTrack.STATE_INITIALIZED) return
                for (active in tracks.values) stopTrack(active)
                if (track.reloadStaticData() == AudioTrack.SUCCESS) track.play()
            } catch (_: Exception) {
                // Audio is a nice-to-have: never let it take the breath player down.
            }
        }
    }

    /** Stops an in-flight cue without discarding the prepared buffers. */
    fun stop() {
        if (!prepared || released) return
        synchronized(lock) {
            if (released) return
            for (track in tracks.values) stopTrack(track)
        }
    }

    private fun stopTrack(track: AudioTrack) {
        try {
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
        } catch (_: Exception) {
            // A failed track must not prevent stopping the others.
        }
    }

    /** Frees the native audio resources. Later play() calls do nothing. */
    fun release() {
        synchronized(lock) {
            released = true
            for (track in tracks.values) {
                stopTrack(track)
                try {
                    track.release()
                } catch (_: Exception) {
                }
            }
            tracks.clear()
        }
    }

    private fun buildTrack(pcm: ShortArray, sampleRate: Int): AudioTrack? = try {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        val written = track.write(pcm, 0, pcm.size)
        if (written != pcm.size || track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            null
        } else {
            track
        }
    } catch (_: Exception) {
        null
    }

    private fun nativeSampleRate(): Int = try {
        val rate = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
        if (rate in 22_050..96_000) rate else 48_000
    } catch (_: Exception) {
        48_000
    }
}

/**
 * The cue synthesiser: pure Kotlin, no Android types, so it can be tested on any JVM.
 * Every buffer starts and ends on silence, every glide is phase-continuous, and the loudest
 * sample of the louder cues sits at about -12 dBFS.
 */
internal object CueSynth {

    /** Peak amplitude for glides and the arpeggio: about -12 dBFS. */
    const val PEAK = 0.25f

    /** The hold tap is deliberately quieter. */
    const val HOLD_PEAK = 0.17f

    // A major pentatonic.
    private const val A3 = 220.0
    private const val E4 = 329.628
    private const val A4 = 440.0
    private const val CS5 = 554.365
    private const val E5 = 659.255

    fun render(cue: Cue, sampleRate: Int): ShortArray = when (cue) {
        Cue.INHALE -> glide(sampleRate, from = A3, to = E4, seconds = 0.78, airFrom = 700.0, airTo = 1500.0, bright = 1.0)
        Cue.EXHALE -> glide(sampleRate, from = E4, to = A3, seconds = 0.98, airFrom = 1300.0, airTo = 500.0, bright = 0.7)
        Cue.HOLD -> bell(sampleRate)
        Cue.COMPLETE -> arpeggio(sampleRate)
    }

    /** A soft tone that glides between two pitches, with a whisper of band-passed noise like breath. */
    private fun glide(
        sampleRate: Int,
        from: Double,
        to: Double,
        seconds: Double,
        airFrom: Double,
        airTo: Double,
        bright: Double,
    ): ShortArray {
        val n = (seconds * sampleRate).roundToInt()
        val out = FloatArray(n)
        val noise = Noise(seed = if (to > from) 11 else 23)
        val bp = BandPass()
        var phase = 0.0
        for (i in 0 until n) {
            val x = i.toDouble() / n
            // Pitch eases over the first 85 % so the tone settles on its target note.
            val glide = smooth((x / 0.85).coerceAtMost(1.0))
            val f = from + (to - from) * glide
            phase += 2.0 * PI * f / sampleRate
            if (phase > 2.0 * PI * 1000) phase -= 2.0 * PI * 1000
            val tone = sin(phase) + 0.22 * bright * sin(2.0 * phase) + 0.07 * bright * sin(3.0 * phase)
            // Air: band-passed noise that follows the breath's direction.
            bp.tune(airFrom + (airTo - airFrom) * glide, q = 1.4, sampleRate = sampleRate)
            val air = bp.process(noise.next()) * 0.55
            val env = envelope(x, attack = 0.10, release = 0.55)
            val airEnv = envelope(x, attack = 0.25, release = 0.70)
            out[i] = (tone * env + air * airEnv).toFloat()
        }
        return toPcm(out, PEAK)
    }

    /** A short, soft mallet note: a sine with a faint inharmonic overtone and a quick decay. */
    private fun bell(sampleRate: Int): ShortArray {
        val seconds = 0.42
        val n = (seconds * sampleRate).roundToInt()
        val out = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            out[i] = (mallet(t, E5) * fadeOut(i.toDouble() / n, 0.15)).toFloat()
        }
        return toPcm(out, HOLD_PEAK)
    }

    /** Three mallet notes rising A4 – C♯5 – E5 over a low A3/E4 pad. */
    private fun arpeggio(sampleRate: Int): ShortArray {
        val seconds = 1.75
        val n = (seconds * sampleRate).roundToInt()
        val out = FloatArray(n)
        val notes = doubleArrayOf(A4, CS5, E5)
        val starts = doubleArrayOf(0.0, 0.17, 0.34)
        var padPhaseA = 0.0
        var padPhaseE = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            val x = i.toDouble() / n
            var v = 0.0
            for (k in notes.indices) {
                val local = t - starts[k]
                if (local >= 0.0) v += mallet(local, notes[k], decay = 0.55) * (0.85 + 0.1 * k)
            }
            padPhaseA += 2.0 * PI * A3 / sampleRate
            padPhaseE += 2.0 * PI * E4 / sampleRate
            val pad = (sin(padPhaseA) + 0.6 * sin(padPhaseE)) * 0.18 * envelope(x, attack = 0.18, release = 0.55)
            out[i] = ((v + pad) * fadeOut(x, 0.12)).toFloat()
        }
        return toPcm(out, PEAK)
    }

    /** One mallet strike at time [t] seconds after it starts. */
    private fun mallet(t: Double, f: Double, decay: Double = 0.16): Double {
        if (t < 0.0) return 0.0
        val attack = min(1.0, t / 0.006) // 6 ms soft attack: no click
        val body = exp(-t / decay)
        val shimmer = exp(-t / (decay * 0.35))
        val w = 2.0 * PI * f * t
        return attack * (body * (sin(w) + 0.16 * sin(2.0 * w)) + shimmer * 0.07 * sin(2.76 * w))
    }

    /** Raised-cosine attack, gentle exponential-ish release, exact zero at both ends. */
    private fun envelope(x: Double, attack: Double, release: Double): Double {
        if (x <= 0.0 || x >= 1.0) return 0.0
        val a = if (x < attack) 0.5 - 0.5 * cos(PI * x / attack) else 1.0
        val releaseStart = 1.0 - release
        val r = if (x > releaseStart) {
            val p = (x - releaseStart) / release
            // Smooth fall that reaches exactly zero at the end.
            0.5 + 0.5 * cos(PI * p)
        } else 1.0
        return a * r
    }

    /** Short raised-cosine fade at the very end so even decaying notes finish on true silence. */
    private fun fadeOut(x: Double, length: Double): Double {
        if (x >= 1.0) return 0.0
        val start = 1.0 - length
        return if (x <= start) 1.0 else 0.5 + 0.5 * cos(PI * (x - start) / length)
    }

    private fun smooth(x: Double): Double = x * x * (3.0 - 2.0 * x)

    /** Normalises to [peak] and converts to 16-bit PCM. */
    private fun toPcm(samples: FloatArray, peak: Float): ShortArray {
        var maxAbs = 0f
        for (s in samples) maxAbs = max(maxAbs, abs(s))
        val gain = if (maxAbs > 0f) peak / maxAbs else 0f
        val pcm = ShortArray(samples.size)
        for (i in samples.indices) {
            val v = (samples[i] * gain * 32767f).roundToInt().coerceIn(-32767, 32767)
            pcm[i] = v.toShort()
        }
        if (pcm.isNotEmpty()) {
            pcm[0] = 0
            pcm[pcm.size - 1] = 0
        }
        return pcm
    }

    /** Small deterministic white-noise source (so the cues sound identical every time). */
    private class Noise(seed: Int) {
        private var state = seed.toLong() * 2_654_435_761L + 1L
        fun next(): Double {
            state = (state * 6_364_136_223_846_793_005L + 1_442_695_040_888_963_407L)
            return ((state ushr 33).toDouble() / (1L shl 31).toDouble()) * 2.0 - 1.0
        }
    }

    /** RBJ band-pass biquad (constant 0 dB peak gain). */
    private class BandPass {
        private var b0 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun tune(freq: Double, q: Double, sampleRate: Int) {
            val w0 = 2.0 * PI * freq / sampleRate
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            b0 = alpha / a0
            b2 = -alpha / a0
            a1 = -2.0 * cos(w0) / a0
            a2 = (1.0 - alpha) / a0
        }

        fun process(x: Double): Double {
            val y = b0 * x + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            return y
        }
    }
}
