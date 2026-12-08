package com.inhale.app.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.inhale.app.data.Categories
import com.inhale.app.data.Technique
import com.inhale.app.engine.BreathSession
import com.inhale.app.settings.SettingsStore
import com.inhale.app.ui.components.BodyText
import com.inhale.app.ui.components.DotButton
import com.inhale.app.ui.components.DotDivider
import com.inhale.app.ui.components.DotText
import com.inhale.app.ui.components.FeelDots
import com.inhale.app.ui.components.SectionLabel
import com.inhale.app.ui.components.TopBar
import com.inhale.app.ui.components.clockTime
import com.inhale.app.ui.components.roundsText
import com.inhale.app.ui.components.shortSeconds
import com.inhale.app.ui.components.spokenLabel
import com.inhale.app.ui.components.spokenSeconds
import com.inhale.app.ui.components.spokenTime
import com.inhale.app.ui.theme.InhaleColors
import com.inhale.app.ui.theme.color
import com.inhale.app.ui.theme.dotoFitSp
import kotlin.math.max

private val EaseOutSoft = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)

private const val GENERAL_SAFETY =
    "Sit or lie down, never while driving or in water. Keep each breath easy, not as big as you can. " +
        "Stop if you feel dizzy, faint or tingly."

private val SAFETY_CHECKS = listOf(
    "I AM SITTING OR LYING DOWN",
    "I AM NOT IN OR NEAR WATER",
    "I AM NOT DRIVING",
)

/**
 * What a technique is and how to do it, the length picker, and BEGIN.
 * Strong practices show a short "before you begin" check on top of the page.
 */
@Composable
fun DetailScreen(
    technique: Technique,
    sessionMinutes: Int,
    onSessionMinutes: (Int) -> Unit,
    safetyCheckVisible: Boolean,
    onBack: () -> Unit,
    onBegin: () -> Unit,
    onConfirmSafety: () -> Unit,
    onDismissSafety: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = technique
    val accent = t.color
    // The same maths the player uses, so this page never promises a different length.
    val plan = remember(t, sessionMinutes) { BreathSession(t, sessionMinutes) }
    val fontScale = LocalDensity.current.fontScale
    // While the check is up, everything underneath is hidden from screen readers.
    val underneath = if (safetyCheckVisible) Modifier.clearAndSetSemantics { } else Modifier

    Box(
        modifier
            .fillMaxSize()
            .background(InhaleColors.Ink)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .then(underneath)
        ) {
            TopBar(onBack = onBack)
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val contentWidthDp = maxWidth.value - 36f
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = 26.dp)
                        .navigationBarsPadding()
                        .padding(bottom = 130.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    Header(technique = t, accent = accent, widthDp = contentWidthDp, fontScale = fontScale)
                    DotDivider()
                    OneRound(technique = t, accent = accent, widthDp = contentWidthDp, fontScale = fontScale)
                    DotDivider()
                    HowLong(
                        minutes = sessionMinutes,
                        onMinutes = onSessionMinutes,
                        accent = accent,
                        plan = plan,
                        suggested = t.session,
                    )
                    DotDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionLabel("HOW TO")
                        BodyText(t.howTo)
                    }
                    DotDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel("GO GENTLY")
                        if (t.safety.isNotBlank()) BodyText(t.safety, size = 14.sp)
                        BodyText(GENERAL_SAFETY, color = InhaleColors.Grey, size = 14.sp)
                    }
                }
            }
        }

        // BEGIN stays at the bottom right while the page scrolls underneath it.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to InhaleColors.Ink.copy(alpha = 0f), 0.5f to InhaleColors.Ink))
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 56.dp, bottom = 30.dp)
                .then(underneath),
            contentAlignment = Alignment.CenterEnd,
        ) {
            DotButton(
                text = "BEGIN",
                onClick = onBegin,
                color = accent,
                size = 26.sp,
                minHeight = 56.dp,
                contentDescription = "Begin ${t.name}, ${spokenTime(plan.totalSeconds)}",
            )
        }

        AnimatedVisibility(
            visible = safetyCheckVisible,
            enter = fadeIn(tween(320, easing = EaseOutSoft)) +
                slideInVertically(tween(320, easing = EaseOutSoft)) { it / 24 },
            exit = fadeOut(tween(180)),
            label = "safetyCheck",
        ) {
            SafetyCheck(technique = t, accent = accent, onConfirm = onConfirmSafety, onDismiss = onDismissSafety)
        }
    }
}

