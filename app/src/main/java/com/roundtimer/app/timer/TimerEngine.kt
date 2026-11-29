package com.roundtimer.app.timer

data class TimerConfig(val rounds: Int, val workSec: Int, val restSec: Int) {
    val workMs: Long get() = workSec * 1000L
    val restMs: Long get() = restSec * 1000L

    /** Whole workout length in seconds, including the 3 s lead-in. */
    val totalSec: Int get() = 3 + rounds * workSec + (rounds - 1).coerceAtLeast(0) * restSec
}

enum class Phase { IDLE, PREP, WORK, REST, DONE }

sealed interface TimerEvent {
    /** Fired as the displayed seconds reach 3, 2 and 1. */
    data class Countdown(val secondsLeft: Int) : TimerEvent
    data class TenSecondWarning(val phase: Phase) : TimerEvent
    data class WorkStart(val round: Int, val lastRound: Boolean) : TimerEvent
    data object RestStart : TimerEvent
    data object Finished : TimerEvent
}

data class TimerSnapshot(
    val phase: Phase,
    val round: Int,
    val totalRounds: Int,
    val remainingMs: Long,
    val phaseTotalMs: Long,
    val paused: Boolean,
    /** During PREP: the phase that starts when the lead-in ends. */
    val upNext: Phase?,
    val config: TimerConfig,
) {
    val secondsLeft: Int get() = ceilSeconds(remainingMs)

    companion object {
        val Idle = TimerSnapshot(Phase.IDLE, 0, 0, 0, 0, false, null, TimerConfig(1, 60, 0))
    }
}

fun ceilSeconds(ms: Long): Int = ((ms.coerceAtLeast(0) + 999) / 1000).toInt()

/**
 * Pure workout state machine. Time is passed in (elapsed-realtime millis), so it can be
 * unit-tested and never drifts: each phase ends at an absolute timestamp, and the next
 * phase starts from that timestamp rather than from when the tick happened to run.
 *
 * Every start, resume and round restart goes through a 3 s PREP lead-in first.
 */
class TimerEngine(private val prepMs: Long = 3_000L) {
    var config = TimerConfig(1, 60, 0)
        private set
    var phase = Phase.IDLE
        private set
    var round = 0
        private set
    var paused = false
        private set

    private var endAt = 0L
    private var phaseTotal = 0L
    private var pausedRemaining = 0L
    private var nextPhase = Phase.WORK
    private var nextRemaining = 0L
    private var lastSecond = Int.MAX_VALUE

    val isActive: Boolean get() = phase == Phase.PREP || phase == Phase.WORK || phase == Phase.REST

    fun start(config: TimerConfig, now: Long): List<TimerEvent> {
        this.config = config
        round = 1
        paused = false
        return beginPrep(Phase.WORK, config.workMs, now)
    }

    fun pause(now: Long) {
        if (!isActive || paused) return
        pausedRemaining = (endAt - now).coerceAtLeast(0)
        paused = true
    }

    /** Continue where it was paused, after a fresh 3 s lead-in. */
    fun resume(now: Long): List<TimerEvent> {
        if (!paused) return emptyList()
        paused = false
        return if (phase == Phase.PREP) beginPrep(nextPhase, nextRemaining, now)
        else beginPrep(phase, pausedRemaining, now)
    }

    /** Restart the current phase (not the whole workout) from full length, after a 3 s lead-in. */
    fun restartRound(now: Long): List<TimerEvent> {
        if (!paused) return emptyList()
        paused = false
        val target = if (phase == Phase.PREP) nextPhase else phase
        return beginPrep(target, fullLength(target), now)
    }

    fun stop() {
        phase = Phase.IDLE
        round = 0
        paused = false
    }

    fun tick(now: Long): List<TimerEvent> {
        if (!isActive || paused) return emptyList()
        val events = mutableListOf<TimerEvent>()
        while (isActive && now >= endAt) {
            val boundary = endAt
            when (phase) {
                Phase.PREP -> {
                    enterPhase(nextPhase, fullLength(nextPhase), nextRemaining, boundary)
                    events += if (nextPhase == Phase.REST) TimerEvent.RestStart else workStart()
                }
                Phase.WORK -> when {
                    round >= config.rounds -> {
                        phase = Phase.DONE
                        events += TimerEvent.Finished
                    }
                    config.restMs > 0 -> {
                        enterPhase(Phase.REST, config.restMs, config.restMs, boundary)
                        events += TimerEvent.RestStart
                    }
                    else -> {
                        round++
                        enterPhase(Phase.WORK, config.workMs, config.workMs, boundary)
                        events += workStart()
                    }
                }
                Phase.REST -> {
                    round++
                    enterPhase(Phase.WORK, config.workMs, config.workMs, boundary)
                    events += workStart()
                }
                else -> Unit
            }
        }
        if (isActive) {
            val sec = ceilSeconds(endAt - now)
            if (sec != lastSecond) {
                if (sec in 1..3) events += TimerEvent.Countdown(sec)
                if (sec == 10 && (phase == Phase.WORK || phase == Phase.REST) && phaseTotal > 15_000) {
                    events += TimerEvent.TenSecondWarning(phase)
                }
                lastSecond = sec
            }
        }
        return events
    }

    fun snapshot(now: Long): TimerSnapshot {
        val remaining = when {
            !isActive -> 0L
            paused -> pausedRemaining
            else -> (endAt - now).coerceAtLeast(0)
        }
        return TimerSnapshot(
            phase = phase,
            round = round,
            totalRounds = config.rounds,
            remainingMs = remaining,
            phaseTotalMs = phaseTotal,
            paused = paused,
            upNext = if (phase == Phase.PREP) nextPhase else null,
            config = config,
        )
    }

    private fun workStart() = TimerEvent.WorkStart(round, lastRound = round >= config.rounds)

    private fun beginPrep(target: Phase, remaining: Long, now: Long): List<TimerEvent> {
        nextPhase = target
        nextRemaining = remaining
        enterPhase(Phase.PREP, prepMs, prepMs, now)
        return tick(now)
    }

    private fun enterPhase(p: Phase, total: Long, remaining: Long, startAt: Long) {
        phase = p
        phaseTotal = total
        endAt = startAt + remaining
        lastSecond = Int.MAX_VALUE
    }

    private fun fullLength(p: Phase): Long = when (p) {
        Phase.WORK -> config.workMs
        Phase.REST -> config.restMs
        Phase.PREP -> prepMs
        else -> 0L
    }
}
