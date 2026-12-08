package com.inhale.app.haptics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import com.inhale.app.engine.Cue

/**
 * Gentle, distinct vibrations so a session can be followed with eyes closed.
 *
 *  - INHALE   a soft swell that rises
 *  - EXHALE   a soft settle that falls
 *  - HOLD     two very light low taps: "stay still"
 *  - COMPLETE a warm three-step pattern: "done"
 *  - tick()   the lightest detent as a name clicks into the centre of the wheel
 *  - click()  a crisp light confirm for toggles and pause/resume
 *
 * The best available technique is picked once, per device:
 *  1. Rich haptic primitives (Android 11+, on phones whose motor supports them).
 *  2. Hand-tuned amplitude ramps (phones with amplitude control).
 *  3. Very short on/off pulses (every other phone), kept brief so they still feel gentle.
 *
 * Every call is fire-and-forget and can never crash the app.
 */
class HapticEngine(context: Context) {

    private enum class Tier { PRIMITIVES, AMPLITUDE, BASIC, NONE }

    private val vibrator: Vibrator? = findVibrator(context.applicationContext)
    private val tier: Tier = pickTier(vibrator)

    private val cueEffects: Map<Cue, VibrationEffect> = buildCueEffects(tier)
    private val tickEffect: VibrationEffect? = buildTick(tier)
    private val clickEffect: VibrationEffect? = buildClick(tier)

    private var lastTickAt = 0L

    fun play(cue: Cue) {
        val effect = cueEffects[cue] ?: return
        vibrate(effect, touch = false)
    }

    fun tick() {
        val effect = tickEffect ?: return
        val now = SystemClock.uptimeMillis()
        if (now - lastTickAt < TICK_MIN_INTERVAL_MS) return
        lastTickAt = now
        vibrate(effect, touch = true)
    }

    fun click() {
        val effect = clickEffect ?: return
        vibrate(effect, touch = true)
    }

    fun cancel() {
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
    }

    // ---------------------------------------------------------------------------------------------

