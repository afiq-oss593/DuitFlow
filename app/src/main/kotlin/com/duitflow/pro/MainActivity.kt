package com.duitflow.pro
import com.duitflow.pro.widget.DuitFlowWidgetUpdater

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.ui.MainViewModel
import com.duitflow.pro.ui.components.TransactionEditorSheet
import com.duitflow.pro.ui.screens.AnalyticsScreen
import com.duitflow.pro.ui.screens.AutoTrackRulesScreen
import com.duitflow.pro.ui.screens.CategoriesScreen
import com.duitflow.pro.ui.screens.HomeScreen
import com.duitflow.pro.ui.screens.SettingsScreen
import com.duitflow.pro.ui.screens.TransactionsScreen
import com.duitflow.pro.ui.screens.WalletScreen
import com.duitflow.pro.ui.theme.BackgroundDark
import com.duitflow.pro.ui.theme.DuitFlowTheme
import com.duitflow.pro.ui.theme.EmeraldPrimary
import com.duitflow.pro.ui.theme.EmeraldSoft
import com.duitflow.pro.ui.theme.SurfaceDark
import com.duitflow.pro.ui.theme.TextMuted
import java.time.LocalDate
import java.time.YearMonth

enum class BottomTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home), TRANSACTIONS("Logs", Icons.Rounded.ReceiptLong),
    WALLET("Wallet", Icons.Rounded.AccountBalanceWallet),
    ANALYTICS("Analytics", Icons.Rounded.BarChart),
        SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        (application as? DuitFlowApp)?.container?.repository?.handleDeeplink(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(BackgroundDark.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(SurfaceDark.toArgb())
        )
        val app = application as DuitFlowApp
        app.container.repository.handleDeeplink(intent)
        setContent {
            DuitFlowTheme {
                val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(app.container.repository))
                DuitFlowRoot(vm)
            }
        }
    }
}

