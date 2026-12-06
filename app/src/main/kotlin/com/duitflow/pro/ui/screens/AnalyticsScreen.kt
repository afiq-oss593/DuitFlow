package com.duitflow.pro.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duitflow.pro.data.model.CategoryItem
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.data.model.WeekStart
import com.duitflow.pro.ui.AnalyticsPeriod
import com.duitflow.pro.ui.components.CategorySubcategoryIconBox
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.EmptyStateCard
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.theme.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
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
    val context = LocalContext.current
    val today = LocalDate.now()
    var periodOffset by remember(period) { mutableIntStateOf(0) }
    var selectedBarIndex by remember(period, periodOffset, selectedMonth, settings.weekStart) { mutableIntStateOf(-1) }
    var drillDownCategory by remember { mutableStateOf<String?>(null) }

    val (periodTransactions, barPoints, periodRangeLabel) = remember(period, periodOffset, selectedMonth, transactions, settings.weekStart) {
        val expenses = transactions.filter {
            it.type == TransactionType.EXPENSE && !it.category.equals("Transfer - own", ignoreCase = true)
        }
        when (period) {
            AnalyticsPeriod.DAY -> {
                val targetDay = today.plusDays(periodOffset.toLong())
                val days = (6 downTo 0).map { targetDay.minusDays(it.toLong()) }
                val filtered = expenses.filter { tx ->
                    runCatching { LocalDate.parse(tx.date) == targetDay }.getOrDefault(false)
                }
                val bars = days.map { d ->
                    val sum = expenses.filter { it.date == d.toString() }.sumOf { it.amount }
                    ChartBarPoint(
                        label = d.format(DateTimeFormatter.ofPattern("E", Locale.US)).take(2),
                        fullLabel = d.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US)),
                        amount = sum,
                        checkDailyLimit = true
                    )
                }
                val lbl = if (periodOffset == 0) "Today (${targetDay.format(DateTimeFormatter.ofPattern("d MMM", Locale.US))})"
                else targetDay.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US))
                Triple(filtered, bars, lbl)
            }

            AnalyticsPeriod.WEEK -> {
                val firstDow = if (settings.weekStart == WeekStart.SUN) DayOfWeek.SUNDAY else DayOfWeek.MONDAY
                val baseStart = today.with(TemporalAdjusters.previousOrSame(firstDow)).plusWeeks(periodOffset.toLong())
                val weekDates = (0L..6L).map { baseStart.plusDays(it) }
                val weekSet = weekDates.map { it.toString() }.toSet()
                val filtered = expenses.filter { it.date in weekSet }
                val bars = weekDates.map { d ->
                    val sum = filtered.filter { it.date == d.toString() }.sumOf { it.amount }
                    ChartBarPoint(
                        label = d.format(DateTimeFormatter.ofPattern("E", Locale.US)).take(2),
                        fullLabel = d.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US)),
                        amount = sum,
                        checkDailyLimit = true
                    )
                }
                val endDay = weekDates.last()
                val lbl = "${baseStart.format(DateTimeFormatter.ofPattern("d MMM", Locale.US))} – ${endDay.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US))}"
                Triple(filtered, bars, lbl)
            }

            AnalyticsPeriod.MONTH -> {
                val targetYm = selectedMonth.plusMonths(periodOffset.toLong())
                val filtered = expenses.filter { tx ->
                    runCatching { YearMonth.from(LocalDate.parse(tx.date)) == targetYm }.getOrDefault(false)
                }
                val daysCount = targetYm.lengthOfMonth()
                val bars = (1..daysCount).map { day ->
                    val d = targetYm.atDay(day)
                    val sum = filtered.filter { it.date == d.toString() }.sumOf { it.amount }
                    ChartBarPoint(
                        label = day.toString(),
                        fullLabel = d.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)),
                        amount = sum,
                        checkDailyLimit = true
                    )
                }
                val lbl = targetYm.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
                Triple(filtered, bars, lbl)
            }

            AnalyticsPeriod.YEAR -> {
                val targetYear = selectedMonth.year + periodOffset
                val filtered = expenses.filter { tx ->
                    runCatching { LocalDate.parse(tx.date).year == targetYear }.getOrDefault(false)
                }
                val bars = (1..12).map { m ->
                    val ym = YearMonth.of(targetYear, m)
                    val sum = filtered.filter { tx ->
                        runCatching { YearMonth.from(LocalDate.parse(tx.date)) == ym }.getOrDefault(false)
                    }.sumOf { it.amount }
                    ChartBarPoint(
                        label = ym.format(DateTimeFormatter.ofPattern("MMM", Locale.US)).take(1),
                        fullLabel = ym.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)),
                        amount = sum,
                        checkDailyLimit = false
                    )
                }
                Triple(filtered, bars, targetYear.toString())
            }
        }
    }

    val totalSpent = remember(periodTransactions) { periodTransactions.sumOf { it.amount } }
    val categoryTotals = remember(periodTransactions, categories) {
        periodTransactions
            .groupBy { it.category.trim().replaceFirstChar { ch -> ch.uppercase() } }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                val icon = categories.firstOrNull { it.name.equals(cat, ignoreCase = true) }?.icon ?: list.firstOrNull()?.icon ?: "category"
                Triple(cat, icon, sum)
            }
            .sortedByDescending { it.third }
    }

    // Dialog Butiran Kategori (Apabila ketik Kemahuan / Keperluan dll.)
    drillDownCategory?.let { chosenCat ->
        val catTxs = remember(periodTransactions, chosenCat) {
            periodTransactions
                .filter { it.category.equals(chosenCat, ignoreCase = true) }
                .sortedByDescending { it.date }
        }
        val subTotals = remember(catTxs) {
            catTxs.groupBy { it.subcategory.trim().ifBlank { "Lain-lain" }.replaceFirstChar { c -> c.uppercase() } }
                .map { (sub, list) -> sub to list.sumOf { it.amount } }
                .sortedByDescending { it.second }
        }
        var selectedSubFilter by remember(chosenCat) { mutableStateOf("ALL") }
        val visibleCatTxs = remember(catTxs, selectedSubFilter) {
            if (selectedSubFilter == "ALL") catTxs
            else catTxs.filter {
                val s = it.subcategory.trim().ifBlank { "Lain-lain" }
                s.equals(selectedSubFilter, ignoreCase = true)
            }
        }

        AlertDialog(
            onDismissRequest = { drillDownCategory = null },
            containerColor = SurfaceDark,
shape = RoundedCornerShape(22.dp),
title = {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
CategorySubcategoryIconBox(category = chosenCat, subcategory = "", isIncome = false, sizeDp = 38)
Column {
Text(chosenCat, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 17.sp)
Text(
"${catTxs.size} transaksi • ${formatMoney(catTxs.sumOf { it.amount }, settings.currencySymbol)}",
color = EmeraldPrimary,
fontSize = 12.sp,
fontWeight = FontWeight.SemiBold
)
}
}
IconButton(onClick = { drillDownCategory = null }) {
Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = TextMuted)
}
}
},
text = {
Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
// Pil Penapis Subkategori di Atas
Row(
modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
horizontalArrangement = Arrangement.spacedBy(6.dp)
) {
val allActive = selectedSubFilter == "ALL"
Box(
modifier = Modifier
.clip(CircleShape)
.background(if (allActive) EmeraldPrimary else SurfaceElevated)
.clickable { selectedSubFilter = "ALL" }
.padding(horizontal = 12.dp, vertical = 6.dp)
) {
Text("Semua (${catTxs.size})", color = if (allActive) BackgroundDark else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
}
subTotals.forEach { (subName, subSum) ->
val isSel = selectedSubFilter.equals(subName, ignoreCase = true)
val subEmo = SubcategoryIconResolver.resolveIcon(chosenCat, if (subName == "Lain-lain") "" else subName, false, context)
Box(
modifier = Modifier
.clip(CircleShape)
.background(if (isSel) EmeraldPrimary else SurfaceElevated)
.clickable { selectedSubFilter = subName }
.padding(horizontal = 12.dp, vertical = 6.dp)
) {
Text(
"$subEmo $subName (${formatMoney(subSum, settings.currencySymbol)})",
color = if (isSel) BackgroundDark else TextSecondary,
fontSize = 11.sp,
fontWeight = FontWeight.Bold
)
}
}
}
// Senarai Transaksi Ikut Tarikh Terkini
Column(
modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
verticalArrangement = Arrangement.spacedBy(8.dp)
) {
visibleCatTxs.take(15).forEach { tx ->
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(12.dp))
.background(SurfaceElevated)
.padding(10.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(10.dp)
) {
CategorySubcategoryIconBox(category = tx.category, subcategory = tx.subcategory, isIncome = false, sizeDp = 36)
Column(modifier = Modifier.weight(1f)) {
Text(tx.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
Text(
buildString {
if (tx.subcategory.isNotBlank()) append("${tx.subcategory} • ")
append(tx.date)
if (tx.accountName.isNotBlank()) append(" • ${tx.accountName}")
},
color = TextSecondary,
fontSize = 11.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
}
Text(formatMoney(tx.amount, settings.currencySymbol), color = RoseExpense, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}
}
}
}
},
confirmButton = {
TextButton(onClick = { drillDownCategory = null }) { Text("Tutup", color = EmeraldPrimary, fontWeight = FontWeight.Bold) }
}
)
}
var animTrigger by remember(period, periodOffset, selectedMonth) { mutableStateOf(false) }
LaunchedEffect(period, periodOffset, selectedMonth) { animTrigger = true }
val barGrowth by animateFloatAsState(
targetValue = if (animTrigger) 1f else 0f,
animationSpec = tween(durationMillis = 500),
label = "bar_growth"
)
LazyColumn(
modifier = Modifier.fillMaxSize().background(BackgroundDark),
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
verticalArrangement = Arrangement.spacedBy(12.dp)
) {
item {
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
Text("Analytics", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, fontWeight = FontWeight.Black)
if (periodOffset != 0) {
Box(
modifier = Modifier
.clip(CircleShape)
.background(EmeraldSoft)
.clickable { periodOffset = 0 }
.padding(horizontal = 12.dp, vertical = 6.dp)
) {
Text("Hari Ini", color = EmeraldPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
}
}
}
}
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
// Bar Navigasi Tarikh (< 6 Dec - 12 Dec 2026 >) + Sokongan Swipe
item {
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(14.dp))
.background(SurfaceDark)
.border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
.padding(horizontal = 10.dp, vertical = 8.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Box(
modifier = Modifier
.size(34.dp)
.clip(CircleShape)
.background(SurfaceElevated)
.clickable { periodOffset -= 1 },
contentAlignment = Alignment.Center
) {
Text("◀", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}
Column(horizontalAlignment = Alignment.CenterHorizontally) {
Text(periodRangeLabel, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
Text("Swipe graf kiri / kanan untuk tukar tempoh", color = TextMuted, fontSize = 10.sp)
}
Box(
modifier = Modifier
.size(34.dp)
.clip(CircleShape)
.background(SurfaceElevated)
.clickable { periodOffset += 1 },
contentAlignment = Alignment.Center
) {
Text("▶", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}
}
}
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
// Kad Graf Utama (Boleh Swipe Kiri/Kanan & Ketik Bar)
item {
val periodTitle = when (period) {
AnalyticsPeriod.DAY -> "Day Spending"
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
var swipeAccum by remember { mutableFloatStateOf(0f) }
DuitCard(
containerColor = SurfaceDark,
modifier = Modifier.pointerInput(period) {
detectHorizontalDragGestures(
onDragStart = { swipeAccum = 0f },
onHorizontalDrag = { change, dragAmount ->
change.consume()
swipeAccum += dragAmount
},
onDragEnd = {
if (swipeAccum > 60f) periodOffset -= 1
else if (swipeAccum < -60f) periodOffset += 1
swipeAccum = 0f
}
)
}
) {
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
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.Top
) {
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
text = "${settings.currencySymbol}${if (chartMid % 1.0 == 0.0) chartMid.toInt().toString() else String.format(Locale.US, "%.1f", chartMid)}",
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
listOf(0f, h / 2f, h).forEach { yPos ->
drawLine(
color = BorderSubtle.copy(alpha = 0.45f),
start = Offset(0f, yPos),
end = Offset(w, yPos),
strokeWidth = 1.dp.toPx()
)
}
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
if (period == AnalyticsPeriod.MONTH) {
val maxD = barPoints.size
val monthMarks = listOf(1, 5, 10, 15, 20, 25, maxD).distinct()
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
monthMarks.forEach { dNum ->
Text(
text = dNum.toString(),
color = if (selectedBarIndex == dNum - 1) EmeraldPrimary else TextMuted,
fontSize = 10.sp,
fontWeight = if (selectedBarIndex == dNum - 1) FontWeight.Bold else FontWeight.Normal,
maxLines = 1,
softWrap = false
)
}
}
} else {
Row(modifier = Modifier.fillMaxWidth()) {
barPoints.forEachIndexed { idx, pt ->
Text(
text = pt.label,
modifier = Modifier.weight(1f),
textAlign = TextAlign.Center,
color = if (selectedBarIndex == idx) EmeraldPrimary else TextMuted,
fontSize = 11.sp,
fontWeight = if (selectedBarIndex == idx) FontWeight.Bold else FontWeight.Normal,
maxLines = 1,
softWrap = false
)
}
}
}
}
}
}
}
}
item {
Spacer(Modifier.height(4.dp))
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
Text("Category Breakdown", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
Text("Ketik kategori untuk butiran ›", color = TextMuted, fontSize = 11.sp)
}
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
items(categoryTotals, key = { it.first }) { (catName, _, sum) ->
val pct = if (totalSpent > 0.0) ((sum / totalSpent) * 100.0).toInt() else 0
val ratio = if (totalSpent > 0.0) (sum / totalSpent).toFloat().coerceIn(0f, 1f) else 0f
DuitCard(
onClick = { drillDownCategory = catName },
containerColor = SurfaceDark
) {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
CategorySubcategoryIconBox(
category = catName,
subcategory = "",
isIncome = false,
sizeDp = 38
)
Text(
text = catName.replaceFirstChar { it.uppercase() },
color = TextPrimary,
fontWeight = FontWeight.Bold,
fontSize = 15.sp
)
}
Text(
text = "${formatMoney(sum, settings.currencySymbol)} ($pct%) ›",
color = TextPrimary,
fontWeight = FontWeight.SemiBold,
fontSize = 13.sp
)
}
LinearProgressIndicator(
progress = { ratio },
modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
color = EmeraldPrimary,
trackColor = SurfaceElevated
)
}
}
}
}
}
}
