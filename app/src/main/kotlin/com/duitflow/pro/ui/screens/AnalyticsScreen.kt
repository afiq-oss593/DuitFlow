package com.duitflow.pro.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.duitflow.pro.ui.theme.BackgroundDark
import com.duitflow.pro.ui.theme.BorderSubtle
import com.duitflow.pro.ui.theme.EmeraldPrimary
import com.duitflow.pro.ui.theme.EmeraldSoft
import com.duitflow.pro.ui.theme.RoseExpense
import com.duitflow.pro.ui.theme.RoseSoft
import com.duitflow.pro.ui.theme.SurfaceDark
import com.duitflow.pro.ui.theme.SurfaceElevated
import com.duitflow.pro.ui.theme.TextMuted
import com.duitflow.pro.ui.theme.TextPrimary
import com.duitflow.pro.ui.theme.TextSecondary
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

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
    val categoryTotals = remember(periodTransactions) {
        periodTransactions
            .groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                val icon = categories.firstOrNull { it.name == cat }?.icon ?: list.firstOrNull()?.icon ?: "category"
                Triple(cat, icon, sum)
            }
            .sortedByDescending { it.third }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Analytics", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        }

        // Day / Week / Month / Year Filter Pills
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
                AnalyticsPeriod.entries.forEach { option ->
                    val selected = period == option
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) EmeraldPrimary else SurfaceDark)
                            .clickable { onSelectPeriod(option) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) BackgroundDark else TextSecondary
                        )
                    }
                }
            }
        }

        // Toggle button for Week Starts On: Sunday / Monday
        item {
            DuitCard(onClick = onToggleWeekStart) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.CalendarViewWeek, contentDescription = null, tint = EmeraldPrimary)
                        Column {
                            Text("Week Starts On", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Tap to switch Sunday / Monday", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                    Text(
                        text = settings.weekStart.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(EmeraldSoft)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Interactive Bar Chart Card
        item {
            DuitCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${period.label} Spending", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Text(
                            text = formatMoney(totalSpent, settings.currencySymbol),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Limit: ${formatMoney(settings.dailyLimit, settings.currencySymbol)}/day", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("â— Normal", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                            Text("â— Over limit", style = MaterialTheme.typography.labelSmall, color = RoseExpense)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                val maxVal = maxOf(
                    barPoints.maxOfOrNull { it.amount } ?: 0.0,
                    if (period != AnalyticsPeriod.YEAR) settings.dailyLimit else 0.0,
                    1.0
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .pointerInput(barPoints) {
                            detectTapGestures { offset ->
                                if (barPoints.isNotEmpty()) {
                                    val barSlot = size.width.toFloat() / barPoints.size
                                    val idx = (offset.x / barSlot).toInt().coerceIn(0, barPoints.lastIndex)
                                    selectedBarIndex = if (selectedBarIndex == idx) -1 else idx
                                }
                            }
                        }
                ) {
                    val count = barPoints.size.coerceAtLeast(1)
                    val slotWidth = size.width / count
                    val barWidth = (slotWidth * 0.62f).coerceIn(6f, 44f)
                    val chartHeight = size.height

                    // Daily limit reference line
                    if (period != AnalyticsPeriod.YEAR && settings.dailyLimit > 0.0) {
                        val limitY = chartHeight - ((settings.dailyLimit / maxVal).toFloat() * chartHeight)
                        drawLine(
                            color = RoseExpense.copy(alpha = 0.65f),
                            start = Offset(0f, limitY),
                            end = Offset(size.width, limitY),
                            strokeWidth = 2.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                        )
                    }

                    barPoints.forEachIndexed { index, point ->
                        val ratio = (point.amount / maxVal).toFloat().coerceIn(0f, 1f)
                        val barH = if (point.amount > 0.0) (ratio * chartHeight).coerceAtLeast(8f) else 3f
                        val x = index * slotWidth + (slotWidth - barWidth) / 2f
                        val y = chartHeight - barH
                        val exceeds = point.checkDailyLimit && point.amount > settings.dailyLimit
                        val isSelected = selectedBarIndex == index
                        val barColor = when {
                            exceeds -> RoseExpense
                            point.amount > 0.0 -> EmeraldPrimary
                            else -> SurfaceElevated
                        }
                        drawRoundRect(
                            color = if (isSelected) barColor else barColor.copy(alpha = 0.85f),
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    barPoints.forEachIndexed { idx, p ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (p.label.isNotEmpty()) {
                                Text(
                                    text = p.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selectedBarIndex == idx) EmeraldPrimary else TextMuted
                                )
                            }
                        }
                    }
                }

                if (selectedBarIndex in barPoints.indices) {
                    val chosen = barPoints[selectedBarIndex]
                    val over = chosen.checkDailyLimit && chosen.amount > settings.dailyLimit
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (over) RoseSoft else EmeraldSoft)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(chosen.fullLabel, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        Text(
                            text = formatMoney(chosen.amount, settings.currencySymbol) + if (over) " (Over limit)" else "",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (over) RoseExpense else EmeraldPrimary
                        )
                    }
                }
            }
        }

        // Category Spending Breakdown
        item {
            Text("Category Breakdown", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }

        if (categoryTotals.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.PieChart,
                    title = "No expenses in this period",
                    subtitle = "Add expenses on the Home tab to see category trends here."
                )
            }
        } else {
            items(categoryTotals, key = { it.first }) { (catName, iconKey, sum) ->
                val pct = if (totalSpent > 0.0) (sum / totalSpent).toFloat() else 0f
                DuitCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(RoseSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(IconRegistry.resolve(iconKey), contentDescription = null, tint = RoseExpense, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(catName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "${formatMoney(sum, settings.currencySymbol)} (${(pct * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { pct.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = RoseExpense,
                                trackColor = SurfaceElevated,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}




