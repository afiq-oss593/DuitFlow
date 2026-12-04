package com.duitflow.pro.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AccountEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        GoalEntity::class,
        CommitmentEntity::class,
        PurchasedItemEntity::class,
        AutoTrackRuleEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DuitFlowDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun goalDao(): GoalDao
    abstract fun commitmentDao(): CommitmentDao
    abstract fun purchasedItemDao(): PurchasedItemDao
    abstract fun autoTrackRuleDao(): AutoTrackRuleDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `auto_track_rules` (
                        `packageName` TEXT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `targetAccountId` TEXT,
                        `targetAccountName` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`packageName`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): DuitFlowDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                DuitFlowDatabase::class.java,
                "duitflow_pro.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
