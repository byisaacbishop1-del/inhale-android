package com.inhale.app.ui.player

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.inhale.app.engine.BreathFrame
import com.inhale.app.ui.theme.InhaleColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The breath player's visual: a ring of 96 dots that traces one round around the edge, and a 24 x 24 grid
 * of dots inside it that fills and empties like water with the breath.
 *
 * All geometry and dot sizes are in the approved prototype's units (a 326 px square, ring inset 5 px,
 * grid inset 10 px with 12.75 px cells, sizes are diameters) and are scaled to the real size when drawn.
 */

private const val REF = 326f
private const val RING_DOTS = 96
private const val RING_NEAR = 5f
private const val RING_FAR = 321f
private const val GRID = 24
private const val GRID_DOTS = GRID * GRID
private const val GRID_INSET = 10f
private const val CELL = 12.75f

/** Width of the radial wipe used when the field changes mode, as a fraction of the centre-to-corner distance. */
private const val WIPE_BAND = 0.35f

/** Longest time the finished round's trail takes to fade out once the next round starts. */
private const val WRAP_FADE_SECONDS = 0.6f

private const val TWO_PI = 2.0 * PI

private val EaseOutSoft = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)
private val ModeSpec: AnimationSpec<Float> = tween(durationMillis = 420, easing = EaseOutSoft)
private val SettleSpec: AnimationSpec<Float> = tween(durationMillis = 520, easing = EaseOutSoft)
private val HoldSpec: AnimationSpec<Float> = tween(durationMillis = 380, easing = EaseOutSoft)
private val NoMotion: AnimationSpec<Float> = snap()

/**
 * The dot ring and the 24 x 24 breath grid. Purely decorative drawing: the player screen provides the
 * accessible labels and handles taps.
 *
 * @param breathTime the session clock; drives the waves while breathing and freezes while paused.
 */
@Composable
fun BreathField(
    frame: BreathFrame,
    breathTime: Float,
    accent: Color,
    paused: Boolean,
    done: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val model = remember { BreathFieldModel() }

    // Mode changes (play icon, check mark, settle-in, holds) blend instead of snapping.
    val pauseTarget = if (paused && !done) 1f else 0f
    val doneTarget = if (done) 1f else 0f
    val readyTarget = if (frame.ready && !done) 1f else 0f
    val holdTarget = if (frame.isHold && !frame.ready) 1f else 0f
    val pauseMix = animateFloatAsState(
        targetValue = pauseTarget,
        animationSpec = if (reduceMotion) NoMotion else ModeSpec,
        label = "breathFieldPause",
    )
    val doneMix = animateFloatAsState(
        targetValue = doneTarget,
        animationSpec = if (reduceMotion) NoMotion else ModeSpec,
        label = "breathFieldDone",
    )
    val readyMix = animateFloatAsState(
        targetValue = readyTarget,
        animationSpec = if (reduceMotion) NoMotion else SettleSpec,
        label = "breathFieldReady",
    )
    val holdMix = animateFloatAsState(
        targetValue = holdTarget,
        animationSpec = if (reduceMotion) NoMotion else HoldSpec,
        label = "breathFieldHold",
    )

    // The session clock stops when the session is done, so the check mark shimmers on its own clock.
    // It starts where the session stopped and wraps every 2π (both shimmer waves repeat over that period).
    val ambient = remember { mutableFloatStateOf(0f) }
    val latestBreathTime = rememberUpdatedState(breathTime)
    LaunchedEffect(done, reduceMotion) {
        if (!done || reduceMotion) return@LaunchedEffect
        val base = latestBreathTime.value.toDouble()
        ambient.floatValue = (base % TWO_PI).toFloat()
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                ambient.floatValue = ((base + (now - start) / 1_000_000_000.0) % TWO_PI).toFloat()
            }
        }
    }

    Canvas(modifier.clearAndSetSemantics { }) {
        // Animated values are read here, in the draw phase, so a transition redraws without recomposing.
        val motion = !reduceMotion
        val done01 = if (motion) doneMix.value else doneTarget
        drawBreathField(
            model = model,
            frame = frame,
            t = breathTime,
            accent = accent,
            motion = motion,
            pauseMix = if (motion) pauseMix.value else pauseTarget,
            doneMix = done01,
            readyMix = if (motion) readyMix.value else readyTarget,
            holdMix = if (motion) holdMix.value else holdTarget,
            ambient = if (motion && done01 > 0f) ambient.floatValue else 0f,
        )
    }
}

