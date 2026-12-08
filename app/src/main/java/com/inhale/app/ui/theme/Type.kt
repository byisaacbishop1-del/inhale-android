package com.inhale.app.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.inhale.app.R

/**
 * Doto: an open-source dot-matrix typeface (SIL Open Font License 1.1).
 * Bundled as two static instances so it looks identical on every Android version.
 */
val DotoFamily = FontFamily(
    Font(R.font.doto_bold, FontWeight.Bold),
    Font(R.font.doto_black, FontWeight.Black),
)

/** Doto is monospaced: every glyph, space included, is exactly 0.6 em wide. */
const val DOTO_ADVANCE_EM = 0.6f

/** Largest font size (in sp) that fits [chars] characters into [widthDp], capped at [maxSp]. */
fun dotoFitSp(chars: Int, widthDp: Float, maxSp: Float, minSp: Float = 10f): Float {
    if (chars <= 0) return maxSp
    val fit = widthDp / (chars * DOTO_ADVANCE_EM)
    return fit.coerceIn(minSp, maxSp)
}
