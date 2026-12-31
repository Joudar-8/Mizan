package com.mizan.finance.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.Locale

@Dao
interface FinanceDao {
    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, id DESC") fun observeTransactions(): Flow<List<FinanceTransaction>>
    @Query("SELECT * FROM transactions WHERE id = :id") suspend fun getTransaction(id: Long): FinanceTransaction?
    @Insert suspend fun insertTransaction(item: FinanceTransaction): Long
    @Update suspend fun updateTransaction(item: FinanceTransaction)
    @Delete suspend fun deleteTransactionRow(item: FinanceTransaction)
    @Query("DELETE FROM transactions WHERE id IN (:ids)") suspend fun deleteTransactionRows(ids: List<Long>): Int
    @Query("UPDATE bank_imported_transactions SET importStatus = 'PENDING', financeTransactionId = NULL WHERE financeTransactionId IN (:ids)")
    suspend fun unlinkDeletedLedgerTransactions(ids: List<Long>)

    @Transaction
    suspend fun deleteTransaction(item: FinanceTransaction) {
        unlinkDeletedLedgerTransactions(listOf(item.id))
        deleteTransactionRow(item)
    }

    @Transaction
    suspend fun deleteTransactions(ids: List<Long>): Int {
        if (ids.isEmpty()) return 0
        unlinkDeletedLedgerTransactions(ids)
        return deleteTransactionRows(ids)
    }
    @Query("UPDATE transactions SET category = :category WHERE type = 'INCOME' AND LOWER(TRIM(description)) = LOWER(TRIM(:merchant))") suspend fun updateIncomeCategoryForMerchant(merchant: String, category: String): Int

    @Query("SELECT * FROM categories WHERE type = :type AND isArchived = 0 ORDER BY name COLLATE NOCASE")
    fun observeCategories(type: String): Flow<List<CategoryEntity>>    @Query("SELECT * FROM categories WHERE type = :type AND isArchived = 1 ORDER BY name COLLATE NOCASE")
    fun observeArchivedCategories(type: String): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM categories ORDER BY type, name COLLATE NOCASE")
    suspend fun backupCategories(): List<CategoryEntity>
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(item: CategoryEntity): Long
    @Update
    suspend fun updateCategory(item: CategoryEntity)
    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategory(id: Long): CategoryEntity?
    @Query("SELECT * FROM categories WHERE type = :type AND normalizedName = :normalizedName LIMIT 1")
    suspend fun findCategory(type: String, normalizedName: String): CategoryEntity?
    @Transaction
    suspend fun renameCategoryAndTransactions(id: Long, newName: String, normalizedName: String): Boolean {
        val category = getCategory(id) ?: return false
        val duplicate = findCategory(category.type, normalizedName)
        if (duplicate != null && duplicate.id != id) return false
        renameTransactionsCategory(category.type, category.name, newName)
        updateCategory(category.copy(name = newName, normalizedName = normalizedName))
        return true
    }
    @Query("SELECT COUNT(*) FROM transactions WHERE type = :type AND category = :name")
    suspend fun countTransactionsUsingCategory(type: String, name: String): Int
    @Query("UPDATE transactions SET category = :newName WHERE type = :type AND category = :oldName")
    suspend fun renameTransactionsCategory(type: String, oldName: String, newName: String): Int
    @Query("DELETE FROM categories")
    suspend fun clearCategories()
    @Query("SELECT * FROM bank_connections ORDER BY createdAt DESC") fun observeBankConnections(): Flow<List<BankConnectionEntity>>
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBankConnection(item: BankConnectionEntity): Long
    @Update suspend fun updateBankConnection(item: BankConnectionEntity)
    @Delete suspend fun deleteBankConnection(item: BankConnectionEntity)
    @Query("SELECT * FROM bank_connections WHERE id = :id LIMIT 1") suspend fun getBankConnection(id: Long): BankConnectionEntity?
    @Query("SELECT * FROM bank_connections WHERE providerId = :providerId AND institutionId = :institutionId LIMIT 1") suspend fun findBankConnection(providerId: String, institutionId: String): BankConnectionEntity?
    @Query("""
        SELECT EXISTS(
            SELECT 1
            FROM bank_imported_transactions imported
            INNER JOIN bank_connections connection ON connection.id = imported.bankConnectionId
            WHERE connection.providerId = 'fio'
              AND imported.providerTransactionId = :providerTransactionId
        )
    """)
    suspend fun hasFioMovement(providerTransactionId: String): Boolean

    @Transaction
    suspend fun insertFioMovementIfNew(item: BankImportedTransactionEntity): Boolean {
        if (hasFioMovement(item.providerTransactionId)) return false
        return insertBankImportedTransaction(item) != -1L
    }
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertBankImportedTransaction(item: BankImportedTransactionEntity): Long
    @Query("SELECT * FROM bank_imported_transactions WHERE id = :id LIMIT 1") suspend fun getBankImportedTransaction(id: Long): BankImportedTransactionEntity?
    @Query("SELECT COUNT(*) FROM bank_imported_transactions WHERE bankConnectionId = :connectionId") suspend fun countBankImportedTransactions(connectionId: Long): Int
    @Query("SELECT bank_imported_transactions.*, bank_connections.institutionName FROM bank_imported_transactions INNER JOIN bank_connections ON bank_connections.id = bank_imported_transactions.bankConnectionId WHERE bank_imported_transactions.importStatus = 'PENDING' ORDER BY bank_imported_transactions.bookingDateMillis DESC")
    fun observeAllPendingBankTransactions(): Flow<List<BankReviewItem>>
    @Query("SELECT * FROM bank_imported_transactions WHERE bankConnectionId = :connectionId AND importStatus = 'PENDING' ORDER BY bookingDateMillis DESC")
    fun observePendingBankTransactions(connectionId: Long): Flow<List<BankImportedTransactionEntity>>
    @Query("UPDATE bank_imported_transactions SET importStatus = :status, financeTransactionId = :financeTransactionId WHERE id = :id")
    suspend fun updateBankImportStatus(id: Long, status: String, financeTransactionId: Long?)

