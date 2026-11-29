package com.roundtimer.app.steps

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Uses Google's activity recognition to notice when the phone is riding in a vehicle
 * (bus, train, car) or on a bike/scooter, and pauses step counting for that time, so a
 * bumpy commute does not turn into steps.
 */
object CommuteDetector {
    private val rides = listOf(DetectedActivity.IN_VEHICLE, DetectedActivity.ON_BICYCLE)

    @SuppressLint("MissingPermission") // checked by StepSensor.hasPermission
    fun register(context: Context) {
        if (!StepSensor.hasPermission(context)) return
        val transitions = rides.flatMap { type ->
            listOf(ActivityTransition.ACTIVITY_TRANSITION_ENTER, ActivityTransition.ACTIVITY_TRANSITION_EXIT).map {
                ActivityTransition.Builder().setActivityType(type).setActivityTransition(it).build()
            }
        }
        runCatching {
            ActivityRecognition.getClient(context)
                .requestActivityTransitionUpdates(ActivityTransitionRequest(transitions), pendingIntent(context))
        }
    }

    private fun pendingIntent(context: Context): PendingIntent {
        // Mutable so Play services can attach the result; the intent is explicit to our receiver.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        return PendingIntent.getBroadcast(context, 9, Intent(context, CommuteReceiver::class.java), flags)
    }
}

class CommuteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = ActivityTransitionResult.extractResult(intent) ?: return
        val last = result.transitionEvents.lastOrNull() ?: return
        val riding = last.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER
        val done = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                StepStore.setInVehicle(context, riding)
                StepWidget.updateAll(context)
            } finally {
                done.finish()
            }
        }
    }
}
