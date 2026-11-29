package com.roundtimer.app.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class StatsTest {
    private val zone = ZoneId.of("Asia/Taipei")
    private fun at(y: Int, mo: Int, d: Int, h: Int = 12) =
        LocalDateTime.of(y, mo, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    private fun entry(activity: String, endedAt: Long, sec: Int) =
        WorkoutEntry(activity, endedAt, sec, 1, sec, 0)

    @Test
    fun weekStartsOnMonday() {
        // 2026-11-29 is a Sunday; the week began Monday 2026-11-23.
        assertEquals(at(2026, 11, 23, 0), StatsPeriod.WEEK.startMillis(at(2026, 11, 29), zone))
    }

    @Test
    fun monthAndMultiMonthStarts() {
        val now = at(2026, 11, 29)
        assertEquals(at(2026, 11, 1, 0), StatsPeriod.MONTH.startMillis(now, zone))
        assertEquals(at(2026, 9, 1, 0), StatsPeriod.THREE_MONTHS.startMillis(now, zone))
        assertEquals(at(2026, 6, 1, 0), StatsPeriod.SIX_MONTHS.startMillis(now, zone))
    }

    @Test
    fun totalsGroupByActivityAndSkipOlderEntries() {
        val entries = listOf(
            entry("跑步", at(2026, 11, 24), 1200),
            entry("跑步", at(2026, 11, 28), 600),
            entry("划船機", at(2026, 11, 25), 900),
            entry("跑步", at(2026, 11, 10), 3000), // before this week
        )
        val totals = Stats.totals(entries, StatsPeriod.WEEK.startMillis(at(2026, 11, 29), zone))
        assertEquals(listOf(ActivityTotal("跑步", 1800, 2), ActivityTotal("划船機", 900, 1)), totals)
    }

    @Test
    fun minutesText() {
        assertEquals("1 分鐘", Stats.minutesText(20))
        assertEquals("45 分鐘", Stats.minutesText(2700))
        assertEquals("1 小時 5 分鐘", Stats.minutesText(3900))
    }

    @Test
    fun pbClockAndPace() {
        assertEquals("7:05", PbFormat.clock(425))
        assertEquals("1:02:05", PbFormat.clock(3725))
        assertEquals("配速 1:46 /500m", PbSport.ROWING.paceText(2000, 425))
        assertEquals("配速 5:00 /公里", PbSport.RUNNING.paceText(5000, 1500))
        assertEquals("均速 30.0 公里/小時", PbSport.CYCLING.paceText(20000, 2400))
    }
}
