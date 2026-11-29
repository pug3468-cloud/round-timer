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

    private val defaults = listOf(
        Preset("空拳", TimerConfig(rounds = 5, workSec = 180, restSec = 60)),
        Preset("AMRAP 30秒", TimerConfig(rounds = 8, workSec = 30, restSec = 30)),
    )
}
