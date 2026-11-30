package com.roundtimer.app.ui

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Share page: only in the owner build (BuildConfig.OWNER_BUILD); the public build never shows it. */

/** Stable link to the newest official APK. */
const val DOWNLOAD_URL =
    "https://github.com/pug3468-cloud/round-timer/releases/latest/download/training-timer.apk"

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
fun ShareScreen(onBack: () -> Unit) {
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
        Spacer(Modifier.height(24.dp))
    }
}
