package com.duitflow.pro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.data.model.WeekStart
import com.duitflow.pro.ui.components.DailyLimitDialog
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.EmptyStateCard
import com.duitflow.pro.ui.components.IconRegistry
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.theme.AmberWarning
import com.duitflow.pro.ui.theme.BlueAccent
import com.duitflow.pro.ui.theme.BorderSubtle
import com.duitflow.pro.ui.theme.EmeraldPrimary
import com.duitflow.pro.ui.theme.EmeraldSoft
import com.duitflow.pro.ui.theme.RoseExpense
import com.duitflow.pro.ui.theme.RoseSoft
import com.duitflow.pro.ui.theme.SurfaceElevated
import com.duitflow.pro.ui.theme.TextMuted
import com.duitflow.pro.ui.theme.TextPrimary
import com.duitflow.pro.ui.theme.TextSecondary
import com.duitflow.pro.ui.theme.VioletAccent
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    selectedMonth: YearMonth,
    selectedDateFilter: LocalDate?,
    transactions: List<TransactionItem>,
    settings: UserSettings,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleDateFilter: (LocalDate) -> Unit,
    onUpdateDailyLimit: (Double) -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    onAddFirstTransaction: () -> Unit
) {
    var heatmapExpanded by remember { mutableStateOf(true) }
    var showLimitDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TransactionItem?>(null) }

    val monthTransactions = remember(transactions, selectedMonth) {
        transactions.filter { tx ->
            runCatching { YearMonth.from(LocalDate.parse(tx.date)) == selectedMonth }.getOrDefault(false)
        }
    }

    val monthIncome = remember(monthTransactions) {
        monthTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    val monthExpense = remember(monthTransactions) {
        monthTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }

    val today = LocalDate.now()
    val focusDate = selectedDateFilter ?: if (YearMonth.from(today) == selectedMonth) today else selectedMonth.atDay(1)
    val focusDayExpense = remember(monthTransactions, focusDate) {
        monthTransactions.filter {
            it.type == TransactionType.EXPENSE && it.date == focusDate.toString()
        }.sumOf { it.amount }
    }

    val visibleTransactions = remember(monthTransactions, selectedDateFilter) {
        if (selectedDateFilter == null) monthTransactions
        else monthTransactions.filter { it.date == selectedDateFilter.toString() }
    }

    val groupedByDate = remember(visibleTransactions) {
        visibleTransactions
            .groupBy { runCatching { LocalDate.parse(it.date) }.getOrDefault(today) }
            .entries
            .sortedByDescending { it.key }
    }

    if (showLimitDialog) {
        DailyLimitDialog(
            currentLimit = settings.dailyLimit,
            currency = settings.currencySymbol,
            onDismiss = { showLimitDialog = false },
            onSave = onUpdateDailyLimit
        )
    }

    pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Transaction?") },
            text = {
                Text("Remove \"${tx.title}\" (${formatMoney(tx.amount, settings.currencySymbol)})? Account balance will be updated.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(tx)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseExpense, contentColor = TextPrimary)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Month Selector (< Dec 2026 >)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "DuitFlow",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Smart Personal Finance",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrevMonth, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = TextPrimary)
                    }
                    Text(
                        text = selectedMonth.format(DateTimeFormatter.ofPattern("MMM yyyy")),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(onClick = onNextMonth, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = TextPrimary)
                    }
                }
            }
        }

        // Clickable Daily Spend Limit Progress Bar
        item {
            val limit = settings.dailyLimit.coerceAtLeast(1.0)
            val ratio = (focusDayExpense / limit).toFloat().coerceIn(0f, 1f)
            val isExceeded = focusDayExpense > settings.dailyLimit
            val progressColor = when {
                isExceeded -> RoseExpense
                ratio >= 0.8f -> AmberWarning
                else -> EmeraldPrimary
            }
            val dateLabel = if (focusDate == today) "Today" else focusDate.format(DateTimeFormatter.ofPattern("d MMM"))

            DuitCard(onClick = { showLimitDialog = true }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Daily Spend Limit ($dateLabel)",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${formatMoney(focusDayExpense, settings.currencySymbol)} / ${formatMoney(settings.dailyLimit, settings.currencySymbol)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isExceeded) RoseExpense else TextPrimary
                        )
                    }
                    Text(
                        text = "Tap to edit",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(EmeraldSoft)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = progressColor,
                    trackColor = SurfaceElevated,
                    strokeCap = StrokeCap.Round
                )
                if (isExceeded) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Exceeded daily limit by ${formatMoney(focusDayExpense - settings.dailyLimit, settings.currencySymbol)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoseExpense
                    )
                }
            }
        }

        // Income & Expense Summary Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DuitCard(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(EmeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                        }
                        Text("Income", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = formatMoney(monthIncome, settings.currencySymbol),
                        style = MaterialTheme.typography.titleLarge,
                        color = EmeraldPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                DuitCard(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(RoseSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = RoseExpense, modifier = Modifier.size(16.dp))
                        }
                        Text("Expense", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = formatMoney(monthExpense, settings.currencySymbol),
                        style = MaterialTheme.typography.titleLarge,
                        color = RoseExpense,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Collapsible Cashflow Heatmap Calendar
        item {
            CashflowHeatmapCard(
                month = selectedMonth,
                transactions = monthTransactions,
                dailyLimit = settings.dailyLimit,
                weekStart = settings.weekStart,
                selectedDate = selectedDateFilter,
                expanded = heatmapExpanded,
                onToggleExpand = { heatmapExpanded = !heatmapExpanded },
                onSelectDate = onToggleDateFilter
            )
        }

        // 50/30/20 Allocation Breakdown
        item {
            AllocationBreakdownCard(
                monthIncome = monthIncome,
                monthExpense = monthExpense,
                monthTransactions = monthTransactions,
                settings = settings
            )
        }

        // Grouped Daily Transaction List Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedDateFilter != null) {
                        "Transactions Â· ${selectedDateFilter.format(DateTimeFormatter.ofPattern("d MMM"))}"
                    } else {
                        "Transactions"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                if (selectedDateFilter != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceElevated)
                            .clickable { onToggleDateFilter(selectedDateFilter) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Clear filter", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                        Icon(Icons.Rounded.Close, contentDescription = "Clear date filter", tint = EmeraldPrimary, modifier = Modifier.size(14.dp))
                    }
                } else {
                    Text(
                        text = "Tap to edit Â· Hold to delete",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        if (groupedByDate.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = "No transactions yet",
                    subtitle = "Tap + below to record your first income or expense.",
                    actionLabel = "Add Transaction",
                    onAction = onAddFirstTransaction
                )
            }
        } else {
            groupedByDate.forEach { (date, dayTxs) ->
                val dayNet = dayTxs.sumOf {
                    if (it.type == TransactionType.INCOME) it.amount else -it.amount
                }
                item(key = "hdr_$date") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val dayLabel = when (date) {
                            today -> "Today Â· ${date.format(DateTimeFormatter.ofPattern("d MMM"))}"
                            today.minusDays(1) -> "Yesterday Â· ${date.format(DateTimeFormatter.ofPattern("d MMM"))}"
                            else -> date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))
                        }
                        Text(dayLabel, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Text(
                            text = formatMoney(dayNet, settings.currencySymbol, signed = true),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (dayNet >= 0) EmeraldPrimary else RoseExpense
                        )
                    }
                }
                items(dayTxs, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        currency = settings.currencySymbol,
                        onTap = { onEditTransaction(tx) },
                        onLongPress = { pendingDelete = tx }
                    )
                }
            }
        }
    }
}

