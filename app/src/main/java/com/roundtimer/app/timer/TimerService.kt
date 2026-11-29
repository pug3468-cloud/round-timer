package com.roundtimer.app.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.roundtimer.app.MainActivity
import com.roundtimer.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground service that owns the running workout, so it keeps counting, beeping and
 * vibrating with the screen off or another app open. The UI only observes [state] and
 * sends commands.
 */
class TimerService : Service() {

    companion object {
        private const val ACTION_START = "start"
        private const val ACTION_PAUSE = "pause"
        private const val ACTION_RESUME = "resume"
        private const val ACTION_RESTART_ROUND = "restart_round"
        private const val ACTION_STOP = "stop"
        private const val EXTRA_ROUNDS = "rounds"
        private const val EXTRA_WORK = "work"
        private const val EXTRA_REST = "rest"
        private const val CHANNEL_ID = "workout"
        private const val NOTIFICATION_ID = 1
        private const val TICK_MS = 100L

        private val _state = MutableStateFlow(TimerSnapshot.Idle)
        val state: StateFlow<TimerSnapshot> = _state.asStateFlow()

        /** Set by MainActivity; the floating timer only shows while the app itself is not visible. */
        @Volatile
        var appVisible = false

        private const val PREFS = "round_timer"
        private const val KEY_OVERLAY = "overlay_enabled"

        fun isOverlayEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_OVERLAY, true)

        fun setOverlayEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_OVERLAY, enabled).apply()
        }

        fun start(context: Context, config: TimerConfig) {
            val intent = Intent(context, TimerService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_ROUNDS, config.rounds)
                .putExtra(EXTRA_WORK, config.workSec)
                .putExtra(EXTRA_REST, config.restSec)
            ContextCompat.startForegroundService(context, intent)
        }

        fun pause(context: Context) = send(context, ACTION_PAUSE)
        fun resume(context: Context) = send(context, ACTION_RESUME)
        fun restartRound(context: Context) = send(context, ACTION_RESTART_ROUND)

        fun stop(context: Context) {
            if (_state.value.phase == Phase.DONE || _state.value.phase == Phase.IDLE) {
                _state.value = TimerSnapshot.Idle
            }
            send(context, ACTION_STOP)
        }

        private fun send(context: Context, action: String) {
            context.startService(Intent(context, TimerService::class.java).setAction(action))
        }
    }

    private val engine = TimerEngine()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var alerts: Alerts
    private lateinit var floating: FloatingTimer
    private var overlayEnabled = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastNotificationKey = ""

    private val ticker = object : Runnable {
        override fun run() {
            step()
            // Keeps running while paused too, so the floating timer follows the app's visibility.
            if (engine.isActive) handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        alerts = Alerts(this)
        floating = FloatingTimer(this)
        val channel = NotificationChannel(CHANNEL_ID, "訓練計時", NotificationManager.IMPORTANCE_LOW)
        channel.setShowBadge(false)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val now = SystemClock.elapsedRealtime()
        when (intent?.action) {
            ACTION_START -> {
                val config = TimerConfig(
                    rounds = intent.getIntExtra(EXTRA_ROUNDS, 1),
                    workSec = intent.getIntExtra(EXTRA_WORK, 60),
                    restSec = intent.getIntExtra(EXTRA_REST, 0),
                )
                handler.removeCallbacksAndMessages(null)
                lastNotificationKey = ""
                overlayEnabled = isOverlayEnabled(this)
                val events = engine.start(config, now)
                goForeground(now)
                acquireWakeLock()
                events.forEach(alerts::play)
                startTicking()
            }
            ACTION_PAUSE -> {
                engine.pause(now)
                publish(now)
            }
            ACTION_RESUME -> {
                engine.resume(now).forEach(alerts::play)
                startTicking()
            }
            ACTION_RESTART_ROUND -> {
                engine.restartRound(now).forEach(alerts::play)
                startTicking()
            }
            ACTION_STOP -> {
                stopWorkout()
                return START_NOT_STICKY
            }
        }
        if (!engine.isActive && engine.phase != Phase.DONE) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        floating.hide()
        alerts.release()
        releaseWakeLock()
        if (engine.isActive) _state.value = TimerSnapshot.Idle
        super.onDestroy()
    }

    private fun startTicking() {
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private fun step() {
        val now = SystemClock.elapsedRealtime()
        engine.tick(now).forEach(alerts::play)
        publish(now)
        if (engine.phase == Phase.DONE) onFinished()
    }

    private fun publish(now: Long) {
        val snap = engine.snapshot(now)
        _state.value = snap
        if (engine.isActive && overlayEnabled && !appVisible) floating.update(snap) else floating.hide()
        val key = "${snap.phase}/${snap.round}/${snap.secondsLeft}/${snap.paused}"
        if (engine.isActive && key != lastNotificationKey) {
            lastNotificationKey = key
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(snap))
        }
    }

    private fun onFinished() {
        handler.removeCallbacks(ticker)
        floating.hide()
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        // Let the finish beep play out before the service goes away.
        handler.postDelayed({ if (!engine.isActive) stopSelf() }, 3000)
    }

    private fun stopWorkout() {
        handler.removeCallbacksAndMessages(null)
        engine.stop()
        floating.hide()
        _state.value = TimerSnapshot.Idle
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun goForeground(now: Long) {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(engine.snapshot(now)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
    }

    private fun buildNotification(s: TimerSnapshot): Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = "第 ${s.round} / ${s.totalRounds} 回合 · ${phaseLabel(s.phase)}" +
            if (s.paused) "（已暫停）" else ""
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(formatClock(s.secondsLeft))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (engine.isActive) {
            val (label, action) = if (s.paused) "繼續" to ACTION_RESUME else "暫停" to ACTION_PAUSE
            val pi = PendingIntent.getService(
                this, action.hashCode(),
                Intent(this, TimerService::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            builder.addAction(0, label, pi)
        }
        return builder.build()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RoundTimer:workout")
            .apply { acquire(4 * 60 * 60 * 1000L) }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }
}

fun phaseLabel(p: Phase): String = when (p) {
    Phase.PREP -> "準備"
    Phase.WORK -> "訓練"
    Phase.REST -> "休息"
    Phase.DONE -> "完成"
    Phase.IDLE -> ""
}

fun formatClock(totalSec: Int): String = "%d:%02d".format(totalSec / 60, totalSec % 60)
