package com.duitflow.pro.data.repository

import com.duitflow.pro.data.local.AccountEntity
import com.duitflow.pro.data.local.AutoTrackRuleEntity
import com.duitflow.pro.data.local.CategoryEntity
import com.duitflow.pro.data.local.CommitmentEntity
import com.duitflow.pro.data.local.DuitFlowDatabase
import com.duitflow.pro.data.local.GoalEntity
import com.duitflow.pro.data.local.PurchasedItemEntity
import com.duitflow.pro.data.local.SettingsDataStore
import com.duitflow.pro.data.local.TransactionEntity
import com.duitflow.pro.data.model.Account
import com.duitflow.pro.data.model.AccountDto
import com.duitflow.pro.data.model.AccountType
import com.duitflow.pro.data.model.AutoTrackRule
import com.duitflow.pro.data.model.CategoryDto
import com.duitflow.pro.data.model.CategoryItem
import com.duitflow.pro.data.model.CommitmentDto
import com.duitflow.pro.data.model.CommitmentItem
import com.duitflow.pro.data.model.DuitFlowBackup
import com.duitflow.pro.data.model.GoalDto
import com.duitflow.pro.data.model.GoalItem
import com.duitflow.pro.data.model.PurchasedItem
import com.duitflow.pro.data.model.SyncState
import com.duitflow.pro.data.model.TransactionDto
import com.duitflow.pro.data.model.TransactionItem
import com.duitflow.pro.data.model.TransactionType
import com.duitflow.pro.data.model.UserSettings
import com.duitflow.pro.data.model.UserSettingsDto
import com.duitflow.pro.data.model.WeekStart
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID

