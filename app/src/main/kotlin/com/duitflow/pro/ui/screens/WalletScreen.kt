package com.duitflow.pro.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.duitflow.pro.data.model.Account
import com.duitflow.pro.data.model.AccountType
import com.duitflow.pro.data.model.CommitmentItem
import com.duitflow.pro.data.model.GoalItem
import com.duitflow.pro.data.model.PurchasedItem
import com.duitflow.pro.ui.components.AnimatedAccountAppear
import com.duitflow.pro.ui.components.DuitCard
import com.duitflow.pro.ui.components.InstallmentsSubTab
import com.duitflow.pro.ui.components.MalaysiaAccountLogo
import com.duitflow.pro.ui.components.MalaysiaAccountSelectorDialog
import com.duitflow.pro.ui.components.EmptyStateCard
import com.duitflow.pro.ui.components.formatMoney
import com.duitflow.pro.ui.components.parseColorHex
import com.duitflow.pro.ui.theme.AmberWarning
import com.duitflow.pro.ui.theme.BackgroundDark
import com.duitflow.pro.ui.theme.BlueAccent
import com.duitflow.pro.ui.theme.BorderSubtle
import com.duitflow.pro.ui.theme.EmeraldPrimary
import com.duitflow.pro.ui.theme.EmeraldSoft
import com.duitflow.pro.ui.theme.RoseExpense
import com.duitflow.pro.ui.theme.SurfaceDark
import com.duitflow.pro.ui.theme.SurfaceElevated
import com.duitflow.pro.ui.theme.TextMuted
import com.duitflow.pro.ui.theme.TextPrimary
import com.duitflow.pro.ui.theme.TextSecondary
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
    incomeTransactions: List<com.duitflow.pro.data.model.TransactionItem> = emptyList(),
    onUpdateIncome: (com.duitflow.pro.data.model.TransactionItem) -> Unit = {},
    onDeleteIncome: (com.duitflow.pro.data.model.TransactionItem) -> Unit = {},
    onLogInstallmentExpense: (title: String, amount: Double, walletId: String, walletName: String, date: String) -> Unit = { _, _, _, _, _ -> }
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    val subTabs = listOf("Accounts", "Goals", "Installments", "Items")

    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var topUpGoalTarget by remember { mutableStateOf<GoalItem?>(null) }
    var showCommitmentDialog by remember { mutableStateOf(false) }
    var showPurchasedDialog by remember { mutableStateOf(false) }

    var showQuickIncomeDialog by remember { mutableStateOf(false) }
    var editingIncomeTx by remember { mutableStateOf<com.duitflow.pro.data.model.TransactionItem?>(null) }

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
                    onClick = {
                        if (parsed != null && parsed > 0) {
                            onUpdateIncome(incTx.copy(title = editTitle.ifBlank { "Income" }, amount = parsed))
                            editingIncomeTx = null
                        }
                    },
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

    if (showQuickIncomeDialog) {

    if (showQuickIncomeDialog) {
        var incTitle by remember { mutableStateOf("Gaji / Duit Masuk") }
        var incAmount by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickIncomeDialog = false },
            containerColor = SurfaceDark,
            title = { Text("💰 Tambah Duit Masuk (Income)", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = incTitle,
                        onValueChange = { incTitle = it },
                        label = { Text("Sumber / Catatan (cth: Gaji, Elaun)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = incAmount,
                        onValueChange = { incAmount = it },
                        label = { Text("Jumlah Duit Masuk ($currency)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val amt = incAmount.toDoubleOrNull()
                Button(
                    onClick = {
                        if (amt != null && amt > 0) {
                            onQuickIncome(incTitle.ifBlank { "Income" }, amt)
                            showQuickIncomeDialog = false
                        }
                    },
                    enabled = amt != null && amt > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                ) { Text("Simpan Income", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showQuickIncomeDialog = false }) { Text("Batal", color = TextMuted) } }
        )
    }

    if (showAccountDialog) {
        MalaysiaAccountSelectorDialog(
            initialName = editingAccount?.name ?: "",
            initialBalance = editingAccount?.balance?.toString() ?: "",
            onDismiss = {
                showAccountDialog = false
                editingAccount = null
            },
            onSave = { name, type, balance, colorHex ->
                onSaveAccount(name, type, balance, colorHex, editingAccount?.id ?: "")
                showAccountDialog = false
                editingAccount = null
            }
        )
    }

    if (showGoalDialog) {
        AddGoalDialog(
            currency = currency,
            onDismiss = { showGoalDialog = false },
            onAdd = { name, target, saved ->
                onAddGoal(name, target, saved)
                showGoalDialog = false
            }
        )
    }

    topUpGoalTarget?.let { goal ->
        TopUpGoalDialog(
            goal = goal,
            accounts = accounts,
            currency = currency,
            onDismiss = { topUpGoalTarget = null },
            onConfirm = { amount, sourceId ->
                onTopUpGoal(goal.id, amount, sourceId)
                topUpGoalTarget = null
            }
        )
    }

    if (showCommitmentDialog) {
        AddCommitmentDialog(
            currency = currency,
            onDismiss = { showCommitmentDialog = false },
            onAdd = { name, amount, day ->
                onAddCommitment(name, amount, day)
                showCommitmentDialog = false
            }
        )
    }

    if (showPurchasedDialog) {
        AddPurchasedItemDialog(
            currency = currency,
            onDismiss = { showPurchasedDialog = false },
            onAdd = { name, amount, note ->
                onAddPurchasedItem(name, amount, LocalDate.now().toString(), note)
                showPurchasedDialog = false
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Wallet", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceDark)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                subTabs.forEachIndexed { idx, title ->
                    val selected = selectedSubTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) EmeraldPrimary else SurfaceDark)
                            .clickable { selectedSubTab = idx }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) BackgroundDark else TextSecondary
                        )
                    }
                }
            }
        }

        when (selectedSubTab) {
            0 -> AccountsSubTab(
                accounts = accounts,
                currency = currency,
                onQuickIncomeClick = { showQuickIncomeDialog = true },
                incomeList = incomeTransactions,
                onEditIncomeClick = { editingIncomeTx = it },
                onAddAccount = {
                    editingAccount = null
                    showAccountDialog = true
                },
                onEditAccount = {
                    editingAccount = it
                    showAccountDialog = true
                },
                onDeleteAccount = onDeleteAccount
            )

            1 -> GoalsSubTab(
                goals = goals,
                currency = currency,
                onAddGoal = { showGoalDialog = true },
                onTopUp = { topUpGoalTarget = it },
                onDeleteGoal = onDeleteGoal
            )

            2 -> InstallmentsSubTab(accounts = accounts, currency = currency, onLogInstallmentExpense = onLogInstallmentExpense)
            2 -> InstallmentsSubTab(accounts = accounts, currency = currency, onLogInstallmentExpense = onLogInstallmentExpense)
            else -> ItemsSubTab(
                commitments = commitments,
                purchasedItems = purchasedItems,
                currency = currency,
                onAddCommitment = { showCommitmentDialog = true },
                onDeleteCommitment = onDeleteCommitment,
                onAddPurchasedItem = { showPurchasedDialog = true },
                onDeletePurchasedItem = onDeletePurchasedItem
            )
        }
    }
}

}