private fun DrawScope.drawBreathField(
    model: BreathFieldModel,
    frame: BreathFrame,
    t: Float,
    accent: Color,
    motion: Boolean,
    pauseMix: Float,
    doneMix: Float,
    readyMix: Float,
    holdMix: Float,
    ambient: Float,
) {
    val side = min(size.width, size.height)
    if (!(side > 0f)) return
    val k = side / REF
    val ox = (size.width - side) * 0.5f
    val oy = (size.height - side) * 0.5f
    val dot = model.dot

    // ---- Ring: a comet trail around the square, one lap per round ------------------------------------
    val u = frame.cycleProgress.coerceIn(0f, 1f)
    val dim = 1f - 0.55f * pauseMix // the trail dims to 45 % while paused

    // When a new round starts, the finished lap fades out instead of vanishing in one frame.
    var remnant = 0f
    if (motion && !frame.ready && frame.round > 1) {
        val fade = min(WRAP_FADE_SECONDS, frame.cycleSeconds * 0.2f)
        val since = u * frame.cycleSeconds
        if (fade > 0f && since < fade) remnant = 1f - smoothstep(since / fade)
    }

    for (i in 0 until RING_DOTS) {
        val uk = model.ringU[i]
        if (uk <= u) {
            dot.set(3.6f, accent, max(0.35f, 1f - (u - uk) * 4f) * dim)
        } else {
            dot.set(2.4f, InhaleColors.DotOff, 1f)
            if (remnant > 0f) dot.blendTo(3.6f, accent, max(0.35f, 1f - (1f - uk) * 4f) * dim, remnant)
        }
        if (readyMix > 0f) {
            val idle = if (motion) 2.4f + 1.4f * (0.5f + 0.5f * sin(t * 4f - uk * 12f)) else 3.1f
            dot.blendTo(idle, InhaleColors.DotIdle, dim, readyMix)
        }
        if (doneMix > 0f) dot.blendTo(3.6f, accent, 0.9f, doneMix)
        drawFieldDot(dot, ox + model.ringX[i] * k, oy + model.ringY[i] * k, k)
    }

    // The head glides along the path at the exact progress rather than hopping from dot to dot.
    val headAlpha = (1f - readyMix) * (1f - doneMix) * dim
    if (headAlpha > 0.004f) {
        drawCircle(
            color = InhaleColors.Paper,
            radius = 3.5f * k,
            center = Offset(ox + ringPathX(u) * k, oy + ringPathY(u) * k),
            alpha = min(1f, headAlpha),
        )
    }

    // ---- Grid: water that rises with the in-breath and falls with the out-breath ---------------------
    val amp = if (motion) 0.022f + 0.018f * holdMix else 0f // 0.022 breathing, 0.04 holding
    val shimmer = if (motion) holdMix else 0f
    val level = frame.level
    val t26 = t * 2.6f
    val t17 = t * 1.7f
    val surf = model.surf
    for (c in 0 until GRID) {
        surf[c] = level + amp * sin(c * 0.42f + t26) + amp * 0.6f * sin(c * 0.95f - t17)
    }
    val vel = frame.velocity
    val spray = if (motion) min(1f, abs(vel) * 2.5f) else 0f
    val sprayOn = spray > 0.08f
    val sprayClock = t * 0.9f
    val sprayDir = if (vel > 0f) -4f else 4f // bubbles rise on the in-breath, droplets fall on the out-breath

    for (i in 0 until GRID_DOTS) {
        val c = model.col[i]
        val h = model.height[i]
        val diff = surf[c] - h
        if (diff > 0.03f) {
            // Under water: accent, a little smaller and fainter with depth.
            var a = 0.5f + 0.5f * max(0f, 1f - diff * 2.2f)
            if (shimmer > 0f) a *= 1f - shimmer * (0.2f - 0.2f * sin(t * 2.4f - model.dist[i] * 0.45f))
            dot.set(6.2f - min(1.8f, diff * 3f), accent, a)
        } else if (diff > -0.02f) {
            // The waterline.
            val d = if (shimmer > 0f) 6.4f + shimmer * (1.6f * sin(t * 7f + model.seed[i] * 20f) - 1.2f) else 6.4f
            dot.set(d, InhaleColors.Paper, 1f)
        } else if (sprayOn && -diff < 0.3f && model.seed[i] > 0.35f &&
            fract(model.colSeed[c] * 5f + sprayClock + h * sprayDir) < 0.07f
        ) {
            dot.set(3.4f, accent, spray * (1f + diff / 0.3f))
        } else {
            dot.set(2f, InhaleColors.DotOffDeep, 1f)
        }

        if (readyMix > 0f) {
            // Settle-in: a slow ripple out from the centre.
            val idle = if (motion) 2f + 2.6f * (0.5f + 0.5f * sin(t * 4f - model.dist[i] * 0.55f)) else 3f
            dot.blendTo(idle, InhaleColors.DotIdle, 1f, readyMix)
        }
        if (pauseMix > 0f) {
            val m = wipe(pauseMix, model.distN[i])
            if (m > 0f) {
                if (model.inPlay[i]) dot.blendTo(6.2f, InhaleColors.Paper, 1f, m)
                else dot.blendTo(2f, InhaleColors.DotOffDeep, 1f, m)
            }
        }
        if (doneMix > 0f) {
            val m = wipe(doneMix, model.distN[i])
            if (m > 0f) {
                if (model.onCheck[i]) {
                    val d = if (motion) 6.4f + 0.6f * sin(ambient * 3f + c * 0.4f) else 6.4f
                    dot.blendTo(d, InhaleColors.Paper, 1f, m)
                } else {
                    val a = if (motion) 0.32f + 0.12f * sin(ambient * 2f - model.dist[i] * 0.4f) else 0.32f
                    dot.blendTo(4.2f, accent, a, m)
                }
            }
        }
        drawFieldDot(dot, ox + model.gridX[i] * k, oy + model.gridY[i] * k, k)
    }
}