@Composable
private fun DuitFlowRoot(vm: MainViewModel) {
    var currentTab by remember { mutableStateOf(BottomTab.HOME) }
    var showAutoTrackRules by remember { mutableStateOf(false) }
    var showCategoriesScreen by remember { mutableStateOf(false) }
    val actCtx = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    var showTxSheet by remember { mutableStateOf(actCtx?.intent?.getBooleanExtra(DuitFlowWidgetUpdater.EXTRA_OPEN_ADD_TX, false) == true) }
    LaunchedEffect(Unit) {
        if (actCtx?.intent?.getBooleanExtra(DuitFlowWidgetUpdater.EXTRA_OPEN_ADD_TX, false) == true) {
            showTxSheet = true
            actCtx.intent?.removeExtra(DuitFlowWidgetUpdater.EXTRA_OPEN_ADD_TX)
        }
    }
    var editingTx by remember { mutableStateOf<TransactionItem?>(null) }

    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val commitments by vm.commitments.collectAsStateWithLifecycle()
    val purchasedItems by vm.purchasedItems.collectAsStateWithLifecycle()
    val autoTrackRules by vm.autoTrackRules.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val selectedMonth by vm.selectedMonth.collectAsStateWithLifecycle()
    val selectedDateFilter by vm.selectedDateFilter.collectAsStateWithLifecycle()
    val analyticsPeriod by vm.analyticsPeriod.collectAsStateWithLifecycle()
    val sessionStatus by vm.sessionStatus.collectAsStateWithLifecycle()
    val syncState by vm.syncState.collectAsStateWithLifecycle()
    val lastSyncMs by vm.lastSyncMs.collectAsStateWithLifecycle()
    val authBusy by vm.authBusy.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        val msg = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearMessage()
    }

    if (showTxSheet) {
        val today = LocalDate.now()
        val defaultDate = selectedDateFilter
            ?: if (YearMonth.from(today) == selectedMonth) today else selectedMonth.atDay(1)
        TransactionEditorSheet(
            initial = editingTx,
            accounts = accounts,
            categories = categories,
            currency = settings.currencySymbol,
            defaultDate = defaultDate,
            onDismiss = {
                showTxSheet = false
                editingTx = null
            },
            onSave = { tx ->
                vm.saveTransaction(tx); actCtx?.let { DuitFlowWidgetUpdater.refreshAll(it) }
            },
            onDelete = { tx ->
                vm.deleteTransaction(tx); actCtx?.let { DuitFlowWidgetUpdater.refreshAll(it) }
            }
        )
    }

    Scaffold(
        containerColor = BackgroundDark,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            // Show the floating "+" button ONLY on the Home tab
            if (currentTab == BottomTab.HOME && !showAutoTrackRules) {
                FloatingActionButton(
                    onClick = {
                        editingTx = null
                        showTxSheet = true
                    },
                    shape = CircleShape,
                    containerColor = EmeraldPrimary,
                    contentColor = BackgroundDark
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add Transaction")
                }
            }
        },
        bottomBar = {
            if (!showAutoTrackRules) {
                NavigationBar(
                    containerColor = SurfaceDark,
                    tonalElevation = 0.dp
                ) {
                    BottomTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { showCategoriesScreen = false; currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = EmeraldPrimary,
                                selectedTextColor = EmeraldPrimary,
                                indicatorColor = EmeraldSoft,
                                unselectedIconColor = TextMuted,
                                unselectedTextColor = TextMuted
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showAutoTrackRules) {
                BackHandler { showAutoTrackRules = false }
                AutoTrackRulesScreen(rules = autoTrackRules, accounts = accounts, onSaveRule = vm::saveAutoTrackRule, onBack = { showAutoTrackRules = false })
            } else {
            androidx.compose.animation.Crossfade(targetState = currentTab, label = "tab_fade") { activeTab ->
            when (activeTab) {
                BottomTab.HOME -> HomeScreen(
                    selectedMonth = selectedMonth,
                    selectedDateFilter = selectedDateFilter,
                    transactions = transactions,
                    settings = settings,
                    onPrevMonth = vm::previousMonth,
                    onNextMonth = vm::nextMonth,
                    onToggleDateFilter = vm::toggleDateFilter,
                    onUpdateDailyLimit = vm::updateDailyLimit,
                    onEditTransaction = { tx ->
                        editingTx = tx
                        showTxSheet = true
                    },
                    onDeleteTransaction = vm::deleteTransaction,
                    onLogNextInstallment = { nextTx -> vm.saveTransaction(nextTx) },
                    onAddFirstTransaction = {
                        editingTx = null
                        showTxSheet = true
                    }
                )

                BottomTab.TRANSACTIONS -> TransactionsScreen(transactions = transactions, accounts = accounts, categories = categories, selectedMonth = selectedMonth, settings = settings, onPrevMonth = vm::previousMonth, onNextMonth = vm::nextMonth, onAddTransaction = { editingTx = null; showTxSheet = true }, onEditTransaction = { tx -> editingTx = tx; showTxSheet = true }, onDeleteTransaction = vm::deleteTransaction, onLogNextInstallment = { nextTx -> vm.saveTransaction(nextTx) }); BottomTab.WALLET -> WalletScreen(
                    accounts = accounts,
                    goals = goals,
                    commitments = commitments,
                    purchasedItems = purchasedItems,
                    currency = settings.currencySymbol,
                    onSaveAccount = vm::saveAccount,
                    onDeleteAccount = vm::deleteAccount,
                    onAddGoal = vm::addGoal,
                    onTopUpGoal = vm::topUpGoal,
                    onDeleteGoal = vm::deleteGoal,
                    onAddCommitment = vm::addCommitment,
                    onDeleteCommitment = vm::deleteCommitment,
                    onAddPurchasedItem = vm::addPurchasedItem,
                    onDeletePurchasedItem = vm::deletePurchasedItem,
                    allTransactions = transactions,
                    incomeTransactions = transactions.filter { it.type == com.duitflow.pro.data.model.TransactionType.INCOME },
                    onUpdateIncome = { editingTx = it; showTxSheet = true },
                    onDeleteIncome = { vm.deleteTransaction(it) },
                    onLogInstallmentExpense = { iTitle, iAmt, wId, wName, iDate -> vm.saveTransaction(TransactionItem(id = "", title = iTitle, amount = iAmt, type = com.duitflow.pro.data.model.TransactionType.EXPENSE, category = "Keperluan", subcategory = "Installment", accountId = wId, accountName = wName, date = iDate, icon = "credit_card")) },
                    onQuickIncome = { incTitle, incAmt ->
                        val targetAcc = accounts.firstOrNull()
                        vm.saveTransaction(
                            TransactionItem(
                                id = "",
                                title = incTitle,
                                amount = incAmt,
                                type = com.duitflow.pro.data.model.TransactionType.INCOME,
                                category = "Income",
                                subcategory = "",
                                accountId = "",
                                accountName = "",
                                date = LocalDate.now().toString(),
                                icon = "payments"
                            )
                        )
                    }
                )

                BottomTab.ANALYTICS -> AnalyticsScreen(
                    period = analyticsPeriod,
                    selectedMonth = selectedMonth,
                    transactions = transactions,
                    categories = categories,
                    settings = settings,
                    onSelectPeriod = vm::setAnalyticsPeriod,
                    onToggleWeekStart = vm::toggleWeekStart
                )

                                BottomTab.SETTINGS -> {
                    if (showCategoriesScreen) {
                        BackHandler { showCategoriesScreen = false }
                        CategoriesScreen(
                            categories = categories,
                            onSaveCategory = { exId, cName, cType, cIcon, cSubs -> vm.saveCategory(name = cName, type = cType, icon = cIcon, subcategories = cSubs, existingId = exId) },
                            onDeleteCategory = vm::deleteCategory,
                            onBack = { showCategoriesScreen = false }
                        )
                    } else {
                        SettingsScreen(
                            settings = settings,
                            sessionStatus = sessionStatus,
                            userEmail = (sessionStatus as? io.github.jan.supabase.auth.status.SessionStatus.Authenticated)?.session?.user?.email,
                            syncState = syncState,
                            lastSyncMs = lastSyncMs,
                            authBusy = authBusy,
                            onSignIn = vm::signIn,
                            onGoogleSignIn = vm::signInWithGoogle,
                            onSignUp = vm::signUp,
                            onSignOut = vm::signOut,
                            onSyncNow = vm::syncNow,
                            onUpdateDailyLimit = vm::updateDailyLimit,
                            onUpdateAllocation = vm::updateAllocations,
                            onToggleWeekStart = vm::toggleWeekStart,
                            onUpdateCurrency = vm::updateCurrency,
                            onExportJson = vm::exportBackupJson,
                            onImportJson = vm::importBackupJson,
                            onNotify = {},
                            enabledAutoTrackCount = autoTrackRules.count { it.isEnabled },
                            onOpenAutoTrackRules = { showAutoTrackRules = true },
                            onOpenCategories = { showCategoriesScreen = true },
                            daysTrackingCount = transactions.map { it.date }.distinct().size,
                            totalLoggedCount = transactions.size,
                            thisMonthCount = transactions.count { it.date.startsWith(selectedMonth.toString()) }
                        )
                    }
                }
            }
            }
            }
        }
    }
}



















