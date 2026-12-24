package com.yancuoce.app.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yancuoce.app.data.local.MistakeEntity
import com.yancuoce.app.data.local.ReviewLogEntity
import com.yancuoce.app.data.local.StudyDailyStatEntity
import com.yancuoce.app.network.AnnualReportResult
import com.yancuoce.app.ui.viewmodel.DioramaStats
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private val ArchiveSheetCard = Color(0xFF171E2C)
private val ArchiveBorder = Color(0x28F4EFE6)
private val ArchiveInk = Color(0xFFF3EFE8)
private val ArchiveMuted = Color(0xFFA7B0C0)
private val ArchiveAmber = Color(0xFFFFCF6E)
private val ArchiveMint = Color(0xFF63F2B6)
private val ArchiveCoral = Color(0xFFFF7A6B)

@Composable
private fun LiveSessionClockBadge(liveSessionSecondsFlow: StateFlow<Int>) {
    val sessionSec by liveSessionSecondsFlow.collectAsState()
    Surface(
        shape = CircleShape,
        color = Color(0x2263F2B6),
        border = BorderStroke(1.dp, ArchiveMint.copy(alpha = 0.5f)),
    ) {
        Text(
            text = "● 自动计时 ${formatExactClock(sessionSec)}",
            color = ArchiveMint,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun StudyArchiveAndAnnualSheet(
    stats: DioramaStats,
    liveSessionSecondsFlow: StateFlow<Int>,
    studyDailyStats: List<StudyDailyStatEntity>,
    mistakes: List<MistakeEntity>,
    reviewLogs: List<ReviewLogEntity>,
    publishedAnnualReports: Map<Int, AnnualReportResult>,
    onOpenPublishedReport: (Int) -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val sdf = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    var selectedYear by remember { mutableIntStateOf(today.year) }
    var selectedMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var chartMode by remember { mutableIntStateOf(0) } // 0=月度曲线, 1=月度热力图, 2=时段分布
    var tappedDayIndex by remember { mutableStateOf<Int?>(null) }
    var tappedHourIndex by remember { mutableStateOf<Int?>(null) }

    val mergedByDate = remember(studyDailyStats, stats.todayOnlineSeconds) {
        val map = linkedMapOf<String, StudyDailyStatEntity>()
        studyDailyStats.forEach { map[it.dateIso] = it }
        val todayIso = today.toString()
        val cur = map[todayIso]
        map[todayIso] = StudyDailyStatEntity(
            dateIso = todayIso,
            totalSeconds = maxOf(cur?.totalSeconds ?: 0, stats.todayOnlineSeconds),
            hourlySecondsJson = cur?.hourlySecondsJson ?: "{}",
            sessionCount = cur?.sessionCount ?: 1,
        )
        map
    }

    // Annual metrics for selectedYear
    val yearStats = remember(mergedByDate, selectedYear) {
        mergedByDate.values.filter { it.dateIso.startsWith("$selectedYear-") }
    }
    val yearTotalSeconds = remember(yearStats) { yearStats.sumOf { it.totalSeconds } }
    val yearActiveDays = remember(yearStats) { yearStats.count { it.totalSeconds >= 60 } }
    val yearAvgSeconds = remember(yearTotalSeconds, yearActiveDays) {
        if (yearActiveDays > 0) yearTotalSeconds / yearActiveDays else 0
    }
    val yearMistakesCount = remember(mistakes, selectedYear) {
        mistakes.count { Instant.ofEpochMilli(it.createdAtEpochMs).atZone(zone).year == selectedYear }
    }

    // Monthly daily seconds array for selectedMonth
    val daysInMonth = selectedMonth.lengthOfMonth()
    val monthDailySeconds = remember(mergedByDate, selectedMonth) {
        (1..daysInMonth).map { day ->
            val iso = selectedMonth.atDay(day).toString()
            mergedByDate[iso]?.totalSeconds ?: 0
        }
    }
    val monthTotalSeconds = remember(monthDailySeconds) { monthDailySeconds.sum() }
    val monthLitDays = remember(monthDailySeconds) { monthDailySeconds.count { it >= 60 } }

    // Monthly 24-hour distribution (in seconds for crisp label accuracy)
    val monthHourlySeconds = remember(mergedByDate, selectedMonth) {
        val prefix = "$selectedMonth-"
        val arr = IntArray(24)
        mergedByDate.values.filter { it.dateIso.startsWith(prefix) }.forEach { st ->
            runCatching {
                val obj = JSONObject(st.hourlySecondsJson)
                for (h in 0..23) {
                    val key = h.toString().padStart(2, '0')
                    arr[h] += obj.optInt(key, 0)
                }
            }
        }
        arr.toList()
    }

    val publishedForYear = publishedAnnualReports[selectedYear * 100]
    val publishedForMonth = publishedAnnualReports[selectedMonth.year * 100 + selectedMonth.monthValue]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + isolated live foreground auto-timer badge (zero sheet recomposition!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Storefront, contentDescription = null, tint = ArchiveAmber, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("深夜自习站 · 年度学习档案", style = MaterialTheme.typography.titleMedium, color = ArchiveInk)
            }
            LiveSessionClockBadge(liveSessionSecondsFlow)
        }

        // 1. Annual Summary Card (< 2026年 >) — Read-Only Annual Report Envelope (Admin-Controlled!)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ArchiveSheetCard,
            border = BorderStroke(1.dp, ArchiveBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${selectedYear} 年度总档案（永久严格留存）",
                        color = ArchiveInk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selectedYear -= 1 }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "上一年", tint = ArchiveMuted)
                        }
                        Text(
                            text = "$selectedYear",
                            color = ArchiveAmber,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                        IconButton(
                            onClick = { if (selectedYear < today.year) selectedYear += 1 },
                            enabled = selectedYear < today.year,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Outlined.ChevronRight,
                                contentDescription = "下一年",
                                tint = if (selectedYear < today.year) ArchiveMuted else ArchiveMuted.copy(alpha = 0.3f),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ArchiveMetricCell("全年总时长", formatHoursMinutes(yearTotalSeconds), ArchiveAmber, Modifier.weight(1.2f))
                    ArchiveMetricCell("活跃天数", "${yearActiveDays}天", ArchiveMint, Modifier.weight(0.9f))
                    ArchiveMetricCell("活跃日均", formatHoursMinutes(yearAvgSeconds), ArchiveInk, Modifier.weight(1f))
                    ArchiveMetricCell("当年错题", "${yearMistakesCount}题", ArchiveCoral, Modifier.weight(0.9f))
                }

                // Strictly Admin-Published Annual Report: users ONLY open once Admin publishes!
                if (publishedForYear != null) {
                    Button(
                        onClick = { onOpenPublishedReport(selectedYear * 100) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArchiveAmber,
                            contentColor = Color(0xFF15120D),
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("拆封 ${selectedYear} 年度学习总结报告（已签发）", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF111723),
                        border = BorderStroke(1.dp, ArchiveBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.LockClock,
                                contentDescription = null,
                                tint = ArchiveAmber.copy(alpha = 0.78f),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${selectedYear} 年度总结报告由管理员年末统一签发，你的每日/每小时记录正完整留存。",
                                color = ArchiveMuted,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
            }
        }

        // 2. Monthly Analytics Card with Multi-Month Back/Forward Navigation
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ArchiveSheetCard,
            border = BorderStroke(1.dp, ArchiveBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "${selectedMonth.year}年${selectedMonth.monthValue}月专注档案",
                            color = ArchiveInk,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                        )
                        Text(
                            text = "本月累计 ${formatHoursMinutes(monthTotalSeconds)} · 已点亮 $monthLitDays/$daysInMonth 天",
                            color = ArchiveMuted,
                            fontSize = 11.5.sp,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                selectedMonth = selectedMonth.minusMonths(1)
                                tappedDayIndex = null
                                tappedHourIndex = null
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "上个月", tint = ArchiveInk)
                        }
                        IconButton(
                            onClick = {
                                val next = selectedMonth.plusMonths(1)
                                if (!next.isAfter(YearMonth.from(today))) {
                                    selectedMonth = next
                                    tappedDayIndex = null
                                    tappedHourIndex = null
                                }
                            },
                            enabled = selectedMonth.isBefore(YearMonth.from(today)),
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                Icons.Outlined.ChevronRight,
                                contentDescription = "下个月",
                                tint = if (selectedMonth.isBefore(YearMonth.from(today))) ArchiveInk else ArchiveMuted.copy(alpha = 0.3f),
                            )
                        }
                    }
                }

                // Monthly Report Envelope if Admin published for this month!
                if (publishedForMonth != null) {
                    Button(
                        onClick = { onOpenPublishedReport(selectedMonth.year * 100 + selectedMonth.monthValue) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArchiveMint,
                            contentColor = Color(0xFF0A1914),
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("拆封 ${selectedMonth.year}年${selectedMonth.monthValue}月 月度学习复盘报告", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                }

                // 3-Segment View Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E131D))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("月度曲线", "月度热力图", "时段分布").forEachIndexed { idx, label ->
                        val active = chartMode == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) Color(0xFF232C3F) else Color.Transparent)
                                .clickable { chartMode = idx }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (active) ArchiveAmber else ArchiveMuted,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }

                when (chartMode) {
                    0 -> MonthlyBezierCurveChart(
                        month = selectedMonth,
                        dailySeconds = monthDailySeconds,
                        tappedDayIndex = tappedDayIndex,
                        onTapDay = { tappedDayIndex = it },
                    )
                    1 -> MonthlyHeatmapGrid(
                        month = selectedMonth,
                        dailySeconds = monthDailySeconds,
                    )
                    else -> MonthlyHourlyDistributionChart(
                        hourlySeconds = monthHourlySeconds,
                        tappedHourIndex = tappedHourIndex,
                        onTapHour = { tappedHourIndex = it },
                    )
                }
            }
        }

        // 3. Real FSRS Review Logs
        Text("真实错题复习记录（今日 ${stats.todayReviews} 题）", style = MaterialTheme.typography.titleSmall, color = ArchiveInk)
        if (reviewLogs.isEmpty()) {
            Text(
                text = "暂无错题回炉复习记录。前往工作台完成 FSRS 错题复习后，这里会自动沉淀真实记录。",
                color = ArchiveMuted,
                fontSize = 12.5.sp,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                reviewLogs.take(8).forEach { log ->
                    val ratingLabel = when (log.rating) {
                        1 -> "重来"
                        2 -> "困难"
                        3 -> "掌握"
                        else -> "轻松"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ArchiveSheetCard,
                        border = BorderStroke(1.dp, ArchiveBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "FSRS 错题回炉复习 · $ratingLabel",
                                    color = ArchiveInk,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = sdf.format(Date(log.reviewedAtEpochMs)),
                                    color = ArchiveMuted,
                                    fontSize = 11.5.sp,
                                )
                            }
                            Text("已归档", color = ArchiveMint, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyBezierCurveChart(
    month: YearMonth,
    dailySeconds: List<Int>,
    tappedDayIndex: Int?,
    onTapDay: (Int) -> Unit,
) {
    val rawMaxMin = ((dailySeconds.maxOrNull() ?: 0) / 60f)
    val niceMaxMin = remember(rawMaxMin) { computeNiceAxisMaxMinutes(rawMaxMin) }
    val niceMaxSec = (niceMaxMin * 60f).coerceAtLeast(60f)
    val peakIdx = dailySeconds.indices.maxByOrNull { dailySeconds[it] } ?: 0
    val activeIdx = tappedDayIndex ?: if ((dailySeconds.getOrNull(peakIdx) ?: 0) > 0) peakIdx else null

    val valuePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#FFCF6E")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val axisPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#8D99AE")
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.MONOSPACE
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "峰值 ${formatHoursMinutes(dailySeconds.maxOrNull() ?: 0)}",
                color = ArchiveMuted,
                fontSize = 11.sp,
            )
            if (activeIdx != null && activeIdx in dailySeconds.indices) {
                val dayNum = activeIdx + 1
                Text(
                    text = "${month.monthValue}月${dayNum}日 · ${formatHoursMinutes(dailySeconds[activeIdx])}",
                    color = ArchiveAmber,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                )
            } else {
                Text("点击曲线查看任意一天时长", color = ArchiveMuted, fontSize = 11.sp)
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0E1420))
                .pointerInput(dailySeconds.size) {
                    detectTapGestures { offset ->
                        val padLeft = 46.dp.toPx()
                        val padRight = 16.dp.toPx()
                        val usableW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                        val frac = ((offset.x - padLeft) / usableW).coerceIn(0f, 1f)
                        val idx = (frac * (dailySeconds.size - 1)).toInt().coerceIn(0, dailySeconds.lastIndex)
                        onTapDay(idx)
                    }
                },
        ) {
            val padLeft = 46.dp.toPx()
            val padRight = 16.dp.toPx()
            val padTop = 26.dp.toPx()
            val padBottom = 18.dp.toPx()
            val w = (size.width - padLeft - padRight).coerceAtLeast(1f)
            val h = (size.height - padTop - padBottom).coerceAtLeast(1f)

            axisPaint.textSize = 9.5.sp.toPx()
            valuePaint.textSize = 10.sp.toPx()

            // Left Y-axis ticks (4 levels: max, 2/3, 1/3, 0) + horizontal guides
            val steps = 3
            for (g in 0..steps) {
                val frac = 1f - g.toFloat() / steps.toFloat()
                val gy = padTop + h * (g.toFloat() / steps.toFloat())
                drawLine(
                    color = Color(0x1AF4EFE6),
                    start = Offset(padLeft, gy),
                    end = Offset(size.width - padRight, gy),
                    strokeWidth = 1.dp.toPx(),
                )
                val tickMin = (niceMaxMin * frac).roundToInt()
                val tickLabel = formatAxisTickMinutes(tickMin)
                drawContext.canvas.nativeCanvas.drawText(
                    tickLabel,
                    padLeft - 6.dp.toPx(),
                    gy + 3.5.dp.toPx(),
                    axisPaint,
                )
            }

            if (dailySeconds.size < 2) return@Canvas
            val pts = dailySeconds.mapIndexed { i, sec ->
                val x = padLeft + w * (i.toFloat() / (dailySeconds.size - 1).toFloat())
                val ratio = (sec.toFloat() / niceMaxSec).coerceIn(0f, 1f)
                val y = padTop + h * (1f - ratio)
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.lastIndex) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, padTop + h)
                lineTo(pts.first().x, padTop + h)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x55FFCF6E), Color(0x05FFCF6E)),
                    startY = padTop,
                    endY = padTop + h,
                ),
            )
            drawPath(
                path = linePath,
                color = ArchiveAmber,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
            )

            // Draw dots + direct duration labels above non-zero points (preventing X-overlap)
            var lastLabelX = -1000f
            val minLabelSpacing = 44.dp.toPx()
            pts.forEachIndexed { idx, p ->
                val sec = dailySeconds[idx]
                val isHighlight = idx == activeIdx
                if (sec > 0 || isHighlight) {
                    drawCircle(
                        color = if (isHighlight) ArchiveMint else ArchiveAmber,
                        radius = if (isHighlight) 4.8.dp.toPx() else 2.6.dp.toPx(),
                        center = p,
                    )
                    if (sec > 0 && (isHighlight || (p.x - lastLabelX) >= minLabelSpacing)) {
                        val lbl = formatHoursMinutes(sec)
                        val tx = p.x.coerceIn(padLeft + 16.dp.toPx(), size.width - padRight - 16.dp.toPx())
                        val ty = (p.y - 9.dp.toPx()).coerceAtLeast(13.dp.toPx())
                        valuePaint.color = if (isHighlight) {
                            android.graphics.Color.parseColor("#63F2B6")
                        } else {
                            android.graphics.Color.parseColor("#FFCF6E")
                        }
                        drawContext.canvas.nativeCanvas.drawText(lbl, tx, ty, valuePaint)
                        lastLabelX = p.x
                    }
                }
            }
        }

        // X-axis day ticks aligned with padLeft..padRight
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 42.dp, end = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf(1, 5, 10, 15, 20, 25, dailySeconds.size).forEach { d ->
                Text(
                    text = "${month.monthValue}-$d",
                    color = ArchiveMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun MonthlyHeatmapGrid(
    month: YearMonth,
    dailySeconds: List<Int>,
) {
    val firstDayOfWeek = month.atDay(1).dayOfWeek.value // 1=Mon .. 7=Sun
    val leadingBlanks = firstDayOfWeek - 1
    val maxSec = dailySeconds.maxOrNull()?.coerceAtLeast(600) ?: 600
    val cells = buildList<Int?> {
        repeat(leadingBlanks) { add(null) }
        for (d in 1..dailySeconds.size) add(d)
        while (size % 7 != 0) add(null)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { wd ->
                Text(
                    text = wd,
                    color = ArchiveMuted,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                week.forEach { dayNum ->
                    if (dayNum == null) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1.05f))
                    } else {
                        val sec = dailySeconds[dayNum - 1]
                        val ratio = (sec.toFloat() / maxSec.toFloat()).coerceIn(0f, 1f)
                        val tileColor = when {
                            sec <= 0 -> Color(0xFF101622)
                            ratio < 0.30f -> Color(0xFF284359)
                            ratio < 0.65f -> Color(0xFF3A678A)
                            else -> Color(0xFF5386AE)
                        }
                        val labelText = when {
                            sec >= 3600 -> String.format(Locale.US, "%.1fh", sec / 3600f)
                            sec >= 60 -> "${sec / 60}m"
                            sec > 0 -> "${sec}s"
                            else -> ""
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.0f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(tileColor)
                                .padding(2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (labelText.isNotEmpty()) {
                                Text(
                                    text = labelText,
                                    color = Color.White,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = "$dayNum",
                                color = if (sec > 0) Color(0xFFDDE7F4) else ArchiveMuted.copy(alpha = 0.55f),
                                fontSize = 9.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyHourlyDistributionChart(
    hourlySeconds: List<Int>,
    tappedHourIndex: Int?,
    onTapHour: (Int) -> Unit,
) {
    val rawMaxMin = ((hourlySeconds.maxOrNull() ?: 0) / 60f)
    val niceMaxMin = remember(rawMaxMin) { computeNiceAxisMaxMinutes(rawMaxMin) }
    val niceMaxSec = (niceMaxMin * 60f).coerceAtLeast(60f)
    val peakHour = hourlySeconds.indices.maxByOrNull { hourlySeconds[it] } ?: 21
    val activeHour = tappedHourIndex ?: if ((hourlySeconds.getOrNull(peakHour) ?: 0) > 0) peakHour else null

    val axisPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#8D99AE")
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.MONOSPACE
        }
    }
    val xAxisPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#8D99AE")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
        }
    }
    val barValuePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#FFCF6E")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("24 小时学习时段分布（点击柱体查看）", color = ArchiveMuted, fontSize = 11.sp)
            if (activeHour != null && activeHour in hourlySeconds.indices && hourlySeconds[activeHour] > 0) {
                Text(
                    text = "${activeHour.toString().padStart(2, '0')}:00 · ${formatHoursMinutes(hourlySeconds[activeHour])}",
                    color = ArchiveMint,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                )
            } else {
                Text("按小时自动聚合", color = ArchiveMuted, fontSize = 11.sp)
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0E1420))
                .pointerInput(hourlySeconds.size) {
                    detectTapGestures { offset ->
                        val padLeft = 44.dp.toPx()
                        val padRight = 12.dp.toPx()
                        val usableW = (size.width - padLeft - padRight).coerceAtLeast(1f)
                        val idx = (((offset.x - padLeft) / usableW) * 24f).toInt().coerceIn(0, 23)
                        onTapHour(idx)
                    }
                },
        ) {
            val padLeft = 44.dp.toPx()
            val padRight = 12.dp.toPx()
            val padTop = 24.dp.toPx()
            val padBottom = 24.dp.toPx()
            val w = (size.width - padLeft - padRight).coerceAtLeast(1f)
            val h = (size.height - padTop - padBottom).coerceAtLeast(1f)

            axisPaint.textSize = 9.5.sp.toPx()
            xAxisPaint.textSize = 9.5.sp.toPx()
            barValuePaint.textSize = 9.5.sp.toPx()

            // Y-axis ticks & horizontal guide lines
            val steps = 3
            for (g in 0..steps) {
                val frac = 1f - g.toFloat() / steps.toFloat()
                val gy = padTop + h * (g.toFloat() / steps.toFloat())
                drawLine(
                    color = Color(0x1AF4EFE6),
                    start = Offset(padLeft, gy),
                    end = Offset(size.width - padRight, gy),
                    strokeWidth = 1.dp.toPx(),
                )
                val tickMin = (niceMaxMin * frac).roundToInt()
                drawContext.canvas.nativeCanvas.drawText(
                    formatAxisTickMinutes(tickMin),
                    padLeft - 6.dp.toPx(),
                    gy + 3.5.dp.toPx(),
                    axisPaint,
                )
            }

            // 24 exact hour columns
            val slotW = w / 24f
            val barW = (slotW * 0.66f).coerceAtLeast(2.dp.toPx())
            val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            for (hour in 0..23) {
                val sec = hourlySeconds.getOrElse(hour) { 0 }
                val cx = padLeft + slotW * (hour + 0.5f)
                val ratio = if (sec > 0) (sec.toFloat() / niceMaxSec).coerceIn(0.06f, 1f) else 0.03f
                val barH = h * ratio
                val topY = padTop + h - barH
                val barCol = when {
                    sec <= 0 -> Color(0xFF1F2736)
                    hour == activeHour -> ArchiveAmber
                    hour >= 22 || hour <= 4 -> Color(0xFF7B9DFF)
                    else -> ArchiveMint.copy(alpha = 0.80f)
                }
                drawRoundRect(
                    color = barCol,
                    topLeft = Offset(cx - barW / 2f, topY),
                    size = Size(barW, barH),
                    cornerRadius = corner,
                )
                // Direct duration label right above every non-zero bar!
                if (sec > 0) {
                    val lbl = formatHoursMinutes(sec)
                    barValuePaint.color = if (hour == activeHour) {
                        android.graphics.Color.parseColor("#FFCF6E")
                    } else {
                        android.graphics.Color.parseColor("#D5DEE9")
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        lbl,
                        cx,
                        (topY - 5.dp.toPx()).coerceAtLeast(12.dp.toPx()),
                        barValuePaint,
                    )
                }
                // Exact aligned X-axis ticks at 0, 4, 8, 12, 16, 20, 23 (never misaligned!)
                if (hour in listOf(0, 4, 8, 12, 16, 20, 23)) {
                    drawContext.canvas.nativeCanvas.drawText(
                        "${hour}点",
                        cx,
                        padTop + h + 15.dp.toPx(),
                        xAxisPaint,
                    )
                }
            }
        }
    }
}

@Composable
fun AnnualWrappedReportDialog(
    report: AnnualReportResult,
    targetSchool: String,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0C111B),
            border = BorderStroke(1.dp, ArchiveAmber.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0x28FFCF6E),
                        border = BorderStroke(1.dp, ArchiveAmber.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = if (report.usedLiveLlm) "${report.year} 年度报告 · 通道二 AI 亲笔" else "${report.year} 年度学习报告",
                            color = ArchiveAmber,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = ArchiveMuted)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF28191D), Color(0xFF152033)),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("年度关键词", color = ArchiveMuted, fontSize = 11.5.sp)
                        Text(
                            text = report.yearKeyword,
                            color = ArchiveAmber,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                        )
                        Text(
                            text = report.personaTitle,
                            color = ArchiveInk,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (report.personaBadge.isNotBlank()) {
                            Text(report.personaBadge, color = ArchiveMint, fontSize = 12.5.sp)
                        }
                    }
                }

                Text(
                    text = report.headlineSummary,
                    color = ArchiveInk,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                )

                if (report.highlights.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        report.highlights.forEach { h ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ArchiveSheetCard,
                                border = BorderStroke(1.dp, ArchiveBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(h.title, color = ArchiveMuted, fontSize = 11.5.sp)
                                        Spacer(Modifier.height(2.dp))
                                        Text(h.note, color = ArchiveInk.copy(alpha = 0.9f), fontSize = 12.5.sp)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = h.metric,
                                        color = ArchiveAmber,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                if (report.timeStory.isNotBlank()) {
                    WrappedNarrativeBlock("时间长河 · 深夜陪伴", report.timeStory)
                }
                if (report.mistakeBattleStory.isNotBlank()) {
                    WrappedNarrativeBlock("错题攻坚 · 破茧之路", report.mistakeBattleStory)
                }

                HorizontalDivider(color = ArchiveBorder)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0x1AFFCF6E),
                    border = BorderStroke(1.dp, ArchiveAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("写给奔赴「$targetSchool」的你", color = ArchiveAmber, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text(report.letterToFuture, color = ArchiveInk, fontSize = 13.5.sp, lineHeight = 21.sp)
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = ArchiveAmber, contentColor = Color(0xFF15120D)),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("珍藏这份年度报告", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun WrappedNarrativeBlock(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ArchiveSheetCard,
        border = BorderStroke(1.dp, ArchiveBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = ArchiveMint, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = ArchiveInk.copy(alpha = 0.92f), fontSize = 13.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun ArchiveMetricCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0E1420))
            .padding(horizontal = 6.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(label, color = ArchiveMuted, fontSize = 10.sp, maxLines = 1)
    }
}

private fun computeNiceAxisMaxMinutes(rawMaxMin: Float): Int {
    if (rawMaxMin <= 10f) return 15
    if (rawMaxMin <= 25f) return 30
    if (rawMaxMin <= 50f) return 60
    if (rawMaxMin <= 110f) return 120
    if (rawMaxMin <= 220f) return 240
    if (rawMaxMin <= 450f) return 480
    return (ceil(rawMaxMin / 120f).toInt() * 120).coerceAtLeast(600)
}

private fun formatAxisTickMinutes(mins: Int): String = when {
    mins <= 0 -> "0分"
    mins < 60 -> "${mins}分"
    mins % 60 == 0 -> "${mins / 60}小时"
    else -> String.format(Locale.US, "%.1fh", mins / 60f)
}

private fun formatHoursMinutes(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return when {
        s < 60 -> "${s}秒"
        s < 3600 -> "${s / 60}分"
        else -> "${s / 3600}h${(s % 3600) / 60}m"
    }
}

private fun formatExactClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", h, m, sec)
    } else {
        String.format(Locale.US, "%02d:%02d", m, sec)
    }
}
