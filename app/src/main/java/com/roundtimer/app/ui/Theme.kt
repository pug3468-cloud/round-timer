package com.roundtimer.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Palette modeled on the Claude interface: warm off-white, dark ink, terracotta accent.
object ClaudeColors {
    val Background = Color(0xFFFAF9F5)
    val Surface = Color(0xFFF0EEE6)
    val Ink = Color(0xFF141413)
    val InkMuted = Color(0xFF6B6A65)
    val Accent = Color(0xFFD97757)
    val Border = Color(0xFFDEDCD1)
    val Rest = Color(0xFF5B7FA6)
    val Prep = Color(0xFF30302E)
}

@Composable
fun RoundTimerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = ClaudeColors.Accent,
            onPrimary = ClaudeColors.Background,
            background = ClaudeColors.Background,
            onBackground = ClaudeColors.Ink,
            surface = ClaudeColors.Surface,
            onSurface = ClaudeColors.Ink,
        ),
        content = content,
    )
}
