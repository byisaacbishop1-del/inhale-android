package com.inhale.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {

    @Test
    fun shortSecondsDropsATrailingZero() {
        assertEquals("16S", shortSeconds(16f))
        assertEquals("1.5S", shortSeconds(1.5f))
        assertEquals("5.5S", shortSeconds(5.5f))
        assertEquals("0S", shortSeconds(0f))
    }

    @Test
    fun clockTimePadsSeconds() {
        assertEquals("0:00", clockTime(0))
        assertEquals("3:05", clockTime(185))
        assertEquals("10:00", clockTime(600))
        assertEquals("0:00", clockTime(-4))
    }

    @Test
    fun spokenTimeReadsNaturally() {
        assertEquals("0 seconds", spokenTime(0))
        assertEquals("1 second", spokenTime(1))
        assertEquals("1 minute", spokenTime(60))
        assertEquals("3 minutes 5 seconds", spokenTime(185))
    }

    @Test
    fun spokenSecondsHandlesHalves() {
        assertEquals("1 second", spokenSeconds(1f))
        assertEquals("1.5 seconds", spokenSeconds(1.5f))
        assertEquals("4 seconds", spokenSeconds(4f))
    }

    @Test
    fun phaseLabelsAreReadAsWords() {
        assertEquals("Inhale", spokenLabel("INHALE"))
        assertEquals("In, left", spokenLabel("IN · LEFT"))
        assertEquals("Breathe 30 times", spokenLabel("BREATHE ×30"))
        assertEquals("Hold and nod", spokenLabel("HOLD + NOD"))
    }

    @Test
    fun roundsArePluralised() {
        assertEquals("1 ROUND", roundsText(1))
        assertEquals("4 ROUNDS", roundsText(4))
    }
}
