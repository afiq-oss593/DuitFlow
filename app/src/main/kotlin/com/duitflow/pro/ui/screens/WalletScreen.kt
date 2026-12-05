package com.duitflow.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.duitflow.pro.data.model.*
import com.duitflow.pro.ui.components.*
import com.duitflow.pro.ui.theme.*
import java.time.LocalDate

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
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Accounts", "Goals", "Items")

    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var viewingAccountHistory by remember { mutableStateOf<Account?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showQuickIncomeDialog by remember { mutableStateOf(false) }
    var editingIncomeTx by remember { mutableStateOf<TransactionItem?>(null) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var topUpGoalTarget by remember { mutableStateOf<GoalItem?>(null) }
    var showCommitmentDialog by remember { mutableStateOf(false) }
    var showPurchasedDialog by remember { mutableStateOf(false) }

    viewingAccountHistory?.let { selectedMethod ->
        val methodTxs = allTransactions.filter {
            it.type == TransactionType.EXPENSE &&
            (it.accountId == selectedMethod.id || it.accountName.equals(selectedMethod.name, ignoreCase = true))
        }
        val totalMethodSpent = methodTxs.sumOf { it.amount }
        AlertDialog(
            onDismissRequest = { viewingAccountHistory = null },
            containerColor = SurfaceDark,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MalaysiaAccountLogo(name = selectedMethod.name, sizeDp = 34)
                    Column {
                        Text(selectedMethod.name, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text("Jumlah dibelanjakan: ${formatMoney(totalMethodSpent, currency)}", color = RoseExpense, style = MaterialTheme.typography.labelMedium)
                    }
                }
            },
            text = {
                if (methodTxs.isEmpty()) {
                    Text("Belum ada transaksi direkodkan menggunakan ${selectedMethod.name}.", color = TextSecondary)
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(methodTxs, key = { it.id }) { tx ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SurfaceElevated).padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("${tx.date} • ${tx.category}", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                                }
                                Text(formatMoney(tx.amount, currency), color = RoseExpense, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingAccountHistory = null }) {
                    Text("Tutup", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showQuickIncomeDialog) {
        var incTitle by remember { mutableStateOf("Gaji / Duit Masuk") }
        var incAmount by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickIncomeDialog = false },
            containerColor = SurfaceDark,
            title = { Text("💰 Tambah Duit Masuk (Income)", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = incTitle, onValueChange = { incTitle = it }, label = { Text("Sumber / Catatan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = incAmount, onValueChange = { incAmount = it }, label = { Text("Jumlah ($currency)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                val amt = incAmount.toDoubleOrNull()
                Button(
                    onClick = { if (amt != null && amt > 0) { onQuickIncome(incTitle.ifBlank { "Income" }, amt); showQuickIncomeDialog = false } },
                    enabled = amt != null && amt > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                ) { Text("Simpan Income", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showQuickIncomeDialog = false }) { Text("Batal", color = TextMuted) } }
        )
    }

    editingIncomeTx?.let { incTx ->
        var editTitle by remember { mutableStateOf(incTx.title) }
        var editAmt by remember { mutableStateOf(if (incTx.amount % 1.0 == 0.0) incTx.amount.toInt().toString() else incTx.amount.toString()) }
        AlertDialog(
            onDismissRequest = { editingIncomeTx = null },
            containerColor = SurfaceDark,
            title = { Text("✏️ Edit Duit Masuk (Income)", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Sumber / Catatan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editAmt, onValueChange = { editAmt = it }, label = { Text("Jumlah ($currency)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                val parsed = editAmt.toDoubleOrNull()
                Button(
                    onClick = { if (parsed != null && parsed > 0) { onUpdateIncome(incTx.copy(title = editTitle.ifBlank { "Income" }, amount = parsed)); editingIncomeTx = null } },
                    enabled = parsed != null && parsed > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                ) { Text("Simpan", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { onDeleteIncome(incTx); editingIncomeTx = null }) { Text("Padam", color = RoseExpense) }
                    TextButton(onClick = { editingIncomeTx = null }) { Text("Batal", color = TextMuted) }
                }
            }
        )
    }

    if (showAccountDialog) {
        MalaysiaAccountSelectorDialog(
            initialName = editingAccount?.name ?: "",
            initialBalance = editingAccount?.balance?.toString() ?: "",
            onDismiss = { showAccountDialog = false; editingAccount = null },
            onSave = { name, type, balance, colorHex ->
                onSaveAccount(name, type, balance, colorHex, editingAccount?.id ?: "")
                showAccountDialog = false
                editingAccount = null
            }
        )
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
val netWorth = remember(allTransactions) { allTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount } - allTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount } }
Column(modifier = Modifier.fillMaxSize().background(BackgroundDark)) {
Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
Text("Wallet", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, fontWeight = FontWeight.Black)
Spacer(Modifier.height(10.dp))
Row(
modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceDark).border(1.dp, BorderSubtle, RoundedCornerShape(14.dp)).padding(4.dp),
horizontalArrangement = Arrangement.spacedBy(4.dp)
) {
subTabs.forEachIndexed { idx, title ->
val selected = selectedSubTab == idx
Box(
modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (selected) EmeraldPrimary else SurfaceDark).clickable { selectedSubTab = idx }.padding(vertical = 9.dp),
contentAlignment = Alignment.Center
) {
Text(title, color = if (selected) BackgroundDark else TextSecondary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
}
}
}
}
when (selectedSubTab) {
0 -> LazyColumn(
modifier = Modifier.fillMaxSize(),
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
verticalArrangement = Arrangement.spacedBy(12.dp)
) {
item {
DuitCard(containerColor = SurfaceElevated) {
Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
Column {
Text("BAKI DUIT KESELURUHAN", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
Spacer(Modifier.height(4.dp))
AnimatedMoneyText(targetAmount = netWorth, currency = currency, color = if (netWorth >= 0) EmeraldPrimary else RoseExpense, fontSizeSp = 28)
}
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
Button(
onClick = { showQuickIncomeDialog = true },
modifier = Modifier.weight(1f),
shape = RoundedCornerShape(12.dp),
colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
) {
Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
Spacer(Modifier.width(4.dp))
Text("Income", fontWeight = FontWeight.Bold)
}
Button(
onClick = { editingAccount = null; showAccountDialog = true },
modifier = Modifier.weight(1f),
shape = RoundedCornerShape(12.dp),
colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark, contentColor = TextPrimary)
) {
Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
Spacer(Modifier.width(4.dp))
Text("Payment Method", fontWeight = FontWeight.SemiBold)
}
}
}
}
}
item {
Text("KAEDAH BAYARAN (PAYMENT METHODS)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
}
items(accounts, key = { it.id }) { acc ->
AnimatedAccountAppear {
DuitCard(onClick = { viewingAccountHistory = acc }) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
MalaysiaAccountLogo(name = acc.name, sizeDp = 40)
Spacer(Modifier.width(12.dp))
Column(modifier = Modifier.weight(1f)) {
Text(acc.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
Text(if (acc.type == AccountType.BANK) "Bank Account" else "Cash / E-Wallet", style = MaterialTheme.typography.labelSmall, color = TextMuted)
}
IconButton(onClick = { onDeleteAccount(acc) }) {
Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = TextMuted)
}
}
}
}
}
if (incomeTransactions.isNotEmpty()) {
item {
Spacer(Modifier.height(6.dp))
Text("REKOD DUIT MASUK (KETIK UNTUK EDIT)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
}
items(incomeTransactions, key = { it.id }) { inc ->
DuitCard(onClick = { editingIncomeTx = inc }) {
Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
Column(modifier = Modifier.weight(1f)) {
Text(inc.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
Text(inc.date, style = MaterialTheme.typography.labelSmall, color = TextMuted)
}
Text("+${formatMoney(inc.amount, currency)}", style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
}
}
}
}
}
1 -> LazyColumn(
modifier = Modifier.fillMaxSize(),
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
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
contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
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
}



