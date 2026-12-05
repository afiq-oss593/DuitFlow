package com.duitflow.pro.ui.screens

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
import com.duitflow.pro.ui.components.AnimatedAccountAppear
import com.duitflow.pro.ui.components.AnimatedMoneyText
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.EmptyStateCard
import com.duitflow.pro.ui.components.AccountLogoWithCustom
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.theme.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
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
    onUpdateDailyLimit: (Double) -> Unit = {},
    onAddFirstTransaction: () -> Unit = {},
    onEditTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    onLogNextInstallment: (TransactionItem) -> Unit = {}
) {
    var showCalendarHeatmap by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }

    val monthTransactions = remember(transactions, selectedMonth) {
        transactions.filter { tx ->
            runCatching { YearMonth.from(LocalDate.parse(tx.date)) == selectedMonth }.getOrDefault(false)
        }
    }

    val totalIncome = remember(monthTransactions) {
        monthTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    val totalExpense = remember(monthTransactions) {
        monthTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }

    val visibleTransactions = remember(monthTransactions, selectedDateFilter, searchText) {
        monthTransactions.filter { tx ->
            val matchDate = selectedDateFilter == null || tx.date == selectedDateFilter.toString()
            val q = searchText.trim().lowercase(Locale.US)
            val matchQuery = q.isEmpty() || tx.title.lowercase(Locale.US).contains(q) || tx.category.lowercase(Locale.US).contains(q) || tx.accountName.lowercase(Locale.US).contains(q)
            matchDate && matchQuery
        }
    }

    val groupedByDate = remember(visibleTransactions) {
        visibleTransactions.groupBy { it.date }.toSortedMap(compareByDescending { it })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BackgroundDark),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Bar Atas: Tajuk Bulan + Butang Toggle Calendar Heatmap & Search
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

        if (showSearchBar) {
            item {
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

        // Pemilih Bulan Panjang Penuh (<   December 2026   >)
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
                    text = selectedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)),
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Month", tint = TextPrimary)
                }
            }
        }

        // 2 Kad Atas: INCOME & EXPENSE (Seperti Gambar Rujukan)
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

        // Calendar Heatmap (Boleh buka/tutup dari ikon kalendar atas — Income diasingkan)
        if (showCalendarHeatmap) {
            item {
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
val dayExpSum = dayList.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
// Header Hari: "Dec 3 [THU]" di kiri & "RM128.39" di kanan
item(key = "hdr_$dateStr") {
Row(
modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
Text(
text = parsedDate?.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)) ?: dateStr,
color = TextPrimary,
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
color = TextSecondary,
fontSize = 10.sp,
fontWeight = FontWeight.Bold
)
}
}
}
if (dayExpSum > 0.0) {
Text(
text = formatMoney(dayExpSum, settings.currencySymbol),
color = RoseExpense,
fontWeight = FontWeight.Bold,
fontSize = 13.sp
)
}
}
}
// Kad Setiap Transaksi dengan Ikon Lawa + Pil Payment Method Berlogo + Lencana Installment
items(dayList, key = { it.id }) { tx ->
val (emojiIcon, iconBg) = getNiceCategoryVisual(tx.category, tx.subcategory, tx.title, tx.type == TransactionType.INCOME)
                    val installmentTag = if (tx.title.contains("(") && tx.title.endsWith(")")) tx.title.substringAfterLast("(").removeSuffix(")") else null
                    val cleanTitle = if (installmentTag != null) tx.title.substringBeforeLast(" (") else tx.title
DuitCard(
onClick = { onEditTransaction(tx) },
containerColor = SurfaceDark
) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(12.dp)
) {
// Ikon Kategori Lawa
Box(
modifier = Modifier
.size(44.dp)
.clip(RoundedCornerShape(12.dp))
.background(iconBg),
contentAlignment = Alignment.Center
) {
Text(emojiIcon, fontSize = 22.sp)
}
// Tajuk + Kategori/Subkategori + Pil Payment Method Berlogo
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
fontWeight = FontWeight.SemiBold
)
}
                                    }
                                    // Lencana Installment (cth: 1/3) jika berkaitan
if (installmentTag != null) {
Box(
modifier = Modifier
.clip(RoundedCornerShape(6.dp))
.background(Color(0xFF1E293B))
.padding(horizontal = 6.dp, vertical = 3.dp)
) {
Text(
text = "🗓️ $installmentTag",
color = TextSecondary,
fontSize = 10.sp,
fontWeight = FontWeight.Bold
)
}
}
}
}
// Jumlah RM di Kanan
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

private fun getNiceCategoryVisual(category: String, subcategory: String, title: String, isIncome: Boolean): Pair<String, Color> {
if (isIncome) return "💵" to Color(0xFF0E3326)
val combined = "$category $subcategory $title".lowercase(Locale.US)
return when {
combined.contains("kopi") || combined.contains("makan") || combined.contains("food") || combined.contains("cafe") || combined.contains("saigon") -> "🍜" to Color(0xFF3B2618)
combined.contains("shopping") || combined.contains("baju") || combined.contains("perfume") || combined.contains("tiktok") || combined.contains("kemahuan") -> "🛍️" to Color(0xFF2B2E1E)
combined.contains("minyak") || combined.contains("tol") || combined.contains("grab") || combined.contains("setel") -> "⛽" to Color(0xFF172B3A)
combined.contains("bil") || combined.contains("sewa") || combined.contains("keperluan") -> "🏠" to Color(0xFF1A2E29)
combined.contains("invest") || combined.contains("asb") || combined.contains("emas") -> "📈" to Color(0xFF1B2438)
combined.contains("akhirat") || combined.contains("sedekah") || combined.contains("zakat") -> "🕌" to Color(0xFF2A1E36)
combined.contains("gunting") || combined.contains("rambut") -> "✂️" to Color(0xFF2D241E)
else -> "🧾" to Color(0xFF1E2532)
}

}




