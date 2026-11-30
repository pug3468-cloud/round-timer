package com.roundtimer.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.security.MessageDigest

/** Stable link to the newest official APK. */
const val DOWNLOAD_URL =
    "https://github.com/pug3468-cloud/round-timer/releases/latest/download/training-timer.apk"

/**
 * The share page is only for the owner (kai). It stays hidden until the owner code is entered
 * once on that phone; friends who install the same APK never see it.
 */
object OwnerUnlock {
    private const val PREFS = "owner"
    private const val KEY = "share_unlocked"
    // SHA-256 of "training-timer:" + code. The code itself is not stored in the repo.
    private const val CODE_HASH = "9617148c139f9f4514e370bfa1205a1b4a4ae464139eb8178ff2e56e945911e5"

    fun isUnlocked(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun set(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()
    }

    fun check(code: String): Boolean = sha256("training-timer:" + code.trim()) == CODE_HASH

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}

fun qrMatrix(text: String): BitMatrix =
    QRCodeWriter().encode(
        text,
        BarcodeFormat.QR_CODE,
        0,
        0,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 0),
    )

@Composable
fun QrCode(text: String, modifier: Modifier = Modifier) {
    val matrix = remember(text) { qrMatrix(text) }
    Canvas(modifier.aspectRatio(1f)) {
        val n = matrix.width
        val cell = size.width / n
        drawRect(Color.White)
        for (y in 0 until n) for (x in 0 until n) {
            if (matrix.get(x, y)) {
                drawRect(
                    ClaudeColors.Ink,
                    topLeft = Offset(x * cell, y * cell),
                    size = Size(cell + 0.5f, cell + 0.5f),
                )
            }
        }
    }
}

@Composable
fun OwnerCodeDialog(onDismiss: () -> Unit, onUnlocked: () -> Unit) {
    val ctx = LocalContext.current
    var code by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("輸入密碼") },
        text = {
            Column {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter(Char::isDigit).take(8); wrong = false },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                if (wrong) Text("密碼不對", color = ClaudeColors.Accent, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (OwnerUnlock.check(code)) {
                    OwnerUnlock.set(ctx, true)
                    onUnlocked()
                } else {
                    wrong = true
                }
            }) { Text("確定", color = ClaudeColors.Accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = ClaudeColors.Ink) } },
        containerColor = ClaudeColors.Background,
    )
}

@Composable
fun ShareScreen(onBack: () -> Unit, onHide: () -> Unit) {
    val ctx = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .background(ClaudeColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton("‹", onClick = onBack)
            Text(
                "分享給朋友",
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = ClaudeColors.Ink,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                QrCode(DOWNLOAD_URL, Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("請朋友用 Android 手機的相機掃描", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = ClaudeColors.Ink)
        Spacer(Modifier.height(8.dp))
        Text(
            "1. 下載完成後點開安裝\n2. 如果跳出「允許安裝未知應用程式」，按允許後再安裝一次",
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = ClaudeColors.InkMuted,
        )
        Spacer(Modifier.height(24.dp))
        BigButton("傳送下載連結", ClaudeColors.Accent, ClaudeColors.Background, height = 60.dp) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Training Timer 下載（Android）：$DOWNLOAD_URL")
            }
            ctx.startActivity(Intent.createChooser(send, "傳送下載連結"))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TextButton(onClick = {
                OwnerUnlock.set(ctx, false)
                onHide()
            }) { Text("在這支手機隱藏分享功能", color = ClaudeColors.InkMuted) }
        }
        Spacer(Modifier.height(24.dp))
    }
}
