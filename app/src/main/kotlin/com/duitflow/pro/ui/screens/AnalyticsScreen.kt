package com.duitflow.pro.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duitflow.pro.data.model.BudgetSplitCalculator
import com.duitflow.pro.data.model.CategoryItem
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.data.model.WeekStart
import com.duitflow.pro.ui.AnalyticsPeriod
import com.duitflow.pro.ui.components.AccountLogoWithCustom
import com.duitflow.pro.ui.components.AnimatedCurrencyText
import com.duitflow.pro.ui.components.CategorySubcategoryIconBox
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.EmptyStateCard
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import com.duitflow.pro.ui.components.bouncyTap
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.theme.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

private data class ChartBarPoint(
    val label: String,
    val emoji: String = "",
    val fullLabel: String,
    val amount: Double,
    val checkDailyLimit: Boolean,
    val date: LocalDate? = null
)

@OptIn(ExperimentalMaterial3Api::class)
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
    var showDateJumpPicker by remember { mutableStateOf(false) }

    val expenses = remember(transactions) {
        transactions.filter {
            it.type == TransactionType.EXPENSE && !it.category.equals("Transfer - own", ignoreCase = true)
        }
    }
    val incomes = remember(transactions) {
        transactions.filter {
            it.type == TransactionType.INCOME && !it.category.equals("Transfer - own", ignoreCase = true)
        }
    }
    val firstDow = if (settings.weekStart == WeekStart.SUN) DayOfWeek.SUNDAY else DayOfWeek.MONDAY

    val periodTransactions = remember(period, periodOffset, selectedMonth, expenses, firstDow) {
        when (period) {
            AnalyticsPeriod.DAY -> {
                val targetDay = today.plusDays(periodOffset.toLong())
                expenses.filter { it.date == targetDay.toString() }
            }
            AnalyticsPeriod.WEEK -> {
                val baseStart = today.with(TemporalAdjusters.previousOrSame(firstDow)).plusWeeks(periodOffset.toLong())
                val weekSet = (0L..6L).map { baseStart.plusDays(it).toString() }.toSet()
                expenses.filter { it.date in weekSet }
            }
            AnalyticsPeriod.MONTH -> {
                val targetYm = selectedMonth.plusMonths(periodOffset.toLong())
                expenses.filter { tx -> runCatching { YearMonth.from(LocalDate.parse(tx.date)) == targetYm }.getOrDefault(false) }
            }
            AnalyticsPeriod.YEAR -> {
                val targetYear = selectedMonth.year + periodOffset
                expenses.filter { tx -> runCatching { LocalDate.parse(tx.date).year == targetYear }.getOrDefault(false) }
            }
        }
    }

    val periodIncomeTotal = remember(period, periodOffset, selectedMonth, incomes, firstDow) {
        when (period) {
            AnalyticsPeriod.DAY -> {
                val targetDay = today.plusDays(periodOffset.toLong())
                incomes.filter { it.date == targetDay.toString() }.sumOf { it.amount }
            }
            AnalyticsPeriod.WEEK -> {
                val baseStart = today.with(TemporalAdjusters.previousOrSame(firstDow)).plusWeeks(periodOffset.toLong())
                val weekSet = (0L..6L).map { baseStart.plusDays(it).toString() }.toSet()
                incomes.filter { it.date in weekSet }.sumOf { it.amount }
            }
            AnalyticsPeriod.MONTH -> {
                val targetYm = selectedMonth.plusMonths(periodOffset.toLong())
                incomes.filter { tx -> runCatching { YearMonth.from(LocalDate.parse(tx.date)) == targetYm }.getOrDefault(false) }.sumOf { it.amount }
            }
            AnalyticsPeriod.YEAR -> {
                val targetYear = selectedMonth.year + periodOffset
                incomes.filter { tx -> runCatching { LocalDate.parse(tx.date).year == targetYear }.getOrDefault(false) }.sumOf { it.amount }
            }
        }
    }

    val prevPeriodTransactions = remember(period, periodOffset, selectedMonth, expenses, firstDow) {
        when (period) {
            AnalyticsPeriod.DAY -> {
                val prevDay = today.plusDays(periodOffset.toLong() - 1L)
                expenses.filter { it.date == prevDay.toString() }
            }
            AnalyticsPeriod.WEEK -> {
                val prevStart = today.with(TemporalAdjusters.previousOrSame(firstDow)).plusWeeks(periodOffset.toLong() - 1L)
                val prevSet = (0L..6L).map { prevStart.plusDays(it).toString() }.toSet()
                expenses.filter { it.date in prevSet }
            }
            AnalyticsPeriod.MONTH -> {
                val prevYm = selectedMonth.plusMonths(periodOffset.toLong() - 1L)
                expenses.filter { tx -> runCatching { YearMonth.from(LocalDate.parse(tx.date)) == prevYm }.getOrDefault(false) }
            }
            AnalyticsPeriod.YEAR -> {
                val prevYear = selectedMonth.year + periodOffset - 1
                expenses.filter { tx -> runCatching { LocalDate.parse(tx.date).year == prevYear }.getOrDefault(false) }
            }
        }
    }
    val prevPeriodTotal = remember(prevPeriodTransactions) { prevPeriodTransactions.sumOf { it.amount } }

    val barPoints = remember(period, periodOffset, selectedMonth, periodTransactions, categories, firstDow) {
        when (period) {
            AnalyticsPeriod.DAY -> {
                val defaultCats = listOf("Keperluan", "Kemahuan", "Pelaburan", "Akhirat")
                val configuredExpenseCats = categories
                    .filter { it.type == TransactionType.EXPENSE }
                    .map { it.name.trim().replaceFirstChar { c -> c.uppercase() } }
                val usedCats = periodTransactions
                    .map { it.category.trim().replaceFirstChar { c -> c.uppercase() } }
                    .filter { it.isNotBlank() }

                val seenLower = mutableSetOf<String>()
                val allDayCats = buildList {
                    (defaultCats + configuredExpenseCats + usedCats).forEach { cat ->
                        if (seenLower.add(cat.lowercase(Locale.US))) add(cat)
                    }
                }

                allDayCats.map { catName ->
                    val sum = periodTransactions.filter { it.category.equals(catName, ignoreCase = true) }.sumOf { it.amount }
                    val emo = SubcategoryIconResolver.resolveIcon(catName, "", false, context)
                    ChartBarPoint(
                        label = catName,
                        emoji = emo,
                        fullLabel = catName,
                        amount = sum,
                        checkDailyLimit = true
                    )
                }
            }
            AnalyticsPeriod.WEEK -> {
                val baseStart = today.with(TemporalAdjusters.previousOrSame(firstDow)).plusWeeks(periodOffset.toLong())
                (0L..6L).map { offset ->
                    val d = baseStart.plusDays(offset)
                    val sum = periodTransactions.filter { it.date == d.toString() }.sumOf { it.amount }
                    ChartBarPoint(
                        label = d.format(DateTimeFormatter.ofPattern("E", Locale.US)).take(3),
                        fullLabel = d.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US)),
                        amount = sum,
                        checkDailyLimit = true,
                        date = d
                    )
                }
            }
            AnalyticsPeriod.MONTH -> {
                val targetYm = selectedMonth.plusMonths(periodOffset.toLong())
                val daysCount = targetYm.lengthOfMonth()
                (1..daysCount).map { day ->
                    val d = targetYm.atDay(day)
                    val sum = periodTransactions.filter { it.date == d.toString() }.sumOf { it.amount }
                    ChartBarPoint(
                        label = day.toString(),
                        fullLabel = d.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)),
                        amount = sum,
                        checkDailyLimit = true,
                        date = d
                    )
                }
            }
            AnalyticsPeriod.YEAR -> {
                val targetYear = selectedMonth.year + periodOffset
                (1..12).map { m ->
                    val ym = YearMonth.of(targetYear, m)
                    val sum = periodTransactions.filter { tx -> runCatching { YearMonth.from(LocalDate.parse(tx.date)) == ym }.getOrDefault(false) }.sumOf { it.amount }
                    ChartBarPoint(
                        label = ym.format(DateTimeFormatter.ofPattern("MMM", Locale.US)).take(3),
                        fullLabel = ym.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)),
                        amount = sum,
                        checkDailyLimit = false
                    )
                }
            }
        }
    }

    val periodRangeLabel = remember(period, periodOffset, selectedMonth, firstDow) {
        when (period) {
            AnalyticsPeriod.DAY -> {
                val targetDay = today.plusDays(periodOffset.toLong())
                if (periodOffset == 0) "Today (${targetDay.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US))})"
                else targetDay.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.US))
            }
            AnalyticsPeriod.WEEK -> {
                val baseStart = today.with(TemporalAdjusters.previousOrSame(firstDow)).plusWeeks(periodOffset.toLong())
                val endDay = baseStart.plusDays(6)
                "${baseStart.format(DateTimeFormatter.ofPattern("d MMM", Locale.US))} – ${endDay.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US))}"
            }
            AnalyticsPeriod.MONTH -> selectedMonth.plusMonths(periodOffset.toLong()).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
            AnalyticsPeriod.YEAR -> (selectedMonth.year + periodOffset).toString()
        }
    }

    val activeDaysCount = remember(period, periodOffset, selectedMonth, firstDow) {
        when (period) {
            AnalyticsPeriod.DAY -> 1
            AnalyticsPeriod.WEEK -> {
                val baseStart = today.with(TemporalAdjusters.previousOrSame(firstDow)).plusWeeks(periodOffset.toLong())
                if (periodOffset == 0) (today.toEpochDay() - baseStart.toEpochDay() + 1).toInt().coerceIn(1, 7) else 7
            }
            AnalyticsPeriod.MONTH -> {
                val targetYm = selectedMonth.plusMonths(periodOffset.toLong())
                if (targetYm == YearMonth.from(today)) today.dayOfMonth.coerceAtLeast(1) else targetYm.lengthOfMonth()
            }
            AnalyticsPeriod.YEAR -> {
                val targetYear = selectedMonth.year + periodOffset
                if (targetYear == today.year) today.dayOfYear.coerceAtLeast(1) else 365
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

    if (showDateJumpPicker) {
        val currentTargetDate = when (period) {
            AnalyticsPeriod.DAY -> today.plusDays(periodOffset.toLong())
            AnalyticsPeriod.WEEK -> today.plusWeeks(periodOffset.toLong())
            AnalyticsPeriod.MONTH -> selectedMonth.plusMonths(periodOffset.toLong()).atDay(1)
            AnalyticsPeriod.YEAR -> LocalDate.of(selectedMonth.year + periodOffset, 1, 1)
        }
        val initialMillis = currentTargetDate.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        val dpState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDateJumpPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = dpState.selectedDateMillis
                    if (millis != null) {
                        val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                        periodOffset = when (period) {
                            AnalyticsPeriod.DAY -> (pickedDate.toEpochDay() - today.toEpochDay()).toInt()
                            AnalyticsPeriod.WEEK -> {
                                val thisStart = today.with(TemporalAdjusters.previousOrSame(firstDow))
                                val pickedStart = pickedDate.with(TemporalAdjusters.previousOrSame(firstDow))
                                ((pickedStart.toEpochDay() - thisStart.toEpochDay()) / 7L).toInt()
                            }
                            AnalyticsPeriod.MONTH -> {
                                val pickedYm = YearMonth.from(pickedDate)
                                ((pickedYm.year - selectedMonth.year) * 12) + (pickedYm.monthValue - selectedMonth.monthValue)
                            }
                            AnalyticsPeriod.YEAR -> pickedDate.year - selectedMonth.year
                        }
                    }
                    showDateJumpPicker = false
                }) {
                    Text("Pilih", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateJumpPicker = false }) { Text("Batal", color = TextMuted) }
            }
        ) {
            DatePicker(state = dpState)
        }
    }

    // HALAMAN PENUH BUTIRAN KATEGORI
    if (drillDownCategory != null) {
        val chosenCat = drillDownCategory!!
        BackHandler { drillDownCategory = null }
        val catTxs = remember(periodTransactions, chosenCat) {
            periodTransactions
                .filter { it.category.equals(chosenCat, ignoreCase = true) }
                .sortedByDescending { it.date }
        }
        val catSum = remember(catTxs) { catTxs.sumOf { it.amount } }
        val catPct = if (totalSpent > 0.0) ((catSum / totalSpent) * 100.0).roundToInt() else 0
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundDark)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = { drillDownCategory = null },
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(SurfaceDark)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = TextPrimary)
                }
                CategorySubcategoryIconBox(category = chosenCat, subcategory = "", isIncome = false, sizeDp = 40)
                Column(modifier = Modifier.weight(1f)) {
                    Text(chosenCat, color = TextPrimary, fontWeight = FontWeight.Black, fontSize = 19.sp)
                    Text(periodRangeLabel, color = TextSecondary, fontSize = 12.sp)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("JUMLAH ${chosenCat.uppercase()}", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatMoney(catSum, settings.currencySymbol), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("$catPct% daripada tempoh ini", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("${catTxs.size} transaksi direkod", color = TextSecondary, fontSize = 11.sp)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val allActive = selectedSubFilter == "ALL"
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (allActive) EmeraldPrimary else SurfaceDark)
                        .border(1.dp, if (allActive) EmeraldPrimary else BorderSubtle, CircleShape)
                        .clickable { selectedSubFilter = "ALL" }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        "Semua (${catTxs.size})",
                        color = if (allActive) BackgroundDark else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                subTotals.forEach { (subName, subSum) ->
                    val isSel = selectedSubFilter.equals(subName, ignoreCase = true)
                    val subEmo = SubcategoryIconResolver.resolveIcon(chosenCat, if (subName == "Lain-lain") "" else subName, false, context)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isSel) EmeraldPrimary else SurfaceDark)
                            .border(1.dp, if (isSel) EmeraldPrimary else BorderSubtle, CircleShape)
                            .clickable { selectedSubFilter = subName }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            "$subEmo $subName • ${formatMoney(subSum, settings.currencySymbol)}",
                            color = if (isSel) BackgroundDark else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleCatTxs, key = { it.id }) { tx ->
                    DuitCard(containerColor = SurfaceDark) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategorySubcategoryIconBox(
                                category = tx.category,
                                subcategory = tx.subcategory,
                                isIncome = false,
                                sizeDp = 42
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tx.title,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = formatMoney(tx.amount, settings.currencySymbol),
                                        color = RoseExpense,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (tx.subcategory.isNotBlank()) "${tx.subcategory} • ${tx.date}" else tx.date,
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                                    )
                                    if (tx.accountName.isNotBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(SurfaceElevated)
                                                .padding(horizontal = 7.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            AccountLogoWithCustom(accountName = tx.accountName, sizeDp = 12)
                                            Text(
                                                text = tx.accountName,
                                                color = TextSecondary,
                                                fontSize = 10.sp,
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
        }
        return
    }

    var rawDragX by remember { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = rawDragX,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
        label = "finger_drag_x"
    )

    val barGrowAnim = remember { Animatable(0f) }
    LaunchedEffect(period, periodOffset, selectedMonth, totalSpent) {
        barGrowAnim.snapTo(0.15f)
        barGrowAnim.animateTo(1f, animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing))
    }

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
                            .bouncyTap()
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
                            .bouncyTap(0.97f)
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

        // Bar Navigasi Tarikh Boleh Ketik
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
                        .bouncyTap()
                        .clickable { periodOffset -= 1 },
                    contentAlignment = Alignment.Center
                ) {
                    Text("◀", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showDateJumpPicker = true }
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Text("$periodRangeLabel ▾", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Ketik tarikh untuk pilih atau swipe graf", color = TextMuted, fontSize = 10.sp)
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated)
                        .bouncyTap()
                        .clickable { periodOffset += 1 },
                    contentAlignment = Alignment.Center
                ) {
                    Text("▶", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Kad Graf Utama
        item {
            val showDailyLimitLine = period != AnalyticsPeriod.YEAR && settings.dailyLimit > 0.0
            val periodTitle = when (period) {
                AnalyticsPeriod.DAY -> "Day Spending (By Category)"
                AnalyticsPeriod.WEEK -> "Week Spending"
                AnalyticsPeriod.MONTH -> "Month Spending"
                AnalyticsPeriod.YEAR -> "Year Spending"
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(period) {
                        detectHorizontalDragGestures(
                            onDragStart = { rawDragX = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                rawDragX = (rawDragX + dragAmount * 0.85f).coerceIn(-240f, 240f)
                            },
                            onDragEnd = {
                                if (rawDragX > 75f) periodOffset -= 1
                                else if (rawDragX < -75f) periodOffset += 1
                                rawDragX = 0f
                            },
                            onDragCancel = { rawDragX = 0f }
                        )
                    }
                    .graphicsLayer {
                        translationX = animatedDragX
                        alpha = (1f - (abs(animatedDragX) / 520f)).coerceIn(0.65f, 1f)
                    }
            ) {
                AnimatedContent(
                    targetState = periodOffset,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(animationSpec = tween(240)) { fullW -> dir * (fullW / 3) } + fadeIn(tween(200)))
                            .togetherWith(slideOutHorizontally(animationSpec = tween(200)) { fullW -> -dir * (fullW / 3) } + fadeOut(tween(160)))
                    },
                    label = "chart_period_slide"
                ) { _ ->
                    val rawMax = maxOf(
                        barPoints.maxOfOrNull { it.amount } ?: 0.0,
                        if (showDailyLimitLine) settings.dailyLimit * 1.18 else 0.0,
                        10.0
                    )
                    val chartMax = ceil(rawMax / 5.0) * 5.0
                    val chartMid = chartMax / 2.0
                    DuitCard(containerColor = SurfaceDark) {
                        Column(
                            modifier = Modifier.animateContentSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(periodTitle, color = TextSecondary, fontSize = 12.sp)
                                    Spacer(Modifier.height(2.dp))
                                    AnimatedCurrencyText(
                                        targetAmount = totalSpent,
                                        prefix = "${settings.currencySymbol} ",
                                        color = TextPrimary,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Black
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
                                    if (showDailyLimitLine) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(RoseSoft)
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Box(modifier = Modifier.width(10.dp).height(2.dp).background(RoseExpense))
                                            Text(
                                                text = "Limit ${formatMoney(settings.dailyLimit, settings.currencySymbol)}",
                                                color = RoseExpense,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(EmeraldPrimary))
                                                Text("Normal", color = EmeraldPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(RoseExpense))
                                                Text("Over", color = RoseExpense, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.height(175.dp).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text("${settings.currencySymbol}${chartMax.toInt()}", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${settings.currencySymbol}${if (chartMid % 1.0 == 0.0) chartMid.toInt().toString() else String.format(Locale.US, "%.1f", chartMid)}",
                                        color = TextMuted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text("${settings.currencySymbol}0", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }

                                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                                    val needsHorizontalScroll = period == AnalyticsPeriod.DAY && barPoints.size > 4
                                    val chartContentModifier = if (needsHorizontalScroll) {
                                        Modifier.width(maxOf(maxWidth, (barPoints.size * 72).dp))
                                    } else {
                                        Modifier.fillMaxWidth()
                                    }
                                    val scrollModifier = if (needsHorizontalScroll) {
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                    } else {
                                        Modifier.fillMaxWidth()
                                    }

                                    Column(modifier = scrollModifier) {
                                        Box(modifier = chartContentModifier.height(175.dp)) {
                                            Canvas(
                                                modifier = Modifier
                                                    .fillMaxSize()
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
                                                if (barPoints.isNotEmpty()) {
                                                    val slotW = w / barPoints.size.toFloat()
                                                    val barW = if (period == AnalyticsPeriod.DAY) {
                                                        (slotW * 0.46f).coerceIn(16.dp.toPx(), 32.dp.toPx())
                                                    } else {
                                                        (slotW * 0.48f).coerceIn(4.dp.toPx(), 24.dp.toPx())
                                                    }
                                                    barPoints.forEachIndexed { idx, pt ->
                                                        if (pt.amount > 0.0) {
                                                            val ratio = (pt.amount / chartMax).toFloat().coerceIn(0.02f, 1f)
                                                            val barH = h * ratio * barGrowAnim.value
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
                                                // Garis Merah Daily Spend Limit (dilukis atas bar supaya sentiasa jelas!)
                                                if (showDailyLimitLine) {
                                                    val limitRatio = (settings.dailyLimit / chartMax).toFloat().coerceIn(0f, 1f)
                                                    val limitY = h * (1f - limitRatio)
                                                    drawLine(
                                                        color = RoseExpense.copy(alpha = 0.92f),
                                                        start = Offset(0f, limitY),
                                                        end = Offset(w, limitY),
                                                        strokeWidth = 2.dp.toPx(),
                                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(6.dp))

                                        if (period == AnalyticsPeriod.MONTH) {
                                            val maxD = barPoints.size
                                            val monthMarks = listOf(1, 5, 10, 15, 20, 25, maxD).distinct()
                                            Row(modifier = chartContentModifier, horizontalArrangement = Arrangement.SpaceBetween) {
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
                                        } else if (period == AnalyticsPeriod.DAY) {
                                            Row(modifier = chartContentModifier) {
                                                barPoints.forEachIndexed { idx, pt ->
                                                    val isSel = selectedBarIndex == idx
                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable { selectedBarIndex = if (isSel) -1 else idx }
                                                            .padding(horizontal = 2.dp, vertical = 2.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally
                                                    ) {
                                                        Text(
                                                            text = pt.emoji.ifBlank { "📦" },
                                                            fontSize = 14.sp
                                                        )
                                                        Text(
                                                            text = pt.label,
                                                            textAlign = TextAlign.Center,
                                                            color = if (isSel) EmeraldPrimary else TextSecondary,
                                                            fontSize = 10.sp,
                                                            lineHeight = 12.sp,
                                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Row(modifier = chartContentModifier) {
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
                }
            }
        }

        // KAD ANALISIS PINTAR & KEMAS
        item {
            val dailyAvg = if (activeDaysCount > 0) totalSpent / activeDaysCount else 0.0
            val elapsedPoints = barPoints.filter { pt -> pt.date == null || !pt.date.isAfter(today) }
            val withinLimitDays = elapsedPoints.count { !it.checkDailyLimit || it.amount <= settings.dailyLimit }
            val elapsedCount = elapsedPoints.size
            val topCat = categoryTotals.firstOrNull()
            val biggestTx = periodTransactions.maxByOrNull { it.amount }
            val isDay = period == AnalyticsPeriod.DAY
            val netFlow = periodIncomeTotal - totalSpent
            var activePopup by remember { mutableStateOf<Int?>(null) } // 1=Perbandingan, 2=Disiplin Had Harian, 3=Belanja Terbesar, 4=Kategori Dominan

            if (activePopup != null) {
                AlertDialog(
                    onDismissRequest = { activePopup = null },
                    containerColor = SurfaceDark,
                    shape = RoundedCornerShape(22.dp),
                    title = {
                        Text(
                            text = when (activePopup) {
                                1 -> "Perbandingan Tempoh"
                                2 -> if (isDay) "Baki Had Harian" else "Disiplin Had Harian"
                                3 -> "Belanja Terbesar"
                                else -> "Kategori Dominan"
                            },
                            color = TextPrimary,
                            fontWeight = FontWeight.Black
                        )
                    },
                    text = {
                        when (activePopup) {
                            1 -> {
                                val diff = totalSpent - prevPeriodTotal
                                val pctDiff = if (prevPeriodTotal > 0.0) ((abs(diff) / prevPeriodTotal) * 100.0).roundToInt() else 0
                                val curByCat = periodTransactions.groupBy { it.category }.mapValues { e -> e.value.sumOf { it.amount } }
                                val prevByCat = prevPeriodTransactions.groupBy { it.category }.mapValues { e -> e.value.sumOf { it.amount } }
                                val allCats = (curByCat.keys + prevByCat.keys).distinct()
                                val deltas = allCats.map { cat -> cat to ((curByCat[cat] ?: 0.0) - (prevByCat[cat] ?: 0.0)) }
                                val maxIncrease = deltas.filter { it.second > 0.01 }.maxByOrNull { it.second }
                                val maxDecrease = deltas.filter { it.second < -0.01 }.minByOrNull { it.second }

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Tempoh Semasa", color = TextSecondary, fontSize = 12.sp)
                                        Text(formatMoney(totalSpent, settings.currencySymbol), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Tempoh Lepas", color = TextSecondary, fontSize = 12.sp)
                                        Text(formatMoney(prevPeriodTotal, settings.currencySymbol), color = TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }
                                    HorizontalDivider(color = BorderSubtle)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Perbezaan", color = TextSecondary, fontSize = 12.sp)
                                        val diffSign = if (diff > 0) "+" else if (diff < 0) "-" else ""
                                        val diffColor = if (diff <= 0) EmeraldPrimary else RoseExpense
                                        val pctLabel = if (prevPeriodTotal > 0.0) " ($pctDiff%)" else ""
                                        Text(
                                            text = "$diffSign${formatMoney(abs(diff), settings.currencySymbol)}$pctLabel",
                                            color = diffColor,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }
                                    if (maxIncrease != null) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Naik Paling Tinggi", color = TextSecondary, fontSize = 12.sp)
                                            Text("${maxIncrease.first} (+${formatMoney(maxIncrease.second, settings.currencySymbol)})", color = RoseExpense, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        }
                                    }
                                    if (maxDecrease != null) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Turun Paling Banyak", color = TextSecondary, fontSize = 12.sp)
                                            Text("${maxDecrease.first} (-${formatMoney(abs(maxDecrease.second), settings.currencySymbol)})", color = EmeraldPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            2 -> {
                                val overLimitDays = (elapsedCount - withinLimitDays).coerceAtLeast(0)
                                val remainingDaily = if (isDay) settings.dailyLimit - totalSpent else settings.dailyLimit - dailyAvg
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Had Harian", color = TextSecondary, fontSize = 12.sp)
                                        Text(formatMoney(settings.dailyLimit, settings.currencySymbol), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(if (isDay) "Belanja Hari Ini" else "Purata Harian", color = TextSecondary, fontSize = 12.sp)
                                        val avgVal = if (isDay) totalSpent else dailyAvg
                                        Text(
                                            text = formatMoney(avgVal, settings.currencySymbol),
                                            color = if (avgVal > settings.dailyLimit) RoseExpense else EmeraldPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                    HorizontalDivider(color = BorderSubtle)
                                    if (!isDay && elapsedCount > 0) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Hari Dalam Had", color = TextSecondary, fontSize = 12.sp)
                                            Text("$withinLimitDays hari", color = EmeraldPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Hari Melebihi Had", color = TextSecondary, fontSize = 12.sp)
                                            Text("$overLimitDays hari", color = if (overLimitDays > 0) RoseExpense else TextSecondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(if (isDay) "Baki Had Hari Ini" else "Baki Purata Harian", color = TextSecondary, fontSize = 12.sp)
                                        val remText = if (remainingDaily >= 0) formatMoney(remainingDaily, settings.currencySymbol)
                                        else "-${formatMoney(abs(remainingDaily), settings.currencySymbol)}"
                                        Text(
                                            text = remText,
                                            color = if (remainingDaily >= 0) EmeraldPrimary else RoseExpense,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                            3 -> {
                                val topExpenses = periodTransactions.sortedByDescending { it.amount }.take(5)
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (topExpenses.isEmpty()) {
                                        Text("Tiada rekod perbelanjaan dalam tempoh ini.", color = TextSecondary, fontSize = 12.sp)
                                    } else {
                                        topExpenses.forEachIndexed { idx, tx ->
                                            if (idx > 0) HorizontalDivider(color = BorderSubtle)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.Top,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                CategorySubcategoryIconBox(
                                                    category = tx.category,
                                                    subcategory = tx.subcategory,
                                                    isIncome = false,
                                                    sizeDp = 34
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(tx.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                    val catText = if (tx.subcategory.isNotBlank()) "${tx.category} • ${tx.subcategory}" else tx.category
                                                    val acctText = if (tx.accountName.isNotBlank()) " • ${tx.accountName}" else ""
                                                    Text("$catText$acctText", color = TextSecondary, fontSize = 11.sp)
                                                    Text(tx.date, color = TextMuted, fontSize = 10.sp)
                                                }
                                                Text(
                                                    text = formatMoney(tx.amount, settings.currencySymbol),
                                                    color = RoseExpense,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                val catName = topCat?.first.orEmpty()
                                val catSum = topCat?.third ?: 0.0
                                val catPct = if (totalSpent > 0.0) ((catSum / totalSpent) * 100.0).roundToInt() else 0
                                val catTxs = periodTransactions.filter { it.category.equals(catName, ignoreCase = true) }
                                val subBreakdown = catTxs
                                    .groupBy { it.subcategory.ifBlank { "Lain-lain" } }
                                    .mapValues { e -> e.value.sumOf { it.amount } }
                                    .entries
                                    .sortedByDescending { it.value }
                                val recentCatTxs = catTxs.sortedByDescending { it.date }.take(4)

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (topCat == null) {
                                        Text("Tiada rekod kategori dalam tempoh ini.", color = TextSecondary, fontSize = 12.sp)
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            CategorySubcategoryIconBox(category = catName, subcategory = "", isIncome = false, sizeDp = 38)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(catName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                                Text("$catPct% daripada jumlah belanja", color = TextSecondary, fontSize = 11.sp)
                                            }
                                            Text(formatMoney(catSum, settings.currencySymbol), color = RoseExpense, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                        }
                                        if (subBreakdown.isNotEmpty()) {
                                            HorizontalDivider(color = BorderSubtle)
                                            Text("PECABAHAN SUBKATEGORI", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            subBreakdown.take(5).forEach { (sub, amt) ->
                                                val sPct = if (catSum > 0.0) ((amt / catSum) * 100.0).roundToInt() else 0
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(sub, color = TextPrimary, fontSize = 12.sp)
                                                    Text("${formatMoney(amt, settings.currencySymbol)} ($sPct%)", color = TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                        if (recentCatTxs.isNotEmpty()) {
                                            HorizontalDivider(color = BorderSubtle)
                                            Text("TRANSAKSI TERKINI", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            recentCatTxs.forEach { tx ->
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                        Text(tx.title, color = TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("${tx.date}${if (tx.accountName.isNotBlank()) " • ${tx.accountName}" else ""}", color = TextMuted, fontSize = 10.sp)
                                                    }
                                                    Text(formatMoney(tx.amount, settings.currencySymbol), color = RoseExpense, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { activePopup = null }) {
                            Text("Tutup", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            val statusBadge: Pair<String, Color> = when {
                isDay && totalSpent == 0.0 -> "✨ Tiada Belanja" to EmeraldPrimary
                isDay && totalSpent > settings.dailyLimit -> "⚠️ Melebihi Had" to RoseExpense
                isDay && totalSpent >= settings.dailyLimit * 0.8 -> "⚡ Hampir Had" to AmberWarning
                isDay -> "✓ Bawah Had" to EmeraldPrimary
                period == AnalyticsPeriod.YEAR -> "Tahunan" to BlueAccent
                elapsedCount > 0 -> {
                    val pctPass = ((withinLimitDays.toDouble() / elapsedCount.toDouble()) * 100.0).roundToInt()
                    "$withinLimitDays/$elapsedCount Hari Patuh ($pctPass%)" to if (pctPass >= 75) EmeraldPrimary else AmberWarning
                }
                else -> "Belum Bermula" to TextSecondary
            }

            val trendLabel = when {
                prevPeriodTotal <= 0.0 && totalSpent > 0.0 -> "Rekod baharu"
                prevPeriodTotal <= 0.0 && totalSpent == 0.0 -> "Tiada belanja"
                totalSpent < prevPeriodTotal -> {
                    val dropPct = (((prevPeriodTotal - totalSpent) / prevPeriodTotal) * 100.0).roundToInt()
                    "▼ Turun $dropPct%"
                }
                totalSpent > prevPeriodTotal -> {
                    val risePct = (((totalSpent - prevPeriodTotal) / prevPeriodTotal) * 100.0).roundToInt()
                    "▲ Naik $risePct%"
                }
                else -> "⚖️ Sama"
            }
            val trendSub = if (prevPeriodTotal > 0.0) "Lepas: ${formatMoney(prevPeriodTotal, settings.currencySymbol)}" else "Tiada rekod tempoh lepas"

            val tile2Title = if (isDay) "BAKI HAD HARIAN" else "PURATA HARIAN"
            val tile2Value = if (isDay) {
                val diff = settings.dailyLimit - totalSpent
                if (diff >= 0.0) formatMoney(diff, settings.currencySymbol)
                else "-${formatMoney(abs(diff), settings.currencySymbol)}"
            } else {
                "${formatMoney(dailyAvg, settings.currencySymbol)} / hari"
            }
            val tile2Sub = if (isDay) {
                if (totalSpent > settings.dailyLimit) "Melebihi had harian" else "Daripada had ${formatMoney(settings.dailyLimit, settings.currencySymbol)}"
            } else {
                if (dailyAvg <= settings.dailyLimit) "✓ Dalam had ${formatMoney(settings.dailyLimit, settings.currencySymbol)}/hari"
                else "⚠ Atas had ${formatMoney(settings.dailyLimit, settings.currencySymbol)}/hari"
            }
            val tile2Color = if ((isDay && totalSpent > settings.dailyLimit) || (!isDay && dailyAvg > settings.dailyLimit)) RoseExpense else EmeraldPrimary

            val tile3Title = if (isDay || period == AnalyticsPeriod.YEAR) "BELANJA TERBESAR" else "DISIPLIN BAJET"
            val tile3Value = if (isDay || period == AnalyticsPeriod.YEAR) {
                biggestTx?.title ?: "Tiada rekod"
            } else {
                "$withinLimitDays / $elapsedCount hari"
            }
            val tile3Sub = if (isDay || period == AnalyticsPeriod.YEAR) {
                biggestTx?.let { "${formatMoney(it.amount, settings.currencySymbol)} (${it.category})" } ?: "-"
            } else {
                biggestTx?.let { "Puncak: ${it.title} (${formatMoney(it.amount, settings.currencySymbol)})" } ?: "Semua hari terkawal"
            }

            val topSubForTopCat = remember(periodTransactions, topCat) {
                if (topCat == null) null
                else periodTransactions
                    .filter { it.category.equals(topCat.first, ignoreCase = true) && it.subcategory.isNotBlank() }
                    .groupBy { it.subcategory.trim() }
                    .maxByOrNull { e -> e.value.sumOf { it.amount } }
                    ?.key
            }
            val domText = if (topCat != null) {
                val topPct = if (totalSpent > 0.0) ((topCat.third / totalSpent) * 100.0).roundToInt() else 0
                val emo = SubcategoryIconResolver.resolveIcon(topCat.first, "", false, context)
                "$emo ${topCat.first} ($topPct%)"
            } else "Tiada rekod"
            val domSub = if (topCat != null) {
                val subPart = if (!topSubForTopCat.isNullOrBlank()) " • $topSubForTopCat" else ""
                "${formatMoney(topCat.third, settings.currencySymbol)}$subPart"
            } else "-"

            val smartTip = when {
                totalSpent == 0.0 && periodIncomeTotal == 0.0 -> "💡 Belum ada rekod untuk tempoh ini. Tekan + untuk mula jejak aliran tunai."
                isDay && totalSpent > settings.dailyLimit -> "💡 Perbelanjaan hari ini melebihi had. Cuba kurangkan belanja tidak wajib esok."
                isDay -> "💡 Masih berbaki ${formatMoney((settings.dailyLimit - totalSpent).coerceAtLeast(0.0), settings.currencySymbol)} daripada had harian anda."
                period == AnalyticsPeriod.MONTH -> {
                    val targetYm = selectedMonth.plusMonths(periodOffset.toLong())
                    val projected = dailyAvg * targetYm.lengthOfMonth()
                    "📈 Unjuran hujung bulan pada kadar semasa: ${formatMoney(projected, settings.currencySymbol)}."
                }
                topCat != null -> "💡 ${topCat.first} menyumbang bahagian terbesar tempoh ini (${formatMoney(topCat.third, settings.currencySymbol)})."
                else -> "💡 Prestasi kewangan anda berada dalam keadaan baik."
            }

            DuitCard(containerColor = SurfaceDark) {
                Column(
                    modifier = Modifier.animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Analisis", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(statusBadge.second.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(statusBadge.first, color = statusBadge.second, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Bar Aliran Masuk / Bersih hanya untuk Month & Year (gaji masuk sebulan sekali)
                    if (period == AnalyticsPeriod.MONTH || period == AnalyticsPeriod.YEAR) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("MASUK", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("+${formatMoney(periodIncomeTotal, settings.currencySymbol)}", color = EmeraldPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("KELUAR", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(formatMoney(totalSpent, settings.currencySymbol), color = RoseExpense, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("BERSIH", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${if (netFlow >= 0) "+" else "-"}${formatMoney(abs(netFlow), settings.currencySymbol)}",
                                    color = if (netFlow >= 0) EmeraldPrimary else RoseExpense,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .clickable { activePopup = 1 }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("PERBANDINGAN", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = trendLabel,
                                color = if (totalSpent <= prevPeriodTotal) EmeraldPrimary else AmberWarning,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(trendSub, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .clickable { activePopup = 2 }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(tile2Title, color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = tile2Value,
                                color = tile2Color,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(tile2Sub, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .clickable(enabled = biggestTx != null) { activePopup = 3 }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(tile3Title, color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = tile3Value,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(tile3Sub, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .clickable(enabled = topCat != null) { activePopup = 4 }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("KATEGORI DOMINAN", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = domText,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(domSub, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(EmeraldSoft)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(smartTip, color = TextPrimary, fontSize = 11.5.sp, lineHeight = 16.sp)
                    }
                }
            }
        }

        // KAD BAJET 50 / 30 / 20 (SENTIASA IKUT INCOME BULAN SEMASA ATAU HAD BULANAN)
        item {
            val activeMonthYm = when (period) {
                AnalyticsPeriod.DAY -> YearMonth.from(today.plusDays(periodOffset.toLong()))
                AnalyticsPeriod.WEEK -> YearMonth.from(today.plusWeeks(periodOffset.toLong()))
                AnalyticsPeriod.MONTH -> selectedMonth.plusMonths(periodOffset.toLong())
                AnalyticsPeriod.YEAR -> selectedMonth
            }
            val splitExpenses = remember(period, expenses, periodTransactions, activeMonthYm) {
                if (period == AnalyticsPeriod.MONTH || period == AnalyticsPeriod.YEAR) periodTransactions
                else expenses.filter { tx -> runCatching { YearMonth.from(LocalDate.parse(tx.date)) == activeMonthYm }.getOrDefault(false) }
            }
            val splitIncome = remember(period, incomes, periodIncomeTotal, activeMonthYm) {
                if (period == AnalyticsPeriod.MONTH || period == AnalyticsPeriod.YEAR) periodIncomeTotal
                else incomes.filter { tx -> runCatching { YearMonth.from(LocalDate.parse(tx.date)) == activeMonthYm }.getOrDefault(false) }.sumOf { it.amount }
            }
            val fallbackBudget = if (period == AnalyticsPeriod.YEAR) {
                settings.dailyLimit * 365.0
            } else {
                settings.dailyLimit * activeMonthYm.lengthOfMonth()
            }
            val splitSummary = remember(splitExpenses, splitIncome, fallbackBudget, settings) {
                BudgetSplitCalculator.calculate(
                    expenses = splitExpenses,
                    incomeTotal = splitIncome,
                    fallbackBudget = fallbackBudget,
                    settings = settings
                )
            }
            DuitCard(containerColor = SurfaceDark) {
                Column(
                    modifier = Modifier.animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Bajet ${settings.allocNeeds} / ${settings.allocWants} / ${settings.allocInvest}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                text = if (splitSummary.isFromIncome) {
                                    "Berdasarkan Income: ${formatMoney(splitSummary.baseAmount, settings.currencySymbol)}"
                                } else {
                                    "Tiada Income • Guna anggaran had ${formatMoney(splitSummary.baseAmount, settings.currencySymbol)}"
                                },
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (splitSummary.isFromIncome) EmeraldSoft else SurfaceElevated)
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (splitSummary.isFromIncome) "Income" else "Anggaran",
                                color = if (splitSummary.isFromIncome) EmeraldPrimary else TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    splitSummary.entries.forEach { entry ->
                        val animProg by animateFloatAsState(
                            targetValue = entry.progressFloat,
                            animationSpec = tween(420, easing = FastOutSlowInEasing),
                            label = "split_${entry.bucket.name}"
                        )
                        val barColor = when {
                            entry.isOver -> RoseExpense
                            entry.usedPct >= 85 -> AmberWarning
                            else -> EmeraldPrimary
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${entry.emoji} ${entry.label} (${entry.targetPct}%)",
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${formatMoney(entry.actualAmount, settings.currencySymbol)} / ${formatMoney(entry.targetAmount, settings.currencySymbol)}",
                                    color = if (entry.isOver) RoseExpense else TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animProg },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                color = barColor,
                                trackColor = BackgroundDark
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${entry.usedPct}% digunakan",
                                    color = barColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (entry.remaining >= 0) {
                                        "Baki ${formatMoney(entry.remaining, settings.currencySymbol)}"
                                    } else {
                                        "Lebih ${formatMoney(abs(entry.remaining), settings.currencySymbol)}"
                                    },
                                    color = if (entry.remaining >= 0) TextMuted else RoseExpense,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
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
                Text("Ketik kategori untuk buka ›", color = EmeraldPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                val pct = if (totalSpent > 0.0) ((sum / totalSpent) * 100.0).roundToInt() else 0
                val targetRatio = if (totalSpent > 0.0) (sum / totalSpent).toFloat().coerceIn(0f, 1f) else 0f
                val animatedRatio by animateFloatAsState(
                    targetValue = targetRatio,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                    label = "cat_progress_$catName"
                )
                DuitCard(
                    onClick = { drillDownCategory = catName },
                    containerColor = SurfaceDark,
                    modifier = Modifier.bouncyTap(0.985f)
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
                            progress = { animatedRatio },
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
