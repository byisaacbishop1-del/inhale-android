package com.inhale.app.engine

import com.inhale.app.data.Technique
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** The four moments that get a sound and/or vibration. */
enum class Cue { INHALE, EXHALE, HOLD, COMPLETE }

/**
 * One guided session of a technique. Pure Kotlin and frame-rate independent:
 * call [advance] with the real time between frames and it returns a [Cue] whenever one should fire.
 */
class BreathSession(val technique: Technique, val minutes: Int) {

    val cycleSeconds: Float = BreathEngine.cycleSeconds(technique.phases).coerceAtLeast(0.01f)

    /** Whole rounds that fit the chosen length (at least one). */
    val rounds: Int = max(1, (minutes * 60f / cycleSeconds).roundToInt())

    /** Breathing time without the settle-in, in whole seconds (rounded up, like the countdown). */
    val totalSeconds: Int = ceil(rounds * cycleSeconds - ROUNDING_SLACK).toInt()

    /** Session clock value at which the last round ends. */
    val endAt: Float = BreathEngine.READY_SECONDS + rounds * cycleSeconds

    // Accumulate in double precision so thousands of frame additions do not drift the clock.
    private var clockSeconds: Double = 0.0
    val elapsed: Float get() = clockSeconds.toFloat()
    var paused: Boolean = false
        private set
    var done: Boolean = false
        private set

    private var lastKey: Long? = null

    /**
     * Seconds of breathing left, rounded up. The settle-in isn't counted, so the player starts on the
     * same time the detail page showed.
     */
    val secondsLeft: Int
        get() = ceil(max(0f, endAt - max(elapsed, BreathEngine.READY_SECONDS)) - ROUNDING_SLACK).toInt().coerceAtLeast(0)

    /** Seconds breathed so far (not counting the settle-in). */
    val secondsBreathed: Int get() = max(0.0, clockSeconds - BreathEngine.READY_SECONDS).toInt()

    val running: Boolean get() = !paused && !done

    fun frame(): BreathFrame =
        if (done) BreathEngine.complete(technique.phases, rounds)
        else BreathEngine.frame(technique.phases, elapsed)

    /**
     * Advance by the whole elapsed interval while running, even when drawing dropped frames.
     * The caller pauses the session while backgrounded. If a stall skips phases, return only the
     * cue for the currently visible phase, never replaying the skipped phases afterwards.
     */
    fun advance(dtSeconds: Float): Cue? {
        if (!running || !dtSeconds.isFinite() || dtSeconds <= 0f) return null
        clockSeconds += dtSeconds.toDouble()

        if (clockSeconds >= endAt) {
            clockSeconds = endAt.toDouble()
            done = true
            paused = true
            return Cue.COMPLETE
        }

        val f = BreathEngine.frame(technique.phases, elapsed)
        if (f.phaseKey == lastKey) return null
        lastKey = f.phaseKey
        return cueFor(f)
    }

    fun togglePause() {
        if (done) restart() else paused = !paused
    }

    fun pause() {
        if (!done) paused = true
    }

    fun restart() {
        clockSeconds = 0.0
        paused = false
        done = false
        lastKey = null
    }

    companion object {
        /** Very fast steps (under 1.5 s) get no cue, or the phone would buzz and beep constantly. */
        const val MIN_CUE_SECONDS = 1.5f

        /** Keeps float noise (64.00001 s) from rounding a whole second up. */
        private const val ROUNDING_SLACK = 0.001f

        fun cueFor(f: BreathFrame): Cue? {
            if (f.ready || f.phaseSeconds < MIN_CUE_SECONDS) return null
            return when {
                f.isPulse -> Cue.INHALE
                f.isHold -> Cue.HOLD
                f.direction > 0 -> Cue.INHALE
                f.direction < 0 -> Cue.EXHALE
                else -> null
            }
        }
    }
}
