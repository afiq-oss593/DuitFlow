package com.duitflow.pro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.ui.MainViewModel
import com.duitflow.pro.ui.components.TransactionEditorSheet
import com.duitflow.pro.ui.screens.AnalyticsScreen
import com.duitflow.pro.ui.screens.AutoTrackRulesScreen
import com.duitflow.pro.ui.screens.CategoriesScreen
import com.duitflow.pro.ui.screens.HomeScreen
import com.duitflow.pro.ui.screens.NotificationsScreen
import com.duitflow.pro.ui.screens.SettingsScreen
import com.duitflow.pro.ui.screens.TransactionsScreen
import com.duitflow.pro.ui.screens.WalletScreen
import com.duitflow.pro.ui.theme.BackgroundDark
import com.duitflow.pro.ui.theme.DuitFlowTheme
import com.duitflow.pro.ui.theme.DuitFlowThemeState
import com.duitflow.pro.ui.theme.EmeraldPrimary
import com.duitflow.pro.ui.theme.EmeraldSoft
import com.duitflow.pro.ui.theme.SurfaceDark
import com.duitflow.pro.ui.theme.TextMuted
import com.duitflow.pro.widget.DuitFlowWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class BottomTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    TRANSACTIONS("Logs", Icons.Rounded.ReceiptLong),
    WALLET("Wallet", Icons.Rounded.AccountBalanceWallet),
    ANALYTICS("Analytics", Icons.Rounded.BarChart),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

private data class WidgetLaunchRequest(
    val id: Long,
    val openAddTx: Boolean,
    val initialType: TransactionType?,
    val openTab: BottomTab?
)

class MainActivity : ComponentActivity() {
    private val _widgetLaunchRequest = MutableStateFlow<WidgetLaunchRequest?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        (application as? DuitFlowApp)?.container?.repository?.handleDeeplink(intent)
        consumeWidgetIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DuitFlowThemeState.syncFromContext(this)
        val app = application as DuitFlowApp
        app.container.repository.handleDeeplink(intent)
        consumeWidgetIntent(intent)
        setContent {
            val isDark = DuitFlowThemeState.isDark
            LaunchedEffect(isDark) {
                val bgArgb = BackgroundDark.toArgb()
                val surfArgb = SurfaceDark.toArgb()
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) SystemBarStyle.dark(bgArgb) else SystemBarStyle.light(bgArgb, bgArgb),
                    navigationBarStyle = if (isDark) SystemBarStyle.dark(surfArgb) else SystemBarStyle.light(surfArgb, surfArgb)
                )
            }
            DuitFlowTheme {
                val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(app.container.repository))
                DuitFlowRoot(
                    vm = vm,
                    widgetLaunchFlow = _widgetLaunchRequest.asStateFlow(),
                    onConsumedWidgetLaunch = { _widgetLaunchRequest.value = null }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DuitFlowThemeState.syncFromContext(this)
        DuitFlowWidgetUpdater.refreshAll(this)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
            androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        ) {
            runCatching {
                android.service.notification.NotificationListenerService.requestRebind(
                    android.content.ComponentName(this, com.duitflow.pro.service.DuitFlowNotificationListenerService::class.java)
                )
            }
        }
    }

    private fun consumeWidgetIntent(intent: android.content.Intent?) {
        intent ?: return
        val openAdd = intent.getBooleanExtra(DuitFlowWidgetUpdater.EXTRA_OPEN_ADD_TX, false)
        val typeRaw = intent.getStringExtra(DuitFlowWidgetUpdater.EXTRA_INITIAL_TX_TYPE)
        val tabRaw = intent.getStringExtra(DuitFlowWidgetUpdater.EXTRA_OPEN_TAB)
        if (!openAdd && tabRaw == null) return

        val parsedType = typeRaw?.let { runCatching { TransactionType.valueOf(it) }.getOrNull() }
        val parsedTab = tabRaw?.let { runCatching { BottomTab.valueOf(it) }.getOrNull() }
        _widgetLaunchRequest.value = WidgetLaunchRequest(
            id = System.nanoTime(),
            openAddTx = openAdd,
            initialType = parsedType,
            openTab = parsedTab
        )
        intent.removeExtra(DuitFlowWidgetUpdater.EXTRA_OPEN_ADD_TX)
        intent.removeExtra(DuitFlowWidgetUpdater.EXTRA_INITIAL_TX_TYPE)
        intent.removeExtra(DuitFlowWidgetUpdater.EXTRA_OPEN_TAB)
    }
}

