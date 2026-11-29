package com.roundtimer.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roundtimer.app.data.Activities
import com.roundtimer.app.data.Stats
import com.roundtimer.app.data.StatsPeriod
import com.roundtimer.app.data.WorkoutEntry
import com.roundtimer.app.data.WorkoutLog
import com.roundtimer.app.timer.formatClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(log: WorkoutLog) {
    var period by remember { mutableStateOf(StatsPeriod.WEEK) }
    var entries by remember { mutableStateOf(log.all()) }
    var deleting by remember { mutableStateOf<WorkoutEntry?>(null) }
    val totals = Stats.totals(entries, period.startMillis(System.currentTimeMillis()))
    val max = totals.maxOfOrNull { it.totalSec } ?: 1
    val dateFmt = remember { SimpleDateFormat("M/d HH:mm", Locale.TAIWAN) }

    Column(
        Modifier
            .fillMaxSize()
            .background(ClaudeColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Text("訓練紀錄", fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = ClaudeColors.Ink)
        Spacer(Modifier.height(16.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(StatsPeriod.entries) { p ->
                val selected = p == period
                Surface(
                    onClick = { period = p },
                    shape = RoundedCornerShape(50),
                    color = if (selected) ClaudeColors.Ink else ClaudeColors.Background,
                    border = BorderStroke(1.dp, if (selected) ClaudeColors.Ink else ClaudeColors.Border),
                ) {
                    Text(
                        p.label,
                        fontSize = 15.sp,
                        color = if (selected) ClaudeColors.Background else ClaudeColors.Ink,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        Surface(shape = RoundedCornerShape(20.dp), color = ClaudeColors.Surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                if (totals.isEmpty()) {
                    Text("${period.sentence}還沒有儲存的訓練", fontSize = 17.sp, color = ClaudeColors.InkMuted)
                } else {
                    Text(
                        "${period.sentence}總共練了 ${Stats.minutesText(totals.sumOf { it.totalSec })}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ClaudeColors.Ink,
                    )
                    Spacer(Modifier.height(14.dp))
                    totals.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${Activities.emojiFor(t.activity)} ${t.activity}",
                                fontSize = 17.sp,
                                color = ClaudeColors.Ink,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "花了 ${Stats.minutesText(t.totalSec)}",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ClaudeColors.Ink,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(ClaudeColors.Border),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(t.totalSec.toFloat() / max)
                                    .background(ClaudeColors.Accent),
                            )
                        }
                        Text(
                            "${t.sessions} 次",
                            fontSize = 13.sp,
                            color = ClaudeColors.InkMuted,
                            modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        Text("最近的訓練", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ClaudeColors.InkMuted)
        Text("長按可刪除", fontSize = 13.sp, color = ClaudeColors.InkMuted)
        Spacer(Modifier.height(8.dp))
        if (entries.isEmpty()) {
            Text("訓練完成後選「儲存」，就會出現在這裡。", fontSize = 15.sp, color = ClaudeColors.InkMuted)
        }
        entries.take(30).forEach { e ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = {}, onLongClick = { deleting = e })
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${Activities.emojiFor(e.activity)} ${e.activity}",
                        fontSize = 16.sp,
                        color = ClaudeColors.Ink,
                    )
                    Text(
                        "${dateFmt.format(Date(e.endedAt))} · ${e.rounds} 回合 ${formatClock(e.workSec)}/${formatClock(e.restSec)}",
                        fontSize = 13.sp,
                        color = ClaudeColors.InkMuted,
                    )
                }
                Text(Stats.minutesText(e.durationSec), fontSize = 16.sp, color = ClaudeColors.Ink)
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    deleting?.let { e ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("刪除這筆紀錄？") },
            text = { Text("${e.activity} · ${Stats.minutesText(e.durationSec)} · ${dateFmt.format(Date(e.endedAt))}") },
            confirmButton = {
                TextButton(onClick = {
                    log.remove(e)
                    entries = log.all()
                    deleting = null
                }) { Text("刪除", color = ClaudeColors.Accent) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消", color = ClaudeColors.Ink) } },
            containerColor = ClaudeColors.Background,
        )
    }
}
