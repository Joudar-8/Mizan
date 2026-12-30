package com.mizan.finance.domain

import com.mizan.finance.data.*
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class FinanceRepository(private val dao: FinanceDao) {
    val transactions: Flow<List<FinanceTransaction>> = dao.observeTransactions()
    suspend fun add(item: FinanceTransaction) { require(item.amount.toBigDecimalOrNull()?.let { it > BigDecimal.ZERO } == true) { "أدخل مبلغاً صحيحاً أكبر من صفر" }; dao.insertTransaction(item) }
    suspend fun update(item: FinanceTransaction) { require(item.amount.toBigDecimalOrNull()?.let { it > BigDecimal.ZERO } == true); dao.updateTransaction(item) }
    suspend fun delete(item: FinanceTransaction) = dao.deleteTransaction(item)
    suspend fun updateIncomeCategoryForMerchant(merchant: String, category: String): Int {
        require(merchant.isNotBlank()) { "اسم التاجر مطلوب" }
        require(category.isNotBlank()) { "التصنيف مطلوب" }
        return dao.updateIncomeCategoryForMerchant(merchant.trim(), category.trim())
    }
    suspend fun setBudget(month: String, amount: String, currency: String) {
        require(amount.toBigDecimalOrNull()?.let { it >= BigDecimal.ZERO } == true) { "قيمة الميزانية غير صحيحة" }
        dao.putBudget(MonthlyBudget(month, amount, currency))
    }
    suspend fun budget(month: String, currency: String) = dao.getBudget(month, currency)
    suspend fun primaryCurrency(): String = dao.getSetting("primary_currency")?.value ?: "EUR"
    suspend fun setPrimaryCurrency(code: String) = dao.putSetting(AppSetting("primary_currency", code))
    suspend fun setRate(from: String, to: String, rate: String) {
        require(rate.toBigDecimalOrNull()?.let { it > BigDecimal.ZERO } == true) { "سعر الصرف يجب أن يكون أكبر من صفر" }
        dao.putSetting(AppSetting("rate_${from}_$to", rate))
    }
    suspend fun rate(from: String, to: String): BigDecimal {
        if (from == to) return BigDecimal.ONE
        return dao.getSetting("rate_${from}_$to")?.value?.toBigDecimalOrNull()
            ?: throw IllegalStateException("لا يوجد سعر صرف محفوظ من $from إلى $to")
    }
    fun monthKey(millis: Long = System.currentTimeMillis()): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM"))
}
