package com.roundtimer.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import com.roundtimer.app.timer.Phase
import com.roundtimer.app.timer.PresetStore
import com.roundtimer.app.timer.TimerService
import com.roundtimer.app.ui.DoneScreen
import com.roundtimer.app.ui.RoundTimerTheme
import com.roundtimer.app.ui.RunningScreen
import com.roundtimer.app.ui.SetupScreen

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        TimerService.appVisible = true
    }

    override fun onStop() {
        TimerService.appVisible = false
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = PresetStore(this)
        val ctx = this
        setContent {
            RoundTimerTheme {
                val state by TimerService.state.collectAsState()
                KeepScreenOn(state.phase == Phase.PREP || state.phase == Phase.WORK || state.phase == Phase.REST)
                AskForNotifications()
                when (state.phase) {
                    Phase.IDLE -> SetupScreen(
                        store = store,
                        onStart = { config ->
                            store.saveLast(config)
                            TimerService.start(ctx, config)
                        },
                    )
                    Phase.DONE -> DoneScreen(state, onBack = { TimerService.stop(ctx) })
                    else -> RunningScreen(
                        state = state,
                        onPause = { TimerService.pause(ctx) },
                        onResume = { TimerService.resume(ctx) },
                        onRestartRound = { TimerService.restartRound(ctx) },
                        onStop = { TimerService.stop(ctx) },
                    )
                }
            }
        }
    }
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

/** Android 13+ needs permission to show the workout notification. */
@Composable
private fun AskForNotifications() {
    if (Build.VERSION.SDK_INT < 33) return
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}
