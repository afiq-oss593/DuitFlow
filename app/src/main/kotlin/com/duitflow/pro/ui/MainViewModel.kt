package com.duitflow.pro.ui

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.duitflow.pro.data.model.Account
import com.duitflow.pro.data.model.AccountType
import com.duitflow.pro.data.model.AutoTrackRule
import com.duitflow.pro.data.model.CategoryItem
import com.duitflow.pro.data.model.CommitmentItem
import com.duitflow.pro.data.model.GoalItem
import com.duitflow.pro.data.model.PurchasedItem
import com.duitflow.pro.data.model.SyncState
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.data.model.WeekStart
import com.duitflow.pro.data.repository.DuitFlowRepository
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

enum class AnalyticsPeriod(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year")
}

class MainViewModel(private val repo: DuitFlowRepository) : ViewModel() {

    val accounts: StateFlow<List<Account>> = repo.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val transactions: StateFlow<List<TransactionItem>> = repo.transactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<CategoryItem>> = repo.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val goals: StateFlow<List<GoalItem>> = repo.goals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val commitments: StateFlow<List<CommitmentItem>> = repo.commitments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val purchasedItems: StateFlow<List<PurchasedItem>> = repo.purchasedItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val autoTrackRules: StateFlow<List<AutoTrackRule>> = repo.autoTrackRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<UserSettings> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    val lastSyncMs: StateFlow<Long> = repo.lastSyncMs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val sessionStatus: StateFlow<SessionStatus> = repo.sessionStatus
    val syncState: StateFlow<SyncState> = repo.syncState

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    val selectedMonth: StateFlow<YearMonth> = _selectedMonth.asStateFlow()

    private val _selectedDateFilter = MutableStateFlow<LocalDate?>(null)
    val selectedDateFilter: StateFlow<LocalDate?> = _selectedDateFilter.asStateFlow()

    private val _analyticsPeriod = MutableStateFlow(AnalyticsPeriod.WEEK)
    val analyticsPeriod: StateFlow<AnalyticsPeriod> = _analyticsPeriod.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureDefaultsSeeded()
            val curAccs = repo.accounts.first()
            listOf(
                Triple("Cash", AccountType.CASH, "#10B981"),
                Triple("MAE", AccountType.CASH, "#F59E0B"),
                Triple("Touch 'n Go eWallet", AccountType.CASH, "#2563EB"),
                Triple("ShopeePay", AccountType.CASH, "#EA580C"),

            ).forEach { (wName, wType, wHex) ->
                if (curAccs.none { it.name.equals(wName, ignoreCase = true) }) {
                    repo.saveAccount(Account(id = "", name = wName, type = wType, balance = 0.0, colorHex = wHex))
                }
            }

