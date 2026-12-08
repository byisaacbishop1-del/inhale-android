package com.inhale.app.ui.intro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.inhale.app.ui.components.DotText
import com.inhale.app.ui.components.LogoGlyphs
import com.inhale.app.ui.theme.InhaleColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// Timeline, in seconds.
private const val SETTLE_END = 0.5f
private const val FILL_END = 3.0f
private const val HOLD_END = 3.6f
private const val FADE_END = 4.2f
private const val FULL = 1.08f

/**
 * The opening: the INHALE. wordmark fills with one slow breath, letter by letter in the palette's
 * colours, holds, then fades into the app. Tap anywhere to skip.
 */
@Composable
fun IntroScreen(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val finish by rememberUpdatedState(onFinished)
    val gate = remember { FinishGate() }
    var t by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (t < FADE_END) {
            withFrameNanos { now -> t = (now - start) / 1_000_000_000f }
        }
        if (gate.tryFinish()) finish()
    }

    val model = remember { LogoModel() }
    val caption = when {
        t < SETTLE_END -> ""
        t < FILL_END -> "BREATHE IN"
        t < HOLD_END -> "HOLD"
        else -> ""
    }

    Box(
        modifier
            .fillMaxSize()
            .background(InhaleColors.Ink)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Skip",
            ) { if (gate.tryFinish()) finish() }
            .semantics { contentDescription = "Inhale. Opening animation. Double tap to skip." }
            .graphicsLayer { alpha = if (t > HOLD_END) max(0f, 1f - (t - HOLD_END) / (FADE_END - HOLD_END)) else 1f },
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val logoWidth = min(maxWidth - 48.dp, 340.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(44.dp),
            ) {
                Canvas(
                    Modifier
                        .width(logoWidth)
                        .aspectRatio(LogoGlyphs.COLS.toFloat() / LogoGlyphs.ROWS)
                        .clearAndSetSemantics { }
                ) {
                    val cell = size.width / LogoGlyphs.COLS
                    drawLogoBreath(model, t, cell)
                }
                DotText(
                    text = caption,
                    size = 14.sp,
                    color = InhaleColors.Grey,
                    letterSpacing = 0.24.em,
                    maxLines = 1,
                    modifier = Modifier
                        .height(20.dp)
                        .clearAndSetSemantics { },
                )
            }
        }
    }
}

/** Makes sure onFinished runs exactly once, whether the animation ends or the person taps. */
private class FinishGate {
    private var done = false
    fun tryFinish(): Boolean {
        if (done) return false
        done = true
        return true
    }
}

/** Precomputed per-dot data for the wordmark. */
private class LogoModel {
    val n = LogoGlyphs.dots.size
    val x = FloatArray(n)
    val y = FloatArray(n)
    val col = IntArray(n)
    val h = FloatArray(n)
    val dist = FloatArray(n)
    val seed = FloatArray(n)
    val colSeed = FloatArray(n)
    val colorIndex = IntArray(n)

    init {
        val midC = (LogoGlyphs.COLS - 1) / 2f
        val midR = (LogoGlyphs.ROWS - 1) / 2f
        LogoGlyphs.dots.forEachIndexed { i, d ->
            x[i] = d.col + 0.5f
            y[i] = d.row + 0.5f
            col[i] = d.col
            h[i] = 1f - d.row / (LogoGlyphs.ROWS - 1f)
            val dx = d.col - midC
            val dy = d.row - midR
            dist[i] = sqrt(dx * dx + dy * dy)
            seed[i] = fract(sin(d.col * 12.9898 + d.row * 78.233) * 43758.5453)
            colSeed[i] = fract(sin(d.col * 91.7 + 3.1) * 43758.5453)
            colorIndex[i] = d.letterIndex
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLogoBreath(model: LogoModel, t: Float, cell: Float) {
    val settling = t < SETTLE_END
    val p = ((t - SETTLE_END) / (FILL_END - SETTLE_END)).coerceIn(0f, 1f)
    val level = FULL * (0.5f - 0.5f * cos(PI.toFloat() * p))
    val filling = t >= SETTLE_END && t < FILL_END
    val velocity = if (filling) FULL * 0.5f * PI.toFloat() * sin(PI.toFloat() * p) / (FILL_END - SETTLE_END) else 0f
    val holding = t >= FILL_END
    val amp = if (holding) 0.04f else 0.024f
    val spray = min(1f, abs(velocity) * 2.5f)

    for (i in 0 until model.n) {
        // Sizes are diameters as a fraction of the cell.
        var d: Float
        var color = InhaleColors.Divider
        var a = 1f
        if (settling) {
            d = 0.34f + 0.27f * (0.5f + 0.5f * sin(t * 6f - model.dist[i] * 0.22f))
            color = InhaleColors.DotIdle
        } else {
            val c = model.col[i]
            val surf = level + amp * sin(c * 0.2f + t * 2.6f) + amp * 0.6f * sin(c * 0.45f - t * 1.7f)
            val diff = surf - model.h[i]
            val letter = InhaleColors.Logo[model.colorIndex[i]]
            when {
                diff > 0.03f -> {
                    d = 0.84f - min(0.19f, diff * 0.32f)
                    a = 0.55f + 0.45f * max(0f, 1f - diff * 2.2f)
                    if (holding) a *= 0.8f + 0.2f * sin(t * 3f - model.dist[i] * 0.3f)
                    color = letter
                }
                diff > -0.025f -> {
                    d = if (holding) 0.73f + 0.19f * sin(t * 8f + model.seed[i] * 20f) else 0.89f
                    color = InhaleColors.Paper
                }
                spray > 0.08f && -diff < 0.3f && model.seed[i] > 0.3f &&
                    fract(model.colSeed[i] * 5f + t * 0.9f - model.h[i] * 4f) < 0.08f -> {
                    d = 0.54f
                    color = letter
                    a = spray * (1f + diff / 0.3f)
                }
                else -> {
                    d = 0.35f
                }
            }
        }
        if (a <= 0.004f) continue
        drawCircle(
            color = color,
            radius = d * 0.5f * cell,
            center = Offset(model.x[i] * cell, model.y[i] * cell),
            alpha = a.coerceIn(0f, 1f),
        )
    }
}

private fun fract(v: Float): Float = v - floor(v)

private fun fract(v: Double): Float = (v - floor(v)).toFloat()