@Composable
private fun CashflowHeatmapCard(
    month: YearMonth,
    transactions: List<TransactionItem>,
    dailyLimit: Double,
    weekStart: WeekStart,
    selectedDate: LocalDate?,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val spendByDay = remember(transactions) {
        transactions.filter { it.type == TransactionType.EXPENSE }
            .groupBy { runCatching { LocalDate.parse(it.date).dayOfMonth }.getOrDefault(-1) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    }
    val incomeByDay = remember(transactions) {
        transactions.filter { it.type == TransactionType.INCOME }
            .groupBy { runCatching { LocalDate.parse(it.date).dayOfMonth }.getOrDefault(-1) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    }

    DuitCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Cashflow Heatmap", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("Tap any day to filter transactions", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = TextSecondary
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                val orderedDays = if (weekStart == WeekStart.SUN) {
                    listOf(
                        DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
                        DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY
                    )
                } else {
                    listOf(
                        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY
                    )
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    orderedDays.forEach { dow ->
                        Text(
                            text = dow.getDisplayName(TextStyle.SHORT, Locale.US).take(2),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))

                val firstDay = month.atDay(1)
                val firstDow = firstDay.dayOfWeek
                val startOffset = orderedDays.indexOf(firstDow).coerceAtLeast(0)
                val totalDays = month.lengthOfMonth()
                val totalCells = startOffset + totalDays
                val rows = (totalCells + 6) / 7

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (c in 0 until 7) {
                                val cellIndex = r * 7 + c
                                val dayNum = cellIndex - startOffset + 1
                                if (dayNum in 1..totalDays) {
                                    val date = month.atDay(dayNum)
                                    val spent = spendByDay[dayNum] ?: 0.0
                                    val earned = incomeByDay[dayNum] ?: 0.0
                                    val isSelected = selectedDate == date
                                    val cellColor = when {
                                        spent > dailyLimit -> RoseExpense.copy(alpha = 0.72f)
                                        spent > dailyLimit * 0.6 -> AmberWarning.copy(alpha = 0.45f)
                                        spent > 0.0 -> RoseExpense.copy(alpha = 0.25f)
                                        earned > 0.0 -> EmeraldPrimary.copy(alpha = 0.45f)
                                        else -> SurfaceElevated
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(cellColor)
                                            .then(
                                                if (isSelected) Modifier.border(2.dp, EmeraldPrimary, RoundedCornerShape(8.dp))
                                                else Modifier
                                            )
                                            .clickable { onSelectDate(date) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = TextPrimary
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllocationBreakdownCard(
    monthIncome: Double,
    monthExpense: Double,
    monthTransactions: List<TransactionItem>,
    settings: UserSettings
) {
    val baseAmount = if (monthIncome > 0.0) monthIncome else monthExpense
    val needsKeywords = setOf("food", "dining", "transport", "bills", "utilities", "health", "rent", "groceries")
    val investKeywords = setOf("invest", "investment", "savings", "etf", "stock", "gold", "asb")

    var needsSpent = 0.0
    var investSpent = 0.0
    var wantsSpent = 0.0

    monthTransactions.filter { it.type == TransactionType.EXPENSE }.forEach { tx ->
        val catLower = tx.category.lowercase()
        when {
            investKeywords.any { catLower.contains(it) } -> investSpent += tx.amount
            needsKeywords.any { catLower.contains(it) } -> needsSpent += tx.amount
            else -> wantsSpent += tx.amount
        }
    }

    DuitCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${settings.allocNeeds}/${settings.allocWants}/${settings.allocInvest} Allocation",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                if (monthIncome > 0.0) "vs Income" else "vs Spend",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        Spacer(Modifier.height(12.dp))
        AllocationRow(
            label = "Needs (${settings.allocNeeds}%)",
            actual = needsSpent,
            target = baseAmount * (settings.allocNeeds / 100.0),
            color = BlueAccent,
            currency = settings.currencySymbol
        )
        Spacer(Modifier.height(10.dp))
        AllocationRow(
            label = "Wants (${settings.allocWants}%)",
            actual = wantsSpent,
            target = baseAmount * (settings.allocWants / 100.0),
            color = AmberWarning,
            currency = settings.currencySymbol
        )
        Spacer(Modifier.height(10.dp))
        AllocationRow(
            label = "Invest / Save (${settings.allocInvest}%)",
            actual = investSpent,
            target = baseAmount * (settings.allocInvest / 100.0),
            color = VioletAccent,
            currency = settings.currencySymbol
        )
    }
}

@Composable
private fun AllocationRow(
    label: String,
    actual: Double,
    target: Double,
    color: Color,
    currency: String
) {
    val progress = if (target > 0.0) (actual / target).toFloat().coerceIn(0f, 1f) else 0f
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(
                "${formatMoney(actual, currency)} / ${formatMoney(target, currency)}",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
        Spacer(Modifier.height(5.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = SurfaceElevated,
            strokeCap = StrokeCap.Round
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransactionRowCard(
    tx: TransactionItem,
    currency: String,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val isExpense = tx.type == TransactionType.EXPENSE
    val accent = if (isExpense) RoseExpense else EmeraldPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceElevated.copy(alpha = 0.65f))
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isExpense) RoseSoft else EmeraldSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = IconRegistry.resolve(tx.icon),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tx.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                append(tx.category)
                if (tx.subcategory.isNotBlank()) append(" Â· ${tx.subcategory}")
                if (tx.accountName.isNotBlank()) append(" Â· ${tx.accountName}")
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatMoney(if (isExpense) -tx.amount else tx.amount, currency, signed = true),
            style = MaterialTheme.typography.titleMedium,
            color = accent
        )
    }
}

