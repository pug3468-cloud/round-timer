package com.roundtimer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import com.roundtimer.app.data.ActivityType
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.roundtimer.app.timer.TimerService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roundtimer.app.timer.Preset
import com.roundtimer.app.timer.PresetStore
import com.roundtimer.app.timer.TimerConfig
import com.roundtimer.app.timer.formatClock

@Composable
fun SetupScreen(
    store: PresetStore,
    activity: ActivityType,
    onBack: () -> Unit,
    onStart: (TimerConfig) -> Unit,
) {
    BackHandler(onBack = onBack)
    var config by remember { mutableStateOf(store.loadLast()) }
    var presets by remember { mutableStateOf(store.load()) }
    var saving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Preset?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(ClaudeColors.Background)
            .systemBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onBack, modifier = Modifier.padding(start = 0.dp)) {
                Text("‹ 換動作", fontSize = 17.sp, color = ClaudeColors.InkMuted)
            }
            Text(
                "${activity.emoji} ${activity.label}",
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = ClaudeColors.Ink,
            )
            Spacer(Modifier.height(20.dp))

            SectionLabel("常用設定")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(presets) { p ->
                    PresetChip(
                        preset = p,
                        selected = p.config == config,
                        onClick = { config = p.config },
                        onLongClick = { deleting = p },
                    )
                }
                item { AddPresetChip { saving = true } }
            }
            Text(
                "點一下套用 · 長按刪除",
                fontSize = 13.sp,
                color = ClaudeColors.InkMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
            Spacer(Modifier.height(24.dp))

            SettingCard("回合數") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton("−", enabled = config.rounds > 1) {
                        config = config.copy(rounds = config.rounds - 1)
                    }
                    Text(
                        "${config.rounds} 回合",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ClaudeColors.Ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                    RoundIconButton("+", enabled = config.rounds < 99) {
                        config = config.copy(rounds = config.rounds + 1)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            SettingCard("訓練時間") {
                TimeEditor(config.workSec, minSec = 5) { config = config.copy(workSec = it) }
            }
            Spacer(Modifier.height(12.dp))
            SettingCard("組間休息") {
                TimeEditor(config.restSec, minSec = 0) { config = config.copy(restSec = it) }
            }
            Spacer(Modifier.height(12.dp))
            OverlayToggle()
            Spacer(Modifier.height(16.dp))
            Text(
                "總時長 ${formatClock(config.totalSec)}（含開始前 3 秒）",
                fontSize = 15.sp,
                color = ClaudeColors.InkMuted,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
        }
        BigButton(
            text = "開始訓練",
            container = ClaudeColors.Accent,
            content = ClaudeColors.Background,
            height = 80.dp,
            onClick = { onStart(config) },
        )
        Spacer(Modifier.height(16.dp))
    }

    if (saving) {
        SavePresetDialog(
            suggested = "${formatClock(config.workSec)}/${formatClock(config.restSec)} ×${config.rounds}",
            onDismiss = { saving = false },
            onSave = { name ->
                presets = presets + Preset(name, config)
                store.save(presets)
                saving = false
            },
        )
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("刪除「${p.name}」？") },
            confirmButton = {
                TextButton(onClick = {
                    presets = presets - p
                    store.save(presets)
                    deleting = null
                }) { Text("刪除", color = ClaudeColors.Accent) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消", color = ClaudeColors.Ink) } },
            containerColor = ClaudeColors.Background,
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = ClaudeColors.InkMuted,
        modifier = Modifier.padding(bottom = 10.dp),
    )
}

@Composable
private fun SettingCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ClaudeColors.Surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ClaudeColors.InkMuted)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

/** Minutes ±1 and seconds ±5, side by side. */
@Composable
private fun TimeEditor(totalSec: Int, minSec: Int, onChange: (Int) -> Unit) {
    val m = totalSec / 60
    val s = totalSec % 60
    fun set(newM: Int, newS: Int) {
        onChange((newM.coerceIn(0, 99) * 60 + newS.coerceIn(0, 55)).coerceAtLeast(minSec))
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        UnitStepper(value = m, unit = "分", modifier = Modifier.weight(1f), canMinus = m > 0, canPlus = m < 99,
            onMinus = { set(m - 1, s) }, onPlus = { set(m + 1, s) })
        Spacer(Modifier.width(12.dp))
        UnitStepper(value = s, unit = "秒", modifier = Modifier.weight(1f), canMinus = s > 0, canPlus = s < 55,
            onMinus = { set(m, s - 5) }, onPlus = { set(m, s + 5) }, pad = true)
    }
}

@Composable
private fun UnitStepper(
    value: Int,
    unit: String,
    modifier: Modifier,
    canMinus: Boolean,
    canPlus: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    pad: Boolean = false,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton("−", enabled = canMinus, onClick = onMinus)
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                if (pad) "%02d".format(value) else value.toString(),
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                color = ClaudeColors.Ink,
            )
            Text(unit, fontSize = 14.sp, color = ClaudeColors.InkMuted, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp))
        }
        RoundIconButton("+", enabled = canPlus, onClick = onPlus)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PresetChip(preset: Preset, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) ClaudeColors.Accent.copy(alpha = 0.12f) else ClaudeColors.Background,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ClaudeColors.Accent else ClaudeColors.Border),
    ) {
        Column(
            Modifier
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(preset.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ClaudeColors.Ink)
            val c = preset.config
            Text(
                "${formatClock(c.workSec)} / ${formatClock(c.restSec)} × ${c.rounds}",
                fontSize = 13.sp,
                color = ClaudeColors.InkMuted,
            )
        }
    }
}

@Composable
private fun AddPresetChip(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = ClaudeColors.Background,
        border = BorderStroke(1.dp, ClaudeColors.Border),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text("＋ 儲存", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ClaudeColors.Accent)
            Text("目前設定", fontSize = 13.sp, color = ClaudeColors.InkMuted)
        }
    }
}

@Composable
private fun SavePresetDialog(suggested: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(suggested) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("儲存為常用設定") },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it.take(20) }, singleLine = true, label = { Text("名稱") })
        },
        confirmButton = {
            TextButton(onClick = { onSave(name.trim().ifEmpty { suggested }) }) {
                Text("儲存", color = ClaudeColors.Accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = ClaudeColors.Ink) } },
        containerColor = ClaudeColors.Background,
    )
}

/** Switch for the floating countdown shown over other apps (needs the "display over other apps" permission). */
@Composable
private fun OverlayToggle() {
    val context = LocalContext.current
    var wanted by remember { mutableStateOf(TimerService.isOverlayEnabled(context)) }
    var permitted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permitted = Settings.canDrawOverlays(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val on = wanted && permitted
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ClaudeColors.Surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("浮動小視窗", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ClaudeColors.Ink)
                Text(
                    if (wanted && !permitted) "需要開啟「顯示在其他應用程式上層」權限，點右邊開關前往設定"
                    else "切到心率等其他 App 時，畫面上會浮著倒數；橘色＝回合、藍色＝休息，可拖曳移動",
                    fontSize = 13.sp,
                    color = ClaudeColors.InkMuted,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = on,
                onCheckedChange = { checked ->
                    wanted = checked
                    TimerService.setOverlayEnabled(context, checked)
                    if (checked && !Settings.canDrawOverlays(context)) {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = ClaudeColors.Accent,
                    checkedThumbColor = ClaudeColors.Background,
                ),
            )
        }
    }
}
