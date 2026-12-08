package com.inhale.app.ui.wheel

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.inhale.app.data.Categories
import com.inhale.app.data.Category
import com.inhale.app.data.Technique
import com.inhale.app.ui.components.BrandMark
import com.inhale.app.ui.components.DotButton
import com.inhale.app.ui.components.DotText
import com.inhale.app.ui.components.FeelDots
import com.inhale.app.ui.theme.InhaleColors
import com.inhale.app.ui.theme.color
import com.inhale.app.ui.theme.dotoFitSp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val EaseOutSoft = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)

/** Angle between neighbouring names on the drum. */
private const val STEP_RAD = (9.0 * PI / 180.0).toFloat()

/** Names further than this from the centre are not composed at all. */
private const val VISIBLE_RANGE = 8

/** How strongly the wheel resists being pulled past its first or last name. */
private const val OVERSCROLL_RESISTANCE = 0.35f

/**
 * Home: a curved drum of technique names. Scroll it up and down (it flings and always settles on a
 * name), swipe left or right to change colour, tap the centred name (or START HERE) to open it.
 */
@Composable
fun WheelScreen(
    category: Category,
    categoryIndex: Int,
    categoryCount: Int,
    techniques: List<Technique>,
    centredIndex: Int,
    onCentredIndexChange: (Int) -> Unit,
    onStepCategory: (Int) -> Unit,
    onOpen: (Technique) -> Unit,
    onAbout: () -> Unit,
    onTick: () -> Unit,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val count = techniques.size
    val lastIndex = (count - 1).coerceAtLeast(0)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val currentTechniques by rememberUpdatedState(techniques)
    val open by rememberUpdatedState(onOpen)
    val step by rememberUpdatedState(onStepCategory)
    val tick by rememberUpdatedState(onTick)
    val report by rememberUpdatedState(onCentredIndexChange)

    // Continuous scroll position, in names. One wheel state per category.
    val pos = remember(categoryIndex) { Animatable(centredIndex.coerceIn(0, lastIndex).toFloat()) }
    val centre by remember(categoryIndex) {
        derivedStateOf { pos.value.roundToInt().coerceIn(0, lastIndex) }
    }

    // A detent tick every time a new name reaches the centre, and tell the view model.
    LaunchedEffect(categoryIndex) {
        var last = pos.value.roundToInt().coerceIn(0, lastIndex)
        snapshotFlow { pos.value.roundToInt().coerceIn(0, lastIndex) }.collect { i ->
            if (i != last) {
                last = i
                tick()
                report(i)
            }
        }
    }

    // Category change: the wheel and panel slide in from the side the person swiped towards.
    val enter = remember { Animatable(1f) }
    var enterDir by remember { mutableFloatStateOf(0f) }
    var shownCategory by remember { mutableIntStateOf(categoryIndex) }
    LaunchedEffect(categoryIndex) {
        if (shownCategory != categoryIndex) {
            val forward = categoryCount > 0 &&
                ((categoryIndex - shownCategory + categoryCount) % categoryCount) == 1
            enterDir = if (forward) 1f else -1f
            shownCategory = categoryIndex
            if (reduceMotion) {
                enter.snapTo(1f)
            } else {
                enter.snapTo(0f)
                enter.animateTo(1f, tween(durationMillis = 360, easing = EaseOutSoft))
            }
        }
    }

    // Light follow-the-finger feedback while swiping sideways.
    val dragX = remember { Animatable(0f) }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(InhaleColors.Ink)
    ) {
        val widthDp = maxWidth.value
        val heightDp = maxHeight.value
        val pxPerDp = density.density
        val widthPx = widthDp * pxPerDp
        val heightPx = heightDp * pxPerDp

        // Geometry from the approved 390 x 844 prototype, scaled to this phone.
        val x0 = 0.313f * widthPx
        val cy = 0.39f * heightPx
        val gapPx = (heightDp * 0.0687f).coerceIn(48f, 64f) * pxPerDp
        val radiusPx = 400f * (widthDp / 390f) * pxPerDp
        val slidePx = 16f * pxPerDp
        val swipeThresholdPx = 50f * pxPerDp
        val nameWidthDp = 0.48f * widthDp

        var rootY by remember { mutableFloatStateOf(0f) }
        var panelTopPx by remember { mutableFloatStateOf(heightPx * 0.72f) }
        var topBarBottomPx by remember { mutableFloatStateOf(heightPx * 0.1f) }

        fun animateToIndex(i: Int) {
            val target = i.coerceIn(0, lastIndex).toFloat()
            scope.launch {
                pos.animateTo(
                    target,
                    if (reduceMotion) tween(140) else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow),
                )
            }
        }

        val decay = remember { exponentialDecay<Float>(frictionMultiplier = 1.1f) }
        fun settle(velocity: Float) {
            scope.launch {
                val start = pos.value
                val natural = if (abs(velocity) > 0.05f) decay.calculateTargetValue(start, velocity) else start
                val target = natural.roundToInt().coerceIn(0, lastIndex).toFloat()
                pos.animateTo(
                    target,
                    if (reduceMotion) tween(160) else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow),
                    initialVelocity = if (reduceMotion) 0f else velocity,
                )
            }
        }

        fun handleTap(p: Offset) {
            if (count == 0) return
            if (p.y > panelTopPx - 4f * pxPerDp) return // taps on the panel's text are not wheel taps
            if (p.y < topBarBottomPx) return // names are faded out behind the top bar
            if (p.x < x0 * 0.75f) return // the category label column
            val s = ((p.y - cy) * STEP_RAD / gapPx).coerceIn(-1f, 1f)
            val d = asin(s) / STEP_RAD
            val i = (pos.value + d).roundToInt()
            if (i !in 0..lastIndex) return
            if (i == centre) open(currentTechniques[i]) else animateToIndex(i)
        }

        val current = techniques.getOrNull(centre)
        val categoryName = if (categoryIndex == 0) "All colours" else category.label

        // ---- The wheel: gestures, the fade mask and the floating names -----------------------------
        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { rootY = it.positionInRoot().y }
                .pointerInput(categoryIndex, count, gapPx, cy, x0, reduceMotion) {
                    val tracker = VelocityTracker()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val wasMoving = pos.isRunning
                        scope.launch { pos.stop() }
                        tracker.resetTracking()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        val slop = viewConfiguration.touchSlop
                        var totalX = 0f
                        var totalY = 0f
                        var axis = 0 // 0 = undecided, 1 = vertical scroll, 2 = sideways swipe
                        var released = false
                        // Where the drag has taken the wheel, kept here so no move is lost between frames.
                        var dragPos = Float.NaN
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            tracker.addPosition(change.uptimeMillis, change.position)
                            if (!change.pressed) {
                                released = true
                                break
                            }
                            val delta = change.positionChange()
                            totalX += delta.x
                            totalY += delta.y
                            if (axis == 0 && (abs(totalX) > slop || abs(totalY) > slop)) {
                                axis = if (abs(totalY) >= abs(totalX)) 1 else 2
                            }
                            if (axis == 1) {
                                change.consume()
                                if (dragPos.isNaN()) dragPos = pos.value
                                var move = -delta.y / gapPx
                                if (reduceMotion) {
                                    dragPos = (dragPos + move).coerceIn(0f, lastIndex.toFloat())
                                } else {
                                    if (dragPos < 0f || dragPos > lastIndex) move *= OVERSCROLL_RESISTANCE
                                    dragPos = (dragPos + move).coerceIn(-1.2f, lastIndex + 1.2f)
                                }
                                val next = dragPos
                                scope.launch { pos.snapTo(next) }
                            } else if (axis == 2) {
                                change.consume()
                                val follow = if (reduceMotion) 0f else totalX * 0.3f
                                scope.launch { dragX.snapTo(follow) }
                            }
                        }
                        when (axis) {
                            0 -> if (released && !wasMoving) handleTap(down.position) else settle(0f)
                            1 -> {
                                val v = -tracker.calculateVelocity().y / gapPx
                                settle(if (released) v else 0f)
                            }
                            else -> {
                                scope.launch { dragX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                val isSwipe = released && abs(totalX) > swipeThresholdPx && abs(totalX) > 1.3f * abs(totalY)
                                if (isSwipe) {
                                    tick()
                                    step(if (totalX < 0f) 1 else -1)
                                } else {
                                    settle(0f)
                                }
                            }
                        }
                    }
                }
                .semantics {
                    if (current != null) {
                        contentDescription = "${current.name}. $categoryName. ${centre + 1} of $count."
                        liveRegion = LiveRegionMode.Polite
                        onClick(label = "Open ${current.name}") {
                            open(current)
                            true
                        }
                        customActions = listOf(
                            CustomAccessibilityAction("Next technique") {
                                animateToIndex(centre + 1)
                                true
                            },
                            CustomAccessibilityAction("Previous technique") {
                                animateToIndex(centre - 1)
                                true
                            },
                            CustomAccessibilityAction("Next colour") {
                                step(1)
                                true
                            },
                            CustomAccessibilityAction("Previous colour") {
                                step(-1)
                                true
                            },
                        )
                    }
                }
                .graphicsLayer {
                    alpha = enter.value
                    translationX = enterDir * (1f - enter.value) * slidePx + dragX.value
                }
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = fadeMask(size.height, panelTopPx, cy + 0.5f * gapPx, pxPerDp),
                        blendMode = BlendMode.DstIn,
                    )
                }
        ) {
            if (count > 0) {
                val from = (centre - VISIBLE_RANGE).coerceAtLeast(0)
                val to = (centre + VISIBLE_RANGE).coerceAtMost(lastIndex)
                for (i in from..to) {
                    val t = techniques[i]
                    key(t.id) {
                        val fitDp = dotoFitSp(t.name.length, nameWidthDp, 30f)
                        DotText(
                            text = t.name,
                            size = (fitDp / density.fontScale).sp,
                            color = t.color,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .clearAndSetSemantics { }
                                .graphicsLayer {
                                    val d = i - pos.value
                                    val th = (d * STEP_RAD).coerceIn(-1.45f, 1.45f)
                                    val ad = abs(d)
                                    translationX = x0 - radiusPx * (1f - cos(th))
                                    translationY = cy + sin(th) * (gapPx / STEP_RAD) - size.height / 2f
                                    rotationZ = th * (180f / PI.toFloat())
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                    alpha = if (ad > 7f) 0f else max(0.25f, 1f - ad * 0.13f)
                                },
                        )
                    }
                }
            }
        }

        // ---- Top bar ---------------------------------------------------------------------------------
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 6.dp)
                .height(48.dp)
                .onGloballyPositioned { topBarBottomPx = it.positionInRoot().y - rootY + it.size.height },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DotButton(
                text = "ABOUT",
                onClick = onAbout,
                color = InhaleColors.Grey,
                size = 12.sp,
                letterSpacing = 0.12.em,
                contentDescription = "About and settings",
            )
            BrandMark()
        }

        // ---- Category label and its dots, centred on the wheel's middle line -------------------------
        val labelText = if (categoryIndex == 0) "ALL" else category.label
        // Keeps 8 dp clear of the names at any font size (0.64 em per glyph, letter spacing included).
        val labelRoomDp = 0.313f * widthDp - 26f
        val labelSp = dotoFitSp(labelText.length, labelRoomDp * 0.6f / 0.64f, 17f * density.fontScale) / density.fontScale
        Column(
            Modifier
                .offset { IntOffset((18f * pxPerDp).roundToInt(), (cy - 11f * pxPerDp).roundToInt()) }
                .graphicsLayer { alpha = enter.value }
                .clearAndSetSemantics {
                    contentDescription = "Colour: $categoryName, ${categoryIndex + 1} of $categoryCount"
                    customActions = listOf(
                        CustomAccessibilityAction("Next colour") {
                            step(1)
                            true
                        },
                        CustomAccessibilityAction("Previous colour") {
                            step(-1)
                            true
                        },
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DotText(
                text = labelText,
                size = labelSp.sp,
                lineHeight = 22.sp,
                letterSpacing = 0.04.em,
                color = if (categoryIndex == 0) InhaleColors.White else category.color,
                maxLines = 1,
                softWrap = false,
            )
            Row(
                Modifier.height(7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (j in 0 until categoryCount) {
                    key(j) {
                        val active = j == categoryIndex
                        val dotSize by animateDpAsState(
                            targetValue = if (active) 7.dp else 4.dp,
                            animationSpec = if (reduceMotion) tween(0) else tween(220, easing = EaseOutSoft),
                            label = "categoryDot",
                        )
                        val base = if (j == 0) InhaleColors.White else Categories.withAll.getOrNull(j)?.color ?: InhaleColors.Grey
                        val alpha = when {
                            active -> 1f
                            j == 0 -> 0.85f
                            else -> 0.5f
                        }
                        Box(
                            Modifier
                                .size(dotSize)
                                .background(base.copy(alpha = alpha), CircleShape)
                        )
                    }
                }
            }
        }

        // ---- The panel describing the centred technique ----------------------------------------------
        if (current != null) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, bottom = 30.dp)
                    .onGloballyPositioned { panelTopPx = it.positionInRoot().y - rootY }
                    .graphicsLayer {
                        alpha = enter.value
                        translationX = enterDir * (1f - enter.value) * slidePx
                    }
            ) {
                AnimatedContent(
                    targetState = current,
                    transitionSpec = {
                        // No size clipping: a goal that wraps to two lines must never be cut off mid-change.
                        if (reduceMotion) (fadeIn(tween(0)) togetherWith fadeOut(tween(0))).using(SizeTransform(clip = false))
                        else (fadeIn(tween(170)) togetherWith fadeOut(tween(110))).using(SizeTransform(clip = false))
                    },
                    contentKey = { it.id },
                    label = "wheelPanel",
                ) { t ->
                    TechniquePanel(
                        technique = t,
                        contentWidthDp = widthDp - 36f,
                        fontScale = density.fontScale,
                        onOpen = open,
                    )
                }
            }
        }
    }
}

