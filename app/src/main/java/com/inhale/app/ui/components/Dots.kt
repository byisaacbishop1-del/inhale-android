package com.inhale.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.inhale.app.data.Feel
import com.inhale.app.ui.theme.DotoFamily
import com.inhale.app.ui.theme.InhaleColors

/** All text in INHALE. is set in Doto. */
@Composable
fun DotText(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = InhaleColors.Paper,
    weight: FontWeight = FontWeight.Black,
    letterSpacing: TextUnit = 0.sp,
    lineHeight: TextUnit = TextUnit.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size,
        fontWeight = weight,
        fontFamily = DotoFamily,
        letterSpacing = letterSpacing,
        lineHeight = lineHeight,
        maxLines = maxLines,
        softWrap = softWrap,
        textAlign = textAlign,
        overflow = overflow,
    )
}

/** Small grey uppercase section label, e.g. "HOW TO". */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = InhaleColors.Grey) {
    DotText(
        text = text,
        size = 12.sp,
        color = color,
        letterSpacing = 0.1.em,
        modifier = modifier.semantics { heading() },
    )
}

/** Body copy: Doto Bold, comfortable line height. */
@Composable
fun BodyText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = InhaleColors.Paper,
    size: TextUnit = 15.sp,
) {
    DotText(
        text = text,
        size = size,
        color = color,
        weight = FontWeight.Bold,
        lineHeight = (size.value * 1.45f).sp,
        modifier = modifier,
    )
}

/** A row of small dots used as a divider. */
@Composable
fun DotDivider(
    modifier: Modifier = Modifier,
    color: Color = InhaleColors.Divider,
    spacing: Dp = 6.dp,
    radius: Dp = 1.2.dp,
) {
    Canvas(
        modifier
            .fillMaxWidth()
            .height(4.dp)
    ) {
        val step = spacing.toPx()
        val r = radius.toPx()
        val cy = size.height / 2f
        var x = step / 2f
        while (x < size.width) {
            drawCircle(color = color, radius = r, center = Offset(x, cy))
            x += step
        }
    }
}

/** Intensity as 1-4 dots: Breeze, Steady, Strong, Gale. */
@Composable
fun FeelDots(
    feel: Feel,
    color: Color,
    modifier: Modifier = Modifier,
    dotSize: Dp = 6.dp,
    gap: Dp = 4.dp,
) {
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = "Intensity ${feel.dots} of 4" },
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until 4) {
            Box(
                Modifier
                    .size(dotSize)
                    .background(if (i < feel.dots) color else InhaleColors.Divider, CircleShape)
            )
        }
    }
}

/**
 * A text-only button: no shape, no ripple. It dims while pressed and keeps a
 * 48 dp minimum touch target.
 */
@Composable
fun DotButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = InhaleColors.Paper,
    size: TextUnit = 15.sp,
    letterSpacing: TextUnit = 0.04.em,
    minHeight: Dp = 48.dp,
    contentDescription: String? = null,
    textAlign: TextAlign? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = minHeight)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (contentDescription != null) Modifier.clearAndSetSemantics { this.contentDescription = contentDescription }
                else Modifier
            )
            .alpha(if (pressed) 0.5f else 1f),
        contentAlignment = Alignment.CenterStart,
    ) {
        DotText(text = text, size = size, color = color, letterSpacing = letterSpacing, textAlign = textAlign, maxLines = 1)
    }
}

/** The wordmark. */
@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    DotText(
        text = "INHALE.",
        size = 15.sp,
        letterSpacing = 0.06.em,
        modifier = modifier.semantics { contentDescription = "Inhale" },
    )
}

/**
 * Top bar used on every inner screen: "‹ BACK" on the left, the wordmark on the right.
 * (Doto has no arrow glyphs, so its own ‹ keeps the button in the dot-matrix face.)
 * Sits below the status bar.
 */
@Composable
fun TopBar(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    start: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 6.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        when {
            onBack != null -> DotButton(text = "‹ BACK", onClick = onBack, contentDescription = "Back")
            start != null -> start()
            else -> Box(Modifier.size(1.dp))
        }
        BrandMark()
    }
}
