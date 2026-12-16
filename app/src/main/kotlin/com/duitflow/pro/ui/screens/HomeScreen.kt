package com.duitflow.pro.ui.screens
import com.duitflow.pro.ui.components.CategorySubcategoryIconBox
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import com.duitflow.pro.ui.components.AnimatedCurrencyText
import com.duitflow.pro.ui.components.StaggeredEntryCard
import com.duitflow.pro.ui.components.bouncyTap
import androidx.compose.foundation.lazy.itemsIndexed
import com.duitflow.pro.ui.components.WalletGroupStorage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.ui.components.AccountLogoWithCustom
import com.duitflow.pro.ui.components.AnimatedAccountAppear
import com.duitflow.pro.ui.components.AnimatedMoneyText
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.EmptyStateCard
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.theme.*
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    selectedMonth: YearMonth,
    selectedDateFilter: LocalDate?,
    transactions: List<TransactionItem>,
    settings: UserSettings,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectMonth: (YearMonth) -> Unit = {},
    onToggleDateFilter: (LocalDate) -> Unit,
    onUpdateDailyLimit: (Double) -> Unit = {},
    onAddFirstTransaction: () -> Unit = {},
    onEditTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    onLogNextInstallment: (TransactionItem) -> Unit = {}
) {
    var showCalendarHeatmap by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var showMonthJumpPicker by remember { mutableStateOf(false) }
    val homeContext = androidx.compose.ui.platform.LocalContext.current

    if (showMonthJumpPicker) {
        val initialMillis = selectedMonth.atDay(1).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        val dpState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showMonthJumpPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { millis ->
                        val picked = Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
                        onSelectMonth(YearMonth.from(picked))
                    }
                    showMonthJumpPicker = false
                }) { Text("Pilih", color = EmeraldPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showMonthJumpPicker = false }) { Text("Batal", color = TextMuted) }
            }
        ) {
            DatePicker(state = dpState)
        }
    }