/**
 * Fades the wheel out at the top of the screen and just above the panel. On short screens the lower
 * fade gets shorter rather than reaching the centred name, which always stays fully visible.
 */
private fun fadeMask(heightPx: Float, panelTopPx: Float, centreBottomPx: Float, pxPerDp: Float): Brush {
    if (heightPx <= 0f) return Brush.verticalGradient(listOf(Color.Black, Color.Black))
    val clearAt = ((panelTopPx - 8f * pxPerDp) / heightPx).coerceIn(0.3f, 1f)
    val room = (panelTopPx - 8f * pxPerDp - centreBottomPx) / heightPx
    val fadeLength = min((110f * pxPerDp / heightPx).coerceIn(0.06f, 0.18f), room).coerceAtLeast(0.03f)
    val topClear = 0.03f
    val topSolid = 0.16f
    val solidUntil = (clearAt - fadeLength).coerceAtLeast(topSolid + 0.01f)
    val clear = clearAt.coerceAtLeast(solidUntil + 0.01f).coerceAtMost(1f)
    return Brush.verticalGradient(
        0f to Color.Transparent,
        topClear to Color.Transparent,
        topSolid to Color.Black,
        solidUntil to Color.Black,
        clear to Color.Transparent,
        1f to Color.Transparent,
        startY = 0f,
        endY = heightPx,
    )
}

