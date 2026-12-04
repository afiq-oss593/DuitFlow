package com.duitflow.pro.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE isDeleted = 0 ORDER BY type ASC, name ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isDeleted = 0")
    suspend fun getAllActive(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE isDirty = 1 AND isDeleted = 0")
    suspend fun getDirty(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE isDeleted = 1")
    suspend fun getDeleted(): List<AccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AccountEntity>)

    @Query("UPDATE accounts SET isDirty = 0 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM accounts")
    suspend fun clearAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY date DESC, updatedAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY date DESC, updatedAt DESC")
    suspend fun getAllActive(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE isDirty = 1 AND isDeleted = 0")
    suspend fun getDirty(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE isDeleted = 1")
    suspend fun getDeleted(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TransactionEntity>)

    @Query("UPDATE transactions SET isDirty = 0 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE isDeleted = 0 ORDER BY type ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE isDeleted = 0")
    suspend fun getAllActive(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE isDirty = 1 AND isDeleted = 0")
    suspend fun getDirty(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE isDeleted = 1")
    suspend fun getDeleted(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CategoryEntity>)

    @Query("UPDATE categories SET isDirty = 0 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM categories")
    suspend fun clearAll()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals WHERE isDeleted = 0")
    suspend fun getAllActive(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): GoalEntity?

    @Query("SELECT * FROM goals WHERE isDirty = 1 AND isDeleted = 0")
    suspend fun getDirty(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE isDeleted = 1")
    suspend fun getDeleted(): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<GoalEntity>)

    @Query("UPDATE goals SET isDirty = 0 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM goals")
    suspend fun clearAll()
}

@Dao
interface CommitmentDao {
    @Query("SELECT * FROM commitments WHERE isDeleted = 0 ORDER BY billingDay ASC")
    fun observeAll(): Flow<List<CommitmentEntity>>

    @Query("SELECT * FROM commitments WHERE isDeleted = 0")
    suspend fun getAllActive(): List<CommitmentEntity>

    @Query("SELECT * FROM commitments WHERE isDirty = 1 AND isDeleted = 0")
    suspend fun getDirty(): List<CommitmentEntity>

    @Query("SELECT * FROM commitments WHERE isDeleted = 1")
    suspend fun getDeleted(): List<CommitmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CommitmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CommitmentEntity>)

    @Query("UPDATE commitments SET isDirty = 0 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM commitments WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM commitments")
    suspend fun clearAll()
}

@Dao
interface PurchasedItemDao {
    @Query("SELECT * FROM purchased_items ORDER BY date DESC, updatedAt DESC")
    fun observeAll(): Flow<List<PurchasedItemEntity>>

    @Query("SELECT * FROM purchased_items ORDER BY date DESC, updatedAt DESC")
    suspend fun getAll(): List<PurchasedItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PurchasedItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PurchasedItemEntity>)

    @Query("DELETE FROM purchased_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM purchased_items")
    suspend fun clearAll()
}

@Dao
interface AutoTrackRuleDao {
    @Query("SELECT * FROM auto_track_rules ORDER BY appName ASC")
    fun observeAll(): Flow<List<AutoTrackRuleEntity>>

    @Query("SELECT * FROM auto_track_rules ORDER BY appName ASC")
    suspend fun getAll(): List<AutoTrackRuleEntity>

    @Query("SELECT * FROM auto_track_rules WHERE packageName = :packageName AND isEnabled = 1 LIMIT 1")
    suspend fun getEnabledRule(packageName: String): AutoTrackRuleEntity?

    @Query("SELECT * FROM auto_track_rules WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): AutoTrackRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AutoTrackRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<AutoTrackRuleEntity>)

    @Query("DELETE FROM auto_track_rules")
    suspend fun clearAll()
}
