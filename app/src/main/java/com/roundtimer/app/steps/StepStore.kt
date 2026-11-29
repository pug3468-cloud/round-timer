package com.roundtimer.app.steps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.coroutines.resume

/** Persists the [StepBook] and the step settings. Shared by the app, the widget and the background job. */
object StepStore {
    private const val PREFS = "steps"
    private val lock = Any()

    fun record(context: Context, counter: Long): Int = synchronized(lock) {
        val book = load(context)
        val added = book.record(counter, LocalDateTime.now())
        book.prune(LocalDate.now())
        save(context, book)
        prefs(context).edit()
            .putLong("last_read_at", System.currentTimeMillis())
            .putLong("last_raw", counter)
            .apply()
        added
    }

    fun book(context: Context): StepBook = synchronized(lock) { load(context) }

    /** When the sensor last reported, and its raw value; 0 if never. For the status panel. */
    fun lastReadAt(context: Context): Long = prefs(context).getLong("last_read_at", 0)
    fun lastRaw(context: Context): Long = prefs(context).getLong("last_raw", -1)

    fun heightCm(context: Context): Int = prefs(context).getInt("height_cm", 175)
    fun setHeightCm(context: Context, v: Int) = prefs(context).edit().putInt("height_cm", v).apply()
    fun goal(context: Context): Int = prefs(context).getInt("goal", 10_000)
    fun setGoal(context: Context, v: Int) = prefs(context).edit().putInt("goal", v).apply()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun load(context: Context): StepBook {
        val raw = prefs(context).getString("book", null) ?: return StepBook()
        return try {
            val o = JSONObject(raw)
            val h = o.getJSONObject("hourly")
            val map = mutableMapOf<String, Int>()
            h.keys().forEach { k -> map[k] = h.getInt(k) }
            StepBook(map, o.getLong("last"))
        } catch (e: Exception) {
            StepBook()
        }
    }

    private fun save(context: Context, book: StepBook) {
        val h = JSONObject()
        book.hourly.forEach { (k, v) -> h.put(k, v) }
        prefs(context).edit()
            .putString("book", JSONObject().put("last", book.lastCounter).put("hourly", h).toString())
            .apply()
    }
}

object StepSensor {
    fun available(context: Context): Boolean =
        context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 29 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
            PackageManager.PERMISSION_GRANTED

    /** One reading of the cumulative step counter, or null if unavailable. */
    suspend fun readOnce(context: Context): Long? {
        if (!hasPermission(context)) return null
        val sm = context.getSystemService(SensorManager::class.java) ?: return null
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return null
        return withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine { cont ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        sm.unregisterListener(this)
                        if (cont.isActive) cont.resume(event.values[0].toLong())
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                cont.invokeOnCancellation { sm.unregisterListener(listener) }
            }
        }
    }

    fun hasDetector(context: Context): Boolean =
        context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null

    /** Fires once per detected step, right away. Used only to show that walking is being picked up. */
    fun listenDetector(context: Context, onStep: () -> Unit): () -> Unit {
        if (!hasPermission(context)) return {}
        val sm = context.getSystemService(SensorManager::class.java) ?: return {}
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) ?: return {}
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) = onStep()
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_FASTEST, 0)
        return { sm.unregisterListener(listener) }
    }

    /** Live readings while the steps screen is open. Returns a function that stops listening. */
    fun listen(context: Context, onReading: (Long) -> Unit): () -> Unit {
        if (!hasPermission(context)) return {}
        val sm = context.getSystemService(SensorManager::class.java) ?: return {}
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return {}
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) = onReading(event.values[0].toLong())
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        // Max report latency 0 asks the phone not to batch readings (some phones still do).
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_FASTEST, 0)
        return { sm.unregisterListener(listener) }
    }
}
