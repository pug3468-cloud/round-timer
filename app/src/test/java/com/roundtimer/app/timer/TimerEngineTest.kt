package com.roundtimer.app.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerEngineTest {
    private val cfg = TimerConfig(rounds = 2, workSec = 20, restSec = 5)

    @Test
    fun startBeginsWithThreeSecondLeadIn() {
        val e = TimerEngine()
        val events = e.start(cfg, now = 0)
        assertEquals(Phase.PREP, e.phase)
        assertEquals(listOf(TimerEvent.Countdown(3)), events)
        assertEquals(3000, e.snapshot(0).remainingMs)
        assertEquals(Phase.WORK, e.snapshot(0).upNext)
        assertEquals(listOf(TimerEvent.Countdown(2)), e.tick(1000))
        assertEquals(listOf(TimerEvent.Countdown(1)), e.tick(2000))
    }

    @Test
    fun runsWorkRestWorkThenFinishes() {
        val e = TimerEngine()
        e.start(cfg, 0)
        assertTrue(TimerEvent.WorkStart(1, lastRound = false) in e.tick(3000))
        assertEquals(Phase.WORK, e.phase)
        assertEquals(1, e.round)
        assertEquals(20_000, e.snapshot(3000).remainingMs)

        assertEquals(listOf(TimerEvent.TenSecondWarning(Phase.WORK)), e.tick(13_000))

        assertTrue(TimerEvent.RestStart in e.tick(23_000))
        assertEquals(Phase.REST, e.phase)

        assertTrue(TimerEvent.WorkStart(2, lastRound = true) in e.tick(28_000))
        assertEquals(2, e.round)

        assertEquals(listOf(TimerEvent.Finished), e.tick(48_000))
        assertEquals(Phase.DONE, e.phase)
        assertFalse(e.isActive)
    }

    @Test
    fun lateTickCatchesUpWithoutDrift() {
        val e = TimerEngine()
        e.start(cfg, 0)
        // One tick 4.5 s late: PREP ended at 3000, so work started then, not at 7500.
        e.tick(7500)
        assertEquals(Phase.WORK, e.phase)
        assertEquals(15_500, e.snapshot(7500).remainingMs)
        // A huge gap runs through several phases at once.
        e.tick(30_000)
        assertEquals(Phase.WORK, e.phase)
        assertEquals(2, e.round)
        assertEquals(18_000, e.snapshot(30_000).remainingMs)
    }

    @Test
    fun pauseFreezesAndResumeAddsLeadInThenContinues() {
        val e = TimerEngine()
        e.start(cfg, 0)
        e.tick(3000)
        e.pause(9000) // 6 s into a 20 s round
        assertTrue(e.paused)
        assertEquals(14_000, e.snapshot(60_000).remainingMs)
        assertTrue(e.tick(60_000).isEmpty())

        val events = e.resume(100_000)
        assertEquals(Phase.PREP, e.phase)
        assertEquals(listOf(TimerEvent.Countdown(3)), events)
        e.tick(103_000)
        assertEquals(Phase.WORK, e.phase)
        assertEquals(1, e.round)
        assertEquals(14_000, e.snapshot(103_000).remainingMs)
        assertEquals(20_000, e.snapshot(103_000).phaseTotalMs)
    }

    @Test
    fun restartRoundRestartsOnlyTheCurrentRound() {
        val e = TimerEngine()
        e.start(cfg, 0)
        e.tick(3000)
        e.tick(28_000) // round 2 starts
        e.pause(35_000)
        e.restartRound(40_000)
        assertEquals(Phase.PREP, e.phase)
        e.tick(43_000)
        assertEquals(Phase.WORK, e.phase)
        assertEquals(2, e.round)
        assertEquals(20_000, e.snapshot(43_000).remainingMs)
    }

    @Test
    fun restartDuringRestRestartsTheRest() {
        val e = TimerEngine()
        e.start(cfg, 0)
        e.tick(3000)
        e.tick(25_000) // 2 s into rest
        e.pause(25_000)
        e.restartRound(30_000)
        e.tick(33_000)
        assertEquals(Phase.REST, e.phase)
        assertEquals(5_000, e.snapshot(33_000).remainingMs)
    }

    @Test
    fun pauseDuringLeadInResumesIntoTheSameTarget() {
        val e = TimerEngine()
        e.start(cfg, 0)
        e.pause(1000)
        e.resume(5000)
        assertEquals(Phase.PREP, e.phase)
        assertEquals(3000, e.snapshot(5000).remainingMs)
        e.tick(8000)
        assertEquals(Phase.WORK, e.phase)
        assertEquals(20_000, e.snapshot(8000).remainingMs)
    }

    @Test
    fun zeroRestSkipsStraightToNextRound() {
        val e = TimerEngine()
        e.start(TimerConfig(rounds = 3, workSec = 30, restSec = 0), 0)
        e.tick(3000)
        assertEquals(listOf(TimerEvent.WorkStart(2, lastRound = false)), e.tick(33_000))
        assertEquals(2, e.round)
    }

    @Test
    fun noTenSecondWarningOnShortRounds() {
        val e = TimerEngine()
        e.start(TimerConfig(rounds = 1, workSec = 15, restSec = 0), 0)
        e.tick(3000)
        assertTrue(e.tick(8000).isEmpty())
    }

    @Test
    fun restGetsItsOwnStartEventAndTenSecondWarning() {
        val e = TimerEngine()
        e.start(TimerConfig(rounds = 2, workSec = 20, restSec = 60), 0)
        e.tick(3000)
        assertEquals(listOf(TimerEvent.RestStart), e.tick(23_000))
        assertEquals(listOf(TimerEvent.TenSecondWarning(Phase.REST)), e.tick(73_000))
    }

    @Test
    fun totalDurationIncludesLeadIn() {
        assertEquals(3 + 5 * 180 + 4 * 60, TimerConfig(5, 180, 60).totalSec)
    }
}