    @Transaction
    suspend fun commitStagedBankTransaction(stagedId: Long): Long? {
        val staged = getBankImportedTransaction(stagedId) ?: return null
        if (staged.importStatus != "PENDING") return null
        val financeId = insertTransaction(FinanceTransaction(
            type = staged.direction, amount = staged.amount, currency = staged.currency,
            category = "غير مصنف", dateMillis = staged.bookingDateMillis,
            description = staged.description, notes = "مستوردة من اتصال مصرفي"
        ))
        updateBankImportStatus(staged.id, "IMPORTED", financeId)
        return financeId
    }

    @Query("SELECT * FROM transactions ORDER BY id") suspend fun backupTransactions(): List<FinanceTransaction>
    @Query("SELECT * FROM budgets ORDER BY yearMonth, currency") suspend fun backupBudgets(): List<MonthlyBudget>
    @Query("SELECT * FROM settings ORDER BY `key`") suspend fun backupSettings(): List<AppSetting>
    @Query("SELECT * FROM bank_connections ORDER BY id") suspend fun backupBankConnections(): List<BankConnectionEntity>
    @Query("SELECT * FROM bank_imported_transactions ORDER BY id") suspend fun backupBankImportedTransactions(): List<BankImportedTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBackupTransactions(items: List<FinanceTransaction>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBackupBudgets(items: List<MonthlyBudget>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBackupSettings(items: List<AppSetting>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBackupBankConnections(items: List<BankConnectionEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBackupBankImportedTransactions(items: List<BankImportedTransactionEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBackupCategories(items: List<CategoryEntity>)

    @Query("DELETE FROM bank_imported_transactions") suspend fun clearBackupBankImportedTransactions()
    @Query("DELETE FROM bank_connections") suspend fun clearBackupBankConnections()
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM budgets") suspend fun clearBudgets()
    @Query("DELETE FROM settings") suspend fun clearSettings()

    @Transaction
    suspend fun createBackupSnapshot(): FinanceBackupSnapshot = FinanceBackupSnapshot(
        backupTransactions(), backupBudgets(), backupSettings(),
        backupBankConnections(), backupBankImportedTransactions(), backupCategories()
    )

    @Transaction
    suspend fun restoreBackupSnapshot(snapshot: FinanceBackupSnapshot) {
        clearBackupBankImportedTransactions()
        clearBackupBankConnections()
        clearTransactions()
        clearBudgets()
        clearSettings()
        clearCategories()
        if (snapshot.transactions.isNotEmpty()) insertBackupTransactions(snapshot.transactions)
        if (snapshot.budgets.isNotEmpty()) insertBackupBudgets(snapshot.budgets)
        if (snapshot.settings.isNotEmpty()) insertBackupSettings(snapshot.settings)
        if (snapshot.bankConnections.isNotEmpty()) insertBackupBankConnections(snapshot.bankConnections)
        if (snapshot.bankImportedTransactions.isNotEmpty()) insertBackupBankImportedTransactions(snapshot.bankImportedTransactions)
        if (snapshot.categories.isNotEmpty()) {
            insertBackupCategories(snapshot.categories)
        } else {
            // Backward compatibility: older backup files did not contain category records.
            val defaults = listOf(
                "INCOME" to listOf("راتب", "عمل تجاري", "عمل حر", "استثمار", "هدية", "غير مصنف", "أخرى"),
                "EXPENSE" to listOf("طعام", "مواصلات", "سكن", "تسوق", "صحة", "ترفيه", "تعليم", "فواتير", "غير مصنف", "أخرى")
            )
            val restoredCategories = defaults.flatMap { (type, names) ->
                names.map { name -> CategoryEntity(type = type, name = name, normalizedName = name.lowercase(Locale.ROOT)) }
            } + snapshot.transactions.map { transaction ->
                val name = transaction.category.trim()
                CategoryEntity(type = transaction.type, name = name, normalizedName = name.lowercase(Locale.ROOT))
            }.filter { it.name.isNotEmpty() && it.type in setOf("INCOME", "EXPENSE") }
            restoredCategories.distinctBy { it.type to it.normalizedName }.forEach { insertCategory(it) }
        }
    }

    @Query("SELECT * FROM budgets WHERE yearMonth = :month AND currency = :currency LIMIT 1") suspend fun getBudget(month: String, currency: String): MonthlyBudget?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBudget(budget: MonthlyBudget)
    @Query("SELECT * FROM settings WHERE `key` = :key LIMIT 1") suspend fun getSetting(key: String): AppSetting?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSetting(setting: AppSetting)
}
