package com.roundtimer.app.steps

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class StepBookTest {
    private fun t(d: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 11, d, h, m)

    @Test
    fun firstReadingIsOnlyABaseline() {
        val b = StepBook()
        assertEquals(0, b.record(50_000, t(29, 8)))
        assertEquals(0, b.day(LocalDate.of(2026, 11, 29)))
    }

    @Test
    fun differencesGoToTheHourOfTheReading() {
        val b = StepBook()
        b.record(1000, t(29, 8))
        b.record(1600, t(29, 8, 30))
        b.record(2600, t(29, 9, 10))
        assertEquals(600, b.hour(LocalDate.of(2026, 11, 29), 8))
        assertEquals(1000, b.hour(LocalDate.of(2026, 11, 29), 9))
        assertEquals(1600, b.day(LocalDate.of(2026, 11, 29)))
    }

    @Test
    fun rebootResetsCounter() {
        val b = StepBook()
        b.record(9000, t(29, 8))
        assertEquals(300, b.record(300, t(29, 10)))
        assertEquals(500, b.record(800, t(29, 11)))
        assertEquals(800, b.day(LocalDate.of(2026, 11, 29)))
    }

    @Test
    fun lastDaysAreOldestFirstAndPruneDropsOldHours() {
        val b = StepBook()
        b.record(0, t(1, 12))
        b.record(100, t(1, 12))
        b.record(300, t(28, 12))
        b.record(600, t(29, 12))
        val week = b.lastDays(LocalDate.of(2026, 11, 29), 3)
        assertEquals(listOf(0, 200, 300), week.map { it.second })
        assertEquals(LocalDate.of(2026, 11, 27), week.first().first)
        b.prune(LocalDate.of(2026, 11, 29), keepDays = 10)
        assertEquals(0, b.day(LocalDate.of(2026, 11, 1)))
        assertEquals(300, b.day(LocalDate.of(2026, 11, 29)))
    }

    @Test
    fun pausedReadingsAreSkipped() {
        val b = StepBook()
        b.record(1000, t(29, 8))
        b.record(1500, t(29, 9))
        assertEquals(0, b.record(4000, t(29, 10), counting = false))
        assertEquals(200, b.record(4200, t(29, 11)))
        assertEquals(700, b.day(LocalDate.of(2026, 11, 29)))
    }

    @Test
    fun impossibleJumpsAreCapped() {
        val b = StepBook()
        b.record(1000, t(29, 8), atMillis = 1_000_000)
        // 5,000 steps in 10 seconds is not walking.
        assertEquals(55, b.record(6000, t(29, 8), atMillis = 1_010_000))
    }

    @Test
    fun distanceFromHeight() {
        assertEquals("0.73 公里", StepMath.kmText(1000, 175))
        assertEquals("10,000", StepMath.stepsText(10_000))
    }
}
