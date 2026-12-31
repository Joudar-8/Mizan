package com.mizan.finance.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinanceBackupTest {
    private lateinit var database: MizanDatabase
    private lateinit var dao: FinanceDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MizanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.financeDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun backupCodecRoundTripsAllSupportedData() {
        val transaction = FinanceTransaction(
            id = 101, type = "EXPENSE", amount = "12.50", currency = "EUR",
            category = "Food", dateMillis = 1_735_689_600_000,
            description = "Lunch", notes = "With colleague", exchangeRateToPrimary = "1.0"
        )
        val connection = BankConnectionEntity(
            id = 201, providerId = "fio", institutionId = "fio-csv",
            institutionName = "Fio banka", accountReference = "CSV statement",
            accountName = "Main", currency = "EUR", connectionStatus = "STATEMENT_IMPORT"
        )
        val staged = BankImportedTransactionEntity(
            id = 301, bankConnectionId = 201, providerTransactionId = "fio-row-1",
            amount = "12.50", currency = "EUR", direction = "EXPENSE",
            description = "Lunch", bookingDateMillis = 1_735_689_600_000,
            importStatus = "IMPORTED", financeTransactionId = 101
        )
        val snapshot = FinanceBackupSnapshot(
            transactions = listOf(transaction),
            budgets = listOf(MonthlyBudget("2026-12", "500.00", "EUR")),
            settings = listOf(AppSetting("primary_currency", "EUR")),
            bankConnections = listOf(connection),
            bankImportedTransactions = listOf(staged),
            categories = listOf(CategoryEntity(
                id = 401, type = "EXPENSE", name = "Food", normalizedName = "food",
                createdAt = 1_735_689_600_000, isArchived = false
            ))
        )

        val decoded = FinanceBackupCodec.decode(FinanceBackupCodec.encode(snapshot))
        assertEquals(snapshot, decoded)
    }

    @Test
    fun codecRejectsInvalidAmountsAndBrokenBankReferences() {
        val snapshot = FinanceBackupSnapshot(
            transactions = listOf(FinanceTransaction(
                id = 101, type = "EXPENSE", amount = "12.50", currency = "EUR",
                category = "Food", dateMillis = 1_735_689_600_000
            )),
            budgets = emptyList(),
            settings = emptyList(),
            bankConnections = emptyList(),
            bankImportedTransactions = emptyList()
        )
        val valid = FinanceBackupCodec.encode(snapshot)
        val invalidAmount = valid.replaceFirst("\"amount\": \"12.50\"", "\"amount\": \"-12.50\"")
        assertThrows(IllegalArgumentException::class.java) {
            FinanceBackupCodec.decode(invalidAmount)
        }

        val connection = BankConnectionEntity(
            id = 201, providerId = "fio", institutionId = "fio-csv",
            institutionName = "Fio banka", accountReference = "CSV statement",
            accountName = "Main", currency = "EUR", connectionStatus = "STATEMENT_IMPORT"
        )
        val staged = BankImportedTransactionEntity(
            id = 301, bankConnectionId = 201, providerTransactionId = "fio-row-2",
            amount = "8.00", currency = "EUR", direction = "EXPENSE",
            description = "Coffee", bookingDateMillis = 1_735_689_600_000,
            importStatus = "PENDING", financeTransactionId = null
        )
        val withBankReference = snapshot.copy(
            bankConnections = listOf(connection),
            bankImportedTransactions = listOf(staged),
            categories = listOf(CategoryEntity(
                id = 401, type = "EXPENSE", name = "Food", normalizedName = "food",
                createdAt = 1_735_689_600_000, isArchived = false
            ))
        )
        val brokenReference = FinanceBackupCodec.encode(withBankReference)
            .replaceFirst("\"bankConnectionId\": 201", "\"bankConnectionId\": 999")
        assertThrows(IllegalArgumentException::class.java) {
            FinanceBackupCodec.decode(brokenReference)
        }
    }

    @Test
    fun restoreReplacesDataAndPreservesBankTransactionLinks() = runBlocking {
        dao.insertTransaction(FinanceTransaction(
            type = "INCOME", amount = "99.00", currency = "EUR",
            category = "Old", dateMillis = 1L
        ))
        dao.putBudget(MonthlyBudget("2026-11", "100.00", "EUR"))
        dao.putSetting(AppSetting("primary_currency", "USD"))

        val transaction = FinanceTransaction(
            id = 101, type = "EXPENSE", amount = "12.50", currency = "EUR",
            category = "Food", dateMillis = 1_735_689_600_000
        )
        val connection = BankConnectionEntity(
            id = 201, providerId = "fio", institutionId = "fio-csv",
            institutionName = "Fio banka", accountReference = "CSV statement",
            accountName = "Main", currency = "EUR", connectionStatus = "STATEMENT_IMPORT"
        )
        val staged = BankImportedTransactionEntity(
            id = 301, bankConnectionId = 201, providerTransactionId = "fio-row-1",
            amount = "12.50", currency = "EUR", direction = "EXPENSE",
            description = "Lunch", bookingDateMillis = 1_735_689_600_000,
            importStatus = "IMPORTED", financeTransactionId = 101
        )
        val replacement = FinanceBackupSnapshot(
            transactions = listOf(transaction),
            budgets = listOf(MonthlyBudget("2026-12", "500.00", "EUR")),
            settings = listOf(AppSetting("primary_currency", "EUR")),
            bankConnections = listOf(connection),
            bankImportedTransactions = listOf(staged)
        )

        dao.restoreBackupSnapshot(replacement)

        val restored = dao.createBackupSnapshot()
        assertEquals(replacement.transactions, restored.transactions)
        assertEquals(replacement.budgets, restored.budgets)
        assertEquals(replacement.settings, restored.settings)
        assertEquals(replacement.bankConnections, restored.bankConnections)
        assertEquals(replacement.bankImportedTransactions, restored.bankImportedTransactions)

        // Legacy backups have no category records. Restore must rebuild defaults
        // and preserve categories referenced by restored transactions.
        assertTrue(restored.categories.any { it.type == "EXPENSE" && it.name == "Food" })
        assertTrue(restored.categories.any { it.type == "INCOME" && it.name == "راتب" })
        assertTrue(restored.categories.any { it.type == "EXPENSE" && it.name == "طعام" })
        assertFalse(restored.categories.any { it.name == "Old" })
    }
}
