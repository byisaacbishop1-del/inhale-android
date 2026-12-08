package com.inhale.app.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.inhale.app.data.Technique
import com.inhale.app.engine.BreathFrame
import com.inhale.app.engine.BreathSession
import com.inhale.app.ui.components.DotText
import com.inhale.app.ui.components.TopBar
import com.inhale.app.ui.components.clockTime
import com.inhale.app.ui.components.roundsText
import com.inhale.app.ui.components.spokenLabel
import com.inhale.app.ui.components.spokenTime
import com.inhale.app.ui.theme.InhaleColors
import com.inhale.app.ui.theme.color
import com.inhale.app.ui.theme.DOTO_ADVANCE_EM
import kotlin.math.min

/** Below this the field would be too small to follow, so the page scrolls instead. */
private const val MIN_FIELD_DP = 180f

/** Largest the field gets, even on big screens. */
private const val MAX_FIELD_DP = 380f

/** Timeline steps are never narrower than one dot. */
private const val MIN_STEP_DP = 7f

private const val STEP_GAP_DP = 6f

/**
 * The breath player: the dot field, a timeline of the round, time left, and the controls.
 *
 * [session] is a plain object that the view model moves on every frame; [tick] changes whenever it does,
 * which is what redraws this screen.
 */
@Composable
fun PlayerScreen(
    session: BreathSession,
    tick: Long,
    cuesOn: Boolean,
    reduceMotion: Boolean,
    onBack: () -> Unit,
    onTogglePause: () -> Unit,
    onRestart: () -> Unit,
    onToggleCues: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val frame = remember(session, tick) { session.frame() }
    val technique = session.technique
    val accent = technique.color
    val done = session.done
    val paused = session.paused
    val fontScale = LocalDensity.current.fontScale

    val action = when {
        done -> "Play again"
        paused -> "Resume"
        else -> "Pause"
    }
    val hint = when {
        done -> "TAP TO GO AGAIN"
        paused -> "TAP TO RESUME"
        frame.ready -> "SETTLE IN"
        else -> "TAP TO PAUSE"
    }

    Column(
        modifier
            .fillMaxSize()
            .background(InhaleColors.Ink)
    ) {
        TopBar(onBack = onBack)

        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            val contentWidth = maxWidth.value - 36f
            // Everything except the field: hint row, gaps, timeline, stats, controls (text scales with font size).
            val fixed = 54f * fontScale + 214f
            val fitSide = minOf(contentWidth, maxHeight.value - fixed, MAX_FIELD_DP)
            val compact = fitSide < MIN_FIELD_DP
            val side = if (compact) min(contentWidth, MIN_FIELD_DP) else fitSide

            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(16.dp))
                if (!compact) Spacer(Modifier.weight(0.85f))

                HintRow(
                    hint = hint,
                    technique = technique,
                    accent = accent,
                    announcement = announcement(frame, paused, done),
                    widthDp = side,
                    fontScale = fontScale,
                )
                Spacer(Modifier.height(10.dp))

                val fieldInteraction = remember { MutableInteractionSource() }
                BreathField(
                    frame = frame,
                    breathTime = session.elapsed,
                    accent = accent,
                    paused = paused,
                    done = done,
                    reduceMotion = reduceMotion,
                    modifier = Modifier
                        .size(side.dp)
                        .clickable(
                            interactionSource = fieldInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = action,
                            onClick = onTogglePause,
                        )
                        .semantics { contentDescription = "Breathing guide" },
                )

                Spacer(Modifier.height(24.dp))
                Timeline(
                    technique = technique,
                    frame = frame,
                    done = done,
                    accent = accent,
                    widthDp = side,
                    fontScale = fontScale,
                )
                Spacer(Modifier.height(16.dp))
                Stats(session = session, frame = frame, widthDp = side)

                if (compact) Spacer(Modifier.height(28.dp)) else {
                    Spacer(Modifier.weight(1.15f))
                    Spacer(Modifier.height(28.dp))
                }

                Controls(
                    action = action,
                    paused = paused,
                    done = done,
                    cuesOn = cuesOn,
                    accent = accent,
                    onTogglePause = onTogglePause,
                    onRestart = onRestart,
                    onToggleCues = onToggleCues,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** What a screen reader announces as the session moves on. Very fast steps are not announced one by one. */
private fun announcement(frame: BreathFrame, paused: Boolean, done: Boolean): String = when {
    done -> "Session complete"
    paused -> "Paused"
    frame.ready -> "Settle in"
    frame.phaseSeconds < BreathSession.MIN_CUE_SECONDS -> "Breathe with the dots"
    else -> spokenLabel(frame.phaseLabel)
}

@Composable
private fun HintRow(
    hint: String,
    technique: Technique,
    accent: Color,
    announcement: String,
    widthDp: Float,
    fontScale: Float,
) {
    // Room is kept for the longest hint ("TAP TO GO AGAIN": 15 characters of 12 sp Doto, 0.1 em spacing), so
    // the name keeps one size as the hint changes. Where that would squeeze the name, the hint steps aside:
    // the field's own play and check marks say the same thing.
    val longestHint = 15f * (0.6f + 0.1f) * 12f * fontScale
    val capDp = 20f * fontScale
    val perDp = technique.name.length.coerceAtLeast(1) * DOTO_ADVANCE_EM
    val besideHint = (widthDp - longestHint - 12f) / perDp
    val showHint = besideHint >= capDp * 0.75f
    val nameDp = min(capDp, if (showHint) besideHint else widthDp / perDp)
    val nameSp = nameDp / fontScale
    Row(
        Modifier.width(widthDp.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Box {
            if (showHint) {
                DotText(
                    text = hint,
                    size = 12.sp,
                    color = InhaleColors.Grey,
                    letterSpacing = 0.1.em,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
            // Invisible: tells screen-reader users which step they're on.
            Box(
                Modifier
                    .size(1.dp)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = announcement
                    }
            )
        }
        if (showHint) Spacer(Modifier.width(12.dp))
        DotText(
            text = technique.name,
            size = nameSp.sp,
            lineHeight = nameSp.sp,
            color = accent,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/**
 * One round as a dotted line per step, filling as the step goes by. The current step's name is always
 * shown (moved left if it would run off the edge); other names are shown only where they fit.
 */
@Composable
private fun Timeline(
    technique: Technique,
    frame: BreathFrame,
    done: Boolean,
    accent: Color,
    widthDp: Float,
    fontScale: Float,
) {
    val phases = technique.phases
    val layout = remember(technique, widthDp) { timelineLayout(phases.map { it.seconds }, widthDp) }
    val current = if (frame.ready || done) -1 else frame.phaseIndex
    val progress = frame.phaseProgress.coerceIn(0f, 1f)

    // Doto is monospaced, so label widths are known without measuring.
    val charDp = (0.6f + 0.02f) * 10f * fontScale
    val labelWidths = phases.map { it.label.length * charDp }
    val placed = ArrayList<Pair<Int, Float>>(phases.size)
    var currentFrom = Float.NaN
    var currentTo = Float.NaN
    if (current in phases.indices) {
        val x = layout.starts[current].coerceAtMost(widthDp - labelWidths[current]).coerceAtLeast(0f)
        placed += current to x
        currentFrom = x
        currentTo = x + labelWidths[current]
    }
    for (i in phases.indices) {
        if (i == current) continue
        val from = layout.starts[i]
        val to = from + labelWidths[i]
        val fits = labelWidths[i] <= layout.widths[i] + 1f
        val clear = currentFrom.isNaN() || to + 6f <= currentFrom || from >= currentTo + 6f
        if (fits && clear) placed += i to from
    }

    Column(
        Modifier
            .width(widthDp.dp)
            .clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
        ) {
            val pxPerDp = size.width / widthDp
            val tile = 7f * pxPerDp
            val trackRadius = 1.6f * pxPerDp
            val fillRadius = 1.9f * pxPerDp
            val cy = size.height / 2f
            for (i in phases.indices) {
                val x0 = layout.starts[i] * pxPerDp
                val w = layout.widths[i] * pxPerDp
                dottedRun(x0, w, tile, cy, trackRadius, InhaleColors.Divider)
                val fill = when {
                    done -> 1f
                    current < 0 -> 0f
                    i < current -> 1f
                    i == current -> progress
                    else -> 0f
                }
                if (fill > 0f) {
                    clipRect(left = x0, top = 0f, right = x0 + w * fill, bottom = size.height) {
                        dottedRun(x0, w, tile, cy, fillRadius, accent)
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height((13f * fontScale).dp)
        ) {
            for ((i, x) in placed) {
                key(i) {
                    DotText(
                        text = phases[i].label,
                        size = 10.sp,
                        color = if (i == current) accent else InhaleColors.Dim,
                        letterSpacing = 0.02.em,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.offset(x = x.dp),
                    )
                }
            }
        }
    }
}

private class TimelineLayout(val starts: FloatArray, val widths: FloatArray)

/** Step widths in proportion to their length, at least [MIN_STEP_DP] each, with gaps between. */
private fun timelineLayout(seconds: List<Float>, widthDp: Float): TimelineLayout {
    val n = seconds.size
    val available = (widthDp - STEP_GAP_DP * (n - 1)).coerceAtLeast(n * MIN_STEP_DP)
    val total = seconds.sum().coerceAtLeast(0.001f)
    val widths = FloatArray(n) { available * seconds[it] / total }
    // Lift very short steps to the minimum and take the difference from the longer ones.
    repeat(3) {
        var deficit = 0f
        var spare = 0f
        for (i in 0 until n) {
            if (widths[i] < MIN_STEP_DP) {
                deficit += MIN_STEP_DP - widths[i]
                widths[i] = MIN_STEP_DP
            } else if (widths[i] > MIN_STEP_DP) {
                spare += widths[i] - MIN_STEP_DP
            }
        }
        if (deficit <= 0f || spare <= 0f) return@repeat
        val take = min(1f, deficit / spare)
        for (i in 0 until n) {
            if (widths[i] > MIN_STEP_DP) widths[i] -= (widths[i] - MIN_STEP_DP) * take
        }
    }
    val starts = FloatArray(n)
    var x = 0f
    for (i in 0 until n) {
        starts[i] = x
        x += widths[i] + STEP_GAP_DP
    }
    return TimelineLayout(starts, widths)
}

private fun DrawScope.dottedRun(x0: Float, width: Float, tile: Float, cy: Float, radius: Float, color: Color) {
    var x = x0 + tile / 2f
    val end = x0 + width
    while (x + radius <= end + 0.5f) {
        drawCircle(color = color, radius = radius, center = Offset(x, cy))
        x += tile
    }
}

@Composable
private fun Stats(session: BreathSession, frame: BreathFrame, widthDp: Float) {
    val rounds = session.rounds
    val left: String
    val right: String
    val spoken: String
    when {
        session.done -> {
            left = "COMPLETE · ${roundsText(rounds)}"
            right = clockTime(session.totalSeconds)
            spoken = "Complete. ${if (rounds == 1) "1 round" else "$rounds rounds"}, ${spokenTime(session.totalSeconds)}"
        }
        else -> {
            val round = frame.round.coerceIn(1, rounds)
            left = if (session.paused) "PAUSED" else "ROUND ${pad2(round)}/${pad2(rounds)}"
            right = "${clockTime(session.secondsLeft)} LEFT"
            spoken = (if (session.paused) "Paused. " else "") +
                "Round $round of $rounds. ${spokenTime(session.secondsLeft)} left"
        }
    }
    Row(
        Modifier
            .width(widthDp.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DotText(text = left, size = 14.sp, color = InhaleColors.Grey, maxLines = 1, softWrap = false)
        DotText(text = right, size = 14.sp, color = InhaleColors.Grey, maxLines = 1, softWrap = false)
    }
}

private fun pad2(n: Int): String = n.toString().padStart(2, '0')

@Composable
private fun Controls(
    action: String,
    paused: Boolean,
    done: Boolean,
    cuesOn: Boolean,
    accent: Color,
    onTogglePause: () -> Unit,
    onRestart: () -> Unit,
    onToggleCues: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Restart
        val restartInteraction = remember { MutableInteractionSource() }
        val restartPressed by restartInteraction.collectIsPressedAsState()
        Row(
            Modifier
                .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
                .clickable(
                    interactionSource = restartInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onRestart,
                )
                .clearAndSetSemantics { contentDescription = "Restart" }
                .alpha(if (restartPressed) 0.5f else 1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Canvas(Modifier.size(16.dp)) { drawRestartIcon(InhaleColors.Paper) }
            DotText(text = "RESTART", size = 13.sp, letterSpacing = 0.06.em, maxLines = 1, softWrap = false)
        }

        // Pause / play / play again
        val mainInteraction = remember { MutableInteractionSource() }
        val mainPressed by mainInteraction.collectIsPressedAsState()
        Box(
            Modifier
                .size(76.dp)
                .clickable(
                    interactionSource = mainInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = onTogglePause,
                )
                .clearAndSetSemantics { contentDescription = action }
                .alpha(if (mainPressed) 0.5f else 1f),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(26.dp)) {
                when {
                    done -> drawRestartIcon(accent)
                    paused -> drawPlayIcon(accent)
                    else -> drawPauseIcon(accent)
                }
            }
        }

        // Sound and vibration cues
        val cuesInteraction = remember { MutableInteractionSource() }
        val cuesPressed by cuesInteraction.collectIsPressedAsState()
        Box(
            Modifier
                .defaultMinSize(minWidth = 96.dp, minHeight = 48.dp)
                .toggleable(
                    value = cuesOn,
                    interactionSource = cuesInteraction,
                    indication = null,
                    role = Role.Switch,
                    onValueChange = { onToggleCues() },
                )
                .semantics { contentDescription = "Sound and vibration cues" }
                .alpha(if (cuesPressed) 0.5f else 1f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            DotText(
                text = if (cuesOn) "CUES ON" else "CUES OFF",
                size = 13.sp,
                letterSpacing = 0.06.em,
                color = if (cuesOn) InhaleColors.Paper else InhaleColors.Dim,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}

/** A circular arrow (drawn in a 16 x 16 box, scaled to fit). */
private fun DrawScope.drawRestartIcon(color: Color) {
    val s = size.minDimension / 16f
    val stroke = Stroke(width = 1.8f * s, cap = StrokeCap.Butt, join = StrokeJoin.Miter)
    drawArc(
        color = color,
        startAngle = 225f,
        sweepAngle = 315f,
        useCenter = false,
        topLeft = Offset(3f * s, 3f * s),
        size = Size(10f * s, 10f * s),
        style = stroke,
    )
    val head = Path().apply {
        moveTo(3f * s, 2f * s)
        lineTo(3f * s, 5f * s)
        lineTo(6f * s, 5f * s)
    }
    drawPath(head, color = color, style = stroke)
}

/** A play triangle (drawn in a 24 x 24 box, scaled to fit). */
private fun DrawScope.drawPlayIcon(color: Color) {
    val s = size.minDimension / 24f
    val triangle = Path().apply {
        moveTo(7f * s, 4f * s)
        lineTo(7f * s, 20f * s)
        lineTo(20f * s, 12f * s)
        close()
    }
    drawPath(triangle, color = color)
}

/** Two pause bars (drawn in a 24 x 24 box, scaled to fit). */
private fun DrawScope.drawPauseIcon(color: Color) {
    val s = size.minDimension / 24f
    drawRect(color = color, topLeft = Offset(6f * s, 4f * s), size = Size(4f * s, 16f * s))
    drawRect(color = color, topLeft = Offset(14f * s, 4f * s), size = Size(4f * s, 16f * s))
}