class DuitFlowRepository(
    private val db: DuitFlowDatabase,
    private val settingsStore: SettingsDataStore,
    private val supabase: SupabaseClient,
    private val onDataChanged: () -> Unit = {}
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    val sessionStatus: StateFlow<SessionStatus> = supabase.auth.sessionStatus

    val settings: Flow<UserSettings> = settingsStore.settingsFlow
    val lastSyncMs: Flow<Long> = settingsStore.lastSyncMsFlow

    val accounts: Flow<List<Account>> = db.accountDao().observeAll().map { list ->
        list.map { it.toModel() }
    }

    val transactions: Flow<List<TransactionItem>> = db.transactionDao().observeAll().map { list ->
        list.map { it.toModel() }
    }

    val categories: Flow<List<CategoryItem>> = db.categoryDao().observeAll().map { list ->
        list.map { it.toModel() }
    }

    // Goals start completely empty
    val goals: Flow<List<GoalItem>> = db.goalDao().observeAll().map { list ->
        list.map { it.toModel() }
    }

    // Commitments start completely empty
    val commitments: Flow<List<CommitmentItem>> = db.commitmentDao().observeAll().map { list ->
        list.map { it.toModel() }
    }

    val purchasedItems: Flow<List<PurchasedItem>> = db.purchasedItemDao().observeAll().map { list ->
        list.map { it.toModel() }
    }

    val autoTrackRules: Flow<List<AutoTrackRule>> = db.autoTrackRuleDao().observeAll().map { list ->
        list.map { it.toModel() }
    }

    // --- Auto-Track Notification Rules ---

    suspend fun saveAutoTrackRule(rule: AutoTrackRule) {
        db.autoTrackRuleDao().upsert(rule.toEntity(System.currentTimeMillis()))
        onDataChanged()
    }

    suspend fun getEnabledAutoTrackRule(packageName: String): AutoTrackRule? {
        return db.autoTrackRuleDao().getEnabledRule(packageName)?.toModel()
    }

    suspend fun resolveAutoTrackAccount(preferredAccountId: String?): Account? {
        val active = db.accountDao().getAllActive()
        val chosen = preferredAccountId?.let { id -> active.firstOrNull { it.id == id } }
            ?: active.firstOrNull()
        return chosen?.toModel()
    }

    suspend fun ensureDefaultsSeeded() {
        if (settingsStore.isSeeded()) return
        val now = System.currentTimeMillis()

        // Seed only sensible default Categories + 1 starter Cash account.
        // Goals and Commitments MUST remain completely empty!
        val defaultCategories = listOf(
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Kemahuan",
                type = TransactionType.EXPENSE,
                icon = "restaurant",
                subcategories = listOf("Groceries", "Hawker / Dining", "Coffee", "Delivery")
            ),
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Transport",
                type = TransactionType.EXPENSE,
                icon = "directions_car",
                subcategories = listOf("Fuel", "Grab / E-Hailing", "Parking & Toll", "Public Transit")
            ),
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Keperluan",
                type = TransactionType.EXPENSE,
                icon = "receipt_long",
                subcategories = listOf("Rent", "Electricity", "Internet", "Mobile Plan")
            ),
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Shopping",
                type = TransactionType.EXPENSE,
                icon = "shopping_bag",
                subcategories = listOf("Clothing", "Electronics", "Home", "Personal Care")
            ),
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Akhirat",
                type = TransactionType.EXPENSE,
                icon = "movie",
                subcategories = listOf("Streaming", "Games", "Movies", "Hobbies")
            ),
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Health",
                type = TransactionType.EXPENSE,
                icon = "favorite",
                subcategories = listOf("Pharmacy", "Clinic", "Fitness")
            ),
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Pelaburan",
                type = TransactionType.EXPENSE,
                icon = "trending_up",
                subcategories = listOf("ETF / Stocks", "ASB / Unit Trust", "Gold", "Crypto")
            ),
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Salary",
                type = TransactionType.INCOME,
                icon = "payments",
                subcategories = listOf("Monthly Pay", "Bonus", "Allowance")
            ),
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Freelance",
                type = TransactionType.INCOME,
                icon = "work",
                subcategories = listOf("Consulting", "Design / Dev", "Side Hustle")
            ),
            CategoryItem(
                id = UUID.randomUUID().toString(),
                name = "Dividends & Returns",
                type = TransactionType.INCOME,
                icon = "savings",
                subcategories = listOf("Dividends", "Interest", "Cashback")
            )
        )

        db.categoryDao().upsertAll(defaultCategories.map { it.toEntity(now, isDirty = true) })

        if (db.accountDao().getAllActive().isEmpty()) {
            db.accountDao().upsert(
                AccountEntity(
                    id = UUID.randomUUID().toString(),
                    name = "Cash Wallet",
                    type = AccountType.CASH.name,
                    balance = 0.0,
                    colorHex = "#10B981",
                    updatedAt = now,
                    isDirty = true,
                    isDeleted = false
                )
            )
        }

        settingsStore.markSeeded()
    }

    // --- Accounts ---

    suspend fun saveAccount(account: Account) {
        val now = System.currentTimeMillis()
        val id = account.id.ifBlank { UUID.randomUUID().toString() }
        db.accountDao().upsert(account.copy(id = id).toEntity(now, isDirty = true))
        onDataChanged()
    }

    suspend fun deleteAccount(id: String) {
        val existing = db.accountDao().getById(id) ?: return
        db.accountDao().upsert(
            existing.copy(
                isDeleted = true,
                isDirty = true,
                updatedAt = System.currentTimeMillis()
            )
        )
        onDataChanged()
    }

    // --- Transactions (also keeps account balances in sync) ---

    suspend fun saveTransaction(tx: TransactionItem) {
        val now = System.currentTimeMillis()
        val existing = if (tx.id.isNotBlank()) db.transactionDao().getById(tx.id) else null
        if (existing != null && !existing.isDeleted) {
            applyBalanceDelta(
                accountId = existing.accountId,
                amount = existing.amount,
                type = TransactionType.valueOf(existing.type),
                reverse = true,
                now = now
            )
        }
        val finalId = tx.id.ifBlank { UUID.randomUUID().toString() }
        db.transactionDao().upsert(tx.copy(id = finalId).toEntity(now, isDirty = true))
        applyBalanceDelta(
            accountId = tx.accountId,
            amount = tx.amount,
            type = tx.type,
            reverse = false,
            now = now
        )
        onDataChanged()
    }

    suspend fun deleteTransaction(id: String) {
        val now = System.currentTimeMillis()
        val existing = db.transactionDao().getById(id) ?: return
        if (!existing.isDeleted) {
            applyBalanceDelta(
                accountId = existing.accountId,
                amount = existing.amount,
                type = TransactionType.valueOf(existing.type),
                reverse = true,
                now = now
            )
        }
        db.transactionDao().upsert(
            existing.copy(
                isDeleted = true,
                isDirty = true,
                updatedAt = now
            )
        )
        onDataChanged()
    }

    private suspend fun applyBalanceDelta(
        accountId: String?,
        amount: Double,
        type: TransactionType,
        reverse: Boolean,
        now: Long
    ) {
        if (accountId.isNullOrBlank()) return
        val acc = db.accountDao().getById(accountId) ?: return
        val sign = when (type) {
            TransactionType.INCOME -> 1.0
            TransactionType.EXPENSE -> -1.0
        } * if (reverse) -1.0 else 1.0
        db.accountDao().upsert(
            acc.copy(
                balance = acc.balance + (amount * sign),
                updatedAt = now,
                isDirty = true
            )
        )
    }

    // --- Categories ---

    suspend fun saveCategory(category: CategoryItem) {
        val now = System.currentTimeMillis()
        val id = category.id.ifBlank { UUID.randomUUID().toString() }
        db.categoryDao().upsert(category.copy(id = id).toEntity(now, isDirty = true))
    }

    suspend fun deleteCategory(id: String) {
        val all = db.categoryDao().getAllActive()
        val existing = all.firstOrNull { it.id == id } ?: return
        db.categoryDao().upsert(
            existing.copy(
                isDeleted = true,
                isDirty = true,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // --- Goals ---

    suspend fun addGoal(name: String, targetAmount: Double, initialSaved: Double = 0.0) {
        val now = System.currentTimeMillis()
        db.goalDao().upsert(
            GoalEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                targetAmount = targetAmount.coerceAtLeast(1.0),
                savedAmount = initialSaved.coerceAtLeast(0.0),
                updatedAt = now,
                isDirty = true,
                isDeleted = false
            )
        )
    }

    suspend fun topUpGoal(goalId: String, amount: Double, sourceAccountId: String? = null) {
        if (amount <= 0.0) return
        val now = System.currentTimeMillis()
        val goal = db.goalDao().getById(goalId) ?: return
        db.goalDao().upsert(
            goal.copy(
                savedAmount = goal.savedAmount + amount,
                updatedAt = now,
                isDirty = true
            )
        )
        if (!sourceAccountId.isNullOrBlank()) {
            val acc = db.accountDao().getById(sourceAccountId)
            if (acc != null) {
                db.accountDao().upsert(
                    acc.copy(
                        balance = acc.balance - amount,
                        updatedAt = now,
                        isDirty = true
                    )
                )
            }
        }
        onDataChanged()
    }

    suspend fun deleteGoal(id: String) {
        val existing = db.goalDao().getById(id) ?: return
        db.goalDao().upsert(
            existing.copy(
                isDeleted = true,
                isDirty = true,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // --- Commitments & Purchased Items ---

    suspend fun addCommitment(name: String, amount: Double, billingDay: Int) {
        val now = System.currentTimeMillis()
        db.commitmentDao().upsert(
            CommitmentEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                amount = amount.coerceAtLeast(0.0),
                billingDay = billingDay.coerceIn(1, 31),
                updatedAt = now,
                isDirty = true,
                isDeleted = false
            )
        )
        onDataChanged()
    }

    suspend fun deleteCommitment(id: String) {
        val existing = db.commitmentDao().getAllActive().firstOrNull { it.id == id } ?: return
        db.commitmentDao().upsert(
            existing.copy(
                isDeleted = true,
                isDirty = true,
                updatedAt = System.currentTimeMillis()
            )
        )
        onDataChanged()
    }

    suspend fun addPurchasedItem(name: String, amount: Double, date: String, note: String) {
        db.purchasedItemDao().upsert(
            PurchasedItemEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                amount = amount.coerceAtLeast(0.0),
                date = date,
                note = note.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePurchasedItem(id: String) {
        db.purchasedItemDao().deleteById(id)
    }

    // --- Settings ---

    suspend fun updateSettings(settings: UserSettings) {
        settingsStore.updateSettings(settings)
        onDataChanged()
    }

    // --- Supabase Auth & Sync ---

    fun currentUserEmail(): String? = supabase.auth.currentUserOrNull()?.email

    fun currentUserId(): String? = supabase.auth.currentUserOrNull()?.id

    suspend fun signIn(email: String, password: String): Result<Unit> {
        return runCatching {
            supabase.auth.signInWith(Email) {
                this.email = email.trim()
                this.password = password
            }
        }.onSuccess {
            syncWithSupabase()
        }
    }

    suspend fun signUp(email: String, password: String): Result<String> {
        return runCatching {
            supabase.auth.signUpWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            val signedIn = supabase.auth.currentUserOrNull() != null
            if (signedIn) {
                syncWithSupabase()
                "Account created and synced!"
            } else {
                "Account created! Check your email to confirm, then sign in to sync."
            }
        }
    }

    suspend fun signOut(): Result<Unit> {
        return runCatching {
            supabase.auth.signOut()
            _syncState.value = SyncState.Idle
        }
    }

    suspend fun syncWithSupabase(): Result<String> {
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: return Result.failure(IllegalStateException("Sign in first to sync with Supabase."))

        _syncState.value = SyncState.Syncing
        return runCatching {
            // 1. Push deletions first
            db.transactionDao().getDeleted().forEach {
                supabase.from("transactions").delete { filter { eq("id", it.id) } }
                db.transactionDao().hardDelete(it.id)
            }
            db.goalDao().getDeleted().forEach {
                supabase.from("goals").delete { filter { eq("id", it.id) } }
                db.goalDao().hardDelete(it.id)
            }
            db.commitmentDao().getDeleted().forEach {
                supabase.from("commitments").delete { filter { eq("id", it.id) } }
                db.commitmentDao().hardDelete(it.id)
            }
            db.categoryDao().getDeleted().forEach {
                supabase.from("categories").delete { filter { eq("id", it.id) } }
                db.categoryDao().hardDelete(it.id)
            }
            db.accountDao().getDeleted().forEach {
                supabase.from("accounts").delete { filter { eq("id", it.id) } }
                db.accountDao().hardDelete(it.id)
            }

            // 2. Push dirty local rows (accounts before transactions)
            val dirtyAccounts = db.accountDao().getDirty()
            if (dirtyAccounts.isNotEmpty()) {
                supabase.from("accounts").upsert(dirtyAccounts.map { it.toDto(userId) })
                db.accountDao().markSynced(dirtyAccounts.map { it.id })
            }

            val dirtyCategories = db.categoryDao().getDirty()
            if (dirtyCategories.isNotEmpty()) {
                supabase.from("categories").upsert(dirtyCategories.map { it.toDto(userId) })
                db.categoryDao().markSynced(dirtyCategories.map { it.id })
            }

            val dirtyTransactions = db.transactionDao().getDirty()
            if (dirtyTransactions.isNotEmpty()) {
                supabase.from("transactions").upsert(dirtyTransactions.map { it.toDto(userId) })
                db.transactionDao().markSynced(dirtyTransactions.map { it.id })
            }

            val dirtyGoals = db.goalDao().getDirty()
            if (dirtyGoals.isNotEmpty()) {
                supabase.from("goals").upsert(dirtyGoals.map { it.toDto(userId) })
                db.goalDao().markSynced(dirtyGoals.map { it.id })
            }

            val dirtyCommitments = db.commitmentDao().getDirty()
            if (dirtyCommitments.isNotEmpty()) {
                supabase.from("commitments").upsert(dirtyCommitments.map { it.toDto(userId) })
                db.commitmentDao().markSynced(dirtyCommitments.map { it.id })
            }

            // Upsert local user_settings
            val localSettings = settingsStore.settingsFlow.first()
            supabase.from("user_settings").upsert(
                UserSettingsDto(
                    userId = userId,
                    dailyLimit = localSettings.dailyLimit,
                    allocNeeds = localSettings.allocNeeds,
                    allocWants = localSettings.allocWants,
                    allocInvest = localSettings.allocInvest,
                    weekStart = localSettings.weekStart.name
                )
            )

            // 3. Pull cloud data (RLS restricts automatically to user's own rows)
            val now = System.currentTimeMillis()
            val remoteAccounts = supabase.from("accounts").select().decodeList<AccountDto>()
            if (remoteAccounts.isNotEmpty()) {
                db.accountDao().upsertAll(remoteAccounts.map { it.toEntity(now) })
            }

            val remoteCategories = supabase.from("categories").select().decodeList<CategoryDto>()
            if (remoteCategories.isNotEmpty()) {
                db.categoryDao().upsertAll(remoteCategories.map { it.toEntity(now) })
            }

            val remoteTransactions = supabase.from("transactions").select().decodeList<TransactionDto>()
            if (remoteTransactions.isNotEmpty()) {
                db.transactionDao().upsertAll(remoteTransactions.map { it.toEntity(now) })
            }

            val remoteGoals = supabase.from("goals").select().decodeList<GoalDto>()
            if (remoteGoals.isNotEmpty()) {
                db.goalDao().upsertAll(remoteGoals.map { it.toEntity(now) })
            }

            val remoteCommitments = supabase.from("commitments").select().decodeList<CommitmentDto>()
            if (remoteCommitments.isNotEmpty()) {
                db.commitmentDao().upsertAll(remoteCommitments.map { it.toEntity(now) })
            }

            val remoteSettings = supabase.from("user_settings").select().decodeList<UserSettingsDto>()
                .firstOrNull()
            if (remoteSettings != null) {
                settingsStore.updateSettings(
                    localSettings.copy(
                        dailyLimit = remoteSettings.dailyLimit,
                        allocNeeds = remoteSettings.allocNeeds,
                        allocWants = remoteSettings.allocWants,
                        allocInvest = remoteSettings.allocInvest,
                        weekStart = runCatching { WeekStart.valueOf(remoteSettings.weekStart) }
                            .getOrDefault(WeekStart.MON)
                    )
                )
            }

            settingsStore.updateLastSyncMs(now)
            val summary = "Synced ${remoteTransactions.size} tx, ${remoteAccounts.size} accounts, ${remoteGoals.size} goals"
            _syncState.value = SyncState.Success(summary)
            onDataChanged()
            summary
        }.onFailure { err ->
            _syncState.value = SyncState.Error(err.message ?: "Sync failed")
        }
    }

    // --- JSON Backup Export / Import ---

    suspend fun exportBackupJson(): String {
        val backup = DuitFlowBackup(
            exportedAt = Instant.now().toString(),
            settings = settingsStore.settingsFlow.first(),
            accounts = db.accountDao().getAllActive().map { it.toModel() },
            categories = db.categoryDao().getAllActive().map { it.toModel() },
            transactions = db.transactionDao().getAllActive().map { it.toModel() },
            goals = db.goalDao().getAllActive().map { it.toModel() },
            commitments = db.commitmentDao().getAllActive().map { it.toModel() },
            purchasedItems = db.purchasedItemDao().getAll().map { it.toModel() },
            autoTrackRules = db.autoTrackRuleDao().getAll().map { it.toModel() }
        )
        return json.encodeToString(backup)
    }

    suspend fun importBackupJson(rawJson: String): Result<String> {
        return runCatching {
            val backup = json.decodeFromString<DuitFlowBackup>(rawJson)
            val now = System.currentTimeMillis()

            db.accountDao().clearAll()
            db.categoryDao().clearAll()
            db.transactionDao().clearAll()
            db.goalDao().clearAll()
            db.commitmentDao().clearAll()
            db.purchasedItemDao().clearAll()
            db.autoTrackRuleDao().clearAll()

            db.accountDao().upsertAll(backup.accounts.map { it.toEntity(now, isDirty = true) })
            db.categoryDao().upsertAll(backup.categories.map { it.toEntity(now, isDirty = true) })
            db.transactionDao().upsertAll(backup.transactions.map { it.toEntity(now, isDirty = true) })
            db.goalDao().upsertAll(backup.goals.map { it.toEntity(now, isDirty = true) })
            db.commitmentDao().upsertAll(backup.commitments.map { it.toEntity(now, isDirty = true) })
            db.purchasedItemDao().upsertAll(backup.purchasedItems.map { it.toEntity(now) })
            db.autoTrackRuleDao().upsertAll(backup.autoTrackRules.map { it.toEntity(now) })
            settingsStore.updateSettings(backup.settings)
            settingsStore.markSeeded()
            onDataChanged()

            "Imported ${backup.transactions.size} transactions & ${backup.accounts.size} accounts"
        }
    }

    // --- Mappers ---

    private fun AccountEntity.toModel() = Account(
        id = id,
        name = name,
        type = runCatching { AccountType.valueOf(type) }.getOrDefault(AccountType.CASH),
        balance = balance,
        colorHex = colorHex
    )

    private fun Account.toEntity(now: Long, isDirty: Boolean) = AccountEntity(
        id = id,
        name = name,
        type = type.name,
        balance = balance,
        colorHex = colorHex,
        updatedAt = now,
        isDirty = isDirty,
        isDeleted = false
    )

    private fun AccountEntity.toDto(userId: String) = AccountDto(
        id = id,
        userId = userId,
        name = name,
        type = type,
        balance = balance,
        colorHex = colorHex
    )

    private fun AccountDto.toEntity(now: Long) = AccountEntity(
        id = id,
        name = name,
        type = type,
        balance = balance,
        colorHex = colorHex,
        updatedAt = now,
        isDirty = false,
        isDeleted = false
    )

    private fun TransactionEntity.toModel() = TransactionItem(
        id = id,
        title = title,
        amount = amount,
        type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
        category = category,
        subcategory = subcategory,
        accountId = accountId,
        accountName = accountName,
        date = date,
        icon = icon
    )

    private fun TransactionItem.toEntity(now: Long, isDirty: Boolean) = TransactionEntity(
        id = id,
        title = title,
        amount = amount,
        type = type.name,
        category = category,
        subcategory = subcategory,
        accountId = accountId,
        accountName = accountName,
        date = date,
        icon = icon,
        updatedAt = now,
        isDirty = isDirty,
        isDeleted = false
    )

    private fun TransactionEntity.toDto(userId: String) = TransactionDto(
        id = id,
        userId = userId,
        title = title,
        amount = amount,
        type = type,
        category = category,
        subcategory = subcategory,
        accountId = accountId,
        accountName = accountName,
        date = date,
        icon = icon
    )

    private fun TransactionDto.toEntity(now: Long) = TransactionEntity(
        id = id,
        title = title,
        amount = amount,
        type = type,
        category = category,
        subcategory = subcategory,
        accountId = accountId,
        accountName = accountName,
        date = date,
        icon = icon,
        updatedAt = now,
        isDirty = false,
        isDeleted = false
    )

    private fun CategoryEntity.toModel(): CategoryItem {
        val subs = runCatching { json.decodeFromString<List<String>>(subsJson) }.getOrDefault(emptyList())
        return CategoryItem(
            id = id,
            name = name,
            type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
            icon = icon,
            subcategories = subs
        )
    }

    private fun CategoryItem.toEntity(now: Long, isDirty: Boolean) = CategoryEntity(
        id = id,
        name = name,
        type = type.name,
        icon = icon,
        subsJson = json.encodeToString(subcategories),
        updatedAt = now,
        isDirty = isDirty,
        isDeleted = false
    )

    private fun CategoryEntity.toDto(userId: String) = CategoryDto(
        id = id,
        userId = userId,
        name = name,
        type = type,
        icon = icon,
        subsJson = subsJson
    )

    private fun CategoryDto.toEntity(now: Long) = CategoryEntity(
        id = id,
        name = name,
        type = type,
        icon = icon,
        subsJson = subsJson,
        updatedAt = now,
        isDirty = false,
        isDeleted = false
    )

    private fun GoalEntity.toModel() = GoalItem(
        id = id,
        name = name,
        targetAmount = targetAmount,
        savedAmount = savedAmount
    )

    private fun GoalItem.toEntity(now: Long, isDirty: Boolean) = GoalEntity(
        id = id,
        name = name,
        targetAmount = targetAmount,
        savedAmount = savedAmount,
        updatedAt = now,
        isDirty = isDirty,
        isDeleted = false
    )

    private fun GoalEntity.toDto(userId: String) = GoalDto(
        id = id,
        userId = userId,
        name = name,
        targetAmount = targetAmount,
        savedAmount = savedAmount
    )

    private fun GoalDto.toEntity(now: Long) = GoalEntity(
        id = id,
        name = name,
        targetAmount = targetAmount,
        savedAmount = savedAmount,
        updatedAt = now,
        isDirty = false,
        isDeleted = false
    )

    private fun CommitmentEntity.toModel() = CommitmentItem(
        id = id,
        name = name,
        amount = amount,
        billingDay = billingDay
    )

    private fun CommitmentItem.toEntity(now: Long, isDirty: Boolean) = CommitmentEntity(
        id = id,
        name = name,
        amount = amount,
        billingDay = billingDay,
        updatedAt = now,
        isDirty = isDirty,
        isDeleted = false
    )

    private fun CommitmentEntity.toDto(userId: String) = CommitmentDto(
        id = id,
        userId = userId,
        name = name,
        amount = amount,
        billingDay = billingDay
    )

    private fun CommitmentDto.toEntity(now: Long) = CommitmentEntity(
        id = id,
        name = name,
        amount = amount,
        billingDay = billingDay,
        updatedAt = now,
        isDirty = false,
        isDeleted = false
    )

    private fun PurchasedItemEntity.toModel() = PurchasedItem(
        id = id,
        name = name,
        amount = amount,
        date = date,
        note = note
    )

    private fun PurchasedItem.toEntity(now: Long) = PurchasedItemEntity(
        id = id,
        name = name,
        amount = amount,
        date = date,
        note = note,
        updatedAt = now
    )

    private fun AutoTrackRuleEntity.toModel() = AutoTrackRule(
        packageName = packageName,
        appName = appName,
        isEnabled = isEnabled,
        targetAccountId = targetAccountId,
        targetAccountName = targetAccountName
    )

    private fun AutoTrackRule.toEntity(now: Long) = AutoTrackRuleEntity(
        packageName = packageName,
        appName = appName,
        isEnabled = isEnabled,
        targetAccountId = targetAccountId,
        targetAccountName = targetAccountName,
        updatedAt = now
    )

    fun handleDeeplink(intent: android.content.Intent) {
        runCatching { supabase.handleDeeplinks(intent) }
    }

    suspend fun signInWithGoogle(): Result<Unit> = runCatching {
        supabase.auth.signInWith(provider = Google, redirectUrl = "com.duitflow.pro://login-callback")
    }

    suspend fun resetPassword(email: String): Result<Unit> = runCatching {
        supabase.auth.resetPasswordForEmail(email.trim())
    }
}
