package com.roundtimer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roundtimer.app.data.Activities
import com.roundtimer.app.data.ActivityType

@Composable
fun HomeScreen(lastCustom: String, onShare: () -> Unit, onPick: (ActivityType) -> Unit) {
    val ctx = LocalContext.current
    var askingName by remember { mutableStateOf(false) }
    var askingCode by remember { mutableStateOf(false) }
    var owner by remember { mutableStateOf(OwnerUnlock.isUnlocked(ctx)) }
    val tiles = Activities.builtIn + Activities.other("其他")

    Column(
        Modifier
            .fillMaxSize()
            .background(ClaudeColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Long-press the title to enter the owner code (hidden on purpose).
            Text(
                "Training Timer",
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = ClaudeColors.Ink,
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(owner) {
                        detectTapGestures(onLongPress = { if (owner) onShare() else askingCode = true })
                    },
            )
            if (owner) {
                Surface(onClick = onShare, shape = RoundedCornerShape(16.dp), color = ClaudeColors.Surface) {
                    Text(
                        "📲 分享",
                        fontSize = 16.sp,
                        color = ClaudeColors.Ink,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Text("今天要練什麼？", fontSize = 17.sp, color = ClaudeColors.InkMuted, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(24.dp))
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { a ->
                    ActivityTile(a, Modifier.weight(1f)) {
                        if (a.id == Activities.OTHER_ID) askingName = true else onPick(a)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }
        Spacer(Modifier.height(24.dp))
    }

    if (askingCode) {
        OwnerCodeDialog(
            onDismiss = { askingCode = false },
            onUnlocked = {
                askingCode = false
                owner = true
                onShare()
            },
        )
    }

    if (askingName) {
        var name by remember { mutableStateOf(lastCustom) }
        AlertDialog(
            onDismissRequest = { askingName = false },
            title = { Text("輸入動作名稱") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(16) },
                    singleLine = true,
                    placeholder = { Text("例如：跳繩、沙包") },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        askingName = false
                        onPick(Activities.other(name.trim()))
                    },
                ) { Text("確定", color = ClaudeColors.Accent) }
            },
            dismissButton = { TextButton(onClick = { askingName = false }) { Text("取消", color = ClaudeColors.Ink) } },
            containerColor = ClaudeColors.Background,
        )
    }
}

@Composable
private fun ActivityTile(a: ActivityType, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = ClaudeColors.Surface,
        modifier = modifier.aspectRatio(1.15f),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(a.emoji, fontSize = 44.sp)
                Spacer(Modifier.height(8.dp))
                Text(a.label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = ClaudeColors.Ink)
            }
        }
    }
}
