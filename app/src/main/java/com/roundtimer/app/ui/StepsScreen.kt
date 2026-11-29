package com.roundtimer.app.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.roundtimer.app.steps.StepMath
import com.roundtimer.app.steps.StepSensor
import com.roundtimer.app.steps.StepStore
import com.roundtimer.app.steps.StepSync
import com.roundtimer.app.steps.StepWidget
import java.time.LocalDate
import java.time.LocalTime

private enum class StepRange(val label: String) { TODAY("今天"), WEEK("7 天"), MONTH("30 天") }

@Composable
fun StepsScreen() {
    val context = LocalContext.current
    var permitted by remember { mutableStateOf(StepSensor.hasPermission(context)) }
    var version by remember { mutableIntStateOf(0) } // bump to re-read stored steps
    var range by remember { mutableStateOf(StepRange.TODAY) }
    var height by remember { mutableIntStateOf(StepStore.heightCm(context)) }
    var goal by remember { mutableIntStateOf(StepStore.goal(context)) }
    var lastWidgetUpdate by remember { mutableLongStateOf(0L) }
    val hasSensor = remember { StepSensor.available(context) }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        permitted = ok
        if (ok) {
            StepSync.schedule(context)
            StepSync.now(context)
        }
    }

    // Live updates while this screen is open.
    DisposableEffect(permitted) {
        val stop = if (permitted) {
            StepSensor.listen(context) { counter ->
                if (StepStore.record(context, counter) > 0) version++
                val now = System.currentTimeMillis()
                if (now - lastWidgetUpdate > 30_000) {
                    lastWidgetUpdate = now
                    StepWidget.updateAll(context)
                }
            }
        } else {
            {}
        }
        onDispose {
            stop()
            StepWidget.updateAll(context)
        }
    }
    LaunchedEffect(permitted) { if (permitted) StepSync.schedule(context) }

    val book = remember(version) { StepStore.book(context) }
    val today = LocalDate.now()
    val todaySteps = book.day(today)
    val pct = if (goal > 0) (todaySteps * 100 / goal).coerceAtMost(100) else 0

    val (values, labels) = when (range) {
        StepRange.TODAY -> {
            val nowHour = LocalTime.now().hour
            (0..nowHour).map { book.hour(today, it) } to listOf("0 時", "${nowHour / 2} 時", "現在")
        }
        StepRange.WEEK -> book.lastDays(today, 7).let { d ->
            d.map { it.second } to listOf(label(d.first().first), label(d[3].first), "今天")
        }
        StepRange.MONTH -> book.lastDays(today, 30).let { d ->
            d.map { it.second } to listOf(label(d.first().first), label(d[15].first), "今天")
        }
    }
    val rangeTotal = values.sum()

    Column(
        Modifier
            .fillMaxSize()
            .background(ClaudeColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(32.dp))
        Text("計步器", fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = ClaudeColors.Ink)
        Spacer(Modifier.height(16.dp))

        if (!hasSensor) {
            InfoCard("這支手機沒有計步感測器，無法使用計步功能。")
            return@Column
        }
        if (!permitted) {
            InfoCard("計步需要「體能活動」權限，才能讀取手機內建的計步感測器。只會記錄步數，不會上傳任何資料。")
            Spacer(Modifier.height(12.dp))
            BigButton("開始計步", ClaudeColors.Accent, ClaudeColors.Background) {
                if (Build.VERSION.SDK_INT >= 29) askPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                else permitted = true
            }
            return@Column
        }

        // Today
        Surface(shape = RoundedCornerShape(20.dp), color = ClaudeColors.Surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("今日步數", fontSize = 15.sp, color = ClaudeColors.InkMuted)
                Text(StepMath.stepsText(todaySteps), fontSize = 52.sp, fontWeight = FontWeight.Bold, color = ClaudeColors.Ink)
                Text(
                    "距離 ${StepMath.kmText(todaySteps, height)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = ClaudeColors.Ink,
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(ClaudeColors.Border),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(pct / 100f)
                            .background(ClaudeColors.Accent),
                    )
                }
                Text(
                    "目標 ${StepMath.stepsText(goal)} 步 · $pct%",
                    fontSize = 13.sp,
                    color = ClaudeColors.InkMuted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepRange.entries.forEach { r ->
                val selected = r == range
                Surface(
                    onClick = { range = r },
                    shape = RoundedCornerShape(50),
                    color = if (selected) ClaudeColors.Ink else ClaudeColors.Background,
                    border = BorderStroke(1.dp, if (selected) ClaudeColors.Ink else ClaudeColors.Border),
                ) {
                    Text(
                        r.label,
                        fontSize = 15.sp,
                        color = if (selected) ClaudeColors.Background else ClaudeColors.Ink,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Surface(shape = RoundedCornerShape(20.dp), color = ClaudeColors.Surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "${StepMath.stepsText(rangeTotal)} 步 · ${StepMath.kmText(rangeTotal, height)}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ClaudeColors.Ink,
                )
                if (range != StepRange.TODAY) {
                    Text(
                        "每日平均 ${StepMath.stepsText(rangeTotal / values.size)} 步",
                        fontSize = 13.sp,
                        color = ClaudeColors.InkMuted,
                    )
                }
                Spacer(Modifier.height(12.dp))
                LineChart(values, labels)
            }
        }

        Spacer(Modifier.height(20.dp))
        Surface(shape = RoundedCornerShape(20.dp), color = ClaudeColors.Surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                SettingRow("身高（用來估算步幅）", "$height 公分",
                    onMinus = { height = (height - 1).coerceAtLeast(120); StepStore.setHeightCm(context, height) },
                    onPlus = { height = (height + 1).coerceAtMost(220); StepStore.setHeightCm(context, height) })
                Spacer(Modifier.height(12.dp))
                SettingRow("每日目標", "${StepMath.stepsText(goal)} 步",
                    onMinus = { goal = (goal - 1000).coerceAtLeast(1000); StepStore.setGoal(context, goal) },
                    onPlus = { goal = (goal + 1000).coerceAtMost(50_000); StepStore.setGoal(context, goal) })
            }
        }

        Spacer(Modifier.height(20.dp))
        val manager = remember { AppWidgetManager.getInstance(context) }
        if (manager.isRequestPinAppWidgetSupported) {
            BigButton(
                "把計步器加到手機桌面",
                ClaudeColors.Background,
                ClaudeColors.Ink,
                height = 64.dp,
                border = BorderStroke(1.dp, ClaudeColors.Border),
            ) {
                manager.requestPinAppWidget(ComponentName(context, StepWidget::class.java), null, null)
            }
            Spacer(Modifier.height(8.dp))
        }
        Text(
            "也可以長按桌面空白處 → 小工具 → Training Timer 加入。放好後長按小工具，就能拖動位置或拉邊框調整大小。",
            fontSize = 13.sp,
            color = ClaudeColors.InkMuted,
        )
        Spacer(Modifier.height(24.dp))
    }
}

