package com.roundtimer.app.ui

import android.Manifest
import android.widget.Toast
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
import com.roundtimer.app.steps.StepBoutFilter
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
    var denied by remember { mutableStateOf(false) }
    var detected by remember { mutableIntStateOf(0) } // steps seen by the step detector since opening
    // Detector steps not yet covered by a step-counter reading. Some phones (e.g. Xiaomi) only
    // report the counter in batches, so these are added on screen to keep the number live.
    var pending by remember { mutableIntStateOf(StepStore.pending(context)) }
    val bout = remember { StepBoutFilter() }
    var inVehicle by remember { mutableStateOf(StepStore.isInVehicle(context)) }
    var counting by remember { mutableStateOf(StepStore.isCounting(context)) }
    var toggling by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var pinTried by remember { mutableStateOf(false) }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        permitted = ok
        denied = !ok
        if (ok) {
            StepSync.schedule(context)
            StepSync.now(context)
        }
    }
    // Re-check when coming back from the system settings page.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val now = StepSensor.hasPermission(context)
                if (now && !permitted) {
                    StepSync.schedule(context)
                    StepSync.now(context)
                }
                permitted = now
                inVehicle = StepStore.isInVehicle(context)
                version++
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    DisposableEffect(permitted) {
        val stop = if (permitted) StepSensor.listenDetector(context) { t ->
            detected++
            // Only steady walking counts; shakes and jolts are dropped by the bout filter.
            val counted = bout.onStep(t)
            if (StepStore.isCounting(context) && !StepStore.isInVehicle(context)) pending += counted
        } else ({})
        onDispose { stop() }
    }

    // Live updates while this screen is open.
    DisposableEffect(permitted) {
        val stop = if (permitted) {
            StepSensor.listen(context) { counter ->
                val before = StepStore.lastRaw(context)
                StepStore.record(context, counter)
                // A new counter reading already includes the live steps shown so far.
                if (counter != before) pending = 0
                version++
                StepStore.setPending(context, pending)
                lastWidgetUpdate = System.currentTimeMillis()
                StepWidget.updateAll(context)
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
    // Keep the home-screen widget showing the same number as this screen.
    LaunchedEffect(pending) {
        StepStore.setPending(context, pending)
        val wait = 3_000 - (System.currentTimeMillis() - lastWidgetUpdate)
        if (wait > 0) kotlinx.coroutines.delay(wait) // a newer change restarts this and is coalesced
        lastWidgetUpdate = System.currentTimeMillis()
        StepWidget.updateAll(context)
    }

    val book = remember(version) { StepStore.book(context) }
    val today = LocalDate.now()
    val todaySteps = book.day(today) + pending
    val pct = if (goal > 0) (todaySteps * 100 / goal).coerceAtMost(100) else 0

    val (values, labels) = when (range) {
        StepRange.TODAY -> {
            val nowHour = LocalTime.now().hour
            (0..nowHour).map { book.hour(today, it) + if (it == nowHour) pending else 0 } to listOf("0 時", "${nowHour / 2} 時", "現在")
        }
        StepRange.WEEK -> book.lastDays(today, 7).let { d ->
            d.map { it.second }.mapIndexed { i, v -> if (i == d.lastIndex) v + pending else v } to listOf(label(d.first().first), label(d[3].first), "今天")
        }
        StepRange.MONTH -> book.lastDays(today, 30).let { d ->
            d.map { it.second }.mapIndexed { i, v -> if (i == d.lastIndex) v + pending else v } to listOf(label(d.first().first), label(d[15].first), "今天")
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
            if (denied) {
                InfoCard("沒有取得「體能活動」權限，所以無法計步。請按下面的按鈕打開 App 設定 → 權限 → 「體能活動」（有些手機叫「身體活動」或「健身運動」），選「允許」，再回到這裡。")
                Spacer(Modifier.height(12.dp))
                BigButton("打開 App 設定", ClaudeColors.Accent, ClaudeColors.Background) { openAppSettings(context) }
            } else {
                InfoCard("計步需要「體能活動」權限，才能讀取手機內建的計步感測器。只會記錄步數，不會上傳任何資料。")
                Spacer(Modifier.height(12.dp))
                BigButton("開始計步", ClaudeColors.Accent, ClaudeColors.Background) {
                    if (Build.VERSION.SDK_INT >= 29) askPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    else permitted = true
                }
            }
            Spacer(Modifier.height(20.dp))
            StatusPanel(context, hasSensor = true, permitted = false, detected = detected)
            return@Column
        }
        if (todaySteps == 0) {
            InfoCard("✅ 已開始計步。從現在起的步數才會記錄（以前的步數讀不到）。帶著手機走 20 步左右，數字就會開始增加。")
            Spacer(Modifier.height(16.dp))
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
                Spacer(Modifier.height(14.dp))
                Text(
                    when {
                        !counting -> "⏸ 已暫停：這段時間走的步數不會算進去"
                        inVehicle -> "🚌 偵測到搭車／騎車，暫時不計步"
                        else -> "● 計步中（只計算連續 10 步以上的規律步伐）"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (counting) ClaudeColors.Accent else ClaudeColors.InkMuted,
                )
                Spacer(Modifier.height(8.dp))
                BigButton(
                    text = when {
                        toggling -> "處理中…"
                        counting -> "⏸ 暫停計步"
                        else -> "▶ 開始計步"
                    },
                    container = if (counting) ClaudeColors.Ink else ClaudeColors.Accent,
                    content = ClaudeColors.Background,
                    height = 60.dp,
                ) {
                    if (toggling) return@BigButton
                    toggling = true
                    val next = !counting
                    scope.launch {
                        StepStore.setCounting(context, next)
                        pending = 0
                        counting = next
                        version++
                        toggling = false
                        StepWidget.updateAll(context)
                    }
                }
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
                val asked = manager.requestPinAppWidget(ComponentName(context, StepWidget::class.java), null, null)
                if (!asked) Toast.makeText(context, "這支手機的桌面不支援直接加入，請用下面的方法從小工具清單加入", Toast.LENGTH_LONG).show()
                pinTried = true
            }
            Spacer(Modifier.height(8.dp))
        }
        if (pinTried) {
            InfoCard(
                if (isXiaomi()) "小米／HyperOS 會擋住自行安裝的 App 放小工具：請按下面的按鈕，在「其他權限」裡把「桌面快捷方式」改成允許，再回來按一次「把計步器加到手機桌面」。"
                else "如果沒有跳出「加到主畫面」的確認視窗，是手機擋住了這個 App 建立桌面項目：請到 App 設定 → 權限，開啟「桌面捷徑」／「建立桌面捷徑」，再按一次上面的按鈕。",
            )
            Spacer(Modifier.height(8.dp))
            BigButton(
                "打開 App 設定",
                ClaudeColors.Background,
                ClaudeColors.Ink,
                height = 56.dp,
                border = BorderStroke(1.dp, ClaudeColors.Border),
            ) { openPermissionSettings(context) }
            Spacer(Modifier.height(8.dp))
        }
        Text(
            if (isXiaomi()) "小米手動加入：在桌面用兩根手指往內捏（或長按空白處）進入編輯模式 → 點「小部件」→ 搜尋或往下找「Training Timer」→ 把「計步器」拖到桌面。如果長按和捏合都沒反應，請先到 設定 → 桌面 → 關閉「鎖定桌面佈局」。放好後長按小工具，就能拖動位置或拉邊框調整大小。"
            else "也可以長按桌面空白處 → 小工具（Widgets）→ 找「Training Timer」裡的「計步器」，拖到桌面上。放好後長按小工具，就能拖動位置或拉邊框調整大小。",
            fontSize = 13.sp,
            color = ClaudeColors.InkMuted,
        )
        Spacer(Modifier.height(20.dp))
        StatusPanel(context, hasSensor = true, permitted = true, detected = detected, lastReadAt = StepStore.lastReadAt(context), lastRaw = StepStore.lastRaw(context))
        Spacer(Modifier.height(24.dp))
    }
}

private fun isXiaomi() = Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true) ||
    Build.MANUFACTURER.equals("Redmi", ignoreCase = true) || Build.MANUFACTURER.equals("POCO", ignoreCase = true)

/** On Xiaomi, opens the app's "other permissions" page (where 桌面快捷方式 lives); elsewhere, app info. */
private fun openPermissionSettings(context: Context) {
    if (isXiaomi()) {
        val miui = Intent("miui.intent.action.APP_PERM_EDITOR")
            .putExtra("extra_pkgname", context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(miui) }.isSuccess) return
    }
    openAppSettings(context)
}

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

/** Small status readout so a problem can be pinned down from a screenshot. */
@Composable
private fun StatusPanel(context: Context, hasSensor: Boolean, permitted: Boolean, detected: Int, lastReadAt: Long = 0, lastRaw: Long = -1) {
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.TAIWAN) }
    val lines = listOf(
        "計步感測器：" + if (hasSensor) "有" else "沒有",
        "體能活動權限：" + if (permitted) "已允許" else "未允許",
        "感測器最後回報：" + if (lastReadAt > 0) "${fmt.format(Date(lastReadAt))}（累計 $lastRaw）" else "還沒有",
        "這次打開後偵測到走路：$detected 步（晃動和零星震動會被過濾）",
        "通勤偵測：" + if (StepStore.isInVehicle(context)) "搭車中，暫停計步" else "未在搭車",
        "手機：${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}",
    )
    Text("狀態檢查", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = ClaudeColors.InkMuted)
    lines.forEach { Text(it, fontSize = 12.sp, color = ClaudeColors.InkMuted) }
    Spacer(Modifier.height(24.dp))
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