private fun DrawScope.drawFieldDot(dot: BreathFieldDot, x: Float, y: Float, k: Float) {
    val a = dot.a
    if (!(a > 0.004f) || !(dot.d > 0f)) return
    drawCircle(
        color = dot.color,
        radius = dot.d * 0.5f * k,
        center = Offset(x, y),
        alpha = if (a < 1f) a else 1f,
    )
}

/** Geometry tables, computed once per field, plus scratch space reused every frame. */
private class BreathFieldModel {
    val ringU = FloatArray(RING_DOTS)
    val ringX = FloatArray(RING_DOTS)
    val ringY = FloatArray(RING_DOTS)

    val gridX = FloatArray(GRID_DOTS)
    val gridY = FloatArray(GRID_DOTS)
    val col = IntArray(GRID_DOTS)
    /** Height from the bottom, 0..1. */
    val height = FloatArray(GRID_DOTS)
    /** Distance from the centre in cells, and the same as a fraction of the centre-to-corner distance. */
    val dist = FloatArray(GRID_DOTS)
    val distN = FloatArray(GRID_DOTS)
    val seed = FloatArray(GRID_DOTS)
    val colSeed = FloatArray(GRID)
    val inPlay = BooleanArray(GRID_DOTS)
    val onCheck = BooleanArray(GRID_DOTS)

    val surf = FloatArray(GRID)
    val dot = BreathFieldDot()

    init {
        for (k in 0 until RING_DOTS) {
            val u = k / RING_DOTS.toFloat()
            ringU[k] = u
            ringX[k] = ringPathX(u)
            ringY[k] = ringPathY(u)
        }
        val mid = (GRID - 1) / 2f
        val corner = sqrt(2f) * mid
        for (c in 0 until GRID) colSeed[c] = fract(sin(c * 91.7 + 3.1) * 43758.5453)
        for (r in 0 until GRID) {
            for (c in 0 until GRID) {
                val i = r * GRID + c
                gridX[i] = GRID_INSET + (c + 0.5f) * CELL
                gridY[i] = GRID_INSET + (r + 0.5f) * CELL
                col[i] = c
                height[i] = 1f - r / (GRID - 1f)
                val dx = c - mid
                val dy = r - mid
                dist[i] = sqrt(dx * dx + dy * dy)
                distN[i] = dist[i] / corner
                seed[i] = fract(sin(c * 12.9898 + r * 78.233) * 43758.5453)
                inPlay[i] = insidePlayIcon(c.toFloat(), r.toFloat())
                onCheck[i] = checkDistance(c.toFloat(), r.toFloat()) < 1.15f
            }
        }
    }
}

