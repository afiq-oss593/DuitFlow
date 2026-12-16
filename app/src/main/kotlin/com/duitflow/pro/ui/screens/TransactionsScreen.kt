package com.duitflow.pro.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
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

private data class InstallmentPlanSummary(
    val key: String,
    val cleanTitle: String,
    val latestTx: TransactionItem,
    val paidTxsByStep: Map<Int, TransactionItem>,
    val paidCount: Int,
    val totalMonths: Int,
    val monthlyAmount: Double,
    val remainingBalance: Double,
    val nextDueDate: LocalDate,
    val isCompleted: Boolean
)

private fun parseInstallmentTag(title: String): Pair<Int, Int>? {
    if (!title.contains(" (") || !title.endsWith(")")) return null
    val rawTag = title.substringAfterLast(" (").removeSuffix(")")
    val parts = rawTag.split("/")
    if (parts.size != 2) return null
    val cur = parts[0].toIntOrNull() ?: return null
    val max = parts[1].toIntOrNull() ?: return null
    if (max <= 0 || cur <= 0) return null
    return cur to max
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    var selectedPlanKeyForSheet by remember { mutableStateOf<String?>(null) }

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
            val isInstallment = parseInstallmentTag(tx.title) != null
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

    val installmentPlans = remember(filteredTransactions) {
        filteredTransactions
            .mapNotNull { tx ->
                val tag = parseInstallmentTag(tx.title) ?: return@mapNotNull null
                val clean = tx.title.substringBeforeLast(" (").trim()
                Triple(clean, tag, tx)
            }
            .groupBy { it.first.lowercase(Locale.US) }
            .map { (key, entries) ->
                val paidByStep = entries.associate { (_, tag, tx) -> tag.first to tx }
                val latestEntry = entries.maxByOrNull { it.second.first }!!
                val cleanTitle = latestEntry.first
                val curStep = latestEntry.second.first
                val totalMonths = entries.maxOf { it.second.second }.coerceAtLeast(curStep)
                val latestTx = latestEntry.third
                val remainingMonths = (totalMonths - curStep).coerceAtLeast(0)
                val nextDate = runCatching { LocalDate.parse(latestTx.date).plusMonths(1) }.getOrDefault(LocalDate.now())
                InstallmentPlanSummary(
                    key = key,
                    cleanTitle = cleanTitle,
                    latestTx = latestTx,
                    paidTxsByStep = paidByStep,
                    paidCount = curStep,
                    totalMonths = totalMonths,
                    monthlyAmount = latestTx.amount,
                    remainingBalance = latestTx.amount * remainingMonths,
                    nextDueDate = nextDate,
                    isCompleted = curStep >= totalMonths
                )
            }
            .sortedWith(
                compareBy<InstallmentPlanSummary> { it.isCompleted }
                    .thenBy { it.nextDueDate }
            )
    }

    val filteredIncome = remember(filteredTransactions) {
        filteredTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    val filteredExpense = remember(filteredTransactions) {
        filteredTransactions.filter { it.type == TransactionType.EXPENSE && !it.category.equals("Transfer - own", true) }.sumOf { it.amount }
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

    // Bottom Sheet Senarai Setiap Bulan Installment
    val activeSheetPlan = selectedPlanKeyForSheet?.let { key ->
        installmentPlans.firstOrNull { it.key == key }
    }
    if (activeSheetPlan != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val firstPaidDate = activeSheetPlan.paidTxsByStep[1]?.date?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        } ?: runCatching {
            LocalDate.parse(activeSheetPlan.latestTx.date).minusMonths((activeSheetPlan.paidCount - 1).toLong().coerceAtLeast(0L))
        }.getOrDefault(LocalDate.now())

        ModalBottomSheet(
            onDismissRequest = { selectedPlanKeyForSheet = null },
            sheetState = sheetState,
            containerColor = SurfaceDark
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategorySubcategoryIconBox(
                        category = activeSheetPlan.latestTx.category,
                        subcategory = activeSheetPlan.latestTx.subcategory,
                        isIncome = false,
                        sizeDp = 46
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = activeSheetPlan.cleanTitle,
                            color = TextPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatMoney(activeSheetPlan.monthlyAmount, settings.currencySymbol)} / bulan • ${activeSheetPlan.paidCount}/${activeSheetPlan.totalMonths} Bulan Dibayar",
                            color = EmeraldPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(onClick = {
                        val target = activeSheetPlan.latestTx
                        selectedPlanKeyForSheet = null
                        onEditTransaction(target)
                    }) {
                        Text("Edit", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                    }
                }

                // Ringkasan Kemajuan & Baki dalam Sheet
                val ratio = if (activeSheetPlan.totalMonths > 0) {
                    (activeSheetPlan.paidCount.toFloat() / activeSheetPlan.totalMonths.toFloat()).coerceIn(0f, 1f)
                } else 1f
                val animRatio by animateFloatAsState(
                    targetValue = ratio,
                    animationSpec = tween(350, easing = FastOutSlowInEasing),
                    label = "sheet_inst_progress"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceElevated)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "Sudah Bayar: ${formatMoney(activeSheetPlan.monthlyAmount * activeSheetPlan.paidCount, settings.currencySymbol)}",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (activeSheetPlan.isCompleted) "✓ Selesai" else "Baki: ${formatMoney(activeSheetPlan.remainingBalance, settings.currencySymbol)}",
                            color = if (activeSheetPlan.isCompleted) EmeraldPrimary else TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animRatio },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                        color = EmeraldPrimary,
                        trackColor = BackgroundDark,
                        strokeCap = StrokeCap.Round
                    )
                }

                Text("JADUAL BAYARAN BULANAN", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items((1..activeSheetPlan.totalMonths).toList(), key = { it }) { step ->
                        val paidTx = activeSheetPlan.paidTxsByStep[step]
                        val isPaid = paidTx != null || step <= activeSheetPlan.paidCount
                        val isNextToPay = !activeSheetPlan.isCompleted && step == activeSheetPlan.paidCount + 1
                        val estDate = firstPaidDate.plusMonths((step - 1).toLong())
                        val dateLabel = paidTx?.date?.let {
                            runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)) }.getOrDefault(it)
                        } ?: estDate.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isNextToPay -> Color(0xFF0E2B25)
                                        isPaid -> SurfaceElevated
                                        else -> SurfaceElevated.copy(alpha = 0.65f)
                                    }
                                )
                                .border(
                                    width = if (isNextToPay) 1.dp else 1.dp,
                                    color = if (isNextToPay) EmeraldPrimary.copy(alpha = 0.55f) else BorderSubtle,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(enabled = paidTx != null) {
                                    if (paidTx != null) {
                                        selectedPlanKeyForSheet = null
                                        onEditTransaction(paidTx)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isPaid -> EmeraldSoft
                                            isNextToPay -> EmeraldPrimary.copy(alpha = 0.2f)
                                            else -> BackgroundDark
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isPaid) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                } else if (isNextToPay) {
                                    Text("$step", color = EmeraldPrimary, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                } else {
                                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Bulan $step",
                                    color = if (isPaid || isNextToPay) TextPrimary else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = when {
                                        isPaid -> "Selesai • $dateLabel"
                                        isNextToPay -> "Seterusnya • $dateLabel"
                                        else -> "Akan Datang • $dateLabel"
                                    },
                                    color = when {
                                        isPaid -> EmeraldPrimary
                                        isNextToPay -> TextSecondary
                                        else -> TextMuted
                                    },
                                    fontSize = 11.sp
                                )
                            }

                            if (isNextToPay) {
                                Button(
                                    onClick = {
                                        val nextTag = "$step/${activeSheetPlan.totalMonths}"
                                        onLogNextInstallment(
                                            activeSheetPlan.latestTx.copy(
                                                id = "",
                                                title = "${activeSheetPlan.cleanTitle} ($nextTag)",
                                                date = LocalDate.now().toString()
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Bayar Sekarang", fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatMoney(paidTx?.amount ?: activeSheetPlan.monthlyAmount, settings.currencySymbol),
                                        color = if (isPaid) TextPrimary else TextMuted,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = if (isPaid) "Selesai" else "Akan Datang",
                                        color = if (isPaid) EmeraldPrimary else TextMuted,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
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
                val subtitleText = if (typeFilter == "INSTALLMENT") {
                    "${installmentPlans.size} pelan ansuran"
                } else {
                    "${filteredTransactions.size} rekod dipaparkan"
                }
                Text(subtitleText, color = TextSecondary, fontSize = 12.sp)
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
                        .bouncyTap(0.97f)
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
            val currentYm = YearMonth.from(today)
            val activePlans = installmentPlans.filter { !it.isCompleted }
            val completedPlans = installmentPlans.filter { it.isCompleted }

            val dueThisMonth = activePlans
                .filter { !YearMonth.from(it.nextDueDate).isAfter(currentYm) }
                .sumOf { it.monthlyAmount }
            val remainingBalance = activePlans.sumOf { it.remainingBalance }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceDark)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("DUE THIS MONTH", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Text(
                        text = formatMoney(dueThisMonth, settings.currencySymbol),
                        color = if (dueThisMonth > 0.0) AmberWarning else TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceDark)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("LEFT TO PAY", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Text(
                        text = formatMoney(remainingBalance, settings.currencySymbol),
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (installmentPlans.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "Tiada pelan ansuran lagi",
                        subtitle = "Tekan + Add dan aktifkan Installment untuk mula jejak bayaran bulanan."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activePlans.isNotEmpty()) {
                        item(key = "hdr_paying") {
                            Text(
                                text = "PAYING (${activePlans.size})",
                                color = TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                        items(activePlans, key = { "active_${it.key}" }) { plan ->
                            InstallmentPlanCard(
                                plan = plan,
                                currency = settings.currencySymbol,
                                onOpenSheet = { selectedPlanKeyForSheet = plan.key },
                                onPayNextMonth = {
                                    val nextStep = plan.paidCount + 1
                                    val nextTag = "$nextStep/${plan.totalMonths}"
                                    onLogNextInstallment(
                                        plan.latestTx.copy(
                                            id = "",
                                            title = "${plan.cleanTitle} ($nextTag)",
                                            date = LocalDate.now().toString()
                                        )
                                    )
                                }
                            )
                        }
                    }

                    if (completedPlans.isNotEmpty()) {
                        item(key = "hdr_done") {
                            Text(
                                text = "SELESAI (${completedPlans.size})",
                                color = EmeraldPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(completedPlans, key = { "done_${it.key}" }) { plan ->
                            InstallmentPlanCard(
                                plan = plan,
                                currency = settings.currencySymbol,
                                onOpenSheet = { selectedPlanKeyForSheet = plan.key },
                                onPayNextMonth = {}
                            )
                        }
                    }
                }
            }
        } else {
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

            if (filteredTransactions.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = "Tiada transaksi ditemui",
                        subtitle = "Cuba tukar penapis di atas atau tekan + Add untuk rekod transaksi baharu."
                    )
                }
            } else {
                val context = LocalContext.current
                val today = remember { LocalDate.now() }
                val yesterday = remember(today) { today.minusDays(1) }
                val groupedByDate = remember(filteredTransactions) {
                    filteredTransactions.groupBy { it.date }.toSortedMap(compareByDescending { it })
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    groupedByDate.forEach { (dateStr, dayList) ->
                        val parsedDate = runCatching { LocalDate.parse(dateStr) }.getOrNull()
                        val dateHeaderLabel = when (parsedDate) {
                            today -> "Today"
                            yesterday -> "Yesterday"
                            null -> dateStr
                            else -> parsedDate.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US))
                        }
                        val dayTotalExpense = dayList
                            .filter { it.type == TransactionType.EXPENSE && !it.category.equals("Transfer - own", ignoreCase = true) }
                            .sumOf { it.amount }
                        val isDayOverLimit = settings.dailyLimit > 0.0 && dayTotalExpense > settings.dailyLimit
                        val headerColor = if (isDayOverLimit) Color(0xFFEF4444) else TextSecondary

                        item(key = "grp_$dateStr") {
                            Column(
                                modifier = Modifier.fillMaxWidth().animateItem(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dateHeaderLabel,
                                        color = headerColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Text(
                                        text = formatMoney(dayTotalExpense, settings.currencySymbol),
                                        color = headerColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(SurfaceDark)
                                        .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                                ) {
                                    dayList.forEachIndexed { idx, tx ->
                                        val isIncome = tx.type == TransactionType.INCOME
                                        val isNotCounted = tx.category.equals("Transfer - own", ignoreCase = true)
                                        val tagPair = parseInstallmentTag(tx.title)
                                        val cleanTitle = if (tagPair != null) tx.title.substringBeforeLast(" (") else tx.title
                                        val instTag = tagPair?.let { "${it.first}/${it.second}" }
                                        val emo = SubcategoryIconResolver.resolveIcon(tx.category, tx.subcategory, isIncome, context)
                                        val iconBg = SubcategoryIconResolver.resolveBadgeTint(tx.category, isIncome)

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .combinedClickable(
                                                    onClick = { onEditTransaction(tx) },
                                                    onLongClick = { txPendingDeleteLogs = tx }
                                                )
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(iconBg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(emo, fontSize = 19.sp)
                                            }

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = cleanTitle,
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    val catSub = if (tx.subcategory.isNotBlank()) "${tx.category} • ${tx.subcategory}" else tx.category
                                                    Text(
                                                        text = catSub,
                                                        color = TextSecondary,
                                                        fontSize = 11.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (tx.accountName.isNotBlank()) {
                                                        AccountLogoWithCustom(accountName = tx.accountName, sizeDp = 13)
                                                        Text(
                                                            text = tx.accountName,
                                                            color = TextSecondary,
                                                            fontSize = 11.sp,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                                if (instTag != null && tagPair != null) {
                                                    val (cur, max) = tagPair
                                                    val done = cur >= max
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = if (done) "✓ $instTag" else "🗓️ $instTag",
                                                            color = if (done) EmeraldPrimary else Color(0xFF38BDF8),
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        if (!done) {
                                                            val nextTag = "${cur + 1}/$max"
                                                            val nextFullTitle = "$cleanTitle ($nextTag)"
                                                            val alreadyLoggedNext = transactions.any { it.title.equals(nextFullTitle, ignoreCase = true) }
                                                            if (!alreadyLoggedNext) {
                                                                Text(
                                                                    text = "Bayar $nextTag",
                                                                    color = EmeraldPrimary,
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier
                                                                        .clip(RoundedCornerShape(6.dp))
                                                                        .background(EmeraldSoft)
                                                                        .clickable {
                                                                            onLogNextInstallment(
                                                                                tx.copy(
                                                                                    id = "",
                                                                                    title = nextFullTitle,
                                                                                    date = LocalDate.now().toString()
                                                                                )
                                                                            )
                                                                        }
                                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = if (isIncome) "+${formatMoney(tx.amount, settings.currencySymbol)}" else "-${formatMoney(tx.amount, settings.currencySymbol)}",
                                                    color = if (isIncome) EmeraldPrimary else TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                                if (isNotCounted) {
                                                    Text(
                                                        text = "not counted",
                                                        color = TextMuted,
                                                        fontSize = 10.sp,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }

                                        if (idx < dayList.lastIndex) {
                                            HorizontalDivider(
                                                color = BorderSubtle.copy(alpha = 0.55f),
                                                modifier = Modifier.padding(horizontal = 14.dp)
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

@Composable
private fun InstallmentPlanCard(
    plan: InstallmentPlanSummary,
    currency: String,
    onOpenSheet: () -> Unit,
    onPayNextMonth: () -> Unit
) {
    val nextStep = plan.paidCount + 1
    val nextDateFormatted = plan.nextDueDate.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US))
    val targetProgress = if (plan.totalMonths > 0) {
        (plan.paidCount.toFloat() / plan.totalMonths.toFloat()).coerceIn(0f, 1f)
    } else 1f
    val animProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "inst_card_progress_${plan.key}"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .animateContentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceDark)
            .border(1.dp, if (plan.isCompleted) EmeraldPrimary.copy(alpha = 0.25f) else BorderSubtle, RoundedCornerShape(18.dp))
            .bouncyTap(0.985f)
            .clickable { onOpenSheet() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Baris Atas: Kiri (Ikon + Nama + Tarikh + Status) & Kanan (Bayaran Bulanan + Baki)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategorySubcategoryIconBox(
                category = plan.latestTx.category,
                subcategory = plan.latestTx.subcategory,
                isIncome = false,
                sizeDp = 44
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = plan.cleanTitle,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (plan.isCompleted) "Semua bayaran selesai" else "Next $nextDateFormatted",
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (plan.isCompleted) EmeraldSoft else SurfaceElevated)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${plan.paidCount}/${plan.totalMonths} Bulan Dibayar",
                        color = if (plan.isCompleted) EmeraldPrimary else Color(0xFF38BDF8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = formatMoney(plan.monthlyAmount, currency),
                    color = TextPrimary,
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = if (plan.isCompleted) "✓ Habis Bayar" else "Baki: ${formatMoney(plan.remainingBalance, currency)}",
                    color = if (plan.isCompleted) EmeraldPrimary else TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // Progress Bar Nipis Berwarna Hijau
        LinearProgressIndicator(
            progress = { animProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = EmeraldPrimary,
            trackColor = SurfaceElevated,
            strokeCap = StrokeCap.Round
        )

        // Baris Bawah: Wallet / Ketik jadual & Butang Bayar Bulan X
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (plan.latestTx.accountName.isNotBlank()) {
                    AccountLogoWithCustom(accountName = plan.latestTx.accountName, sizeDp = 14)
                    Text(
                        text = plan.latestTx.accountName,
                        color = TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("•", color = TextMuted, fontSize = 11.sp)
                }
                Text(
                    text = "Jadual bulan ›",
                    color = TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }

            if (!plan.isCompleted) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(EmeraldPrimary)
                        .bouncyTap()
                        .clickable { onPayNextMonth() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Bayar Bulan $nextStep",
                        color = BackgroundDark,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
