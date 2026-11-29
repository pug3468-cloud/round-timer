package com.roundtimer.app.timer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Preset(val name: String, val config: TimerConfig)

class PresetStore(context: Context) {
    private val prefs = context.getSharedPreferences("round_timer", Context.MODE_PRIVATE)

    fun load(): List<Preset> {
        val raw = prefs.getString("presets", null) ?: return defaults
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Preset(
                    o.getString("name"),
                    TimerConfig(o.getInt("rounds"), o.getInt("work"), o.getInt("rest")),
                )
            }
        } catch (e: Exception) {
            defaults
        }
    }

    fun save(presets: List<Preset>) {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(
                JSONObject()
                    .put("name", p.name)
                    .put("rounds", p.config.rounds)
                    .put("work", p.config.workSec)
                    .put("rest", p.config.restSec),
            )
        }
        prefs.edit().putString("presets", arr.toString()).apply()
    }

    fun loadLast(): TimerConfig = TimerConfig(
        rounds = prefs.getInt("last_rounds", 5),
        workSec = prefs.getInt("last_work", 180),
        restSec = prefs.getInt("last_rest", 60),
    )

    fun saveLast(c: TimerConfig) {
        prefs.edit()
            .putInt("last_rounds", c.rounds)
            .putInt("last_work", c.workSec)
            .putInt("last_rest", c.restSec)
            .apply()
    }

    /** The activity the current/last workout is for, so it can be logged when it finishes. */
    var currentActivity: String
        get() = prefs.getString("current_activity", "空拳") ?: "空拳"
        set(value) = prefs.edit().putString("current_activity", value).apply()

    /** Last name typed for "其他". */
    var lastCustomActivity: String
        get() = prefs.getString("last_custom_activity", "") ?: ""
        set(value) = prefs.edit().putString("last_custom_activity", value).apply()

    private val defaults = listOf(
        Preset("空拳", TimerConfig(rounds = 5, workSec = 180, restSec = 60)),
        Preset("AMRAP 30秒", TimerConfig(rounds = 8, workSec = 30, restSec = 30)),
    )
}