@Composable
private fun AccountsSubTab(
    accounts: List<Account>,
    currency: String,
    onQuickIncomeClick: () -> Unit = {},
    incomeList: List<com.duitflow.pro.data.model.TransactionItem> = emptyList(),
    onEditIncomeClick: (com.duitflow.pro.data.model.TransactionItem) -> Unit = {},
    onAddAccount: () -> Unit,
    onEditAccount: (Account) -> Unit,
    onDeleteAccount: (Account) -> Unit
) {
    val cashAndBank = accounts.filter { it.type != AccountType.CARD }.sumOf { it.balance }
    val cardDebt = accounts.filter { it.type == AccountType.CARD }.sumOf { it.balance }
    val netWorth = cashAndBank - cardDebt

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DuitCard(containerColor = SurfaceElevated) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("BAKI DUIT KESELURUHAN", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = formatMoney(netWorth, currency),
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (netWorth >= 0) EmeraldPrimary else RoseExpense
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onQuickIncomeClick,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Income", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onAddAccount,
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

        AccountType.entries.forEach { groupType ->
            val itemsInGroup = accounts.filter { it.type == groupType }
            item {
                Text(
                    text = when (groupType) {
                        AccountType.CASH -> "Cash / E-Wallets"
                        AccountType.BANK -> "Bank Accounts"
                        AccountType.CARD -> "Credit Cards"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (itemsInGroup.isEmpty()) {
                item {
                    Text(
                        "No ${groupType.label.lowercase()} added",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            } else {
                items(itemsInGroup, key = { it.id }) { acc ->
                    val accent = parseColorHex(acc.colorHex)
                    val icon = when (acc.type) {
                        AccountType.CASH -> Icons.Rounded.Wallet
                        AccountType.BANK -> Icons.Rounded.AccountBalance
                        AccountType.CARD -> Icons.Rounded.CreditCard
                    }
                    AnimatedAccountAppear {
                        DuitCard(onClick = { onEditAccount(acc) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MalaysiaAccountLogo(name = acc.name, sizeDp = 40)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(acc.type.label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }


                            IconButton(onClick = { onDeleteAccount(acc) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete account", tint = TextMuted)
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
private fun GoalsSubTab(
    goals: List<GoalItem>,
    currency: String,
    onAddGoal: () -> Unit,
    onTopUp: (GoalItem) -> Unit,
    onDeleteGoal: (GoalItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Savings Goals", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Button(
                    onClick = onAddGoal,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Goal", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (goals.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Flag,
                    title = "No savings goals yet",
                    subtitle = "Goals start empty. Create a target for your emergency fund, travel, or gadgets.",
                    actionLabel = "Create Goal",
                    onAction = onAddGoal
                )
            }
        } else {
            items(goals, key = { it.id }) { goal ->
                val pct = (goal.savedAmount / goal.targetAmount.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
                DuitCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(goal.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "${formatMoney(goal.savedAmount, currency)} of ${formatMoney(goal.targetAmount, currency)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        IconButton(onClick = { onDeleteGoal(goal) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete goal", tint = TextMuted)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = EmeraldPrimary,
                        trackColor = SurfaceElevated,
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${(pct * 100).toInt()}% completed",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPrimary
                        )
                        Button(
                            onClick = { onTopUp(goal) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSoft, contentColor = EmeraldPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Top Up", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemsSubTab(
    commitments: List<CommitmentItem>,
    purchasedItems: List<PurchasedItem>,
    currency: String,
    onAddCommitment: () -> Unit,
    onDeleteCommitment: (CommitmentItem) -> Unit,
    onAddPurchasedItem: () -> Unit,
    onDeletePurchasedItem: (PurchasedItem) -> Unit,
    onQuickIncome: (title: String, amount: Double) -> Unit = { _, _ -> },
    incomeTransactions: List<com.duitflow.pro.data.model.TransactionItem> = emptyList(),
    onUpdateIncome: (com.duitflow.pro.data.model.TransactionItem) -> Unit = {},
    onDeleteIncome: (com.duitflow.pro.data.model.TransactionItem) -> Unit = {},
    onLogInstallmentExpense: (title: String, amount: Double, walletId: String, walletName: String, date: String) -> Unit = { _, _, _, _, _ -> }
) {
    val monthlyTotal = commitments.sumOf { it.amount }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Monthly Commitments", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "Total: ${formatMoney(monthlyTotal, currency)}/mo",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberWarning
                    )
                }
                Button(
                    onClick = onAddCommitment,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Commitment", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (commitments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "No monthly commitments",
                    subtitle = "Commitments start empty. Add rent, subscriptions, or loan bills with billing day.",
                    actionLabel = "Add Commitment",
                    onAction = onAddCommitment
                )
            }
        } else {
            items(commitments, key = { it.id }) { item ->
                DuitCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AmberWarning.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Billing day: ${item.billingDay}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Text(formatMoney(item.amount, currency), style = MaterialTheme.typography.titleMedium, color = RoseExpense)
                        IconButton(onClick = { onDeleteCommitment(item) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete commitment", tint = TextMuted)
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Purchased Items Log", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Button(
                    onClick = onAddPurchasedItem,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated, contentColor = EmeraldPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log Item", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (purchasedItems.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ShoppingBag,
                    title = "No purchased items logged",
                    subtitle = "Track notable items or gear you bought with price and date.",
                    actionLabel = "Log Purchased Item",
                    onAction = onAddPurchasedItem
                )
            }
        } else {
            items(purchasedItems, key = { it.id }) { p ->
                DuitCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BlueAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = BlueAccent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                buildString {
                                    append(p.date)
                                    if (p.note.isNotBlank()) append(" • ${p.note}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Text(formatMoney(p.amount, currency), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        IconButton(onClick = { onDeletePurchasedItem(p) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete item", tint = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountEditorDialog(
    initial: Account?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (String, AccountType, Double, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: AccountType.BANK) }
    var balanceText by remember { mutableStateOf(initial?.balance?.toString() ?: "0") }
    val palette = listOf("#10B981", "#3B82F6", "#F59E0B", "#8B5CF6", "#F43F5E")
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text(if (initial == null) "Add Account" else "Edit Account", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name") },
                    placeholder = { Text("e.g. Maybank, Touch 'n Go, Visa") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldSoft,
                                selectedLabelColor = EmeraldPrimary
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text(if (type == AccountType.CARD) "Current Owed ($currency)" else "Balance ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        val c = parseColorHex(hex)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(
                                    if (colorHex == hex) Modifier.border(2.dp, TextPrimary, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            val bal = balanceText.toDoubleOrNull()
            Button(
                onClick = { if (name.isNotBlank() && bal != null) onSave(name, type, bal, colorHex) },
                enabled = name.isNotBlank() && bal != null,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
    )
}

@Composable
private fun AddGoalDialog(
    currency: String,
    onDismiss: () -> Unit,
    onAdd: (String, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var savedText by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("New Savings Goal", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Goal Name") },
                    placeholder = { Text("e.g. Emergency Fund") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Target Amount ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = { savedText = it },
                    label = { Text("Starting Saved ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val target = targetText.toDoubleOrNull()
            val saved = savedText.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { if (name.isNotBlank() && target != null && target > 0) onAdd(name, target, saved) },
                enabled = name.isNotBlank() && target != null && target > 0,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
    )
}

@Composable
private fun TopUpGoalDialog(
    goal: GoalItem,
    accounts: List<Account>,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, String?) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Top Up \"${goal.name}\"", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (accounts.isNotEmpty()) {
                    Text("Deduct from account (optional)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = { selectedAccountId = null },
                            label = { Text("Do not deduct from account") }
                        )
                        accounts.filter { it.type != AccountType.CARD }.forEach { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text("${acc.name} (${formatMoney(acc.balance, currency)})") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull()
            Button(
                onClick = { if (amt != null && amt > 0) onConfirm(amt, selectedAccountId) },
                enabled = amt != null && amt > 0,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
            ) { Text("Top Up") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
    )
}

@Composable
private fun AddCommitmentDialog(
    currency: String,
    onDismiss: () -> Unit,
    onAdd: (String, Double, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var billingDayText by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Add Monthly Commitment", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Commitment Name") },
                    placeholder = { Text("e.g. Fibre Internet, Rent") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monthly Amount ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = billingDayText,
                    onValueChange = { billingDayText = it },
                    label = { Text("Billing Day (1 - 31)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull()
            val day = billingDayText.toIntOrNull()
            Button(
                onClick = { if (name.isNotBlank() && amt != null && day != null && day in 1..31) onAdd(name, amt, day) },
                enabled = name.isNotBlank() && amt != null && day != null && day in 1..31,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
    )
}

@Composable
private fun AddPurchasedItemDialog(
    currency: String,
    onDismiss: () -> Unit,
    onAdd: (String, Double, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = { Text("Log Purchased Item", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Price ($currency)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val amt = amountText.toDoubleOrNull()
            Button(
                onClick = { if (name.isNotBlank() && amt != null && amt >= 0) onAdd(name, amt, note) },
                enabled = name.isNotBlank() && amt != null && amt >= 0,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = BackgroundDark)
            ) { Text("Log") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        }
    )
}











}

