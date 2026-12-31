package com.mizan.finance.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FinanceTransaction::class,
        MonthlyBudget::class,
        AppSetting::class,
        BankConnectionEntity::class,
        BankImportedTransactionEntity::class,
        CategoryEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class MizanDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile private var INSTANCE: MizanDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS bank_connections (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        providerId TEXT NOT NULL,
                        institutionId TEXT NOT NULL,
                        institutionName TEXT NOT NULL,
                        accountReference TEXT NOT NULL,
                        accountName TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        connectionStatus TEXT NOT NULL,
                        consentExpiresAt INTEGER,
                        lastSyncedAt INTEGER,
                        createdAt INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS bank_imported_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        bankConnectionId INTEGER NOT NULL,
                        providerTransactionId TEXT NOT NULL,
                        amount TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        direction TEXT NOT NULL,
                        description TEXT NOT NULL,
                        bookingDateMillis INTEGER NOT NULL,
                        importStatus TEXT NOT NULL,
                        financeTransactionId INTEGER,
                        FOREIGN KEY(bankConnectionId) REFERENCES bank_connections(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bank_imported_transactions_bankConnectionId_providerTransactionId ON bank_imported_transactions(bankConnectionId, providerTransactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_imported_transactions_bankConnectionId_bookingDateMillis ON bank_imported_transactions(bankConnectionId, bookingDateMillis)")
            }
        }


        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        type TEXT NOT NULL,
                        name TEXT NOT NULL,
                        normalizedName TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        isArchived INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_categories_type_normalizedName ON categories(type, normalizedName)")
                seedCategories(db)
            }
        }

        private fun seedCategories(db: SupportSQLiteDatabase) {
            val defaults = listOf(
                "INCOME" to listOf("راتب", "عمل تجاري", "عمل حر", "استثمار", "هدية", "غير مصنف", "أخرى"),
                "EXPENSE" to listOf("طعام", "مواصلات", "سكن", "تسوق", "صحة", "ترفيه", "تعليم", "فواتير", "غير مصنف", "أخرى")
            )
            defaults.forEach { (type, names) ->
                names.forEach { name ->
                    val escaped = name.replace("'", "''")
                    db.execSQL("INSERT OR IGNORE INTO categories(type, name, normalizedName, createdAt, isArchived) VALUES('$type', '$escaped', '$escaped', 0, 0)")
                }
            }
            db.execSQL("""
                INSERT OR IGNORE INTO categories(type, name, normalizedName, createdAt, isArchived)
                SELECT type, TRIM(category), LOWER(TRIM(category)), 0, 0
                FROM transactions
                WHERE type IN ('INCOME', 'EXPENSE') AND TRIM(category) <> ''
            """.trimIndent())
        }

        fun get(context: Context): MizanDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                MizanDatabase::class.java,
                "mizan.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        seedCategories(db)
                    }
                }).build().also { INSTANCE = it }
        }
    }
}
