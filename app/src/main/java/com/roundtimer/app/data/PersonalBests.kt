package com.roundtimer.app.data

import android.content.Context
import org.json.JSONObject

/** A standard distance people commonly race or test over, in meters. */
data class PbDistance(val key: String, val label: String, val meters: Int)

enum class PbSport(val label: String, val emoji: String, val distances: List<PbDistance>) {
    RUNNING(
        "跑步", "🏃",
        listOf(
            PbDistance("run_1k", "1 公里", 1000),
            PbDistance("run_mile", "1 英里", 1609),
            PbDistance("run_5k", "5 公里", 5000),
            PbDistance("run_10k", "10 公里", 10000),
            PbDistance("run_half", "半程馬拉松", 21097),
            PbDistance("run_full", "全程馬拉松", 42195),
        ),
    ),
    ROWING(
        "划船機", "🚣",
        listOf(
            PbDistance("row_500", "500 公尺", 500),
            PbDistance("row_1k", "1000 公尺", 1000),
            PbDistance("row_2k", "2000 公尺", 2000),
            PbDistance("row_5k", "5000 公尺", 5000),
            PbDistance("row_6k", "6000 公尺", 6000),
            PbDistance("row_10k", "10000 公尺", 10000),
            PbDistance("row_half", "半馬 21097 公尺", 21097),
        ),
    ),
    CYCLING(
        "腳踏車", "🚴",
        listOf(
            PbDistance("bike_5k", "5 公里", 5000),
            PbDistance("bike_10k", "10 公里", 10000),
            PbDistance("bike_20k", "20 公里", 20000),
            PbDistance("bike_40k", "40 公里", 40000),
            PbDistance("bike_100k", "100 公里", 100000),
        ),
    );

    /** Pace shown next to a time: min/km for running, /500 m for rowing, km/h for cycling. */
    fun paceText(meters: Int, totalSec: Int): String {
        if (totalSec <= 0) return ""
        return when (this) {
            RUNNING -> "配速 ${PbFormat.clock(Math.round(totalSec * 1000.0 / meters).toInt())} /公里"
            ROWING -> "配速 ${PbFormat.clock(Math.round(totalSec * 500.0 / meters).toInt())} /500m"
            CYCLING -> "均速 %.1f 公里/小時".format(meters / 1000.0 / (totalSec / 3600.0))
        }
    }
}

data class PbRecord(val totalSec: Int, val date: Long)

object PbFormat {
    /** 75 → "1:15", 3725 → "1:02:05". */
    fun clock(totalSec: Int): String {
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}

class PersonalBests(context: Context) {
    private val prefs = context.getSharedPreferences("personal_bests", Context.MODE_PRIVATE)

    fun get(key: String): PbRecord? {
        val raw = prefs.getString(key, null) ?: return null
        return try {
            val o = JSONObject(raw)
            PbRecord(o.getInt("sec"), o.getLong("date"))
        } catch (e: Exception) {
            null
        }
    }

    fun set(key: String, record: PbRecord) {
        prefs.edit().putString(key, JSONObject().put("sec", record.totalSec).put("date", record.date).toString()).apply()
    }

    fun clear(key: String) {
        prefs.edit().remove(key).apply()
    }
}
