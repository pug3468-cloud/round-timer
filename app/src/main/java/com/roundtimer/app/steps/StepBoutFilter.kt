package com.roundtimer.app.steps

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Turns raw "a step happened" events into counted steps the way dedicated pedometers do:
 * a step only counts once it is part of a walking bout, meaning at least [minBout] steps in
 * a row, each 0.25–2 s apart, with a steady rhythm. Shaking the phone (too fast, or too
 * short and irregular) and scattered jolts (a bus over bumps) never form a bout, so they
 * are dropped. When a bout is confirmed, its first steps are credited all at once.
 */
class StepBoutFilter(
    private val minBout: Int = 10,
    private val minIntervalMs: Long = 250,
    private val maxIntervalMs: Long = 2000,
    private val maxVariation: Double = 0.35,
) {
    private val pending = ArrayList<Long>()
    private var inBout = false
    private var lastStep = -1L
    private var boutInterval = 0.0

    /** Feeds one detected step at [timeMs]; returns how many steps to count now. */
    fun onStep(timeMs: Long): Int {
        val gap = if (lastStep < 0) -1L else timeMs - lastStep
        lastStep = timeMs

        if (inBout) {
            // Stay in the bout while the rhythm holds (within half to double the bout's pace).
            if (gap in minIntervalMs..maxIntervalMs && gap > boutInterval * 0.5 && gap < boutInterval * 2.0) {
                boutInterval = boutInterval * 0.8 + gap * 0.2
                return 1
            }
            inBout = false
            pending.clear()
            pending.add(timeMs)
            return 0
        }

        if (gap !in minIntervalMs..maxIntervalMs) {
            // Too fast (shaking) or a long pause: start over from this step.
            pending.clear()
        }
        pending.add(timeMs)
        if (pending.size < minBout) return 0

        val intervals = pending.zipWithNext { a, b -> (b - a).toDouble() }
        val mean = intervals.average()
        val sd = sqrt(intervals.sumOf { (it - mean) * (it - mean) } / intervals.size)
        if (sd / mean <= maxVariation) {
            inBout = true
            boutInterval = mean
            val credited = pending.size
            pending.clear()
            return credited
        }
        // Not steady yet: keep a sliding window of the latest steps.
        pending.removeAt(0)
        return 0
    }

    fun reset() {
        pending.clear()
        inBout = false
        lastStep = -1
    }

    companion object {
        /**
         * Upper bound on believable steps between two counter readings [elapsedMs] apart:
         * about 3.5 steps a second (a fast sprint), plus a little slack.
         */
        fun maxPlausible(elapsedMs: Long): Long = (abs(elapsedMs) / 1000.0 * 3.5).toLong() + 20
    }
}
