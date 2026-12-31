package com.mizan.finance.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BankImportDaoTest {
    private lateinit var database: MizanDatabase
    private lateinit var dao: FinanceDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MizanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.financeDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun duplicateProviderTransactionIsIgnored() {
        val connectionId = kotlinx.coroutines.runBlocking {
            dao.insertBankConnection(
                BankConnectionEntity(
                    providerId = "fio",
                    institutionId = "fio-sk",
                    institutionName = "Fio banka",
                    accountReference = "••••1234",
                    accountName = "Main account",
                    currency = "EUR"
                )
            )
        }
        val row = BankImportedTransactionEntity(
            bankConnectionId = connectionId,
            providerTransactionId = "provider-tx-001",
            amount = "12.50",
            currency = "EUR",
            direction = "EXPENSE",
            description = "Test payment",
            bookingDateMillis = 1_735_689_600_000
        )

        kotlinx.coroutines.runBlocking {
            assertNotEquals(-1L, dao.insertBankImportedTransaction(row))
            assertEquals(-1L, dao.insertBankImportedTransaction(row))
            assertEquals(1, dao.countBankImportedTransactions(connectionId))
        }
    }

    @Test
    fun sameFioMovementIsNotImportedAgainThroughOtherSource() = kotlinx.coroutines.runBlocking {
        val csvConnectionId = dao.insertBankConnection(
            BankConnectionEntity(
                providerId = "fio",
                institutionId = "fio-csv",
                institutionName = "Fio banka",
                accountReference = "CSV statement",
                accountName = "CSV import",
                currency = "EUR"
            )
        )
        val apiConnectionId = dao.insertBankConnection(
            BankConnectionEntity(
                providerId = "fio",
                institutionId = "fio-api-primary",
                institutionName = "Fio banka",
                accountReference = "••••1234",
                accountName = "Fio API account",
                currency = "EUR"
            )
        )
        val csvRow = BankImportedTransactionEntity(
            bankConnectionId = csvConnectionId,
            providerTransactionId = "fio-global-movement-123",
            amount = "18.75",
            currency = "EUR",
            direction = "EXPENSE",
            description = "Card purchase",
            bookingDateMillis = 1_735_689_600_000
        )
        val apiRow = csvRow.copy(bankConnectionId = apiConnectionId)

        assertEquals(true, dao.insertFioMovementIfNew(csvRow))
        assertEquals(false, dao.insertFioMovementIfNew(apiRow))
        assertEquals(1, dao.countBankImportedTransactions(csvConnectionId))
        assertEquals(0, dao.countBankImportedTransactions(apiConnectionId))
    }

    @Test
    fun bulkDeleteRemovesOnlySelectedTransactions() = kotlinx.coroutines.runBlocking {
        val firstIncomeId = dao.insertTransaction(
            FinanceTransaction(
                type = "INCOME",
                amount = "100.00",
                currency = "EUR",
                category = "Salary",
                dateMillis = 1_735_689_600_000,
                description = "Employer"
            )
        )
        val expenseId = dao.insertTransaction(
            FinanceTransaction(
                type = "EXPENSE",
                amount = "15.00",
                currency = "EUR",
                category = "Food",
                dateMillis = 1_735_689_600_001,
                description = "Lunch"
            )
        )
        val secondIncomeId = dao.insertTransaction(
            FinanceTransaction(
                type = "INCOME",
                amount = "20.00",
                currency = "EUR",
                category = "Other",
                dateMillis = 1_735_689_600_002,
                description = "Refund"
            )
        )

        assertEquals(2, dao.deleteTransactions(listOf(firstIncomeId, secondIncomeId, firstIncomeId)))
        assertNull(dao.getTransaction(firstIncomeId))
        assertNull(dao.getTransaction(secondIncomeId))
        assertNotNull(dao.getTransaction(expenseId))
    }

    @Test
    fun stagedTransactionCanBeCommittedOnlyOnce() = kotlinx.coroutines.runBlocking {
        val connectionId = dao.insertBankConnection(
            BankConnectionEntity(
                providerId = "revolut",
                institutionId = "revolut-eea",
                institutionName = "Revolut",
                accountReference = "••••5678",
                accountName = "Everyday",
                currency = "EUR"
            )
        )
        val stagedId = dao.insertBankImportedTransaction(
            BankImportedTransactionEntity(
                bankConnectionId = connectionId,
                providerTransactionId = "revolut-tx-001",
                amount = "25.00",
                currency = "EUR",
                direction = "INCOME",
                description = "Salary",
                bookingDateMillis = 1_735_689_600_000
            )
        )

        val financeId = dao.commitStagedBankTransaction(stagedId)
        assertNotNull(financeId)
        assertNull(dao.commitStagedBankTransaction(stagedId))
        assertNotNull(dao.getTransaction(financeId!!))
        assertEquals("IMPORTED", dao.getBankImportedTransaction(stagedId)?.importStatus)
    }
    @Test
    fun deletingImportedLedgerTransactionKeepsBackupValidAndAllowsReviewAgain() = kotlinx.coroutines.runBlocking {
        val connectionId = dao.insertBankConnection(
            BankConnectionEntity(
                providerId = "fio",
                institutionId = "fio-sk",
                institutionName = "Fio banka",
                accountReference = "CSV statement",
                accountName = "Imported account",
                currency = "EUR"
            )
        )
        val stagedId = dao.insertBankImportedTransaction(
            BankImportedTransactionEntity(
                bankConnectionId = connectionId,
                providerTransactionId = "fio-delete-regression-001",
                amount = "42.00",
                currency = "EUR",
                direction = "EXPENSE",
                description = "Test imported payment",
                bookingDateMillis = 1_735_689_600_000
            )
        )
        val financeId = dao.commitStagedBankTransaction(stagedId)!!
        val ledgerRow = dao.getTransaction(financeId)!!
        dao.deleteTransaction(ledgerRow)

        val stagedAfterDelete = dao.getBankImportedTransaction(stagedId)!!
        assertEquals("PENDING", stagedAfterDelete.importStatus)
        assertNull(stagedAfterDelete.financeTransactionId)
        assertNull(dao.getTransaction(financeId))

        val backupJson = FinanceBackupCodec.encode(dao.createBackupSnapshot())
        assertNotNull(FinanceBackupCodec.decode(backupJson))
    }

    @Test
    fun renamingCategoryUpdatesOnlyTransactionsOfItsType() = kotlinx.coroutines.runBlocking {
        val categoryId = dao.insertCategory(CategoryEntity(type = "INCOME", name = "Salary", normalizedName = "salary"))
        val incomeId = dao.insertTransaction(FinanceTransaction(type = "INCOME", amount = "100.00", currency = "EUR", category = "Salary", dateMillis = 1_735_689_600_000, description = "Employer"))
        val expenseId = dao.insertTransaction(FinanceTransaction(type = "EXPENSE", amount = "30.00", currency = "EUR", category = "Salary", dateMillis = 1_735_689_600_001, description = "Refunded purchase"))

        assertEquals(true, dao.renameCategoryAndTransactions(categoryId, "Employment", "employment"))
        assertEquals("Employment", dao.getTransaction(incomeId)?.category)
        assertEquals("Salary", dao.getTransaction(expenseId)?.category)
        assertEquals("Employment", dao.getCategory(categoryId)?.name)
    }

    @Test
    fun categoryRenameRejectsDuplicateNameWithoutChangingTransactions() = kotlinx.coroutines.runBlocking {
        val firstId = dao.insertCategory(CategoryEntity(type = "EXPENSE", name = "Food", normalizedName = "food"))
        dao.insertCategory(CategoryEntity(type = "EXPENSE", name = "Groceries", normalizedName = "groceries"))
        val transactionId = dao.insertTransaction(FinanceTransaction(type = "EXPENSE", amount = "12.00", currency = "EUR", category = "Food", dateMillis = 1_735_689_600_000, description = "Lunch"))

        assertEquals(false, dao.renameCategoryAndTransactions(firstId, "Groceries", "groceries"))
        assertEquals("Food", dao.getTransaction(transactionId)?.category)
        assertEquals("Food", dao.getCategory(firstId)?.name)
    }
    @Test
    fun restoringLegacyBackupRebuildsCategoriesAndRemovesStaleOnes() = kotlinx.coroutines.runBlocking {
        dao.insertCategory(CategoryEntity(type = "EXPENSE", name = "Stale category", normalizedName = "stale category"))
        val legacySnapshot = FinanceBackupSnapshot(
            transactions = listOf(
                FinanceTransaction(
                    type = "INCOME",
                    amount = "100.00",
                    currency = "EUR",
                    category = "Salary",
                    dateMillis = 1_735_689_600_000,
                    description = "Employer"
                )
            ),
            budgets = emptyList(),
            settings = emptyList(),
            bankConnections = emptyList(),
            bankImportedTransactions = emptyList(),
            categories = emptyList()
        )

        dao.restoreBackupSnapshot(legacySnapshot)

        val incomeNames = dao.observeCategories("INCOME").first().map { it.name }
        val expenseNames = dao.observeCategories("EXPENSE").first().map { it.name }
        assertFalse("Legacy category should be rebuilt from transactions", incomeNames.isEmpty())
        assertEquals(true, incomeNames.contains("Salary"))
        assertEquals(true, incomeNames.contains("راتب"))
        assertEquals(false, expenseNames.contains("Stale category"))
        assertEquals(true, expenseNames.contains("طعام"))
    }

    @Test
    fun archivedCategoryCanBeRestoredToActiveList() = kotlinx.coroutines.runBlocking {
        val id = dao.insertCategory(CategoryEntity(type = "EXPENSE", name = "Travel", normalizedName = "travel"))
        val category = dao.getCategory(id)!!
        dao.updateCategory(category.copy(isArchived = true))
        assertEquals(listOf(id), dao.observeArchivedCategories("EXPENSE").first().map { it.id })
        dao.updateCategory(category.copy(isArchived = false))
        assertEquals(listOf(id), dao.observeCategories("EXPENSE").first().map { it.id })
        assertEquals(emptyList<Long>(), dao.observeArchivedCategories("EXPENSE").first().map { it.id })
    }
}