private fun label(d: LocalDate) = "${d.monthValue}/${d.dayOfMonth}"

@Composable
private fun InfoCard(text: String) {
    Surface(shape = RoundedCornerShape(20.dp), color = ClaudeColors.Surface, modifier = Modifier.fillMaxWidth()) {
        Text(text, fontSize = 16.sp, color = ClaudeColors.Ink, modifier = Modifier.padding(18.dp))
    }
}

@Composable
private fun SettingRow(title: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Text(title, fontSize = 14.sp, color = ClaudeColors.InkMuted)
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton("−", onClick = onMinus)
        Text(
            value,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            color = ClaudeColors.Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        RoundIconButton("+", onClick = onPlus)
    }
}

/** Step line chart with a soft fill, the peak value on top and three date/time labels below. */
@Composable
private fun LineChart(values: List<Int>, labels: List<String>) {
    val peak = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Text("最高 ${StepMath.stepsText(values.maxOrNull() ?: 0)}", fontSize = 12.sp, color = ClaudeColors.InkMuted)
    Spacer(Modifier.height(4.dp))
    val accent = ClaudeColors.Accent
    val grid = ClaudeColors.Border
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(180.dp),
    ) {
        val h = size.height
        val w = size.width
        for (i in 0..3) {
            val y = h * i / 3f
            drawLine(grid, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        if (values.isEmpty()) return@Canvas
        val stepX = if (values.size > 1) w / (values.size - 1) else 0f
        val points = values.mapIndexed { i, v ->
            Offset(if (values.size > 1) i * stepX else w / 2, h - v.toFloat() / peak * h * 0.92f)
        }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent)))
        drawPath(line, accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(accent, radius = 5.dp.toPx(), center = points.last())
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        labels.forEachIndexed { i, l ->
            Text(
                l,
                fontSize = 12.sp,
                color = ClaudeColors.InkMuted,
                textAlign = when (i) {
                    0 -> TextAlign.Start
                    labels.lastIndex -> TextAlign.End
                    else -> TextAlign.Center
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
