package com.inhale.app.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density

private val InhaleScheme = darkColorScheme(
    primary = InhaleColors.Paper,
    onPrimary = InhaleColors.Ink,
    background = InhaleColors.Ink,
    onBackground = InhaleColors.Paper,
    surface = InhaleColors.Ink,
    onSurface = InhaleColors.Paper,
)

/** Large system font sizes are respected, but capped so the dot layouts never break. */
private const val MAX_FONT_SCALE = 1.3f

@Composable
fun InhaleTheme(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE))
    CompositionLocalProvider(
        LocalDensity provides capped,
    ) {
        MaterialTheme(colorScheme = InhaleScheme) {
            CompositionLocalProvider(
                LocalTextStyle provides TextStyle(fontFamily = DotoFamily, color = InhaleColors.Paper),
                content = content,
            )
        }
    }
}
