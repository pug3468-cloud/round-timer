package com.roundtimer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import com.roundtimer.app.data.Activities
import com.roundtimer.app.data.Stats
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roundtimer.app.timer.Phase
import com.roundtimer.app.timer.TimerSnapshot
import com.roundtimer.app.timer.formatClock
import com.roundtimer.app.timer.phaseLabel

private val OnPhase = Color(0xFFFAF9F5)

@Composable
fun RunningScreen(
    state: TimerSnapshot,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestartRound: () -> Unit,
    onStop: () -> Unit,
) {
    val target = when (state.phase) {
        Phase.WORK -> ClaudeColors.Accent
        Phase.REST -> ClaudeColors.Rest
        else -> ClaudeColors.Prep
    }
    val bg by animateColorAsState(target, label = "phase")

    Box(
        Modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(roundLine(state), fontSize = 26.sp, fontWeight = FontWeight.Medium, color = OnPhase)
            Spacer(Modifier.weight(1f))
            Text(phaseLabel(state.phase), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = OnPhase)
            BigClock(
                if (state.phase == Phase.PREP) state.secondsLeft.toString() else formatClock(state.secondsLeft),
            )
            if (state.phase == Phase.PREP && state.upNext != null) {
                Text("接著：${phaseLabel(state.upNext)}", fontSize = 22.sp, color = OnPhase.copy(alpha = 0.8f))
            } else {
                val progress = if (state.phaseTotalMs > 0) {
                    1f - state.remainingMs.toFloat() / state.phaseTotalMs
                } else 0f
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    color = OnPhase,
                    trackColor = OnPhase.copy(alpha = 0.25f),
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                )
            }
            Spacer(Modifier.weight(1f))
            if (!state.paused) {
                BigButton(
                    text = "暫停",
                    container = OnPhase.copy(alpha = 0.18f),
                    content = OnPhase,
                    height = 120.dp,
                    border = BorderStroke(2.dp, OnPhase.copy(alpha = 0.6f)),
                    onClick = onPause,
                )
            }
        }
        if (state.paused) {
            PausedOverlay(state, onResume, onRestartRound, onStop)
        }
    }
}

private fun roundLine(s: TimerSnapshot): String = when (s.phase) {
    Phase.REST -> "下一回合 ${s.round + 1} / ${s.totalRounds}"
    else -> "第 ${s.round} / ${s.totalRounds} 回合"
}

@Composable
private fun BigClock(text: String) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val size = with(LocalDensity.current) { (maxWidth / 3.1f).toSp() }
        Text(
            text,
            fontSize = size,
            fontWeight = FontWeight.Bold,
            color = OnPhase,
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PausedOverlay(
    state: TimerSnapshot,
    onResume: () -> Unit,
    onRestartRound: () -> Unit,
    onStop: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(ClaudeColors.Ink.copy(alpha = 0.92f))
            // Swallow taps so nothing underneath can be hit by accident.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("已暫停", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = OnPhase)
            Spacer(Modifier.height(8.dp))
            Text(
                "${roundLine(state)} · ${phaseLabel(state.phase)} 剩 ${formatClock(state.secondsLeft)}",
                fontSize = 18.sp,
                color = OnPhase.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(40.dp))
            BigButton("繼續", ClaudeColors.Accent, OnPhase, height = 96.dp, onClick = onResume)
            Spacer(Modifier.height(16.dp))
            BigButton(
                text = if (state.phase == Phase.REST) "休息重來" else "這組重來",
                container = Color.Transparent,
                content = OnPhase,
                height = 80.dp,
                border = BorderStroke(2.dp, OnPhase.copy(alpha = 0.6f)),
                onClick = onRestartRound,
            )
            Text(
                "兩者都會先倒數 3 秒",
                fontSize = 14.sp,
                color = OnPhase.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 10.dp),
            )
            Spacer(Modifier.height(48.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, OnPhase.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                    .combinedClickable(onClick = {}, onLongClick = onStop),
                contentAlignment = Alignment.Center,
            ) {
                Text("長按結束整個訓練", fontSize = 16.sp, color = OnPhase.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
fun DoneScreen(state: TimerSnapshot, activity: String, onSave: () -> Unit, onSkip: () -> Unit) {
    val c = state.config
    // Round and rest time, without the 3 s lead-in.
    val durationSec = c.totalSec - 3
    BackHandler(onBack = onSkip)
    Column(
        Modifier
            .fillMaxSize()
            .background(ClaudeColors.Background)
            .systemBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Text("完成！", fontSize = 64.sp, fontWeight = FontWeight.Bold, color = ClaudeColors.Accent)
        Spacer(Modifier.height(12.dp))
        Text(
            "${Activities.emojiFor(activity)} $activity · ${Stats.minutesText(durationSec)}",
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            color = ClaudeColors.Ink,
        )
        Text(
            "${c.rounds} 回合 · 訓練 ${formatClock(c.workSec)} / 休息 ${formatClock(c.restSec)}",
            fontSize = 16.sp,
            color = ClaudeColors.InkMuted,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.weight(1f))
        Text("你希望儲存這次訓練嗎？", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = ClaudeColors.Ink)
        Spacer(Modifier.height(16.dp))
        BigButton("是，儲存", ClaudeColors.Accent, ClaudeColors.Background, height = 80.dp, onClick = onSave)
        Spacer(Modifier.height(12.dp))
        BigButton(
            "否",
            ClaudeColors.Background,
            ClaudeColors.Ink,
            height = 64.dp,
            border = BorderStroke(1.dp, ClaudeColors.Border),
            onClick = onSkip,
        )
    }
}