    private fun vibrate(effect: VibrationEffect, touch: Boolean) {
        val v = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Touch feedback follows the system "touch feedback" setting; breath cues are
                // interactive media and follow the media vibration intensity.
                val usage = if (touch) VibrationAttributes.USAGE_TOUCH else VibrationAttributes.USAGE_MEDIA
                v.vibrate(effect, VibrationAttributes.createForUsage(usage))
            } else {
                v.vibrate(effect)
            }
        } catch (_: Exception) {
            // Haptics are a nice-to-have.
        }
    }

    private fun buildCueEffects(tier: Tier): Map<Cue, VibrationEffect> = try {
        when (tier) {
            Tier.PRIMITIVES -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) primitiveCues() else amplitudeCues()
            Tier.AMPLITUDE -> amplitudeCues()
            Tier.BASIC -> basicCues()
            Tier.NONE -> emptyMap()
        }
    } catch (_: Exception) {
        emptyMap()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun primitiveCues(): Map<Cue, VibrationEffect> {
        val hasLow = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supports {
            areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
        }
        val hasThud = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supports {
            areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
        }
        val tap = if (hasLow) lowTickId() else VibrationEffect.Composition.PRIMITIVE_TICK

        val inhale = VibrationEffect.startComposition()
            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.45f)
            .compose()
        val exhale = VibrationEffect.startComposition()
            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.45f)
            .addPrimitive(tap, 0.25f, 60)
            .compose()
        val hold = VibrationEffect.startComposition()
            .addPrimitive(tap, if (hasLow) 0.55f else 0.3f)
            .addPrimitive(tap, if (hasLow) 0.55f else 0.3f, 90)
            .compose()
        val complete = VibrationEffect.startComposition()
            .addPrimitive(if (hasThud) thudId() else VibrationEffect.Composition.PRIMITIVE_CLICK, if (hasThud) 0.5f else 0.35f)
            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.5f, 70)
            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.35f, 110)
            .compose()
        return mapOf(Cue.INHALE to inhale, Cue.EXHALE to exhale, Cue.HOLD to hold, Cue.COMPLETE to complete)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun lowTickId(): Int = VibrationEffect.Composition.PRIMITIVE_LOW_TICK

    @RequiresApi(Build.VERSION_CODES.S)
    private fun thudId(): Int = VibrationEffect.Composition.PRIMITIVE_THUD

    /** Amplitude ramps (0..255). Every timing array has exactly one amplitude per segment. */
    private fun amplitudeCues(): Map<Cue, VibrationEffect> {
        val inhale = VibrationEffect.createWaveform(
            longArrayOf(40, 40, 40, 40, 40, 40, 40, 30),
            intArrayOf(14, 26, 40, 54, 68, 82, 96, 0),
            -1,
        )
        val exhale = VibrationEffect.createWaveform(
            longArrayOf(30, 40, 40, 40, 40, 40, 30),
            intArrayOf(92, 74, 58, 42, 28, 14, 0),
            -1,
        )
        val hold = VibrationEffect.createWaveform(
            longArrayOf(16, 90, 16),
            intArrayOf(90, 0, 90),
            -1,
        )
        val complete = VibrationEffect.createWaveform(
            longArrayOf(26, 80, 40, 40, 40, 40, 60, 24),
            intArrayOf(130, 0, 45, 75, 100, 120, 0, 90),
            -1,
        )
        return mapOf(Cue.INHALE to inhale, Cue.EXHALE to exhale, Cue.HOLD to hold, Cue.COMPLETE to complete)
    }

    /** No amplitude control: on/off timings only (the first value is an initial pause). */
    private fun basicCues(): Map<Cue, VibrationEffect> = mapOf(
        Cue.INHALE to VibrationEffect.createWaveform(longArrayOf(0, 18, 50, 30), -1),
        Cue.EXHALE to VibrationEffect.createWaveform(longArrayOf(0, 30, 50, 14), -1),
        Cue.HOLD to VibrationEffect.createWaveform(longArrayOf(0, 12, 90, 12), -1),
        Cue.COMPLETE to VibrationEffect.createWaveform(longArrayOf(0, 26, 80, 26, 80, 45), -1),
    )

    private fun buildTick(tier: Tier): VibrationEffect? = try {
        when {
            tier == Tier.NONE -> null
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
            tier == Tier.AMPLITUDE || tier == Tier.PRIMITIVES -> VibrationEffect.createOneShot(10, 60)
            else -> VibrationEffect.createOneShot(8, VibrationEffect.DEFAULT_AMPLITUDE)
        }
    } catch (_: Exception) {
        null
    }

    private fun buildClick(tier: Tier): VibrationEffect? = try {
        when {
            tier == Tier.NONE -> null
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            tier == Tier.AMPLITUDE || tier == Tier.PRIMITIVES -> VibrationEffect.createOneShot(14, 110)
            else -> VibrationEffect.createOneShot(12, VibrationEffect.DEFAULT_AMPLITUDE)
        }
    } catch (_: Exception) {
        null
    }

    private inline fun supports(query: Vibrator.() -> Boolean): Boolean = try {
        vibrator?.query() == true
    } catch (_: Exception) {
        false
    }

    private fun pickTier(v: Vibrator?): Tier = try {
        when {
            v == null || !v.hasVibrator() -> Tier.NONE
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && supports {
                areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_SLOW_RISE,
                    VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                )
            } -> Tier.PRIMITIVES
            v.hasAmplitudeControl() -> Tier.AMPLITUDE
            else -> Tier.BASIC
        }
    } catch (_: Exception) {
        Tier.NONE
    }

    companion object {
        /** Ticks closer together than this merge into one, so a fast fling stays a soft purr, not a buzz. */
        private const val TICK_MIN_INTERVAL_MS = 25L

        private fun findVibrator(context: Context): Vibrator? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                context.getSystemService(Vibrator::class.java)
            }
        } catch (_: Exception) {
            null
        }
    }
}
