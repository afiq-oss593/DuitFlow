package com.duitflow.pro.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val balance: Double,
    val colorHex: String,
    val updatedAt: Long,
    val isDirty: Boolean = true,
    val isDeleted: Boolean = false
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amount: Double,
    val type: String,
    val category: String,
    val subcategory: String,
    val accountId: String?,
    val accountName: String,
    val date: String,
    val icon: String,
    val updatedAt: Long,
    val isDirty: Boolean = true,
    val isDeleted: Boolean = false
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val icon: String,
    val subsJson: String,
    val updatedAt: Long,
    val isDirty: Boolean = true,
    val isDeleted: Boolean = false
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double,
    val updatedAt: Long,
    val isDirty: Boolean = true,
    val isDeleted: Boolean = false
)

@Entity(tableName = "commitments")
data class CommitmentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Double,
    val billingDay: Int,
    val updatedAt: Long,
    val isDirty: Boolean = true,
    val isDeleted: Boolean = false
)

@Entity(tableName = "purchased_items")
data class PurchasedItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Double,
    val date: String,
    val note: String,
    val updatedAt: Long
)

@Entity(tableName = "auto_track_rules")
data class AutoTrackRuleEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isEnabled: Boolean,
    val targetAccountId: String?,
    val targetAccountName: String,
    val updatedAt: Long
)
