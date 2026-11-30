package com.roundtimer.app

import android.Manifest
import android.content.Intent
import android.os.Build
import com.roundtimer.app.steps.StepSensor
import com.roundtimer.app.steps.StepSync
import com.roundtimer.app.steps.StepWidget
import com.roundtimer.app.ui.StepsScreen
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.sp
import com.roundtimer.app.data.Activities
import com.roundtimer.app.data.ActivityType
import com.roundtimer.app.data.PersonalBests
import com.roundtimer.app.data.WorkoutEntry
import com.roundtimer.app.data.WorkoutLog
import com.roundtimer.app.timer.Phase
import com.roundtimer.app.timer.PresetStore
import com.roundtimer.app.timer.TimerService
import com.roundtimer.app.ui.ClaudeColors
import com.roundtimer.app.ui.DoneScreen
import com.roundtimer.app.ui.HomeScreen
import com.roundtimer.app.ui.PbScreen
import com.roundtimer.app.ui.RoundTimerTheme
import com.roundtimer.app.ui.RunningScreen
import com.roundtimer.app.ui.SetupScreen
import com.roundtimer.app.ui.ShareScreen
import com.roundtimer.app.ui.StatsScreen

class MainActivity : ComponentActivity() {
    /** Set when opened from the step widget, so the steps tab is shown. */
    private val openSteps = mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getStringExtra(StepWidget.EXTRA_OPEN) == StepWidget.OPEN_STEPS) openSteps.value = true
    }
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
        val log = WorkoutLog(this)
        val pbs = PersonalBests(this)
        val ctx = this
        if (intent?.getStringExtra(StepWidget.EXTRA_OPEN) == StepWidget.OPEN_STEPS) openSteps.value = true
        if (StepSensor.hasPermission(this)) StepSync.schedule(this)
        setContent {
            RoundTimerTheme {
                val state by TimerService.state.collectAsState()
                KeepScreenOn(state.phase == Phase.PREP || state.phase == Phase.WORK || state.phase == Phase.REST)
                AskForNotifications()
                when (state.phase) {
                    Phase.IDLE -> MainTabs(store, log, pbs, openSteps.value) { openSteps.value = false }
                    Phase.DONE -> DoneScreen(
                        state = state,
                        activity = store.currentActivity,
                        onSave = {
                            val c = state.config
                            log.add(
                                WorkoutEntry(
                                    activity = store.currentActivity,
                                    endedAt = System.currentTimeMillis(),
                                    durationSec = c.totalSec - 3,
                                    rounds = c.rounds,
                                    workSec = c.workSec,
                                    restSec = c.restSec,
                                ),
                            )
                            TimerService.stop(ctx)
                        },
                        onSkip = { TimerService.stop(ctx) },
                    )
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

private enum class Tab(val label: String, val icon: String) {
    TRAIN("訓練", "⏱"),
    STATS("紀錄", "📊"),
    STEPS("計步", "👣"),
    PB("PB", "🏆"),
}

@Composable
private fun MainTabs(
    store: PresetStore,
    log: WorkoutLog,
    pbs: PersonalBests,
    openSteps: Boolean,
    onOpenedSteps: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.TRAIN) }
    LaunchedEffect(openSteps) {
        if (openSteps) {
            tab = Tab.STEPS
            onOpenedSteps()
        }
    }
    var pickedId by rememberSaveable { mutableStateOf<String?>(null) }
    var pickedLabel by rememberSaveable { mutableStateOf("") }
    val ctx = LocalView.current.context
    var sharing by rememberSaveable { mutableStateOf(false) }

    if (tab == Tab.TRAIN && sharing) {
        BackHandler { sharing = false }
        Box(Modifier.fillMaxSize().systemBarsPadding()) {
            ShareScreen(onBack = { sharing = false }, onHide = { sharing = false })
        }
        return
    }

    if (tab == Tab.TRAIN && pickedId != null) {
        val activity = Activities.builtIn.firstOrNull { it.id == pickedId } ?: Activities.other(pickedLabel)
        SetupScreen(
            store = store,
            activity = activity,
            onBack = { pickedId = null },
            onStart = { config ->
                store.saveLast(config)
                store.currentActivity = activity.label
                TimerService.start(ctx, config)
            },
        )
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding(),
    ) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                Tab.TRAIN -> HomeScreen(lastCustom = store.lastCustomActivity, onShare = { sharing = true }) { a: ActivityType ->
                    if (a.id == Activities.OTHER_ID) store.lastCustomActivity = a.label
                    pickedId = a.id
                    pickedLabel = a.label
                }
                Tab.STATS -> StatsScreen(log)
                Tab.STEPS -> StepsScreen()
                Tab.PB -> PbScreen(pbs)
            }
        }
        NavigationBar(containerColor = ClaudeColors.Surface) {
            Tab.entries.forEach { t ->
                NavigationBarItem(
                    selected = t == tab,
                    onClick = { tab = t },
                    icon = { Text(t.icon, fontSize = 22.sp) },
                    label = { Text(t.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedTextColor = ClaudeColors.Ink,
                        unselectedTextColor = ClaudeColors.InkMuted,
                        indicatorColor = ClaudeColors.Accent.copy(alpha = 0.18f),
                    ),
                )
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
