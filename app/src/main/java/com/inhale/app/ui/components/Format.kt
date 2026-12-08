package com.inhale.app.ui.components

import kotlin.math.roundToInt

/** "16S", "1.5S": a length in seconds as shown on screen. */
fun shortSeconds(seconds: Float): String {
    val tenths = (seconds * 10f).roundToInt().coerceAtLeast(0)
    return if (tenths % 10 == 0) "${tenths / 10}S" else "${tenths / 10}.${tenths % 10}S"
}

/** "3:05". */
fun clockTime(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/** "3 minutes 5 seconds", for screen readers. */
fun spokenTime(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val m = s / 60
    val r = s % 60
    val parts = mutableListOf<String>()
    if (m > 0) parts += if (m == 1) "1 minute" else "$m minutes"
    if (r > 0 || m == 0) parts += if (r == 1) "1 second" else "$r seconds"
    return parts.joinToString(" ")
}

/** "4 seconds", "1.5 seconds", for screen readers. */
fun spokenSeconds(seconds: Float): String {
    val tenths = (seconds * 10f).roundToInt().coerceAtLeast(0)
    if (tenths == 10) return "1 second"
    val text = if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"
    return "$text seconds"
}

private val TIMES = Regex("×\\s*(\\d+)")

/** Turns a phase label such as "IN · LEFT" or "BREATHE ×30" into words a screen reader says well. */
fun spokenLabel(label: String): String {
    val words = label
        .replace(TIMES, "$1 times")
        .replace(" · ", ", ")
        .replace("·", ",")
        .replace(" + ", " and ")
        .lowercase()
    return words.replaceFirstChar { it.uppercase() }
}

/** "1 round", "4 rounds". */
fun roundsText(rounds: Int): String = if (rounds == 1) "1 ROUND" else "$rounds ROUNDS"
