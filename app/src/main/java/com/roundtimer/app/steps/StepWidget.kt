package com.roundtimer.app.steps

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.roundtimer.app.MainActivity
import com.roundtimer.app.R
import java.time.LocalDate

/**
 * Home-screen step widget. Users resize and move it with the launcher's own long-press
 * controls; on Android 12+ it switches between a compact and a detailed layout by size.
 */
class StepWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
        StepSync.schedule(context)
        StepSync.now(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        manager.updateAppWidget(id, views(context))
    }

    companion object {
        const val EXTRA_OPEN = "open"
        const val OPEN_STEPS = "steps"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, StepWidget::class.java))
            if (ids.isEmpty()) return
            val v = views(context)
            ids.forEach { manager.updateAppWidget(it, v) }
        }

        private fun views(context: Context): RemoteViews {
            val steps = StepStore.book(context).day(LocalDate.now())
            val goal = StepStore.goal(context)
            val height = StepStore.heightCm(context)
            val pct = if (goal > 0) (steps * 100 / goal).coerceAtMost(100) else 0
            val open = PendingIntent.getActivity(
                context, 7,
                Intent(context, MainActivity::class.java)
                    .putExtra(EXTRA_OPEN, OPEN_STEPS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

            val small = RemoteViews(context.packageName, R.layout.widget_steps_small).apply {
                setTextViewText(R.id.widget_steps, StepMath.stepsText(steps))
                setOnClickPendingIntent(R.id.widget_root, open)
            }
            val large = RemoteViews(context.packageName, R.layout.widget_steps).apply {
                setTextViewText(R.id.widget_steps, StepMath.stepsText(steps))
                setTextViewText(R.id.widget_detail, "${StepMath.kmText(steps, height)} · 目標 $pct%")
                setProgressBar(R.id.widget_progress, 100, pct, false)
                setOnClickPendingIntent(R.id.widget_root, open)
            }
            return if (Build.VERSION.SDK_INT >= 31) {
                RemoteViews(mapOf(SizeF(60f, 40f) to small, SizeF(150f, 90f) to large))
            } else {
                large
            }
        }
    }
}
