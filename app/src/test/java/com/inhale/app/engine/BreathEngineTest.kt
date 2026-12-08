package com.inhale.app.engine

import com.inhale.app.data.Categories
import com.inhale.app.data.Phase
import com.inhale.app.data.TechniqueLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathEngineTest {

    private val box = TechniqueLibrary.byId("BOX")!!

    @Test
    fun libraryHas68UniqueTechniques() {
        assertEquals(68, TechniqueLibrary.all.size)
        assertEquals(68, TechniqueLibrary.all.map { it.id }.toSet().size)
        assertEquals(68, TechniqueLibrary.wheelAll.size)
        for (t in TechniqueLibrary.all) {
            assertTrue("${t.id} has phases", t.phases.isNotEmpty())
            assertTrue("${t.id} cycle", t.cycleSeconds > 0f)
            assertTrue("${t.id} category", Categories.list.any { it.id == t.categoryId })
        }
    }

    @Test
    fun readyThenBoxPhases() {
        val r = BreathEngine.frame(box.phases, 1f)
        assertTrue(r.ready)
        assertEquals(0f, r.level, 0.0001f)

        val inhaleMid = BreathEngine.frame(box.phases, 3f + 2f)
        assertEquals("INHALE", inhaleMid.phaseLabel)
        assertEquals(1, inhaleMid.direction)
        assertEquals(0.5f, inhaleMid.level, 0.01f)

        val hold = BreathEngine.frame(box.phases, 3f + 6f)
        assertTrue(hold.isHold)
        assertEquals(1f, hold.level, 0.001f)

        val exhale = BreathEngine.frame(box.phases, 3f + 10f)
        assertEquals(-1, exhale.direction)

        val round2 = BreathEngine.frame(box.phases, 3f + 17f)
        assertEquals(2, round2.round)
        assertEquals("INHALE", round2.phaseLabel)
    }

    @Test
    fun pulsePhasesStayInRange() {
        val fire = TechniqueLibrary.byId("FIRE")!!
        var t = 3f
        while (t < 3f + fire.cycleSeconds * 2) {
            val f = BreathEngine.frame(fire.phases, t)
            assertTrue(f.level in 0f..1.0001f)
            t += 0.05f
        }
    }

    @Test
    fun everyTechniqueProducesSaneFrames() {
        for (tech in TechniqueLibrary.all) {
            var t = 0f
            while (t < 3f + tech.cycleSeconds * 2.2f) {
                val f = BreathEngine.frame(tech.phases, t)
                assertFalse("${tech.id} level NaN", f.level.isNaN())
                assertFalse("${tech.id} velocity NaN", f.velocity.isNaN())
                assertTrue("${tech.id} level range ${f.level}", f.level in -0.001f..1.001f)
                assertTrue("${tech.id} cycle range", f.cycleProgress in 0f..1f)
                t += 0.25f
            }
        }
    }

    @Test
    fun sessionCuesAndCompletes() {
        val s = BreathSession(box, minutes = 1)
        assertEquals(4, s.rounds) // 60 / 16 = 3.75 -> 4
        val cues = mutableListOf<Cue>()
        var guard = 0
        while (!s.done && guard < 100_000) {
            s.advance(1f / 60f)?.let { cues += it }
            guard++
        }
        assertTrue(s.done)
        assertEquals(Cue.COMPLETE, cues.last())
        assertEquals(Cue.INHALE, cues.first())
        // 4 rounds x 4 phases, then COMPLETE
        assertEquals(17, cues.size)
    }

    @Test
    fun pauseStopsTheClock() {
        val s = BreathSession(box, minutes = 3)
        s.advance(0.05f)
        s.togglePause()
        val before = s.elapsed
        repeat(100) { s.advance(0.05f) }
        assertEquals(before, s.elapsed, 0.00001f)
        s.togglePause()
        s.advance(0.05f)
        assertTrue(s.elapsed > before)
    }

    @Test
    fun droppedFramesDoNotStretchTheSessionOrReplaySkippedCues() {
        val s = BreathSession(box, minutes = 1)
        assertEquals(Cue.EXHALE, s.advance(11.5f)) // 3 s ready, then 4 s inhale and 4 s hold.
        assertEquals(11.5f, s.elapsed, 0f)
        assertEquals("EXHALE", s.frame().phaseLabel)
        assertNull(s.advance(0.5f)) // same phase, no repeated cue
        assertEquals(Cue.COMPLETE, s.advance(100f))
        assertTrue(s.done)
        assertEquals(s.endAt, s.elapsed, 0f)
        assertEquals(0, s.secondsLeft)
        assertEquals(s.totalSeconds, s.secondsBreathed)
        assertNull(s.advance(1f))
    }

    @Test
    fun pausedOrInvalidIntervalsCannotAdvanceOrConsumeACue() {
        val s = BreathSession(box, minutes = 1)
        s.advance(2.75f)
        s.pause()
        assertNull(s.advance(20f))
        s.togglePause()
        listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -1f, 0f).forEach {
            assertNull(s.advance(it))
        }
        assertEquals(2.75f, s.elapsed, 0f)
        assertEquals(Cue.INHALE, s.advance(0.25f))
    }

    @Test
    fun noExhaleCueForAStationaryTarget() {
        val phases = listOf(Phase("STILL", 4f, 0f))
        val frame = BreathEngine.frame(phases, BreathEngine.READY_SECONDS + 1f)
        assertEquals(0, frame.direction)
        assertFalse(frame.isHold)
        assertNull(BreathSession.cueFor(frame))
    }

    @Test
    fun roundsJoinWithoutAJump() {
        // Includes the pulse runs (POWER, TUMMO...) that start right after an empty round.
        for (tech in TechniqueLibrary.all) {
            val cycle = tech.cycleSeconds
            val end = BreathEngine.frame(tech.phases, 3f + cycle - 0.0005f)
            val next = BreathEngine.frame(tech.phases, 3f + cycle + 0.0005f)
            assertEquals("${tech.id} joins smoothly", end.level, next.level, 0.02f)
        }
    }

    @Test
    fun countdownStartsAtThePlannedLength() {
        val s = BreathSession(box, minutes = 1)
        assertEquals(64, s.totalSeconds)
        assertEquals(s.totalSeconds, s.secondsLeft)
        repeat(30) { s.advance(0.1f) } // the 3 s settle-in is not counted
        assertEquals(s.totalSeconds, s.secondsLeft)
        s.advance(0.1f)
        assertEquals(s.totalSeconds, s.secondsLeft) // rounds up while the first second runs
    }

    @Test
    fun everyCuedBreathMoves() {
        // A step that plays an inhale or exhale cue must visibly fill or empty the field.
        for (tech in TechniqueLibrary.all) {
            val cycle = tech.cycleSeconds
            var start = 0f
            for (p in tech.phases) {
                val mid = BreathEngine.frame(tech.phases, 3f + cycle + start + p.seconds / 2f) // round 2
                if (!p.isHold && !p.isPulse && BreathSession.cueFor(mid) != null) {
                    assertTrue("${tech.id} ${p.label} moves", mid.direction != 0)
                }
                start += p.seconds
            }
        }
    }

    @Test
    fun fastPhasesHaveNoCue() {
        val fire = TechniqueLibrary.byId("FIRE")!!
        val f = BreathEngine.frame(fire.phases, 3.1f)
        assertTrue(f.isPulse)
        assertNotNull(BreathSession.cueFor(f)) // the 30 s pulse run gets one cue at its start
        val twoPart = TechniqueLibrary.byId("TWO-PART")!!
        val g = BreathEngine.frame(twoPart.phases, 3.1f)
        assertNull(BreathSession.cueFor(g)) // 1 s steps: no cue spam
    }
}
