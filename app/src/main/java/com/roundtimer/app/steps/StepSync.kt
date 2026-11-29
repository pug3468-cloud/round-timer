package com.roundtimer.app.steps

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Reads the step counter every 15 minutes in the background and refreshes the home-screen widget. */
class StepWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        CommuteDetector.register(applicationContext) // registrations do not survive a reboot
        StepSensor.readOnce(applicationContext)?.let { StepStore.record(applicationContext, it) }
        StepWidget.updateAll(applicationContext)
        return Result.success()
    }
}

object StepSync {
    fun schedule(context: Context) {
        CommuteDetector.register(context)
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "step_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<StepWorker>(15, TimeUnit.MINUTES).build(),
        )
    }

    fun now(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "step_sync_now",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<StepWorker>().build(),
        )
    }
}