            val curCats = repo.categories.first()
            listOf(
                Triple("Keperluan", "clay_home", listOf("Makan", "Minum", "Minyak", "Bil", "Personal Care", "Barang Dapur", "Kesihatan")),
                Triple("Kemahuan", "clay_bag", listOf("Makan", "Minum", "Leisure", "Entertainment", "Saja")),
                Triple("Pelaburan", "clay_invest", listOf("Moomoo Malaysia", "ASNB Ria", "TNG GOinvest", "Versa Emas", "Versa ETF", "Luno Malaysia", "Emas Fizikal")),
                Triple("Akhirat", "clay_mosque", listOf("Sedekah", "Zakat / Wakaf", "Keluarga"))
            ).forEach { (cName, cIcon, cSubs) ->
                val existing = curCats.firstOrNull { it.name.equals(cName, ignoreCase = true) }
                if (existing == null) {
                    repo.saveCategory(
                        com.duitflow.pro.data.model.CategoryItem(
                            id = "",
                            name = cName,
                            type = com.duitflow.pro.data.model.TransactionType.EXPENSE,
                            icon = cIcon,
                            subcategories = cSubs
                        )
                    )
                } else {
                    val mergedSubs = (existing.subcategories + cSubs).distinct()
                    if (mergedSubs.size > existing.subcategories.size) {
                        repo.saveCategory(existing.copy(subcategories = mergedSubs))
                    }
                }
            }
            if (false) listOf(
                Triple("Akhirat", "clay_mosque", listOf("Sedekah", "Zakat", "Infaq / Wakaf", "Ibu Bapa"))
            ).forEach { (cName, cIcon, cSubs) ->
                val existing = curCats.firstOrNull { it.type == TransactionType.EXPENSE && it.name.equals(cName, ignoreCase = true) }
                if (existing == null) {
                    repo.saveCategory(CategoryItem(id = "", name = cName, type = TransactionType.EXPENSE, icon = cIcon, subcategories = cSubs))
                } else if (existing.subcategories.isEmpty()) {
                    repo.saveCategory(existing.copy(subcategories = cSubs))
                }
            }
        }
    }
    fun clearMessage() {
        _message.value = null
    }

    fun postMessage(msg: String) {
        _message.value = msg
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.minusMonths(1)
        _selectedDateFilter.value = null
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.plusMonths(1)
        _selectedDateFilter.value = null
    }

    fun selectMonth(ym: YearMonth) {
        _selectedMonth.value = ym
        _selectedDateFilter.value = null
    }

    fun toggleDateFilter(date: LocalDate) {
        _selectedDateFilter.value = if (_selectedDateFilter.value == date) null else date
    }

    fun setAnalyticsPeriod(period: AnalyticsPeriod) {
        _analyticsPeriod.value = period
    }

    // --- Transactions ---

    fun saveTransaction(tx: TransactionItem) {
        viewModelScope.launch {
            repo.saveTransaction(tx)
            _message.value = "Saved \"${tx.title}\""
        }
    }

    fun deleteTransaction(tx: TransactionItem) {
        viewModelScope.launch {
            repo.deleteTransaction(tx.id)
            _message.value = "Deleted \"${tx.title}\""
        }
    }

    // --- Accounts ---

    fun saveAccount(name: String, type: AccountType, balance: Double, colorHex: String, existingId: String = "") {
        viewModelScope.launch {
            repo.saveAccount(
                Account(
                    id = existingId,
                    name = name.trim(),
                    type = type,
                    balance = balance,
                    colorHex = colorHex
                )
            )
            _message.value = "Saved account \"$name\""
        }
    }

    fun deleteAccount(account: Account) {
        viewModelScope.launch {
            repo.deleteAccount(account.id)
            _message.value = "Removed \"${account.name}\""
        }
    }

    // --- Goals ---

    fun addGoal(name: String, targetAmount: Double, initialSaved: Double = 0.0) {
        viewModelScope.launch {
            repo.addGoal(name, targetAmount, initialSaved)
            _message.value = "Added goal \"$name\""
        }
    }

    fun topUpGoal(goalId: String, amount: Double, sourceAccountId: String? = null) {
        viewModelScope.launch {
            repo.topUpGoal(goalId, amount, sourceAccountId)
            _message.value = "Topped up goal"
        }
    }

    fun deleteGoal(goal: GoalItem) {
        viewModelScope.launch {
            repo.deleteGoal(goal.id)
            _message.value = "Deleted goal \"${goal.name}\""
        }
    }

    // --- Commitments & Purchased Items ---

    fun addCommitment(name: String, amount: Double, billingDay: Int) {
        viewModelScope.launch {
            repo.addCommitment(name, amount, billingDay)
            _message.value = "Added monthly commitment \"$name\""
        }
    }

    fun deleteCommitment(item: CommitmentItem) {
        viewModelScope.launch {
            repo.deleteCommitment(item.id)
            _message.value = "Removed \"${item.name}\""
        }
    }

    fun addPurchasedItem(name: String, amount: Double, date: String, note: String) {
        viewModelScope.launch {
            repo.addPurchasedItem(name, amount, date, note)
            _message.value = "Logged purchase \"$name\""
        }
    }

    fun deletePurchasedItem(item: PurchasedItem) {
        viewModelScope.launch {
            repo.deletePurchasedItem(item.id)
            _message.value = "Removed \"${item.name}\""
        }
    }

    // --- Categories ---

    fun saveCategory(name: String, type: TransactionType, icon: String, subcategories: List<String>, existingId: String = "") {
        viewModelScope.launch {
            repo.saveCategory(
                CategoryItem(
                    id = existingId,
                    name = name.trim(),
                    type = type,
                    icon = icon,
                    subcategories = subcategories
                )
            )
            _message.value = "Saved category \"$name\""
        }
    }

    fun deleteCategory(category: CategoryItem) {
        viewModelScope.launch {
            repo.deleteCategory(category.id)
            _message.value = "Removed category \"${category.name}\""
        }
    }

    // --- Settings ---

    fun updateDailyLimit(limit: Double) {
        viewModelScope.launch {
            val current = settings.value
            repo.updateSettings(current.copy(dailyLimit = limit))
            _message.value = "Daily spend limit updated"
        }
    }

    fun updateAllocations(needs: Int, wants: Int, invest: Int) {
        viewModelScope.launch {
            val current = settings.value
            repo.updateSettings(current.copy(allocNeeds = needs, allocWants = wants, allocInvest = invest))
            _message.value = "Allocation targets updated ($needs/$wants/$invest)"
        }
    }

    fun toggleWeekStart() {
        viewModelScope.launch {
            val current = settings.value
            val next = if (current.weekStart == WeekStart.MON) WeekStart.SUN else WeekStart.MON
            repo.updateSettings(current.copy(weekStart = next))
        }
    }

    fun updateCurrency(symbol: String) {
        viewModelScope.launch {
            val current = settings.value
            repo.updateSettings(current.copy(currencySymbol = symbol))
        }
    }

    // --- Auto-Track Rules ---

    fun saveAutoTrackRule(rule: AutoTrackRule) {
        viewModelScope.launch {
            repo.saveAutoTrackRule(rule)
        }
    }

    // --- Supabase Auth & Sync ---

    fun currentUserEmail(): String? = repo.currentUserEmail()

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            _authBusy.value = true
            repo.signIn(email, password)
                .onSuccess { _message.value = "Signed in & synced with Supabase" }
                .onFailure { _message.value = "Sign-in failed: ${it.message}" }
            _authBusy.value = false
        }
    }

    fun signUp(email: String, password: String) {
        viewModelScope.launch {
            _authBusy.value = true
            repo.signUp(email, password)
                .onSuccess { msg -> _message.value = msg }
                .onFailure { _message.value = "Sign-up failed: ${it.message}" }
            _authBusy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repo.signOut()
            _message.value = "Signed out (offline mode active)"
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            repo.syncWithSupabase()
                .onSuccess { msg -> _message.value = msg }
                .onFailure { err -> _message.value = err.message ?: "Sync failed" }
        }
    }

    // --- JSON Backup ---

    suspend fun exportBackupJson(): String = repo.exportBackupJson()

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            repo.importBackupJson(jsonText)
                .onSuccess { msg -> _message.value = msg }
                .onFailure { err -> _message.value = "Import failed: ${err.message}" }
        }
    }

    class Factory(private val repo: DuitFlowRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repo) as T
        }
    }

    fun handleDeeplink(intent: android.content.Intent) {
        repo.handleDeeplink(intent)
    }

    fun signInWithGoogle() {
        viewModelScope.launch {
            repo.signInWithGoogle()
                .onFailure { _message.value = "Ralat Google Sign-In: ${it.message}" }
        }
    }

    fun resetPassword(email: String) {
        viewModelScope.launch {
            _authBusy.value = true
            repo.resetPassword(email)
                .onSuccess { _message.value = "Emel tetapan semula kata laluan telah dihantar ke $email" }
                .onFailure { _message.value = "Gagal hantar reset: ${it.message}" }
            _authBusy.value = false
        }
    }
}









