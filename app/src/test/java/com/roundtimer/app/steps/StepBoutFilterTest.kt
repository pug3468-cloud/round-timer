package com.roundtimer.app.steps

import org.junit.Assert.assertEquals
import org.junit.Test

class StepBoutFilterTest {
    private fun feed(f: StepBoutFilter, times: List<Long>) = times.sumOf { f.onStep(it) }

    @Test
    fun steadyWalkingCountsEveryStep() {
        val f = StepBoutFilter()
        // 30 steps, 550 ms apart, with a little natural jitter.
        val times = (0 until 30).map { it * 550L + (if (it % 2 == 0) 20 else -20) }
        assertEquals(30, feed(f, times))
    }

    @Test
    fun shakingThePhoneIsIgnored() {
        val f = StepBoutFilter()
        // 20 shakes, 150 ms apart: faster than anyone walks or runs.
        assertEquals(0, feed(f, (0 until 20).map { it * 150L }))
    }

    @Test
    fun shortBurstUnderTenStepsIsIgnored() {
        val f = StepBoutFilter()
        // 9 steps then a long pause, then 9 more.
        val times = (0 until 9).map { it * 500L } + (0 until 9).map { 20_000L + it * 500L }
        assertEquals(0, feed(f, times))
    }

    @Test
    fun irregularJoltsAreIgnored() {
        val f = StepBoutFilter()
        // A bus over bumps: within the step-interval range but with no steady rhythm.
        val gaps = listOf(300L, 1800L, 400L, 1500L, 260L, 1900L, 700L, 350L, 1700L, 300L, 1600L, 450L, 1950L, 280L)
        val times = gaps.runningFold(0L) { t, g -> t + g }
        assertEquals(0, feed(f, times))
    }

    @Test
    fun boutEndsWhenRhythmBreaks() {
        val f = StepBoutFilter()
        val walk = (0 until 12).map { it * 500L }
        assertEquals(12, feed(f, walk))
        // A few shakes right after walking do not count.
        val shakes = (1..6).map { 5_500L + it * 120L }
        assertEquals(0, feed(f, shakes))
    }

    @Test
    fun counterJumpsAreCappedToARealisticPace() {
        assertEquals(55, StepBoutFilter.maxPlausible(10_000))
    }
}
