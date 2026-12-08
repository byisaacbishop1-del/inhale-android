package com.inhale.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.inhale.app.data.Categories
import com.inhale.app.data.Category
import com.inhale.app.data.Technique

/** The INHALE. palette. Dark ink background, paper text, one bright colour per category. */
object InhaleColors {
    val Ink = Color(0xFF0F100F)
    val Paper = Color(0xFFF3F3F0)
    val White = Color(0xFFFFFFFF)

    /** Secondary body text. */
    val Mist = Color(0xFFD6D7D2)
    /** Labels and quiet text. 8:1 contrast on Ink. */
    val Grey = Color(0xFFA9AAA6)
    /** Inactive options. */
    val Dim = Color(0xFF8A8B87)
    /** Very quiet text, hold segments. */
    val Faint = Color(0xFF6A6B67)

    /** Dots that are waiting (the settle-in pulse). */
    val DotIdle = Color(0xFF4A4B48)
    /** Dotted dividers and empty intensity dots. */
    val Divider = Color(0xFF3A3B39)
    /** An empty dot in the ring. */
    val DotOff = Color(0xFF2E2F2C)
    /** An empty dot in the breath grid. */
    val DotOffDeep = Color(0xFF2A2B29)

    /** Letter colours of the INHALE. logo: I N H A L E . */
    val Logo: List<Color> = listOf(
        Color(0xFF0381ED),
        Color(0xFFFC7B00),
        Color(0xFFAE78D2),
        Color(0xFFCEF932),
        Color(0xFF00A346),
        Color(0xFFFF2B47),
        Color(0xFFF3F3F0),
    )
}

val Category.color: Color get() = Color(argb)

val Technique.color: Color get() = Categories.byId(categoryId).color