@Composable
private fun Header(technique: Technique, accent: Color, widthDp: Float, fontScale: Float) {
    val t = technique
    val nameSp = dotoFitSp(t.name.length, widthDp, 46f) / fontScale
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DotText(
            text = Categories.byId(t.categoryId).label,
            size = 13.sp,
            color = accent,
            letterSpacing = 0.1.em,
        )
        DotText(
            text = t.name,
            size = nameSp.sp,
            lineHeight = nameSp.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.semantics { heading() },
        )
        DotText(
            text = t.fullName,
            size = 14.sp,
            weight = FontWeight.Bold,
            lineHeight = 19.sp,
            color = InhaleColors.Grey,
        )
        DotText(
            text = "Good for ${goalPhrase(t.goal)}",
            size = 16.sp,
            weight = FontWeight.Bold,
            lineHeight = 22.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DotText(text = t.level.label, size = 12.sp, color = accent, letterSpacing = 0.08.em)
            FeelDots(feel = t.feel, color = accent)
            DotText(text = t.feel.label, size = 12.sp, color = accent, letterSpacing = 0.08.em)
        }
    }
}

/** "Focus / Stress" becomes "focus / stress", but "CO2" and "HRV" keep their capitals. */
private fun goalPhrase(goal: String): String =
    goal.split(" ").joinToString(" ") { word ->
        val letters = word.filter { it.isLetter() }
        if (letters.length >= 2 && letters.all { it.isUpperCase() }) word else word.lowercase()
    }

private class Segment(val label: String, val seconds: Float, val color: Color, val labelColor: Color)

/** Rising steps in the category colour, falling steps in paper, holds in grey. */
private fun roundSegments(technique: Technique, accent: Color): List<Segment> {
    var level = technique.phases.lastOrNull { it.target != null }?.target ?: 0f
    return technique.phases.map { p ->
        val target = p.target
        val c = when {
            p.isPulse -> accent
            target == null -> InhaleColors.Faint
            target > level -> accent
            else -> InhaleColors.Paper
        }
        if (target != null) level = target
        // Hold labels use a lighter grey than their dots so the text stays easy to read.
        Segment(p.label, p.seconds, c, if (target == null && !p.isPulse) InhaleColors.Dim else c)
    }
}

@Composable
private fun OneRound(technique: Technique, accent: Color, widthDp: Float, fontScale: Float) {
    val segments = remember(technique, accent) { roundSegments(technique, accent) }
    val cycle = technique.cycleSeconds
    val description = remember(technique) {
        "One round, ${spokenSeconds(cycle)}: " +
            technique.phases.joinToString(", ") { "${spokenLabel(it.label)}, ${spokenSeconds(it.seconds)}" }
    }

    // Short steps get a little extra room so the bar stays readable.
    val weights = segments.map { max(it.seconds, cycle * 0.12f) }
    val total = weights.sum().coerceAtLeast(0.001f)
    val available = widthDp - 6f * (segments.size - 1)
    val charDp = 0.6f * 11f * fontScale
    val labelsFit = segments.indices.all { i ->
        val width = available * weights[i] / total
        max(segments[i].label.length, shortSeconds(segments[i].seconds).length) * charDp <= width
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DotText(text = "ONE ROUND", size = 12.sp, color = InhaleColors.Grey, letterSpacing = 0.1.em)
            DotText(text = shortSeconds(cycle), size = 12.sp, color = InhaleColors.Grey, letterSpacing = 0.1.em)
        }
        if (labelsFit) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                segments.forEachIndexed { i, s ->
                    Column(Modifier.weight(weights[i]), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        DottedBar(s.color)
                        DotText(text = s.label, size = 11.sp, color = s.labelColor, maxLines = 1, softWrap = false)
                        DotText(
                            text = shortSeconds(s.seconds),
                            size = 11.sp,
                            weight = FontWeight.Bold,
                            color = InhaleColors.Grey,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        } else {
            // Too many short steps to label under the bar: keep the bar to scale and list the steps below it.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                segments.forEachIndexed { i, s -> DottedBar(s.color, Modifier.weight(weights[i])) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in segments) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .background(s.color, CircleShape)
                        )
                        Spacer(Modifier.width(10.dp))
                        DotText(
                            text = s.label,
                            size = 12.sp,
                            color = s.labelColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f),
                        )
                        DotText(text = shortSeconds(s.seconds), size = 12.sp, weight = FontWeight.Bold, color = InhaleColors.Grey)
                    }
                }
            }
        }
    }
}

