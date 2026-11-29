package com.roundtimer.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roundtimer.app.data.PbDistance
import com.roundtimer.app.data.PbFormat
import com.roundtimer.app.data.PbRecord
import com.roundtimer.app.data.PbSport
import com.roundtimer.app.data.PersonalBests
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PbScreen(pbs: PersonalBests) {
    var sport by remember { mutableStateOf(PbSport.RUNNING) }
    var editing by remember { mutableStateOf<PbDistance?>(null) }
    var version by remember { mutableIntStateOf(0) } // bump to re-read after a save
    val dateFmt = remember { SimpleDateFormat("yyyy/M/d", Locale.TAIWAN) }

    Column(
        Modifier
            .fillMaxSize()
            .background(ClaudeColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Text("個人最佳 PB", fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = ClaudeColors.Ink)
        Text("點任一距離輸入或更新成績", fontSize = 15.sp, color = ClaudeColors.InkMuted, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PbSport.entries.forEach { s ->
                val selected = s == sport
                Surface(
                    onClick = { sport = s },
                    shape = RoundedCornerShape(50),
                    color = if (selected) ClaudeColors.Ink else ClaudeColors.Background,
                    border = BorderStroke(1.dp, if (selected) ClaudeColors.Ink else ClaudeColors.Border),
                ) {
                    Text(
                        "${s.emoji} ${s.label}",
                        fontSize = 15.sp,
                        color = if (selected) ClaudeColors.Background else ClaudeColors.Ink,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Surface(shape = RoundedCornerShape(20.dp), color = ClaudeColors.Surface, modifier = Modifier.fillMaxWidth()) {
            Column {
                sport.distances.forEachIndexed { i, d ->
                    // Reading `version` makes this recompose after a save.
                    val record = version.let { pbs.get(d.key) }
                    if (i > 0) HorizontalDivider(color = ClaudeColors.Border, modifier = Modifier.padding(horizontal = 18.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { editing = d }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(d.label, fontSize = 17.sp, color = ClaudeColors.Ink, modifier = Modifier.weight(1f))
                        if (record == null) {
                            Text("＋ 新增", fontSize = 15.sp, color = ClaudeColors.Accent)
                        } else {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    PbFormat.clock(record.totalSec),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ClaudeColors.Ink,
                                )
                                Text(
                                    "${sport.paceText(d.meters, record.totalSec)} · ${dateFmt.format(Date(record.date))}",
                                    fontSize = 12.sp,
                                    color = ClaudeColors.InkMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    editing?.let { d ->
        PbDialog(
            sport = sport,
            distance = d,
            current = pbs.get(d.key),
            onDismiss = { editing = null },
            onSave = { sec ->
                pbs.set(d.key, PbRecord(sec, System.currentTimeMillis()))
                version++
                editing = null
            },
            onClear = {
                pbs.clear(d.key)
                version++
                editing = null
            },
        )
    }
}

@Composable
private fun PbDialog(
    sport: PbSport,
    distance: PbDistance,
    current: PbRecord?,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
    onClear: () -> Unit,
) {
    var h by remember { mutableStateOf(current?.let { (it.totalSec / 3600).takeIf { v -> v > 0 }?.toString() } ?: "") }
    var m by remember { mutableStateOf(current?.let { ((it.totalSec % 3600) / 60).toString() } ?: "") }
    var s by remember { mutableStateOf(current?.let { (it.totalSec % 60).toString() } ?: "") }
    val total = (h.toIntOrNull() ?: 0) * 3600 + (m.toIntOrNull() ?: 0) * 60 + (s.toIntOrNull() ?: 0)
    val valid = total > 0 && (m.toIntOrNull() ?: 0) < 60 && (s.toIntOrNull() ?: 0) < 60
    val slower = current != null && total > current.totalSec

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${sport.label} ${distance.label}") },
        text = {
            Column {
                if (current != null) {
                    Text("目前 PB：${PbFormat.clock(current.totalSec)}", color = ClaudeColors.InkMuted)
                    Spacer(Modifier.height(10.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NumberField(h, "時") { h = it }
                    Spacer(Modifier.width(8.dp))
                    NumberField(m, "分") { m = it }
                    Spacer(Modifier.width(8.dp))
                    NumberField(s, "秒") { s = it }
                }
                if (valid) {
                    Spacer(Modifier.height(10.dp))
                    Text(sport.paceText(distance.meters, total), color = ClaudeColors.InkMuted)
                }
                if (valid && slower) {
                    Text("比目前 PB 慢，儲存會取代原本的紀錄", color = ClaudeColors.Accent, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(total) }) { Text("儲存", color = ClaudeColors.Accent) }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = onClear) { Text("清除", color = ClaudeColors.InkMuted) }
                TextButton(onClick = onDismiss) { Text("取消", color = ClaudeColors.Ink) }
            }
        },
        containerColor = ClaudeColors.Background,
    )
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NumberField(value: String, unit: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter(Char::isDigit).take(2)) },
        singleLine = true,
        label = { Text(unit) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.weight(1f),
    )
}