var txPendingDelete by remember { mutableStateOf<TransactionItem?>(null) }
txPendingDelete?.let { targetTx ->
AlertDialog(
onDismissRequest = { txPendingDelete = null },
containerColor = SurfaceDark,
title = { Text("Padam Transaksi?", color = TextPrimary, fontWeight = FontWeight.Bold) },
text = { Text("Rekod '${targetTx.title}' akan dipadamkan secara kekal.", color = TextSecondary) },
confirmButton = {
Button(
onClick = { onDeleteTransaction(targetTx); txPendingDelete = null },
colors = ButtonDefaults.buttonColors(containerColor = RoseExpense)
) { Text("Padam", color = Color.White, fontWeight = FontWeight.Bold) }
},
dismissButton = {
TextButton(onClick = { txPendingDelete = null }) { Text("Batal", color = TextMuted) }
}
)
}
val monthTransactions = remember(transactions, selectedMonth) {
transactions.filter { tx ->
runCatching { YearMonth.from(LocalDate.parse(tx.date)) == selectedMonth }.getOrDefault(false)
}
}
val totalIncome = remember(monthTransactions) {
monthTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
}
val totalExpense = remember(monthTransactions) {
monthTransactions.filter { it.type == TransactionType.EXPENSE && !it.category.equals("Transfer - own", true) }.sumOf { it.amount }
}
val visibleTransactions = remember(monthTransactions, selectedDateFilter, searchText) {
monthTransactions.filter { tx ->
val matchDate = selectedDateFilter == null || tx.date == selectedDateFilter.toString()
val q = searchText.trim().lowercase(Locale.US)
val matchQuery = q.isEmpty() ||
tx.title.lowercase(Locale.US).contains(q) ||
tx.category.lowercase(Locale.US).contains(q) ||
tx.subcategory.lowercase(Locale.US).contains(q) ||
tx.accountName.lowercase(Locale.US).contains(q)
matchDate && matchQuery
}
}
val groupedByDate = remember(visibleTransactions) {
visibleTransactions.groupBy { it.date }.toSortedMap(compareByDescending { it })
}
val dueInstallments = remember(transactions) {
val today = LocalDate.now()
transactions.filter {
it.type == TransactionType.EXPENSE &&
it.title.contains(" (") && it.title.endsWith(")") &&
it.title.substringAfterLast("(").contains("/")
}.groupBy { it.title.substringBeforeLast(" (").lowercase(Locale.US) }
.mapNotNull { (_, group) ->
val latest = group.maxByOrNull { tx ->
tx.title.substringAfterLast("(").substringBefore("/").toIntOrNull() ?: 1
} ?: return@mapNotNull null
val parts = latest.title.substringAfterLast("(").removeSuffix(")").split("/")
val cur = parts.getOrNull(0)?.toIntOrNull() ?: 1
val max = parts.getOrNull(1)?.toIntOrNull() ?: 1
if (cur >= max) return@mapNotNull null
val dueDate = runCatching { LocalDate.parse(latest.date).plusMonths(1) }.getOrNull() ?: return@mapNotNull null
if (!dueDate.isAfter(today)) Triple(latest, "${cur + 1}/$max", dueDate.toString()) else null
}
}
LazyColumn(
modifier = Modifier.fillMaxSize().background(BackgroundDark),
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
verticalArrangement = Arrangement.spacedBy(12.dp)
) {
item {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Text(
text = selectedMonth.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)),
style = MaterialTheme.typography.titleLarge,
color = TextPrimary,
fontWeight = FontWeight.Black
)
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
IconButton(
onClick = { showCalendarHeatmap = !showCalendarHeatmap },
modifier = Modifier
.size(38.dp)
.clip(CircleShape)
.background(if (showCalendarHeatmap) EmeraldSoft else SurfaceDark)
) {
Icon(
Icons.Rounded.CalendarMonth,
contentDescription = "Calendar Heatmap",
tint = if (showCalendarHeatmap) EmeraldPrimary else TextPrimary,
modifier = Modifier.size(20.dp)
)
}
IconButton(
onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) searchText = "" },
modifier = Modifier
.size(38.dp)
.clip(CircleShape)
.background(if (showSearchBar) EmeraldSoft else SurfaceDark)
) {
Icon(
Icons.Rounded.Search,
contentDescription = "Search",
tint = if (showSearchBar) EmeraldPrimary else TextPrimary,
modifier = Modifier.size(20.dp)
)
}
}
}
}
item {
    AnimatedVisibility(
        visible = showSearchBar,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = { Text("Cari transaksi, kategori atau wallet...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
    }
}
item {
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(16.dp))
.background(SurfaceDark)
.border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
.padding(horizontal = 6.dp, vertical = 4.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
IconButton(onClick = onPrevMonth) {
Icon(Icons.Rounded.ChevronLeft, contentDescription = "Prev Month", tint = TextPrimary)
}
Text(
text = "${selectedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))} ▾",
color = TextPrimary,
fontWeight = FontWeight.Bold,
fontSize = 16.sp,
modifier = Modifier
    .clip(RoundedCornerShape(10.dp))
    .clickable { showMonthJumpPicker = true }
    .padding(horizontal = 10.dp, vertical = 4.dp)
)
IconButton(onClick = onNextMonth) {
Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Month", tint = TextPrimary)
}
}
}
item {
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
DuitCard(modifier = Modifier.weight(1f), containerColor = SurfaceDark) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
Box(
modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(EmeraldSoft),
contentAlignment = Alignment.Center
) { Text("💰", fontSize = 18.sp) }
Column {
Text("INCOME", color = EmeraldPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(2.dp))
AnimatedMoneyText(targetAmount = totalIncome, currency = settings.currencySymbol, color = TextPrimary, fontSizeSp = 16)
}
}
}
DuitCard(modifier = Modifier.weight(1f), containerColor = SurfaceDark) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
Box(
modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(RoseSoft),
contentAlignment = Alignment.Center
) { Text("🛍️", fontSize = 18.sp) }
Column {
Text("EXPENSE", color = RoseExpense, fontSize = 11.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(2.dp))
AnimatedMoneyText(targetAmount = totalExpense, currency = settings.currencySymbol, color = TextPrimary, fontSizeSp = 16)
}
}
}
}
}
item {
    val monthBalance = totalIncome - totalExpense
    val todayStr = remember { LocalDate.now().toString() }
    val todaySpent = remember(transactions, todayStr) {
        transactions.filter {
            it.date == todayStr && it.type == TransactionType.EXPENSE && !it.category.equals("Transfer - own", true)
        }.sumOf { it.amount }
    }
    val dailyLeft = (settings.dailyLimit - todaySpent).coerceAtLeast(0.0)
    DuitCard(containerColor = SurfaceDark, modifier = Modifier.bouncyTap(0.99f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(if (monthBalance >= 0) EmeraldSoft else RoseSoft),
                    contentAlignment = Alignment.Center
                ) { Text("💳", fontSize = 16.sp) }
                Column {
                    Text("BAKI BULAN INI", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${if (monthBalance < 0) "-" else ""}${formatMoney(kotlin.math.abs(monthBalance), settings.currencySymbol)}",
                        color = if (monthBalance >= 0) EmeraldPrimary else RoseExpense,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("BAKI HAD HARI INI", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = formatMoney(dailyLeft, settings.currencySymbol),
                    color = if (todaySpent > settings.dailyLimit) RoseExpense else TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}
if (dueInstallments.isNotEmpty()) {
item {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
dueInstallments.forEach { (tx, nextTag, dueDateStr) ->
val baseName = tx.title.substringBeforeLast(" (")
DuitCard(containerColor = Color(0xFF0E2923)) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Column(modifier = Modifier.weight(1f)) {
Text("🗓️ ANSURAN BULAN INI ($nextTag)", color = EmeraldPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
Text("$baseName • ${formatMoney(tx.amount, settings.currencySymbol)}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
}
Button(
onClick = {
onLogNextInstallment(tx.copy(id = "", title = "$baseName ($nextTag)", date = dueDateStr))
},
shape = RoundedCornerShape(10.dp),
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark),
contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
) {
Text("+ Log $nextTag", fontWeight = FontWeight.Black, fontSize = 12.sp)
}
}
}
}
}
}
}
item {
    AnimatedVisibility(
        visible = showCalendarHeatmap,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        DuitCard(containerColor = SurfaceDark) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Daily Spending Heatmap", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (selectedDateFilter != null) {
                        TextButton(onClick = { selectedDateFilter?.let { onToggleDateFilter(it) } }) {
                            Text("Reset Filter", color = EmeraldPrimary, fontSize = 12.sp)
                        }
                    }
                }
                val daysInMonth = selectedMonth.lengthOfMonth()
                val rows = (1..daysInMonth).chunked(7)
                rows.forEach { weekDays ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        weekDays.forEach { d ->
                            val dateObj = selectedMonth.atDay(d)
                            val dayExp = monthTransactions.filter { it.type == TransactionType.EXPENSE && it.date == dateObj.toString() }.sumOf { it.amount }
                            val cellColor = when {
                                dayExp == 0.0 -> SurfaceElevated
                                dayExp <= settings.dailyLimit -> Color(0xFF0E4F3A)
                                else -> Color(0xFF7F1D1D)
                            }
                            val isSelected = selectedDateFilter == dateObj
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(cellColor)
                                    .border(if (isSelected) 2.dp else 0.dp, EmeraldPrimary, RoundedCornerShape(8.dp))
                                    .clickable { onToggleDateFilter(dateObj) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(d.toString(), color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        repeat(7 - weekDays.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
if (groupedByDate.isEmpty()) {
item {
EmptyStateCard(
icon = Icons.Rounded.ReceiptLong,
title = "Tiada transaksi lagi",
subtitle = "Tekan butang + di bawah untuk rekod perbelanjaan atau imbas resit."
)
}
} else {
groupedByDate.forEach { (dateStr, dayList) ->
val parsedDate = runCatching { LocalDate.parse(dateStr) }.getOrNull()
val dayExpSum = dayList
    .filter { it.type == TransactionType.EXPENSE && !it.category.equals("Transfer - own", ignoreCase = true) }
    .sumOf { it.amount }
val isDayOverLimit = settings.dailyLimit > 0.0 && dayExpSum > settings.dailyLimit
val headerRed = Color(0xFFEF4444)
item(key = "hdr_$dateStr") {
Row(
modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
Text(
text = parsedDate?.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) ?: dateStr,
color = if (isDayOverLimit) headerRed else TextPrimary,
fontWeight = FontWeight.Bold,
fontSize = 14.sp
)
if (parsedDate != null) {
Box(
modifier = Modifier
.clip(RoundedCornerShape(6.dp))
.background(SurfaceElevated)
.padding(horizontal = 6.dp, vertical = 2.dp)
) {
Text(
text = parsedDate.format(DateTimeFormatter.ofPattern("EEE", Locale.US)).uppercase(Locale.US),
color = if (isDayOverLimit) headerRed else TextSecondary,
fontSize = 10.sp,
fontWeight = FontWeight.Bold
)
}
}
}
if (dayExpSum > 0.0) {
Text(
text = formatMoney(dayExpSum, settings.currencySymbol),
color = if (isDayOverLimit) headerRed else TextSecondary,
fontWeight = FontWeight.Bold,
fontSize = 13.sp
)
}
}
}
items(dayList, key = { it.id }) { tx ->
val (emojiIcon, iconBg) = getNiceCategoryVisual(tx.category, tx.subcategory, tx.title, tx.type == TransactionType.INCOME, homeContext)
val installmentTag = if (tx.title.contains(" (") && tx.title.endsWith(")") && tx.title.substringAfterLast("(").contains("/")) tx.title.substringAfterLast("(").removeSuffix(")") else null
val cleanTitle = if (installmentTag != null) tx.title.substringBeforeLast(" (") else tx.title

DuitCard(
onClick = { onEditTransaction(tx) },
onLongClick = { txPendingDelete = tx },
containerColor = SurfaceDark,
modifier = Modifier.animateItem().bouncyTap(0.985f)
) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(12.dp)
) {
Box(
modifier = Modifier
.size(44.dp)
.clip(RoundedCornerShape(12.dp))
.background(iconBg),
contentAlignment = Alignment.Center
) {
Text(emojiIcon, fontSize = 22.sp)
}
Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
Text(
text = cleanTitle,
color = TextPrimary,
fontWeight = FontWeight.Bold,
fontSize = 15.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
Text(
text = if (tx.subcategory.isNotBlank()) "${tx.category} • ${tx.subcategory}" else tx.category,
color = TextSecondary,
fontSize = 12.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
Row(
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(6.dp),
modifier = Modifier.padding(top = 2.dp)
) {
if (tx.type == TransactionType.EXPENSE) {
Row(
modifier = Modifier
.clip(RoundedCornerShape(6.dp))
.background(SurfaceElevated)
.padding(horizontal = 6.dp, vertical = 3.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(5.dp)
) {
AccountLogoWithCustom(accountName = tx.accountName, sizeDp = 15)
Text(
text = tx.accountName.ifBlank { "Cash" },
color = Color(0xFF38BDF8),
fontSize = 11.sp,
fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
}
}
if (installmentTag != null) {
val parts = installmentTag.split("/")
val curStep = parts.getOrNull(0)?.toIntOrNull() ?: 1
val maxStep = parts.getOrNull(1)?.toIntOrNull() ?: 1
val isFinal = curStep >= maxStep
Box(
modifier = Modifier
.clip(RoundedCornerShape(6.dp))
.background(if (isFinal) EmeraldSoft else Color(0xFF1E293B))
.padding(horizontal = 6.dp, vertical = 3.dp)
) {
Text(
text = if (isFinal) "✓ $installmentTag" else "🗓️ $installmentTag",
color = if (isFinal) EmeraldPrimary else TextSecondary,
fontSize = 10.sp,
fontWeight = FontWeight.Bold
)
}
if (!isFinal) {
val nextTag = "${curStep + 1}/$maxStep"; val nextFullTitle = "$cleanTitle ($nextTag)"; val alreadyLoggedNext = transactions.any { it.title.equals(nextFullTitle, ignoreCase = true) }; var clickedOnce by remember(tx.id) { mutableStateOf(false) }; if (alreadyLoggedNext || clickedOnce) { Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(SurfaceElevated).padding(horizontal = 7.dp, vertical = 3.dp)) { Text("✓ $nextTag Direkod", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold) } } else
Box(
modifier = Modifier
.clip(RoundedCornerShape(6.dp))
.background(Color(0xFF0E3326))
.border(1.dp, EmeraldPrimary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
.clickable {
val nextDate = runCatching { LocalDate.parse(tx.date).plusMonths(1).toString() }.getOrDefault(LocalDate.now().toString())
onLogNextInstallment(
tx.copy(
id = "",
title = "$cleanTitle ($nextTag)",
date = nextDate
)
)
}
.padding(horizontal = 7.dp, vertical = 3.dp)
) {
Text(text = "Bayar $nextTag",
color = EmeraldPrimary,
fontSize = 10.sp,
fontWeight = FontWeight.Bold
, maxLines = 1, softWrap = false)
}
}
}
}
}
Text(
text = if (tx.type == TransactionType.INCOME) "+${formatMoney(tx.amount, settings.currencySymbol)}" else formatMoney(tx.amount, settings.currencySymbol),
color = if (tx.type == TransactionType.INCOME) EmeraldPrimary else RoseExpense,
fontWeight = FontWeight.Bold,
fontSize = 15.sp
)
}
}

}
}
}
}
}
private fun getNiceCategoryVisual(category: String, subcategory: String, title: String, isIncome: Boolean, context: android.content.Context? = null): Pair<String, Color> {
    return com.duitflow.pro.ui.components.SubcategoryIconResolver.resolveIcon(category, subcategory, isIncome, context) to
        com.duitflow.pro.ui.components.SubcategoryIconResolver.resolveBadgeTint(category, isIncome)
}



