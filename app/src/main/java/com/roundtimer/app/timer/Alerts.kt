package com.roundtimer.app.timer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Cues for timer events. Round start, rest start, the 10-second warning and the finish
 * are spoken in English, each with its own tone and vibration pattern so they can be told
 * apart without looking. The 3-2-1 countdown stays a short beep. Everything plays on the
 * alarm stream, so it sounds in silent mode and follows the alarm volume.
 */
class Alerts(context: Context) {
    private val handler = Handler(Looper.getMainLooper())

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

    private var voiceReady = false
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) return@TextToSpeech
            val engine = tts ?: return@TextToSpeech
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            engine.setSpeechRate(1.1f)
            voiceReady = listOf(Locale.US, Locale.UK, Locale.ENGLISH)
                .any { engine.setLanguage(it) >= TextToSpeech.LANG_AVAILABLE }
        }
    }

    fun play(event: TimerEvent) {
        when (event) {
            is TimerEvent.Countdown -> {
                beep(ToneGenerator.TONE_PROP_BEEP, 150)
                vibrate(longArrayOf(0, 80))
            }
            is TimerEvent.WorkStart -> {
                // Bright double beep, then the voice.
                beep(ToneGenerator.TONE_PROP_ACK, 300)
                vibrate(longArrayOf(0, 600))
                speak(if (event.lastRound) "Final round. Go!" else "Round ${event.round}. Go!", delayMs = 350)
            }
            TimerEvent.RestStart -> {
                // Lower, longer tone than the round start.
                beep(ToneGenerator.TONE_DTMF_0, 600)
                vibrate(longArrayOf(0, 150, 120, 150))
                speak("Rest", delayMs = 650)
            }
            is TimerEvent.TenSecondWarning -> {
                beep(ToneGenerator.TONE_PROP_BEEP2, 300)
                vibrate(longArrayOf(0, 80, 100, 80, 100, 80))
                speak(if (event.phase == Phase.REST) "Ten seconds. Get ready." else "Last ten seconds!", delayMs = 350)
            }
            TimerEvent.Finished -> {
                beep(ToneGenerator.TONE_PROP_ACK, 300)
                vibrate(longArrayOf(0, 400, 150, 400, 150, 700))
                speak("Workout complete. Great job!", delayMs = 350)
            }
        }
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        tts?.shutdown()
        tts = null
        tone?.release()
    }

    private fun speak(text: String, delayMs: Long) {
        handler.postDelayed({
            val engine = tts
            if (voiceReady && engine != null) {
                val params = Bundle().apply {
                    putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM)
                }
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, text)
            }
        }, delayMs)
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
