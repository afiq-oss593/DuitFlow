package com.duitflow.pro.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class AccountType(val label: String) {
    CASH("Cash / E-Wallet"),
    BANK("Bank Account"),
    CARD("Credit Card")
}

@Serializable
enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income")
}

@Serializable
enum class WeekStart(val label: String) {
    SUN("Sunday"),
    MON("Monday")
}

@Serializable
data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val balance: Double,
    val colorHex: String = "#10B981"
)

@Serializable
data class TransactionItem(
    val id: String,
    val title: String,
    val amount: Double,
    val type: TransactionType,
    val category: String,
    val subcategory: String = "",
    val accountId: String? = null,
    val accountName: String = "",
    val date: String, // ISO YYYY-MM-DD
    val icon: String = "receipt"
)

@Serializable
data class CategoryItem(
    val id: String,
    val name: String,
    val type: TransactionType,
    val icon: String = "category",
    val subcategories: List<String> = emptyList()
)

@Serializable
data class GoalItem(
    val id: String,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double = 0.0
)

@Serializable
data class CommitmentItem(
    val id: String,
    val name: String,
    val amount: Double,
    val billingDay: Int
)

@Serializable
data class PurchasedItem(
    val id: String,
    val name: String,
    val amount: Double,
    val date: String,
    val note: String = ""
)

@Serializable
data class AutoTrackRule(
    val packageName: String,
    val appName: String,
    val isEnabled: Boolean = false,
    val targetAccountId: String? = null,
    val targetAccountName: String = ""
)

@Serializable
data class UserSettings(
    val dailyLimit: Double = 100.0,
    val allocNeeds: Int = 50,
    val allocWants: Int = 30,
    val allocInvest: Int = 20,
    val weekStart: WeekStart = WeekStart.MON,
    val currencySymbol: String = "RM"
)

// --- Supabase Postgrest DTOs (1:1 with Postgres columns) ---

@Serializable
data class AccountDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    val type: String,
    val balance: Double,
    @SerialName("color_hex") val colorHex: String
)

@Serializable
data class TransactionDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val title: String,
    val amount: Double,
    val type: String,
    val category: String,
    val subcategory: String = "",
    @SerialName("account_id") val accountId: String? = null,
    @SerialName("account_name") val accountName: String = "",
    val date: String,
    val icon: String = "receipt"
)

@Serializable
data class CategoryDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    val type: String,
    val icon: String,
    @SerialName("subs_json") val subsJson: String
)

@Serializable
data class GoalDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    @SerialName("target_amount") val targetAmount: Double,
    @SerialName("saved_amount") val savedAmount: Double
)

@Serializable
data class CommitmentDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    val amount: Double,
    @SerialName("billing_day") val billingDay: Int
)

@Serializable
data class UserSettingsDto(
    @SerialName("user_id") val userId: String,
    @SerialName("daily_limit") val dailyLimit: Double,
    @SerialName("alloc_needs") val allocNeeds: Int,
    @SerialName("alloc_wants") val allocWants: Int,
    @SerialName("alloc_invest") val allocInvest: Int,
    @SerialName("week_start") val weekStart: String
)

@Serializable
data class DuitFlowBackup(
    val version: Int = 1,
    val exportedAt: String,
    val settings: UserSettings,
    val accounts: List<Account>,
    val categories: List<CategoryItem>,
    val transactions: List<TransactionItem>,
    val goals: List<GoalItem>,
    val commitments: List<CommitmentItem>,
    val purchasedItems: List<PurchasedItem> = emptyList(),
    val autoTrackRules: List<AutoTrackRule> = emptyList()
)

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Success(val message: String) : SyncState
    data class Error(val message: String) : SyncState
}
