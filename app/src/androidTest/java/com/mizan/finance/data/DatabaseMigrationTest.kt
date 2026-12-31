package com.mizan.finance.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Builds a real version-1 Room database, then opens it with the current database
 * and verifies that the 1 -> 2 migration preserves user data.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseMigrationTest {
    @Test
    fun migrationFromVersionOnePreservesTransactionsBudgetsAndSettings() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "mizan-migration-test.db"
        context.deleteDatabase(databaseName)

        val oldDb = Room.databaseBuilder(context, LegacyMizanDatabase::class.java, databaseName)
            .allowMainThreadQueries()
            .build()

        val transactionId = oldDb.dao().insertTransaction(
            FinanceTransaction(
                type = "INCOME",
                amount = "1500.00",
                currency = "EUR",
                category = "Salary",
                dateMillis = 1_735_689_600_000,
                description = "Legacy salary",
                notes = "Keep this record"
            )
        )
        oldDb.dao().putBudget(MonthlyBudget("2026-12", "900.00", "EUR"))
        oldDb.dao().putSetting(AppSetting("primary_currency", "EUR"))
        oldDb.close()

        val migratedDb = Room.databaseBuilder(context, MizanDatabase::class.java, databaseName)
            .addMigrations(MizanDatabase.MIGRATION_1_2, MizanDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = migratedDb.financeDao()
            val transaction = dao.getTransaction(transactionId)
            assertNotNull(transaction)
            assertEquals("Legacy salary", transaction?.description)
            assertEquals("Keep this record", transaction?.notes)
            assertEquals("900.00", dao.getBudget("2026-12", "EUR")?.amount)
            assertEquals("EUR", dao.getSetting("primary_currency")?.value)
            val migratedCategories = dao.backupCategories()
            assertEquals(true, migratedCategories.any { it.type == "INCOME" && it.name == "Salary" })
            assertEquals(true, migratedCategories.any { it.type == "EXPENSE" && it.name == "طعام" })

            // New tables must be usable after migration as well.
            val connectionId = dao.insertBankConnection(
                BankConnectionEntity(
                    providerId = "fio",
                    institutionId = "fio-sk",
                    institutionName = "Fio banka",
                    accountReference = "••••1234",
                    accountName = "Main",
                    currency = "EUR"
                )
            )
            assertNotNull(dao.getBankConnection(connectionId))
        } finally {
            migratedDb.close()
            context.deleteDatabase(databaseName)
        }
    }
}

@Dao
private interface LegacyFinanceDao {
    @Insert
    suspend fun insertTransaction(item: FinanceTransaction): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putBudget(item: MonthlyBudget)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSetting(item: AppSetting)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransaction(id: Long): FinanceTransaction?
}

@Database(
    entities = [FinanceTransaction::class, MonthlyBudget::class, AppSetting::class],
    version = 1,
    exportSchema = false
)
private abstract class LegacyMizanDatabase : RoomDatabase() {
    abstract fun dao(): LegacyFinanceDao
}