/** A 10 dp tall row of dots, one every 8 dp. */
@Composable
private fun DottedBar(color: Color, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val step = 8.dp.toPx()
        val r = 2.3.dp.toPx()
        val cy = size.height / 2f
        var x = step / 2f
        while (x + r <= size.width + 0.5f) {
            drawCircle(color = color, radius = r, center = Offset(x, cy))
            x += step
        }
    }
}

@Composable
private fun HowLong(
    minutes: Int,
    onMinutes: (Int) -> Unit,
    accent: Color,
    plan: BreathSession,
    suggested: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel("HOW LONG")
        Row(
            Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (m in SettingsStore.SESSION_OPTIONS) {
                LengthOption(
                    minutes = m,
                    selected = m == minutes,
                    accent = accent,
                    onClick = { onMinutes(m) },
                )
            }
        }
        DotText(
            text = "${roundsText(plan.rounds)} · ${clockTime(plan.totalSeconds)}",
            size = 13.sp,
            weight = FontWeight.Bold,
            color = InhaleColors.Grey,
            modifier = Modifier.semantics {
                contentDescription = "${plan.rounds} ${if (plan.rounds == 1) "round" else "rounds"}, ${spokenTime(plan.totalSeconds)}"
            },
        )
        DotText(
            text = "SUGGESTED · $suggested",
            size = 13.sp,
            weight = FontWeight.Bold,
            color = InhaleColors.Dim,
        )
    }
}

@Composable
private fun LengthOption(minutes: Int, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val color = if (selected) accent else InhaleColors.Dim
    Box(
        Modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = if (minutes == 1) "1 minute" else "$minutes minutes" }
            .alpha(if (pressed) 0.5f else 1f),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .width(IntrinsicSize.Max)
                .clearAndSetSemantics { },
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            DotText(text = "$minutes MIN", size = 17.sp, color = color, maxLines = 1, softWrap = false)
            DotLine(color = if (selected) accent else Color.Transparent, radius = 1.4.dp)
        }
    }
}

/** A thin dotted line, one dot every 6 dp. */
@Composable
private fun DotLine(color: Color, radius: Dp, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(4.dp)
    ) {
        if (color.alpha == 0f) return@Canvas
        val step = 6.dp.toPx()
        val r = radius.toPx()
        val cy = size.height / 2f
        var x = step / 2f
        while (x + r <= size.width + 0.5f) {
            drawCircle(color = color, radius = r, center = Offset(x, cy))
            x += step
        }
    }
}

@Composable
private fun SafetyCheck(technique: Technique, accent: Color, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(InhaleColors.Ink.copy(alpha = 0.94f))
            // Being the top-most touch target is what keeps the page underneath from reacting. This only
            // observes: consuming here would cancel its own buttons' taps and stop it scrolling.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } }
            .semantics { paneTitle = "Before you begin" }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 30.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            DotDivider(color = accent, radius = 1.4.dp)
            DotText(
                text = "BEFORE YOU BEGIN",
                size = 28.sp,
                lineHeight = 30.sp,
                modifier = Modifier.semantics { heading() },
            )
            BodyText(
                text = "${technique.name} is a strong practice. Take a second to check:",
                color = InhaleColors.Mist,
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (line in SAFETY_CHECKS) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .background(accent, CircleShape)
                        )
                        DotText(text = line, size = 15.sp, lineHeight = 19.sp)
                    }
                }
            }
            if (technique.safety.isNotBlank()) {
                BodyText(text = technique.safety, color = InhaleColors.Grey, size = 14.sp)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DotButton(
                    text = "NOT NOW",
                    onClick = onDismiss,
                    color = InhaleColors.Grey,
                    size = 18.sp,
                    minHeight = 56.dp,
                    contentDescription = "Not now",
                )
                DotButton(
                    text = "I'M READY",
                    onClick = onConfirm,
                    color = accent,
                    size = 26.sp,
                    minHeight = 56.dp,
                    contentDescription = "I'm ready. Begin ${technique.name}",
                )
            }
        }
    }
}
