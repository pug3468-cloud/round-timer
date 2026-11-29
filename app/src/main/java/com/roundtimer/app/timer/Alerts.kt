package com.roundtimer.app.timer

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Beeps and vibration for timer events. Uses the alarm stream so it still sounds in silent mode. */
class Alerts(context: Context) {
    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME)
    } catch (e: RuntimeException) {
        null
    }

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }

    fun play(event: TimerEvent) {
        when (event) {
            is TimerEvent.Countdown -> {
                beep(ToneGenerator.TONE_PROP_BEEP, 150)
                vibrate(longArrayOf(0, 80))
            }
            TimerEvent.TenSecondWarning -> {
                beep(ToneGenerator.TONE_PROP_BEEP2, 400)
                vibrate(longArrayOf(0, 80, 120, 80))
            }
            TimerEvent.WorkStart -> {
                beep(ToneGenerator.TONE_CDMA_HIGH_L, 700)
                vibrate(longArrayOf(0, 500))
            }
            TimerEvent.RestStart -> {
                beep(ToneGenerator.TONE_CDMA_LOW_L, 700)
                vibrate(longArrayOf(0, 500))
            }
            TimerEvent.Finished -> {
                beep(ToneGenerator.TONE_CDMA_HIGH_L, 1500)
                vibrate(longArrayOf(0, 400, 150, 400, 150, 700))
            }
        }
    }

    fun release() {
        tone?.release()
    }

    private fun beep(type: Int, durationMs: Int) {
        tone?.startTone(type, durationMs)
    }

    private fun vibrate(pattern: LongArray) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        v.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }
}