/** One dot's look while it is being worked out: diameter (prototype px), colour and alpha. */
private class BreathFieldDot {
    var d = 0f
    var color = Color.Transparent
    var a = 0f

    fun set(d: Float, color: Color, a: Float) {
        this.d = d
        this.color = color
        this.a = a
    }

    /** Moves this look [m] of the way (0..1) towards another one. */
    fun blendTo(d: Float, color: Color, a: Float, m: Float) {
        if (m >= 1f) {
            set(d, color, a)
            return
        }
        if (!(m > 0f)) return
        this.d += (d - this.d) * m
        this.a += (a - this.a) * m
        if (color != this.color) this.color = mixColor(this.color, color, m)
    }
}

/**
 * Point on the ring's square path at [u] (0..1 of a round), in prototype px. The path starts at the
 * bottom-left corner and runs up the left side, right along the top, down the right side and back along
 * the bottom, so Box breathing traces the square: up = in, across = hold, down = out, back = hold.
 */
private fun ringPathX(u: Float): Float {
    val q = u.coerceIn(0f, 1f) * 4f
    val side = min(3, floor(q).toInt())
    val along = (q - side) * (RING_FAR - RING_NEAR)
    return when (side) {
        0 -> RING_NEAR
        1 -> RING_NEAR + along
        2 -> RING_FAR
        else -> RING_FAR - along
    }
}

private fun ringPathY(u: Float): Float {
    val q = u.coerceIn(0f, 1f) * 4f
    val side = min(3, floor(q).toInt())
    val along = (q - side) * (RING_FAR - RING_NEAR)
    return when (side) {
        0 -> RING_FAR - along
        1 -> RING_NEAR
        2 -> RING_NEAR + along
        else -> RING_FAR
    }
}

/** The play icon's triangle, in grid cells. Points on an edge count as inside. */
private fun insidePlayIcon(x: Float, y: Float): Boolean {
    val d1 = (x - 17f) * (6f - 11.5f) - (8.5f - 17f) * (y - 11.5f)
    val d2 = (x - 8.5f) * (17f - 6f) - (8.5f - 8.5f) * (y - 6f)
    val d3 = (x - 8.5f) * (11.5f - 17f) - (17f - 8.5f) * (y - 17f)
    val negative = d1 < 0f || d2 < 0f || d3 < 0f
    val positive = d1 > 0f || d2 > 0f || d3 > 0f
    return !(negative && positive)
}

/** Distance, in grid cells, from a cell to the check mark's two strokes. */
private fun checkDistance(x: Float, y: Float): Float = min(
    segmentDistance(x, y, 5.5f, 12f, 9.5f, 16f),
    segmentDistance(x, y, 9.5f, 16f, 18f, 6.5f),
)

private fun segmentDistance(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
    val vx = bx - ax
    val vy = by - ay
    val t = (((px - ax) * vx + (py - ay) * vy) / (vx * vx + vy * vy)).coerceIn(0f, 1f)
    val dx = px - (ax + t * vx)
    val dy = py - (ay + t * vy)
    return sqrt(dx * dx + dy * dy)
}

/** Per-dot progress of a radial wipe that starts at the centre: [mix] 0..1 overall, [dn] 0 (centre)..1 (corner). */
private fun wipe(mix: Float, dn: Float): Float {
    if (mix >= 1f) return 1f
    return smoothstep((mix * (1f + WIPE_BAND) - dn) / WIPE_BAND)
}

private fun smoothstep(x: Float): Float = when {
    !(x > 0f) -> 0f
    x >= 1f -> 1f
    else -> x * x * (3f - 2f * x)
}

private fun fract(v: Float): Float = v - floor(v)

private fun fract(v: Double): Float = (v - floor(v)).toFloat()

private fun clamp01(v: Float): Float = if (v > 0f) (if (v < 1f) v else 1f) else 0f

private fun mixColor(from: Color, to: Color, m: Float): Color = Color(
    red = clamp01(from.red + (to.red - from.red) * m),
    green = clamp01(from.green + (to.green - from.green) * m),
    blue = clamp01(from.blue + (to.blue - from.blue) * m),
)
