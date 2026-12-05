package com.duitflow.pro.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duitflow.pro.data.model.*
import com.duitflow.pro.ui.components.*
import com.duitflow.pro.ui.theme.*
import java.time.LocalDate
import java.util.Locale

@Composable
fun WalletScreen(
    accounts: List<Account>,
    goals: List<GoalItem>,
    commitments: List<CommitmentItem>,
    purchasedItems: List<PurchasedItem>,
    currency: String,
    onSaveAccount: (name: String, type: AccountType, balance: Double, colorHex: String, existingId: String) -> Unit,
    onDeleteAccount: (Account) -> Unit,
    onAddGoal: (name: String, target: Double, saved: Double) -> Unit,
    onTopUpGoal: (goalId: String, amount: Double, sourceAccountId: String?) -> Unit,
    onDeleteGoal: (GoalItem) -> Unit,
    onAddCommitment: (name: String, amount: Double, billingDay: Int) -> Unit,
    onDeleteCommitment: (CommitmentItem) -> Unit,
    onAddPurchasedItem: (name: String, amount: Double, date: String, note: String) -> Unit,
    onDeletePurchasedItem: (PurchasedItem) -> Unit,
    onQuickIncome: (title: String, amount: Double) -> Unit = { _, _ -> },
    allTransactions: List<TransactionItem> = emptyList(),
    incomeTransactions: List<TransactionItem> = emptyList(),
    onUpdateIncome: (TransactionItem) -> Unit = {},
    onDeleteIncome: (TransactionItem) -> Unit = {},
    onLogInstallmentExpense: (title: String, amount: Double, walletId: String, walletName: String, date: String) -> Unit = { _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Accounts", "Goals", "Items")

    var allGroups by remember { mutableStateOf(WalletGroupStorage.loadAllGroups(context)) }
    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    var showCreateGroupScreen by remember { mutableStateOf(false) }
    var addingToGroup by remember { mutableStateOf<String?>(null) }
    var viewingAccountHistory by remember { mutableStateOf<Account?>(null) }

    var showGoalDialog by remember { mutableStateOf(false) }
    var topUpGoalTarget by remember { mutableStateOf<GoalItem?>(null) }
    var showCommitmentDialog by remember { mutableStateOf(false) }
    var showPurchasedDialog by remember { mutableStateOf(false) }

    // SKRIN 2: Create Group
    if (showCreateGroupScreen) {
        CreateGroupFullScreen(
            onCancel = { showCreateGroupScreen = false },
            onSave = { newGrp ->
                allGroups = WalletGroupStorage.addGroup(context, newGrp)
                showCreateGroupScreen = false
            }
        )
        return
    }

    // SKRIN 3 & 4: New Account + Choose Logo (Library / Custom)
    addingToGroup?.let { targetGrp ->
        NewAccountFullScreen(
            initialGroup = targetGrp,
            allGroups = allGroups.toTypedArray(),
            currency = currency,
            onCancel = { addingToGroup = null },
            onSave = { name, type, grpName, badgeType, colorHex, customLogoPath ->
                WalletGroupStorage.saveAccountMeta(context, name, grpName, badgeType, customLogoPath)
                onSaveAccount(name, type, 0.0, colorHex, "")
                addingToGroup = null
            }
        )
        return
    }

    // HALAMAN PENUH SEJARAH TRANSAKSI MENGIKUT WALLET YANG DIKETIK
    viewingAccountHistory?.let { selectedMethod ->
        BackHandler { viewingAccountHistory = null }
        val methodTxs = allTransactions.filter {
            it.type == TransactionType.EXPENSE &&
            (it.accountId == selectedMethod.id || it.accountName.equals(selectedMethod.name, ignoreCase = true))
        }
        val totalMethodSpent = methodTxs.sumOf { it.amount }

        Column(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = { viewingAccountHistory = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                AccountLogoWithCustom(accountName = selectedMethod.name, sizeDp = 38)
                Column(modifier = Modifier.weight(1f)) {
                    Text(selectedMethod.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Black)
                    Text("${methodTxs.size} transaksi direkodkan", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                var showConfirmDeleteAcc by remember { mutableStateOf(false) }
                if (showConfirmDeleteAcc) {
                    AlertDialog(
                        onDismissRequest = { showConfirmDeleteAcc = false },
                        containerColor = SurfaceDark,
                        title = { Text("Padam Akaun ${selectedMethod.name}?", color = TextPrimary, fontWeight = FontWeight.Bold) },
                        text = { Text("Akaun ini akan dibuang daripada senarai Wallet anda.", color = TextSecondary) },
                        confirmButton = {
                            Button(
                                onClick = {
                                    onDeleteAccount(selectedMethod)
                                    showConfirmDeleteAcc = false
                                    viewingAccountHistory = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RoseExpense)
                            ) { Text("Padam Akaun", color = Color.White, fontWeight = FontWeight.Bold) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showConfirmDeleteAcc = false }) { Text("Batal", color = TextMuted) }
                        }
                    )
                }
                TextButton(onClick = { showConfirmDeleteAcc = true }) {
                    Text("Padam Akaun", color = RoseExpense, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    DuitCard(containerColor = SurfaceElevated) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("JUMLAH DIBELANJAKAN (${selectedMethod.name.uppercase()})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(formatMoney(totalMethodSpent, currency), style = MaterialTheme.typography.headlineMedium, color = RoseExpense, fontWeight = FontWeight.Black)
                        }
                    }
                }

                if (methodTxs.isEmpty()) {
                    item {
                        DuitCard {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Tiada transaksi lagi", color = TextPrimary, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                Text("Perbelanjaan yang dibayar guna ${selectedMethod.name} akan dipaparkan di sini.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                } else {
                    items(methodTxs, key = { it.id }) { tx ->
                        DuitCard(containerColor = SurfaceDark) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(tx.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (tx.subcategory.isNotBlank()) "${tx.category} • ${tx.subcategory}" else tx.category,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                    Text(tx.date, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(formatMoney(tx.amount, currency), style = MaterialTheme.typography.titleMedium, color = RoseExpense, fontWeight = FontWeight.Bold)
                                    IconButton(
                                        onClick = { onDeleteIncome(tx) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Padam Log", tint = RoseExpense, modifier = Modifier.size(18.dp))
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

    if (showGoalDialog) {
        var gName by remember { mutableStateOf("") }
        var gTarget by remember { mutableStateOf("") }
        var gSaved by remember { mutableStateOf("0") }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            containerColor = SurfaceDark,
            title = { Text("New Savings Goal", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
OutlinedTextField(value = gName, onValueChange = { gName = it }, label = { Text("Goal Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
OutlinedTextField(value = gTarget, onValueChange = { gTarget = it }, label = { Text("Target ($currency)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
OutlinedTextField(value = gSaved, onValueChange = { gSaved = it }, label = { Text("Saved ($currency)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
}
},
confirmButton = {
val tVal = gTarget.toDoubleOrNull()
Button(enabled = gName.isNotBlank() && tVal != null && tVal > 0, onClick = { onAddGoal(gName.trim(), tVal!!, gSaved.toDoubleOrNull() ?: 0.0); showGoalDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)) { Text("Save", fontWeight = FontWeight.Bold) }
},
dismissButton = { TextButton(onClick = { showGoalDialog = false }) { Text("Cancel", color = TextMuted) } }
)
}
topUpGoalTarget?.let { goal ->
var amtTxt by remember { mutableStateOf("") }
AlertDialog(
onDismissRequest = { topUpGoalTarget = null },
containerColor = SurfaceDark,
title = { Text("Top Up ${goal.name}", color = TextPrimary, fontWeight = FontWeight.Bold) },
text = { OutlinedTextField(value = amtTxt, onValueChange = { amtTxt = it }, label = { Text("Amount ($currency)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()) },
confirmButton = {
val v = amtTxt.toDoubleOrNull()
Button(enabled = v != null && v > 0, onClick = { onTopUpGoal(goal.id, v!!, accounts.firstOrNull()?.id); topUpGoalTarget = null }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)) { Text("Confirm", fontWeight = FontWeight.Bold) }
},
dismissButton = { TextButton(onClick = { topUpGoalTarget = null }) { Text("Cancel", color = TextMuted) } }
)
}
if (showCommitmentDialog) {
var cName by remember { mutableStateOf("") }
var cAmt by remember { mutableStateOf("") }
var cDay by remember { mutableStateOf("1") }
AlertDialog(
onDismissRequest = { showCommitmentDialog = false },
containerColor = SurfaceDark,
title = { Text("New Monthly Commitment", color = TextPrimary, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
OutlinedTextField(value = cName, onValueChange = { cName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
OutlinedTextField(value = cAmt, onValueChange = { cAmt = it }, label = { Text("Amount ($currency)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
OutlinedTextField(value = cDay, onValueChange = { cDay = it }, label = { Text("Billing Day (1-28)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
}
},
confirmButton = {
val v = cAmt.toDoubleOrNull()
Button(enabled = cName.isNotBlank() && v != null && v > 0, onClick = { onAddCommitment(cName.trim(), v!!, (cDay.toIntOrNull() ?: 1).coerceIn(1, 28)); showCommitmentDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)) { Text("Save", fontWeight = FontWeight.Bold) }
},
dismissButton = { TextButton(onClick = { showCommitmentDialog = false }) { Text("Cancel", color = TextMuted) } }
)
}
if (showPurchasedDialog) {
var pName by remember { mutableStateOf("") }
var pAmt by remember { mutableStateOf("") }
var pNote by remember { mutableStateOf("") }
AlertDialog(
onDismissRequest = { showPurchasedDialog = false },
containerColor = SurfaceDark,
title = { Text("Log Purchased Item", color = TextPrimary, fontWeight = FontWeight.Bold) },
text = {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
OutlinedTextField(value = pName, onValueChange = { pName = it }, label = { Text("Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
OutlinedTextField(value = pAmt, onValueChange = { pAmt = it }, label = { Text("Price ($currency)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
OutlinedTextField(value = pNote, onValueChange = { pNote = it }, label = { Text("Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
}
},
confirmButton = {
val v = pAmt.toDoubleOrNull()
Button(enabled = pName.isNotBlank() && v != null && v > 0, onClick = { onAddPurchasedItem(pName.trim(), v!!, LocalDate.now().toString(), pNote.trim()); showPurchasedDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)) { Text("Save", fontWeight = FontWeight.Bold) }
},
dismissButton = { TextButton(onClick = { showPurchasedDialog = false }) { Text("Cancel", color = TextMuted) } }
)
}
val totalIn = remember(allTransactions) { allTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount } }
val totalOut = remember(allTransactions) { allTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount } }
val netWorth = totalIn - totalOut
Box(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
Column(modifier = Modifier.fillMaxSize()) {
// Bar Atas: Tab "Accounts | Goals | Items" + Butang "+" di Penjuru Kanan untuk Create Group (Gaya Gambar 2)
Row(
modifier = Modifier
.fillMaxWidth()
.padding(horizontal = 16.dp, vertical = 12.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
subTabs.forEachIndexed { idx, title ->
val selected = selectedSubTab == idx
Column(
modifier = Modifier.clickable { selectedSubTab = idx },
horizontalAlignment = Alignment.CenterHorizontally
) {
Text(
text = title,
color = if (selected) TextPrimary else TextSecondary,
fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
fontSize = 18.sp
)
Spacer(Modifier.height(4.dp))
Box(
modifier = Modifier
.width(if (selected) 48.dp else 0.dp)
.height(3.dp)
.clip(RoundedCornerShape(2.dp))
.background(if (selected) Color(0xFF38BDF8) else Color.Transparent)
)
}
}
}
// Butang "+" di atas kanan untuk Create Group
Box(
modifier = Modifier
.size(34.dp)
.clip(CircleShape)
.background(SurfaceElevated)
.border(1.dp, BorderSubtle, CircleShape)
.clickable { showCreateGroupScreen = true },
contentAlignment = Alignment.Center
) {
Icon(Icons.Rounded.Add, contentDescription = "Create Group", tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
}
}
when (selectedSubTab) {
0 -> LazyColumn(
modifier = Modifier.fillMaxSize(),
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 104.dp),
verticalArrangement = Arrangement.spacedBy(16.dp)
) {
// Kad Ringkasan Atas (Gaya Gambar 1 & Gambar 2 — Tanpa butang Income / Payment Method)
item {
DuitCard(containerColor = SurfaceDark) {
Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
Column {
Text("NET WORTH", style = MaterialTheme.typography.labelSmall, color = TextSecondary, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(4.dp))
AnimatedMoneyText(
targetAmount = netWorth,
currency = currency,
color = if (netWorth >= 0) TextPrimary else RoseExpense,
fontSizeSp = 28
)
}
HorizontalDivider(color = BorderSubtle)
Row(modifier = Modifier.fillMaxWidth()) {
Column(modifier = Modifier.weight(1f)) {
Text("↗ INCOME", color = EmeraldPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(2.dp))
Text(formatMoney(totalIn, currency), color = EmeraldPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
}
Column(modifier = Modifier.weight(1f)) {
Text("↘ SPENT", color = RoseExpense, fontSize = 10.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(2.dp))
Text(formatMoney(totalOut, currency), color = RoseExpense, fontWeight = FontWeight.Bold, fontSize = 14.sp)
}
}
}
}
}
// Susunan Kumpulan Kad Bertingkat Berwarna (Gaya Gambar 2)
items(allGroups, key = { it }) { grpName ->
val groupAccounts = accounts.filter {
WalletGroupStorage.getAccountGroup(context, it.name, it.type).equals(grpName, ignoreCase = true)
}
val groupTotalSpent = groupAccounts.sumOf { acc ->
allTransactions.filter {
it.type == TransactionType.EXPENSE &&
(it.accountId == acc.id || it.accountName.equals(acc.name, ignoreCase = true))
}.sumOf { it.amount }
}
val isCollapsed = collapsedGroups[grpName] == true
val isCustomGroup = grpName !in WalletGroupStorage.defaultGroups
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
// Header Kumpulan (cth: CASH   -RM12.28)
Row(
modifier = Modifier
.fillMaxWidth()
.clickable { collapsedGroups[grpName] = !isCollapsed }
.padding(horizontal = 2.dp),
horizontalArrangement = Arrangement.SpaceBetween,
verticalAlignment = Alignment.CenterVertically
) {
Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
Text(
text = grpName.uppercase(Locale.US),
color = TextSecondary,
fontWeight = FontWeight.Bold,
fontSize = 12.sp
)
if (isCustomGroup) {
Text(
text = "✕",
color = RoseExpense,
fontSize = 11.sp,
modifier = Modifier.clickable {
allGroups = WalletGroupStorage.deleteCustomGroup(context, grpName)
}
)
}
}
Text(
text = if (groupTotalSpent > 0.0) "-${formatMoney(groupTotalSpent, currency)}" else formatMoney(0.0, currency),
color = if (groupTotalSpent > 0.0) RoseExpense else TextSecondary,
fontWeight = FontWeight.Bold,
fontSize = 12.sp
)
}
if (!isCollapsed) {
if (groupAccounts.isEmpty()) {
Box(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(16.dp))
.background(SurfaceDark)
.border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
.clickable { addingToGroup = grpName }
.padding(14.dp),
contentAlignment = Alignment.Center
) {
Text("+ Tambah akaun dalam $grpName", color = TextMuted, fontSize = 12.sp)
}
} else {
// Kad Bertingkat Berwarna (Stacked Deck)
Column(
modifier = Modifier
.fillMaxWidth()
.clip(RoundedCornerShape(18.dp))
.border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
) {
groupAccounts.forEachIndexed { index, acc ->
val accSpent = allTransactions.filter {
it.type == TransactionType.EXPENSE &&
(it.accountId == acc.id || it.accountName.equals(acc.name, ignoreCase = true))
}.sumOf { it.amount }
val isLast = index == groupAccounts.lastIndex
val cardTint = getBrandCardTint(acc.name, acc.colorHex)
Box(
modifier = Modifier
.fillMaxWidth()
.height(if (isLast) 96.dp else 64.dp)
.background(
Brush.horizontalGradient(
listOf(cardTint, cardTint.copy(alpha = 0.72f))
)
)
.clickable { viewingAccountHistory = acc }
.padding(horizontal = 16.dp, vertical = 14.dp),
contentAlignment = Alignment.TopCenter
) {
Row(
modifier = Modifier.fillMaxWidth(),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Row(
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.spacedBy(12.dp),
modifier = Modifier.weight(1f)
) {
AccountLogoWithCustom(accountName = acc.name, sizeDp = 34)
Text(
text = acc.name,
color = Color.White,
fontWeight = FontWeight.Bold,
fontSize = 15.sp,
maxLines = 1
)
}
Text(
text = if (accSpent > 0.0) "-${formatMoney(accSpent, currency)}" else formatMoney(0.0, currency),
color = if (accSpent > 0.0) Color(0xFFFDA4AF) else Color.White.copy(alpha = 0.85f),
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
1 -> LazyColumn(
modifier = Modifier.fillMaxSize(),
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
verticalArrangement = Arrangement.spacedBy(12.dp)
) {
item {
Button(onClick = { showGoalDialog = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)) {
Icon(Icons.Rounded.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Add Savings Goal", fontWeight = FontWeight.Bold)
}
}
items(goals, key = { it.id }) { goal ->
val ratio = if (goal.targetAmount > 0) (goal.savedAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f) else 0f
DuitCard {
Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
Text(goal.name, color = TextPrimary, fontWeight = FontWeight.Bold)
IconButton(onClick = { onDeleteGoal(goal) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = TextMuted) }
}
Text("${formatMoney(goal.savedAmount, currency)} / ${formatMoney(goal.targetAmount, currency)}", color = EmeraldPrimary, fontWeight = FontWeight.SemiBold)
LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)), color = EmeraldPrimary, trackColor = BackgroundDark, strokeCap = StrokeCap.Round)
OutlinedButton(onClick = { topUpGoalTarget = goal }) { Text("Top Up", color = TextPrimary) }
}
}
}
}
else -> LazyColumn(
modifier = Modifier.fillMaxSize(),
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
verticalArrangement = Arrangement.spacedBy(12.dp)
) {
item {
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
Button(onClick = { showCommitmentDialog = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated, contentColor = TextPrimary)) {
Text("+ Commitment")
}
Button(onClick = { showPurchasedDialog = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)) {
Text("+ Item", fontWeight = FontWeight.Bold)
}
}
}
items(commitments, key = { it.id }) { item ->
DuitCard {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
Column(modifier = Modifier.weight(1f)) {
Text(item.name, color = TextPrimary, fontWeight = FontWeight.Bold)
Text("Billing day: ${item.billingDay}", color = TextMuted, style = MaterialTheme.typography.labelSmall)
}
Text(formatMoney(item.amount, currency), color = RoseExpense, fontWeight = FontWeight.Bold)
IconButton(onClick = { onDeleteCommitment(item) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = TextMuted) }
}
}
}
items(purchasedItems, key = { it.id }) { p ->
DuitCard {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
Column(modifier = Modifier.weight(1f)) {
Text(p.name, color = TextPrimary, fontWeight = FontWeight.Bold)
Text(p.date, color = TextMuted, style = MaterialTheme.typography.labelSmall)
}
Text(formatMoney(p.amount, currency), color = TextPrimary, fontWeight = FontWeight.Bold)
IconButton(onClick = { onDeletePurchasedItem(p) }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = TextMuted) }
}
}
}
}
}
}
// Butang Pil Terapung "+ Add account" di Penjuru Bawah Kanan (Gaya Gambar 1)
if (selectedSubTab == 0) {
Button(
onClick = { addingToGroup = "E-Wallets" },
modifier = Modifier
.align(Alignment.BottomEnd)
.padding(end = 18.dp, bottom = 18.dp)
.height(48.dp),
shape = CircleShape,
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark),
elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
) {
Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
Spacer(Modifier.width(6.dp))
Text("Add account", fontWeight = FontWeight.Black, fontSize = 14.sp)
}
}
}
}
private fun getBrandCardTint(name: String, fallbackHex: String): Color {
val low = name.lowercase(Locale.US)
return when {
low == "cash" -> Color(0xFF133B2E)
low.contains("tng") || low.contains("touch") -> Color(0xFF142D4C)
low.contains("shopee") -> Color(0xFF331B3F)
low.contains("mae") || low.contains("maybank") -> Color(0xFF3D3212)
low.contains("samsung") -> Color(0xFF172544)
low.contains("cimb") -> Color(0xFF3F161D)
low.contains("gx") -> Color(0xFF281947)
else -> parseColorHex(fallbackHex).copy(alpha = 0.28f)
}
}




