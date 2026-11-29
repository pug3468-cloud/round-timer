package com.roundtimer.app.timer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.roundtimer.app.MainActivity
import kotlin.math.abs

/**
 * Small draggable countdown that floats over other apps (e.g. a heart-rate screen).
 * Its color tells the phase at a glance: orange = round, blue = rest, dark = get ready,
 * grey = paused. Tap it to open the app.
 */
class FloatingTimer(private val context: Context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val prefs = context.getSharedPreferences("round_timer", Context.MODE_PRIVATE)
    private val density = context.resources.displayMetrics.density

    private var root: LinearLayout? = null
    private lateinit var phaseText: TextView
    private lateinit var timeText: TextView
    private lateinit var roundText: TextView
    private val background = GradientDrawable().apply { cornerRadius = 18 * density }

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = prefs.getInt("overlay_x", (16 * density).toInt())
        y = prefs.getInt("overlay_y", (120 * density).toInt())
    }

    val isShowing: Boolean get() = root != null

    fun update(s: TimerSnapshot) {
        if (root == null) {
            if (!Settings.canDrawOverlays(context)) return
            create()
        }
        val color = when {
            s.paused -> 0xFF6B6A65.toInt()
            s.phase == Phase.WORK -> 0xFFD97757.toInt()
            s.phase == Phase.REST -> 0xFF5B7FA6.toInt()
            else -> 0xFF30302E.toInt()
        }
        background.setColor(color)
        phaseText.text = if (s.paused) "暫停" else phaseLabel(s.phase)
        timeText.text = if (s.phase == Phase.PREP) s.secondsLeft.toString() else formatClock(s.secondsLeft)
        roundText.text = if (s.phase == Phase.REST) {
            "下一回合 ${s.round + 1}/${s.totalRounds}"
        } else {
            "第 ${s.round}/${s.totalRounds} 回合"
        }
    }

    fun hide() {
        root?.let { runCatching { wm.removeView(it) } }
        root = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun create() {
        fun label(sizeSp: Float, bold: Boolean) = TextView(context).apply {
            setTextColor(0xFFFAF9F5.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            gravity = Gravity.CENTER
            if (bold) typeface = Typeface.DEFAULT_BOLD
            fontFeatureSettings = "tnum"
        }
        phaseText = label(18f, true)
        timeText = label(34f, true)
        roundText = label(13f, false)
        val pad = (12 * density).toInt()
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(pad + pad / 2, pad / 2, pad + pad / 2, pad / 2)
            background = this@FloatingTimer.background
            elevation = 8 * density
            addView(phaseText)
            addView(timeText)
            addView(roundText)
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false
        val slop = 10 * density
        layout.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY
                    startX = params.x; startY = params.y
                    dragged = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (abs(dx) > slop || abs(dy) > slop) dragged = true
                    if (dragged) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        runCatching { wm.updateViewLayout(v, params) }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (dragged) {
                        prefs.edit().putInt("overlay_x", params.x).putInt("overlay_y", params.y).apply()
                    } else {
                        context.startActivity(
                            Intent(context, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        )
                    }
                }
            }
            true
        }
        wm.addView(layout, params)
        root = layout
    }
}
