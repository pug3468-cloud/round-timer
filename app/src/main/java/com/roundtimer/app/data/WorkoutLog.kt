package com.roundtimer.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** One saved workout. [durationSec] is the round and rest time (the 3 s lead-in is not counted). */
data class WorkoutEntry(
    val activity: String,
    val endedAt: Long,
    val durationSec: Int,
    val rounds: Int,
    val workSec: Int,
    val restSec: Int,
)

enum class StatsPeriod(val label: String, val sentence: String) {
    WEEK("本週", "你這週"),
    MONTH("本月", "你這個月"),
    THREE_MONTHS("近 3 個月", "你近 3 個月"),
    SIX_MONTHS("近 6 個月", "你近 6 個月"),
    YEAR("近 12 個月", "你近 12 個月");

    /** Start of the period in epoch millis. Weeks start on Monday. */
    fun startMillis(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val start: LocalDate = when (this) {
            WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            MONTH -> today.withDayOfMonth(1)
            THREE_MONTHS -> today.withDayOfMonth(1).minusMonths(2)
            SIX_MONTHS -> today.withDayOfMonth(1).minusMonths(5)
            YEAR -> today.withDayOfMonth(1).minusMonths(11)
        }
        return start.atStartOfDay(zone).toInstant().toEpochMilli()
    }
}

data class ActivityTotal(val activity: String, val totalSec: Int, val sessions: Int)

object Stats {
    /** Total time per activity since [from], largest first. */
    fun totals(entries: List<WorkoutEntry>, from: Long): List<ActivityTotal> =
        entries.filter { it.endedAt >= from }
            .groupBy { it.activity }
            .map { (name, list) -> ActivityTotal(name, list.sumOf { it.durationSec }, list.size) }
            .sortedByDescending { it.totalSec }

    /** "1 小時 5 分鐘" / "45 分鐘"; under a minute rounds up to 1. */
    fun minutesText(totalSec: Int): String {
        val min = (totalSec + 59) / 60
        return if (min >= 60) "${min / 60} 小時 ${min % 60} 分鐘" else "$min 分鐘"
    }
}

class WorkoutLog(context: Context) {
    private val prefs = context.getSharedPreferences("workout_log", Context.MODE_PRIVATE)

    fun all(): List<WorkoutEntry> {
        val raw = prefs.getString("entries", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                WorkoutEntry(
                    activity = o.getString("activity"),
                    endedAt = o.getLong("endedAt"),
                    durationSec = o.getInt("durationSec"),
                    rounds = o.optInt("rounds"),
                    workSec = o.optInt("workSec"),
                    restSec = o.optInt("restSec"),
                )
            }.sortedByDescending { it.endedAt }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun add(entry: WorkoutEntry) = write(all() + entry)

    fun remove(entry: WorkoutEntry) = write(all() - entry)

    private fun write(entries: List<WorkoutEntry>) {
        val arr = JSONArray()
        entries.forEach {
            arr.put(
                JSONObject()
                    .put("activity", it.activity)
                    .put("endedAt", it.endedAt)
                    .put("durationSec", it.durationSec)
                    .put("rounds", it.rounds)
                    .put("workSec", it.workSec)
                    .put("restSec", it.restSec),
            )
        }
        prefs.edit().putString("entries", arr.toString()).apply()
    }
}
