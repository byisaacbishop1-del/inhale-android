package com.inhale.app.ui.about

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.inhale.app.BuildConfig
import com.inhale.app.data.Categories
import com.inhale.app.ui.components.BodyText
import com.inhale.app.ui.components.DotDivider
import com.inhale.app.ui.components.DotText
import com.inhale.app.ui.components.SectionLabel
import com.inhale.app.ui.components.StaticDotLogo
import com.inhale.app.ui.components.TopBar
import com.inhale.app.ui.theme.InhaleColors
import com.inhale.app.ui.theme.color

private val HOW_IT_WORKS = listOf(
    "Scroll the wheel up and down to find a breath.",
    "Swipe left or right to show one colour at a time.",
    "Tap the middle name or START HERE, choose a length, then BEGIN.",
    "Breathe in as the dots rise, out as they fall, and stay still while they shimmer.",
)

private const val GO_GENTLY =
    "INHALE. is for everyday calm and energy, not medical advice. Sit or lie down, never while driving or " +
        "in water, and stop if you feel dizzy, faint or tingly. If you are pregnant or have a heart or breathing " +
        "condition, skip long holds and fast breathing."

/** What INHALE. is for, how to use it, what the colours mean, and the few settings there are. */
@Composable
fun AboutScreen(
    soundOn: Boolean,
    hapticsOn: Boolean,
    introOn: Boolean,
    onSound: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onIntro: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(InhaleColors.Ink)
    ) {
        TopBar(onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 40.dp)
                .navigationBarsPadding()
                .padding(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            StaticDotLogo(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 340.dp)
                    .fillMaxWidth()
            )

            // Why it exists.
            Column(
                Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BodyText("INHALE. is free to use, for everyone. Always.", size = 17.sp)
                BodyText(
                    "We built it because we don't believe health or knowledge should ever sit behind a paywall. " +
                        "We believe in privacy and freedom.",
                    color = InhaleColors.Mist,
                )
                BodyText(
                    "No accounts. No ads. No tracking. The app doesn't even have internet access, " +
                        "so nothing you do here ever leaves your phone.",
                    color = InhaleColors.Mist,
                )
            }

            DotDivider()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionLabel("HOW IT WORKS")
                HOW_IT_WORKS.forEachIndexed { i, step ->
                    Row(
                        Modifier.semantics(mergeDescendants = true) { },
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DotText(
                            text = "${i + 1}",
                            size = 15.sp,
                            lineHeight = 21.sp,
                            color = InhaleColors.Logo[i % InhaleColors.Logo.size],
                            modifier = Modifier.width(16.dp),
                        )
                        DotText(
                            text = step,
                            size = 15.sp,
                            weight = FontWeight.Bold,
                            lineHeight = 21.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            DotDivider()
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionLabel("THE COLOURS")
                for (c in Categories.list) {
                    Row(
                        Modifier.clearAndSetSemantics { contentDescription = "${c.label}: ${c.blurb}" },
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier
                                .padding(top = 4.dp)
                                .size(10.dp)
                                .background(c.color, CircleShape)
                        )
                        DotText(
                            text = c.label,
                            size = 15.sp,
                            lineHeight = 18.sp,
                            color = c.color,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.width(92.dp),
                        )
                        DotText(
                            text = c.blurb,
                            size = 14.sp,
                            weight = FontWeight.Bold,
                            lineHeight = 18.sp,
                            color = InhaleColors.Mist,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            DotDivider()
            Column {
                SectionLabel("SETTINGS", Modifier.padding(bottom = 4.dp))
                SettingRow(
                    title = "SOUND CUES",
                    detail = "A soft tone each time the breath changes",
                    checked = soundOn,
                    onChange = onSound,
                )
                SettingRow(
                    title = "VIBRATION",
                    detail = "A gentle pulse you can follow with your eyes closed",
                    checked = hapticsOn,
                    onChange = onHaptics,
                )
                SettingRow(
                    title = "OPENING ANIMATION",
                    detail = "The logo takes a breath when the app opens",
                    checked = introOn,
                    onChange = onIntro,
                )
            }

            DotDivider()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("GO GENTLY")
                BodyText(GO_GENTLY, color = InhaleColors.Grey, size = 14.sp)
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DotText(
                    text = "V${BuildConfig.VERSION_NAME} · MADE FOR SLOW MOMENTS",
                    size = 12.sp,
                    letterSpacing = 0.1.em,
                    lineHeight = 16.sp,
                    color = InhaleColors.Dim,
                )
                DotText(
                    text = "TYPE: DOTO · SIL OPEN FONT LICENSE 1.1",
                    size = 12.sp,
                    letterSpacing = 0.1.em,
                    lineHeight = 16.sp,
                    color = InhaleColors.Dim,
                )
            }
        }
    }
}

/** A whole-row switch: title and one line of detail on the left, ON / OFF and a dot on the right. */
@Composable
private fun SettingRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onValueChange = onChange,
            )
            .alpha(if (pressed) 0.6f else 1f)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DotText(text = title, size = 15.sp, lineHeight = 18.sp)
            DotText(
                text = detail,
                size = 13.sp,
                weight = FontWeight.Bold,
                lineHeight = 18.sp,
                color = InhaleColors.Grey,
            )
        }
        Spacer(Modifier.width(16.dp))
        Row(
            Modifier.clearAndSetSemantics { },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DotText(
                text = if (checked) "ON" else "OFF",
                size = 15.sp,
                color = if (checked) InhaleColors.Paper else InhaleColors.Dim,
            )
            Box(
                Modifier
                    .size(8.dp)
                    .background(if (checked) InhaleColors.Paper else InhaleColors.Divider, CircleShape)
            )
        }
    }
}
