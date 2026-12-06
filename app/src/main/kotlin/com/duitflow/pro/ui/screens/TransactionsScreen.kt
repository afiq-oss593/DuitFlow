package com.duitflow.pro.ui.screens
import com.duitflow.pro.ui.components.CategorySubcategoryIconBox
import com.duitflow.pro.ui.components.SubcategoryIconResolver
import com.duitflow.pro.ui.components.AnimatedCurrencyText
import com.duitflow.pro.ui.components.StaggeredEntryCard
import com.duitflow.pro.ui.components.bouncyTap
import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.duitflow.pro.data.model.*
import com.duitflow.pro.ui.components.*
import com.duitflow.pro.ui.theme.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TransactionsScreen(
    transactions: List<TransactionItem>,
    accounts: List<Account>,
    categories: List<CategoryItem>,
    selectedMonth: YearMonth,
    settings: UserSettings,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddTransaction: () -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    onLogNextInstallment: (TransactionItem) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("ALL") } // ALL, EXPENSE, INCOME, INSTALLMENT
    var allTimeMode by remember { mutableStateOf(false) }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }
    var selectedAccountFilter by remember { mutableStateOf("ALL") }

    var showCatMenu by remember { mutableStateOf(false) }
    var showAccMenu by remember { mutableStateOf(false) }
    var txPendingDeleteLogs by remember { mutableStateOf<TransactionItem?>(null) }

    val hasActiveFilter = searchQuery.isNotBlank() ||
        typeFilter != "ALL" ||
        allTimeMode ||
        selectedCategoryFilter != "ALL" ||
        selectedAccountFilter != "ALL"

    val filteredTransactions = remember(
        transactions,
        searchQuery,
        typeFilter,
        allTimeMode,
        selectedMonth,
        selectedCategoryFilter,
        selectedAccountFilter
    ) {
        transactions.filter { tx ->
            val matchMonth = allTimeMode || typeFilter == "INSTALLMENT" || tx.date.startsWith(selectedMonth.toString())
            val isInstallment = tx.title.contains("(") && tx.title.endsWith(")") && tx.title.substringAfterLast("(").contains("/")
            val matchType = when (typeFilter) {
                "EXPENSE" -> tx.type == TransactionType.EXPENSE
                "INCOME" -> tx.type == TransactionType.INCOME
                "INSTALLMENT" -> isInstallment
                else -> true
            }
            val matchCategory = selectedCategoryFilter == "ALL" || tx.category.equals(selectedCategoryFilter, ignoreCase = true)
            val matchAccount = selectedAccountFilter == "ALL" || tx.accountName.equals(selectedAccountFilter, ignoreCase = true)
            val q = searchQuery.trim()
            val matchQuery = q.isBlank() ||
                tx.title.contains(q, ignoreCase = true) ||
                tx.category.contains(q, ignoreCase = true) ||
                tx.subcategory.contains(q, ignoreCase = true) ||
                tx.accountName.contains(q, ignoreCase = true)

            matchMonth && matchType && matchCategory && matchAccount && matchQuery
        }.sortedByDescending { it.date }
    }

    val filteredIncome = remember(filteredTransactions) {
        filteredTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    val filteredExpense = remember(filteredTransactions) {
        filteredTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }

    txPendingDeleteLogs?.let { targetTx ->
        AlertDialog(
            onDismissRequest = { txPendingDeleteLogs = null },
            containerColor = SurfaceDark,
            title = { Text("Padam Transaksi?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Rekod \"${targetTx.title}\" akan dipadamkan secara kekal.", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = { onDeleteTransaction(targetTx); txPendingDeleteLogs = null },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseExpense)
                ) { Text("Padam", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { txPendingDeleteLogs = null }) { Text("Batal", color = TextMuted) }
            }
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Bar Atas: Tajuk + Reset Filter + Butang "+ Add"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Transactions", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, fontWeight = FontWeight.Black)
                Text("${filteredTransactions.size} rekod dipaparkan", color = TextSecondary, fontSize = 12.sp)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasActiveFilter) {
                    TextButton(
                        onClick = {
                            searchQuery = ""
                            typeFilter = "ALL"
                            allTimeMode = false
                            selectedCategoryFilter = "ALL"
                            selectedAccountFilter = "ALL"
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("↺ Reset", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                Button(
                    onClick = onAddTransaction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
        }

        // Bar Carian Masa Nyata
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("🔍 Cari transaksi, kategori, atau wallet...", fontSize = 13.sp, maxLines = 1) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = TextMuted, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // Penapis Jenis: Semua | Expense | Income | Installment
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceDark)
                .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "ALL" to "Semua",
                "EXPENSE" to "Expense",
                "INCOME" to "Income",
                "INSTALLMENT" to "Installment"
            ).forEach { (key, label) ->
                val active = typeFilter == key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) EmeraldPrimary else Color.Transparent)
                        .clickable { typeFilter = key }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) BackgroundDark else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // Baris Penapis Kedua (Bulan / All Time, Kategori & Wallet)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Pil Tempoh: Bulan Semasa (< Dec 2026 >) atau Semua Bulan
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(SurfaceDark)
                    .border(1.dp, if (!allTimeMode) EmeraldPrimary.copy(alpha = 0.5f) else BorderSubtle, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!allTimeMode) {
                    Text(
                        text = "◀",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { onPrevMonth() }.padding(horizontal = 4.dp)
                    )
                    Text(
                        text = selectedMonth.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)),
color = TextPrimary,
fontWeight = FontWeight.Bold,
fontSize = 12.sp,
modifier = Modifier.clickable { allTimeMode = true }
)
Text(
text = "▶",
color = TextSecondary,
fontSize = 11.sp,
modifier = Modifier.clickable { onNextMonth() }.padding(horizontal = 4.dp)
)
} else {
Text(
text = "📅 Semua Bulan",
color = EmeraldPrimary,
fontWeight = FontWeight.Bold,
fontSize = 12.sp,
modifier = Modifier.clickable { allTimeMode = false }.padding(horizontal = 4.dp)
)
}
}
// Dropdown Penapis Kategori
Box {
Row(
modifier = Modifier
.clip(CircleShape)
.background(if (selectedCategoryFilter != "ALL") EmeraldSoft else SurfaceDark)
.border(1.dp, if (selectedCategoryFilter != "ALL") EmeraldPrimary else BorderSubtle, CircleShape)
.clickable { showCatMenu = true }
.padding(horizontal = 12.dp, vertical = 6.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(4.dp)
) {
Text(
text = if (selectedCategoryFilter == "ALL") "Kategori: Semua" else selectedCategoryFilter,
color = if (selectedCategoryFilter != "ALL") EmeraldPrimary else TextPrimary,
fontSize = 12.sp,
fontWeight = FontWeight.SemiBold
)
Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
}
DropdownMenu(expanded = showCatMenu, onDismissRequest = { showCatMenu = false }) {
DropdownMenuItem(
text = { Text("Semua Kategori") },
onClick = { selectedCategoryFilter = "ALL"; showCatMenu = false }
)
categories.map { it.name }.distinct().forEach { catName ->
DropdownMenuItem(
text = { Text(catName) },
onClick = { selectedCategoryFilter = catName; showCatMenu = false }
)
}
}
}
// Dropdown Penapis Wallet
Box {
Row(
modifier = Modifier
.clip(CircleShape)
.background(if (selectedAccountFilter != "ALL") EmeraldSoft else SurfaceDark)
.border(1.dp, if (selectedAccountFilter != "ALL") EmeraldPrimary else BorderSubtle, CircleShape)
.clickable { showAccMenu = true }
.padding(horizontal = 12.dp, vertical = 6.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(4.dp)
) {
Text(
text = if (selectedAccountFilter == "ALL") "Wallet: Semua" else selectedAccountFilter,
color = if (selectedAccountFilter != "ALL") EmeraldPrimary else TextPrimary,
fontSize = 12.sp,
fontWeight = FontWeight.SemiBold
)
Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
}
DropdownMenu(expanded = showAccMenu, onDismissRequest = { showAccMenu = false }) {
DropdownMenuItem(
text = { Text("Semua Wallet") },
onClick = { selectedAccountFilter = "ALL"; showAccMenu = false }
)
accounts.map { it.name }.distinct().forEach { accName ->
DropdownMenuItem(
text = { Text(accName) },
onClick = { selectedAccountFilter = accName; showAccMenu = false }
)
}
}
}
}
if (typeFilter == "INSTALLMENT") {
    val today = LocalDate.now()
    val currentYmStr = YearMonth.from(today).toString()
    val activePlans = filteredTransactions.groupBy {
        if (it.title.contains(" (")) it.title.substringBeforeLast(" (").lowercase() else it.title.lowercase()
    }.mapNotNull { (_, items) ->
        val latest = items.maxByOrNull { tx ->
            tx.title.substringAfterLast("(").substringBefore("/").toIntOrNull() ?: 1
        } ?: return@mapNotNull null
        val parts = latest.title.substringAfterLast("(").removeSuffix(")").split("/")
        val cur = parts.getOrNull(0)?.toIntOrNull() ?: 1
        val max = parts.getOrNull(1)?.toIntOrNull() ?: 1
        if (cur < max) Triple(latest, cur, max) else null
    }
    val dueThisMonth = activePlans.filter { (tx, _, _) ->
        val nextDateStr = runCatching { LocalDate.parse(tx.date).plusMonths(1).toString() }.getOrDefault("")
        nextDateStr.startsWith(currentYmStr)
    }.sumOf { it.first.amount }
    val remainingBalance = activePlans.sumOf { (tx, cur, max) -> tx.amount * (max - cur) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(SurfaceDark).border(1.dp, BorderSubtle, RoundedCornerShape(18.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("DUE THIS MONTH", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                Text(formatMoney(dueThisMonth, settings.currencySymbol), color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
            }
            Column(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(SurfaceDark).border(1.dp, BorderSubtle, RoundedCornerShape(18.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("LEFT TO PAY", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                Text(formatMoney(remainingBalance, settings.currencySymbol), color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
            }
        }

        if (activePlans.isNotEmpty()) {
            Text("PAYING", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            activePlans.forEach { (planTx, cur, max) ->
                val cleanPlanTitle = if (planTx.title.contains(" (")) planTx.title.substringBeforeLast(" (") else planTx.title
                val nextDateFormatted = runCatching { LocalDate.parse(planTx.date).plusMonths(1).format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)) }.getOrDefault(planTx.date)
                val nextDateIso = runCatching { LocalDate.parse(planTx.date).plusMonths(1).toString() }.getOrDefault(LocalDate.now().toString())
                val nextTag = "${cur + 1}/$max"

                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SurfaceDark).border(1.dp, BorderSubtle, RoundedCornerShape(18.dp)).clickable { onEditTransaction(planTx) }.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CategorySubcategoryIconBox(category = planTx.category, subcategory = planTx.subcategory, isIncome = false, sizeDp = 44)
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(cleanPlanTitle, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Next $nextDateFormatted • ${formatMoney(planTx.amount, settings.currencySymbol)}", color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("$cur/$max", color = Color(0xFF60A5FA), fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF0E3326)).border(1.dp, EmeraldPrimary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .clickable { onLogNextInstallment(planTx.copy(id = "", title = "$cleanPlanTitle ($nextTag)", date = nextDateIso)) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Bayar $nextTag ›", color = EmeraldPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (stepIdx in 1..max.coerceIn(1, 24)) {
                            Box(
                                modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape)
                                    .background(if (stepIdx <= cur) Color(0xFF60A5FA) else Color(0xFF283044))
                            )
                        }
                    }
                }
            }
        }
    }
}
// Kad Ringkasan Masuk & Belanja (Mengikut Penapis Aktif)
Row(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(14.dp))
.background(SurfaceDark)
.border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
.padding(horizontal = 14.dp, vertical = 10.dp),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Column {
Text("MASUK", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
Text("+${formatMoney(filteredIncome, settings.currencySymbol)}", color = EmeraldPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}
Column(horizontalAlignment = Alignment.CenterHorizontally) {
Text("BELANJA", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
Text("-${formatMoney(filteredExpense, settings.currencySymbol)}", color = RoseExpense, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}
Column(horizontalAlignment = Alignment.End) {
val net = filteredIncome - filteredExpense
Text("BERSIH", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
Text(formatMoney(net, settings.currencySymbol), color = if (net >= 0) TextPrimary else RoseExpense, fontWeight = FontWeight.Bold, fontSize = 13.sp)
}
}
// Senarai Penuh Transaksi (Boleh Ketik Edit, + Log 2/3, & Padam)
if (typeFilter != "INSTALLMENT") {
if (filteredTransactions.isEmpty()) {
Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
EmptyStateCard(
icon = Icons.Rounded.ReceiptLong,
title = "Tiada transaksi ditemui",
subtitle = "Cuba tukar penapis di atas atau tekan + Add untuk rekod transaksi baharu."
)
}
} else {
LazyColumn(
modifier = Modifier.weight(1f),
contentPadding = PaddingValues(bottom = 84.dp),
verticalArrangement = Arrangement.spacedBy(8.dp)
) {
items(filteredTransactions, key = { it.id }) { tx ->
val hasInst = tx.title.contains(" (") && tx.title.endsWith(")") && tx.title.substringAfterLast("(").contains("/")
val cleanTitle = if (hasInst) tx.title.substringBeforeLast(" (") else tx.title
val instTag = if (hasInst) tx.title.substringAfterLast("(").removeSuffix(")") else null
AnimatedAccountAppear {
DuitCard(onClick = { onEditTransaction(tx) }, onLongClick = { txPendingDeleteLogs = tx }, containerColor = SurfaceDark) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(10.dp)
) {
CategorySubcategoryIconBox(
    category = tx.category,
    subcategory = tx.subcategory,
    isIncome = tx.type == TransactionType.INCOME,
    sizeDp = 44
)
Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
Text(
text = cleanTitle,
color = TextPrimary,
fontWeight = FontWeight.Bold,
fontSize = 15.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
Text(
text = buildString {
append(tx.category)
if (tx.subcategory.isNotBlank()) append(" • ${tx.subcategory}")
append(" • ${tx.date}")
},
color = TextSecondary,
fontSize = 11.sp,
maxLines = 1,
overflow = TextOverflow.Ellipsis
)
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
if (tx.type == TransactionType.EXPENSE && tx.accountName.isNotBlank()) {
Row(
modifier = Modifier
.clip(RoundedCornerShape(6.dp))
.background(SurfaceElevated)
.padding(horizontal = 6.dp, vertical = 2.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(4.dp)
) {
AccountLogoWithCustom(accountName = tx.accountName, sizeDp = 14)
Text(tx.accountName, color = TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
}
}
if (instTag != null) {
val parts = instTag.split("/")
val cur = parts.getOrNull(0)?.toIntOrNull() ?: 1
val max = parts.getOrNull(1)?.toIntOrNull() ?: 1
val done = cur >= max
Box(
modifier = Modifier
.clip(RoundedCornerShape(6.dp))
.background(if (done) EmeraldSoft else Color(0xFF1E293B))
.padding(horizontal = 6.dp, vertical = 2.dp)
) {
Text(
text = if (done) "✓ $instTag" else "🗓️ $instTag",
color = if (done) EmeraldPrimary else TextSecondary,
fontSize = 10.sp,
fontWeight = FontWeight.Bold
)
}
if (!done) {
val nextTag = "${cur + 1}/$max"; val nextFullTitle = "$cleanTitle ($nextTag)"; val alreadyLoggedNext = transactions.any { it.title.equals(nextFullTitle, ignoreCase = true) }; var clickedOnce by remember(tx.id) { mutableStateOf(false) }; if (alreadyLoggedNext || clickedOnce) { Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(SurfaceElevated).padding(horizontal = 7.dp, vertical = 2.dp)) { Text("✓ $nextTag Direkod", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold) } } else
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
.padding(horizontal = 7.dp, vertical = 2.dp)
) {
Text(text = "Bayar $nextTag", color = EmeraldPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
}
}
}
}
}
Text(
text = if (tx.category.equals("Transfer - own", true)) "-${formatMoney(tx.amount, settings.currencySymbol)}" else if (tx.type == TransactionType.INCOME) "+${formatMoney(tx.amount, settings.currencySymbol)}" else formatMoney(tx.amount, settings.currencySymbol),
color = if (tx.type == TransactionType.INCOME) EmeraldPrimary else RoseExpense,
fontWeight = FontWeight.Bold,
fontSize = 14.sp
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



