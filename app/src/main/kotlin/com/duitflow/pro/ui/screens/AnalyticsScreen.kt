package com.duitflow.pro.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duitflow.pro.data.model.CategoryItem
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.data.model.WeekStart
import com.duitflow.pro.ui.AnalyticsPeriod
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.EmptyStateCard
import com.duitflow.pro.ui.components.IconRegistry
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.ceil

private data class ChartBarPoint(
    val label: String,
    val fullLabel: String,
    val amount: Double,
    val checkDailyLimit: Boolean
)

@Composable
fun AnalyticsScreen(
    period: AnalyticsPeriod,
    selectedMonth: YearMonth,
    transactions: List<TransactionItem>,
    categories: List<CategoryItem>,
    settings: UserSettings,
    onSelectPeriod: (AnalyticsPeriod) -> Unit,
    onToggleWeekStart: () -> Unit
) {
    val today = LocalDate.now()
    var selectedBarIndex by remember(period, selectedMonth, settings.weekStart) { mutableIntStateOf(-1) }

    val (periodTransactions, barPoints) = remember(period, selectedMonth, transactions, settings.weekStart) {
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }
        when (period) {
            AnalyticsPeriod.DAY -> {
                val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
                val filtered = expenses.filter { tx ->
                    runCatching { LocalDate.parse(tx.date) == today }.getOrDefault(false)
                }
                val bars = days.map { d ->
                    val sum = expenses.filter { it.date == d.toString() }.sumOf { it.amount }
                    ChartBarPoint(
                        label = d.format(DateTimeFormatter.ofPattern("E")).take(2),
                        fullLabel = d.format(DateTimeFormatter.ofPattern("EEE, d MMM")),
                        amount = sum,
                        checkDailyLimit = true
                    )
                }
                filtered to bars
            }

            AnalyticsPeriod.WEEK -> {
                val firstDow = if (settings.weekStart == WeekStart.SUN) DayOfWeek.SUNDAY else DayOfWeek.MONDAY
                val weekStartDate = today.with(TemporalAdjusters.previousOrSame(firstDow))
                val weekDates = (0L..6L).map { weekStartDate.plusDays(it) }
                val weekSet = weekDates.map { it.toString() }.toSet()
                val filtered = expenses.filter { it.date in weekSet }
                val bars = weekDates.map { d ->
                    val sum = filtered.filter { it.date == d.toString() }.sumOf { it.amount }
                    ChartBarPoint(
                        label = d.format(DateTimeFormatter.ofPattern("E")).take(2),
                        fullLabel = d.format(DateTimeFormatter.ofPattern("EEE, d MMM")),
                        amount = sum,
                        checkDailyLimit = true
                    )
                }
                filtered to bars
            }

            AnalyticsPeriod.MONTH -> {
                val filtered = expenses.filter { tx ->
                    runCatching { YearMonth.from(LocalDate.parse(tx.date)) == selectedMonth }.getOrDefault(false)
                }
                val daysCount = selectedMonth.lengthOfMonth()
                val bars = (1..daysCount).map { day ->
                    val d = selectedMonth.atDay(day)
                    val sum = filtered.filter { it.date == d.toString() }.sumOf { it.amount }
                    ChartBarPoint(
                        label = if (day == 1 || day % 5 == 0 || day == daysCount) day.toString() else "",
                        fullLabel = d.format(DateTimeFormatter.ofPattern("d MMM yyyy")),
                        amount = sum,
                        checkDailyLimit = true
                    )
                }
                filtered to bars
            }

            AnalyticsPeriod.YEAR -> {
                val year = selectedMonth.year
                val filtered = expenses.filter { tx ->
                    runCatching { LocalDate.parse(tx.date).year == year }.getOrDefault(false)
                }
                val bars = (1..12).map { m ->
                    val ym = YearMonth.of(year, m)
                    val sum = filtered.filter { tx ->
                        runCatching { YearMonth.from(LocalDate.parse(tx.date)) == ym }.getOrDefault(false)
                    }.sumOf { it.amount }
                    ChartBarPoint(
                        label = ym.format(DateTimeFormatter.ofPattern("MMM")).take(1),
                        fullLabel = ym.format(DateTimeFormatter.ofPattern("MMM yyyy")),
                        amount = sum,
                        checkDailyLimit = false
                    )
                }
                filtered to bars
            }
        }
    }

    val totalSpent = remember(periodTransactions) { periodTransactions.sumOf { it.amount } }
    val categoryTotals = remember(periodTransactions, categories) {
        periodTransactions
            .groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                val icon = categories.firstOrNull { it.name == cat }?.icon ?: list.firstOrNull()?.icon ?: "category"
                Triple(cat, icon, sum)
            }
            .sortedByDescending { it.third }
    }

    var animTrigger by remember(period, selectedMonth) { mutableStateOf(false) }
    LaunchedEffect(period, selectedMonth) { animTrigger = true }
    val barGrowth by animateFloatAsState(
        targetValue = if (animTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 600),
        label = "bar_growth"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BackgroundDark),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Analytics", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, fontWeight = FontWeight.Black)
        }

        // Pemilih Tempoh: Day | Week | Month | Year
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnalyticsPeriod.entries.forEach { p ->
                    val selected = p == period
                    val label = when (p) {
                        AnalyticsPeriod.DAY -> "Day"
                        AnalyticsPeriod.WEEK -> "Week"
                        AnalyticsPeriod.MONTH -> "Month"
                        AnalyticsPeriod.YEAR -> "Year"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) EmeraldPrimary else SurfaceDark)
                            .clickable { onSelectPeriod(p) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) BackgroundDark else TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Kad Week Starts On
        item {
            DuitCard(onClick = onToggleWeekStart, containerColor = SurfaceDark) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(EmeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
Icon(Icons.Rounded.CalendarViewWeek, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
}
Column {
Text("Week Starts On", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
Text("Tap to switch Sunday / Monday", color = TextSecondary, fontSize = 12.sp)
}
}
Box(
modifier = Modifier
.clip(RoundedCornerShape(10.dp))
.background(EmeraldSoft)
.padding(horizontal = 12.dp, vertical = 6.dp)
) {
Text(
text = if (settings.weekStart == WeekStart.SUN) "Sunday" else "Monday",
color = EmeraldPrimary,
fontWeight = FontWeight.Bold,
fontSize = 12.sp
)
}
}
}
}
// Kad Graf Utama dengan Nombor di Sebelah Kiri & Legenda Bersih
item {
val periodTitle = when (period) {
AnalyticsPeriod.DAY -> "Today Spending"
AnalyticsPeriod.WEEK -> "Week Spending"
AnalyticsPeriod.MONTH -> "Month Spending"
AnalyticsPeriod.YEAR -> "Year Spending"
}
val rawMax = maxOf(
barPoints.maxOfOrNull { it.amount } ?: 0.0,
if (period != AnalyticsPeriod.YEAR) settings.dailyLimit * 1.25 else 0.0,
10.0
)
val chartMax = ceil(rawMax / 5.0) * 5.0
val chartMid = chartMax / 2.0
DuitCard(containerColor = SurfaceDark) {
Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
Row(
modifier = Modifier.fillMaxWidth(),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.Top
) {
Column {
Text(periodTitle, color = TextSecondary, fontSize = 12.sp)
Spacer(Modifier.height(2.dp))
Text(
text = formatMoney(totalSpent, settings.currencySymbol),
color = TextPrimary,
fontWeight = FontWeight.Black,
fontSize = 24.sp
)
if (selectedBarIndex in barPoints.indices) {
val pt = barPoints[selectedBarIndex]
Text(
text = "${pt.fullLabel}: ${formatMoney(pt.amount, settings.currencySymbol)}",
color = EmeraldPrimary,
fontSize = 12.sp,
fontWeight = FontWeight.SemiBold
)
}
}
Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
if (period != AnalyticsPeriod.YEAR) {
Text(
text = "Limit: ${formatMoney(settings.dailyLimit, settings.currencySymbol)}/day",
color = TextSecondary,
fontSize = 11.sp
)
}
// Legenda Bulatan Warna Bersih (Tiada simbol pelik)
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(EmeraldPrimary))
Text("Normal", color = EmeraldPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
}
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(RoseExpense))
Text("Over limit", color = RoseExpense, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
}
}
}
}
// Graf dengan Kolum Nombor di Sebelah Kiri (Y-Axis)
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.Top
) {
// Kolum Nombor Y-Axis (Atas, Tengah, 0)
Column(
modifier = Modifier
.height(170.dp)
.padding(end = 8.dp),
verticalArrangement = Arrangement.SpaceBetween,
horizontalAlignment = Alignment.End
) {
Text(
text = "${settings.currencySymbol}${chartMax.toInt()}",
color = TextMuted,
fontSize = 10.sp,
fontWeight = FontWeight.SemiBold
)
Text(
text = "${settings.currencySymbol}${if (chartMid % 1.0 == 0.0) chartMid.toInt().toString() else String.format("%.1f", chartMid)}",
color = TextMuted,
fontSize = 10.sp,
fontWeight = FontWeight.SemiBold
)
Text(
text = "${settings.currencySymbol}0",
color = TextMuted,
fontSize = 10.sp,
fontWeight = FontWeight.SemiBold
)
}
// Kawasan Bar & Label Hari
Column(modifier = Modifier.weight(1f)) {
Canvas(
modifier = Modifier
.fillMaxWidth()
.height(170.dp)
.pointerInput(barPoints) {
detectTapGestures { offset ->
if (barPoints.isNotEmpty()) {
val slotW = size.width / barPoints.size.toFloat()
val idx = (offset.x / slotW).toInt().coerceIn(0, barPoints.lastIndex)
selectedBarIndex = if (selectedBarIndex == idx) -1 else idx
}
}
}
) {
val w = size.width
val h = size.height
// Garis Grid Mendatar (Atas, Tengah, Bawah)
listOf(0f, h / 2f, h).forEach { yPos ->
drawLine(
color = BorderSubtle.copy(alpha = 0.45f),
start = Offset(0f, yPos),
end = Offset(w, yPos),
strokeWidth = 1.dp.toPx()
)
}
// Garis Putus-putus Daily Limit
if (period != AnalyticsPeriod.YEAR && settings.dailyLimit > 0.0) {
val limitRatio = (settings.dailyLimit / chartMax).toFloat().coerceIn(0f, 1f)
val limitY = h * (1f - limitRatio)
drawLine(
color = RoseExpense.copy(alpha = 0.65f),
start = Offset(0f, limitY),
end = Offset(w, limitY),
strokeWidth = 1.5.dp.toPx(),
pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
)
}
// Lukis Bar Perbelanjaan
if (barPoints.isNotEmpty()) {
val slotW = w / barPoints.size.toFloat()
val barW = (slotW * 0.42f).coerceIn(4.dp.toPx(), 20.dp.toPx())
barPoints.forEachIndexed { idx, pt ->
if (pt.amount > 0.0) {
val ratio = ((pt.amount / chartMax).toFloat() * barGrowth).coerceIn(0.02f, 1f)
val barH = h * ratio
val left = idx * slotW + (slotW - barW) / 2f
val top = h - barH
val isOver = pt.checkDailyLimit && pt.amount > settings.dailyLimit
val barColor = if (isOver) RoseExpense else EmeraldPrimary
drawRoundRect(
color = barColor,
topLeft = Offset(left, top),
size = Size(barW, barH),
cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
)
}
}
}
}
Spacer(Modifier.height(6.dp))
// Label Hari di Bawah Bar (Su, Mo, Tu...)
Row(modifier = Modifier.fillMaxWidth()) {
barPoints.forEachIndexed { idx, pt ->
Text(
text = pt.label,
modifier = Modifier.weight(1f),
textAlign = TextAlign.Center,
color = if (selectedBarIndex == idx) EmeraldPrimary else TextMuted,
fontSize = 11.sp,
fontWeight = if (selectedBarIndex == idx) FontWeight.Bold else FontWeight.Normal,
maxLines = 1
)
}
}
}
}
}
}
}
// Pecahan Mengikut Kategori (Category Breakdown)
item {
Spacer(Modifier.height(4.dp))
Text("Category Breakdown", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
}
if (categoryTotals.isEmpty()) {
item {
EmptyStateCard(
icon = Icons.Rounded.PieChart,
title = "No spending data",
subtitle = "Transactions recorded in this period will break down here."
)
}
} else {
items(categoryTotals, key = { it.first }) { (catName, catIcon, sum) ->
val pct = if (totalSpent > 0.0) ((sum / totalSpent) * 100.0).toInt() else 0
val ratio = if (totalSpent > 0.0) (sum / totalSpent).toFloat().coerceIn(0f, 1f) else 0f
DuitCard(containerColor = SurfaceDark) {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
Box(
modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(RoseSoft),
contentAlignment = Alignment.Center
) {
Icon(IconRegistry.resolve(catIcon), contentDescription = null, tint = RoseExpense, modifier = Modifier.size(18.dp))
}
Text(catName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
}
Text(
text = "${formatMoney(sum, settings.currencySymbol)} ($pct%)",
color = TextPrimary,
fontWeight = FontWeight.SemiBold,
fontSize = 13.sp
)
}
LinearProgressIndicator(
progress = { ratio },
modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
color = RoseExpense,
trackColor = SurfaceElevated
)
}
}
}
}
}
}



