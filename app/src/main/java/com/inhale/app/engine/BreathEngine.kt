package com.inhale.app.engine

import com.inhale.app.data.Phase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * A snapshot of where the breath is at one moment of a session.
 * Pure data: everything the visuals, sound and haptics need is in here.
 */
data class BreathFrame(
    /** True during the 3 second "settle in" before the first breath. */
    val ready: Boolean,
    /** Index of the current phase in the technique's phase list, or -1 while [ready]. */
    val phaseIndex: Int,
    val phaseLabel: String,
    /** Full length of the current phase in seconds. */
    val phaseSeconds: Float,
    /** 0..1 progress through the current phase. */
    val phaseProgress: Float,
    val secondsLeftInPhase: Float,
    /** How full the lungs are: 0 = empty, 1 = full. Can briefly read up to ~1.08 when a session completes. */
    val level: Float,
    /** Rate of change of [level] per second (positive while filling). Drives the bubble/droplet spray. */
    val velocity: Float,
    /** +1 breathing in, -1 breathing out, 0 holding. Fast-breath (pulse) phases report +1. */
    val direction: Int,
    val isHold: Boolean,
    val isPulse: Boolean,
    /** 1-based round number. */
    val round: Int,
    /** 0..1 progress through the current round. Drives the dot ring. */
    val cycleProgress: Float,
    val cycleSeconds: Float,
    /** Changes exactly when a new phase starts. Use it to fire cues once per phase. */
    val phaseKey: Long,
)

object BreathEngine {

    /** Seconds of "settle in" before the first breath. */
    const val READY_SECONDS = 3f

    /** Resting level between fast pulses, and after a run of them. */
    const val PULSE_FLOOR = 0.15f

    /** Level used for the "complete" state: slightly over full so the whole grid glows. */
    const val COMPLETE_LEVEL = 1.08f

    private const val READY_KEY = -1L

    fun cycleSeconds(phases: List<Phase>): Float = phases.fold(0f) { acc, p -> acc + p.seconds }

    /** Where the breath is [elapsed] seconds after pressing BEGIN (including the ready time). */
    fun frame(phases: List<Phase>, elapsed: Float): BreathFrame {
        require(phases.isNotEmpty()) { "A technique needs at least one phase" }
        val cycle = cycleSeconds(phases).coerceAtLeast(0.01f)

        if (elapsed < READY_SECONDS) {
            return BreathFrame(
                ready = true,
                phaseIndex = -1,
                phaseLabel = "READY",
                phaseSeconds = READY_SECONDS,
                phaseProgress = (elapsed / READY_SECONDS).coerceIn(0f, 1f),
                secondsLeftInPhase = READY_SECONDS - elapsed,
                level = 0f,
                velocity = 0f,
                direction = 0,
                isHold = false,
                isPulse = false,
                round = 1,
                cycleProgress = 0f,
                cycleSeconds = cycle,
                phaseKey = READY_KEY,
            )
        }

        // The level the lungs are at when a round ends (and so when the next one starts).
        var endLevel = 0f
        for (p in phases) if (p.target != null) endLevel = p.target

        val e = elapsed - READY_SECONDS
        val round = floor(e / cycle).toInt() + 1
        val tc = (e - (round - 1) * cycle).coerceIn(0f, cycle)

        var acc = 0f
        var lv = endLevel
        for (i in phases.indices) {
            val p = phases[i]
            val last = i == phases.lastIndex
            if (tc < acc + p.seconds || last) {
                val secs = p.seconds.coerceAtLeast(0.01f)
                val pr = ((tc - acc) / secs).coerceIn(0f, 1f)
                val key = round.toLong() * 1000L + i
                val left = (p.seconds - (tc - acc)).coerceAtLeast(0f)

                if (p.isPulse) {
                    val w = 2f * PI.toFloat() * p.pulses * pr
                    // The first pulse starts from wherever the breath is (often empty after a round),
                    // easing to the usual floor, so a new round never jumps.
                    val trough = lv + (PULSE_FLOOR - lv) * (pr * p.pulses).coerceAtMost(1f)
                    val wave = 0.5f - 0.5f * cos(w)
                    return BreathFrame(
                        ready = false,
                        phaseIndex = i,
                        phaseLabel = p.label,
                        phaseSeconds = p.seconds,
                        phaseProgress = pr,
                        secondsLeftInPhase = left,
                        level = trough + (1f - trough) * wave,
                        velocity = (1f - trough) * PI.toFloat() * p.pulses * sin(w) / secs,
                        direction = 1,
                        isHold = false,
                        isPulse = true,
                        round = round,
                        cycleProgress = tc / cycle,
                        cycleSeconds = cycle,
                        phaseKey = key,
                    )
                }

                val to = p.target ?: lv
                val k = 0.5f - 0.5f * cos(PI.toFloat() * pr)
                val direction = when {
                    p.target == null -> 0
                    to > lv -> 1
                    to < lv -> -1
                    else -> 0
                }
                return BreathFrame(
                    ready = false,
                    phaseIndex = i,
                    phaseLabel = p.label,
                    phaseSeconds = p.seconds,
                    phaseProgress = pr,
                    secondsLeftInPhase = left,
                    level = lv + (to - lv) * k,
                    velocity = (to - lv) * 0.5f * PI.toFloat() * sin(PI.toFloat() * pr) / secs,
                    direction = direction,
                    isHold = p.target == null,
                    isPulse = false,
                    round = round,
                    cycleProgress = tc / cycle,
                    cycleSeconds = cycle,
                    phaseKey = key,
                )
            }
            if (p.target != null) lv = p.target
            acc += p.seconds
        }
        error("unreachable")
    }

    /** The resting "well done" frame shown when a session ends. */
    fun complete(phases: List<Phase>, rounds: Int): BreathFrame = BreathFrame(
        ready = false,
        phaseIndex = phases.lastIndex,
        phaseLabel = "COMPLETE",
        phaseSeconds = 0f,
        phaseProgress = 1f,
        secondsLeftInPhase = 0f,
        level = COMPLETE_LEVEL,
        velocity = 0f,
        direction = 0,
        isHold = true,
        isPulse = false,
        round = rounds,
        cycleProgress = 1f,
        cycleSeconds = cycleSeconds(phases),
        phaseKey = Long.MAX_VALUE,
    )
}
