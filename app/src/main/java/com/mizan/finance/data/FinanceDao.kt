package com.mizan.finance.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceDao {
    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC, id DESC") fun observeTransactions(): Flow<List<FinanceTransaction>>
    @Query("SELECT * FROM transactions WHERE id = :id") suspend fun getTransaction(id: Long): FinanceTransaction?
    @Insert suspend fun insertTransaction(item: FinanceTransaction): Long
    @Update suspend fun updateTransaction(item: FinanceTransaction)
    @Delete suspend fun deleteTransaction(item: FinanceTransaction)
    @Query("UPDATE transactions SET category = :category WHERE type = 'INCOME' AND LOWER(TRIM(description)) = LOWER(TRIM(:merchant))") suspend fun updateIncomeCategoryForMerchant(merchant: String, category: String): Int
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("SELECT * FROM budgets WHERE yearMonth = :month AND currency = :currency LIMIT 1") suspend fun getBudget(month: String, currency: String): MonthlyBudget?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBudget(budget: MonthlyBudget)
    @Query("SELECT * FROM settings WHERE `key` = :key LIMIT 1") suspend fun getSetting(key: String): AppSetting?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSetting(setting: AppSetting)
}
