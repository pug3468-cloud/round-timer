package com.roundtimer.app.steps

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Hour-by-hour step history built from the phone's step counter, which only reports a
 * running total since the last reboot. Each reading adds the difference from the previous
 * reading to the current hour. A reading lower than the previous one means the phone
 * restarted, so the reading itself is the new steps.
 */
class StepBook(
    val hourly: MutableMap<String, Int> = mutableMapOf(),
    var lastCounter: Long = -1,
    /** Epoch millis of the last reading, used to reject impossible jumps. */
    var lastAt: Long = -1,
) {
    /**
     * Records a counter reading taken at [at]; returns the steps added. While counting is
     * paused ([counting] false) the reading only moves the baseline, so those steps are skipped.
     */
    fun record(counter: Long, at: LocalDateTime, counting: Boolean = true, atMillis: Long = -1): Int {
        var delta = when {
            lastCounter < 0 -> 0L // first reading ever: just a baseline
            counter < lastCounter -> counter // phone restarted
            else -> counter - lastCounter
        }
        // More steps than anyone could take in the elapsed time = not real walking.
        if (atMillis > 0 && lastAt > 0) delta = minOf(delta, StepBoutFilter.maxPlausible(atMillis - lastAt))
        lastCounter = counter
        if (atMillis > 0) lastAt = atMillis
        if (!counting) return 0
        if (delta > 0) {
            val k = key(at.toLocalDate(), at.hour)
            hourly[k] = (hourly[k] ?: 0) + delta.toInt()
        }
        return delta.toInt()
    }

    fun hour(date: LocalDate, hour: Int): Int = hourly[key(date, hour)] ?: 0

    fun day(date: LocalDate): Int = (0..23).sumOf { hour(date, it) }

    /** Daily totals for the [days] days ending on [today], oldest first. */
    fun lastDays(today: LocalDate, days: Int): List<Pair<LocalDate, Int>> =
        (days - 1 downTo 0).map { today.minusDays(it.toLong()).let { d -> d to day(d) } }

    /** Drops hours older than [keepDays] days. */
    fun prune(today: LocalDate, keepDays: Long = 90) {
        val cutoff = key(today.minusDays(keepDays), 0)
        hourly.keys.removeAll { it < cutoff }
    }

    companion object {
        private val dayFmt = DateTimeFormatter.ISO_LOCAL_DATE
        fun key(date: LocalDate, hour: Int) = date.format(dayFmt) + "T" + "%02d".format(Locale.US, hour)
    }
}

object StepMath {
    /** Stride length estimated from height (a common walking rule of thumb: 41.5% of height). */
    fun strideMeters(heightCm: Int): Double = heightCm * 0.415 / 100.0

    fun km(steps: Int, heightCm: Int): Double = steps * strideMeters(heightCm) / 1000.0

    fun kmText(steps: Int, heightCm: Int): String = "%.2f 公里".format(Locale.US, km(steps, heightCm))

    fun stepsText(steps: Int): String = "%,d".format(Locale.US, steps)
}