@Composable
private fun DuitFlowRoot(
    vm: MainViewModel,
    widgetLaunchFlow: StateFlow<WidgetLaunchRequest?>,
    onConsumedWidgetLaunch: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { BottomTab.entries.size })
    var currentTab by remember { mutableStateOf(BottomTab.HOME) }
    var showAutoTrackRules by remember { mutableStateOf(false) }
    var showCategoriesScreen by remember { mutableStateOf(false) }
    var showNotificationsScreen by remember { mutableStateOf(false) }
    var showTxSheet by remember { mutableStateOf(false) }
    var quickTxType by remember { mutableStateOf<TransactionType?>(null) }
    var editingTx by remember { mutableStateOf<TransactionItem?>(null) }

    LaunchedEffect(pagerState.currentPage) {
        currentTab = BottomTab.entries[pagerState.currentPage]
    }

    val pendingWidgetLaunch by widgetLaunchFlow.collectAsStateWithLifecycle()
    LaunchedEffect(pendingWidgetLaunch?.id) {
        val req = pendingWidgetLaunch ?: return@LaunchedEffect
        if (req.openTab != null) {
            showAutoTrackRules = false
            showCategoriesScreen = false
            showNotificationsScreen = false
            currentTab = req.openTab
            pagerState.scrollToPage(req.openTab.ordinal)
        }
        if (req.openAddTx) {
            editingTx = null
            quickTxType = req.initialType
            showTxSheet = true
        }
        onConsumedWidgetLaunch()
    }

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
            initialType = quickTxType,
            onDismiss = {
                showTxSheet = false
                editingTx = null
                quickTxType = null
            },
            onSave = { tx ->
                vm.saveTransaction(tx)
                quickTxType = null
            },
            onDelete = { tx ->
                vm.deleteTransaction(tx)
                quickTxType = null
            }
        )
    }

    Scaffold(
        containerColor = BackgroundDark,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (currentTab == BottomTab.HOME && !showAutoTrackRules) {
                FloatingActionButton(
                    onClick = {
                        editingTx = null
                        quickTxType = null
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
                            onClick = {
                                showCategoriesScreen = false
                                showNotificationsScreen = false
                                currentTab = tab
                                scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                            },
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
                AutoTrackRulesScreen(
                    rules = autoTrackRules,
                    accounts = accounts,
                    onSaveRule = vm::saveAutoTrackRule,
                    onBack = { showAutoTrackRules = false }
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    userScrollEnabled = !showCategoriesScreen && !showNotificationsScreen
                ) { pageIndex ->
                    when (BottomTab.entries[pageIndex]) {
                        BottomTab.HOME -> HomeScreen(
                            selectedMonth = selectedMonth,
                            selectedDateFilter = selectedDateFilter,
                            transactions = transactions,
                            settings = settings,
                            onPrevMonth = vm::previousMonth,
                            onNextMonth = vm::nextMonth,
                            onSelectMonth = vm::selectMonth,
                            onToggleDateFilter = vm::toggleDateFilter,
                            onUpdateDailyLimit = vm::updateDailyLimit,
                            onEditTransaction = { tx ->
                                editingTx = tx
                                quickTxType = null
                                showTxSheet = true
                            },
                            onDeleteTransaction = vm::deleteTransaction,
                            onLogNextInstallment = { nextTx -> vm.saveTransaction(nextTx) },
                            onAddFirstTransaction = {
                                editingTx = null
                                quickTxType = null
                                showTxSheet = true
                            }
                        )

                        BottomTab.TRANSACTIONS -> TransactionsScreen(
                            transactions = transactions,
                            accounts = accounts,
                            categories = categories,
                            selectedMonth = selectedMonth,
                            settings = settings,
                            onPrevMonth = vm::previousMonth,
                            onNextMonth = vm::nextMonth,
                            onAddTransaction = {
                                editingTx = null
                                quickTxType = null
                                showTxSheet = true
                            },
                            onEditTransaction = { tx ->
                                editingTx = tx
                                quickTxType = null
                                showTxSheet = true
                            },
                            onDeleteTransaction = vm::deleteTransaction,
                            onLogNextInstallment = { nextTx -> vm.saveTransaction(nextTx) }
                        )

                        BottomTab.WALLET -> WalletScreen(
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
                            incomeTransactions = transactions.filter { it.type == TransactionType.INCOME },
                            onUpdateIncome = {
                                editingTx = it
                                quickTxType = null
                                showTxSheet = true
                            },
                            onDeleteIncome = { vm.deleteTransaction(it) },
                            onLogInstallmentExpense = { iTitle, iAmt, wId, wName, iDate ->
                                vm.saveTransaction(
                                    TransactionItem(
                                        id = "",
                                        title = iTitle,
                                        amount = iAmt,
                                        type = TransactionType.EXPENSE,
                                        category = "Keperluan",
                                        subcategory = "Installment",
                                        accountId = wId,
                                        accountName = wName,
                                        date = iDate,
                                        icon = "credit_card"
                                    )
                                )
                            },
                            onQuickIncome = { incTitle, incAmt ->
                                vm.saveTransaction(
                                    TransactionItem(
                                        id = "",
                                        title = incTitle,
                                        amount = incAmt,
                                        type = TransactionType.INCOME,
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
                            if (showNotificationsScreen) {
                                NotificationsScreen(onBack = { showNotificationsScreen = false })
                            } else if (showCategoriesScreen) {
                                BackHandler { showCategoriesScreen = false }
                                CategoriesScreen(
                                    categories = categories,
                                    onSaveCategory = { exId, cName, cType, cIcon, cSubs ->
                                        vm.saveCategory(
                                            name = cName,
                                            type = cType,
                                            icon = cIcon,
                                            subcategories = cSubs,
                                            existingId = exId
                                        )
                                    },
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
                                    onResetPassword = vm::resetPassword,
                                    onSignOut = vm::signOut,
                                    onSyncNow = vm::syncNow,
                                    onUpdateDailyLimit = vm::updateDailyLimit,
                                    onUpdateAllocation = vm::updateAllocations,
                                    onToggleWeekStart = vm::toggleWeekStart,
                                    onUpdateCurrency = vm::updateCurrency,
                                    onExportJson = vm::exportBackupJson,
                                    onImportJson = vm::importBackupJson,
                                    onNotify = vm::postMessage,
                                    enabledAutoTrackCount = autoTrackRules.count { it.isEnabled },
                                    onOpenAutoTrackRules = { showAutoTrackRules = true },
                                    onOpenCategories = { showCategoriesScreen = true },
                                    onOpenNotifications = { showNotificationsScreen = true },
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
