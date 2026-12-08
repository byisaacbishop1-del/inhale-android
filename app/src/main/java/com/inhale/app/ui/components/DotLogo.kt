package com.inhale.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.inhale.app.ui.theme.InhaleColors

/** One dot of the INHALE. wordmark. [letterIndex] 0..6 picks the colour from [InhaleColors.Logo]. */
data class LogoDot(val col: Int, val row: Int, val letterIndex: Int)

/**
 * "INHALE." drawn from 5 x 7 pixel glyphs, each glyph pixel split into a 2 x 2 block of dots,
 * one empty column between letters: 74 x 14 dots in total.
 */
object LogoGlyphs {
    const val COLS: Int = 74
    const val ROWS: Int = 14

    private val GLYPHS: Map<Char, List<String>> = mapOf(
        'I' to listOf("#####", "..#..", "..#..", "..#..", "..#..", "..#..", "#####"),
        'N' to listOf("#...#", "##..#", "#.#.#", "#.#.#", "#..##", "#...#", "#...#"),
        'H' to listOf("#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"),
        'A' to listOf(".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"),
        'L' to listOf("#....", "#....", "#....", "#....", "#....", "#....", "#####"),
        'E' to listOf("#####", "#....", "#....", "####.", "#....", "#....", "#####"),
        '.' to listOf(".", ".", ".", ".", ".", ".", "#"),
    )

    val dots: List<LogoDot> = buildList {
        var x = 0
        "INHALE.".forEachIndexed { letter, ch ->
            val glyph = GLYPHS.getValue(ch)
            val width = glyph[0].length
            for (gy in glyph.indices) {
                for (gx in 0 until width) {
                    if (glyph[gy][gx] != '#') continue
                    for (sy in 0..1) for (sx in 0..1) {
                        add(LogoDot(col = (x + gx) * 2 + sx, row = gy * 2 + sy, letterIndex = letter))
                    }
                }
            }
            x += width + 1
        }
    }
}

/** The full-colour dot wordmark, at rest. Fills the width it is given. */
@Composable
fun StaticDotLogo(modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .aspectRatio(LogoGlyphs.COLS.toFloat() / LogoGlyphs.ROWS)
            .semantics { contentDescription = "Inhale" }
    ) {
        val cell = size.width / LogoGlyphs.COLS
        val radius = cell * 0.41f
        for (d in LogoGlyphs.dots) {
            drawCircle(
                color = InhaleColors.Logo[d.letterIndex],
                radius = radius,
                center = Offset((d.col + 0.5f) * cell, (d.row + 0.5f) * cell),
            )
        }
    }
}