@Composable
private fun TechniquePanel(
    technique: Technique,
    contentWidthDp: Float,
    fontScale: Float,
    onOpen: (Technique) -> Unit,
) {
    val t = technique
    // "START HERE ›" is 12 characters of 16 sp Doto plus letter spacing.
    val buttonWidthDp = 12 * 0.64f * 16f * fontScale
    val nameFit = dotoFitSp(t.name.length, (contentWidthDp - buttonWidthDp - 12f).coerceAtLeast(80f), 22f)
    // Three equal cells with 12 dp gaps. Values shrink to fit at large font sizes instead of breaking mid-word.
    val cellDp = (contentWidthDp - 24f) / 3f
    val levelSp = dotoFitSp(t.level.label.length, cellDp, 13f * fontScale) / fontScale
    val feelSp = dotoFitSp(t.feel.label.length, cellDp - 44f, 13f * fontScale) / fontScale

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            DotText(
                text = t.name,
                size = (nameFit / fontScale).sp,
                color = t.color,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(12.dp))
            DotButton(
                text = "START HERE ›",
                onClick = { onOpen(t) },
                size = 16.sp,
                contentDescription = "Start ${t.name}",
            )
        }
        Spacer(Modifier.height(4.dp))
        DotText(
            text = t.pattern,
            size = 13.sp,
            weight = FontWeight.Bold,
            lineHeight = 17.sp,
            color = InhaleColors.Grey,
        )
        Spacer(Modifier.height(12.dp))
        DotText(
            text = t.goal,
            size = 16.sp,
            weight = FontWeight.Bold,
            lineHeight = 21.sp,
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetaCell("LEVEL", Modifier.weight(1f)) {
                DotText(text = t.level.label, size = levelSp.sp, lineHeight = 17.sp, maxLines = 1, softWrap = false)
            }
            MetaCell("FEEL", Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FeelDots(feel = t.feel, color = t.color)
                    Spacer(Modifier.width(8.dp))
                    DotText(text = t.feel.label, size = feelSp.sp, lineHeight = 17.sp, color = t.color, maxLines = 1, softWrap = false)
                }
            }
            MetaCell("SESSION", Modifier.weight(1f)) {
                DotText(text = t.session, size = 13.sp, lineHeight = 17.sp)
            }
        }
    }
}

@Composable
private fun MetaCell(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DotText(text = label, size = 11.sp, letterSpacing = 0.1.em, color = InhaleColors.Grey)
        content()
    }
}
