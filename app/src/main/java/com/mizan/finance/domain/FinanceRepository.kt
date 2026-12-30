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
    val bankConnections: Flow<List<BankConnectionEntity>> = dao.observeBankConnections()

    suspend fun addBankConnection(connection: BankConnectionEntity): Long {
        require(connection.providerId in setOf("fio", "revolut", "salt_edge")) { "مزود البنك غير مدعوم" }
        require(connection.institutionName.isNotBlank()) { "اسم البنك مطلوب" }
        require(connection.currency.isNotBlank()) { "عملة الحساب مطلوبة" }
        require(connection.accountReference.length <= 80) { "مرجع الحساب طويل جداً" }
        return dao.insertBankConnection(connection)
    }

    suspend fun stageBankTransaction(item: BankImportedTransactionEntity): Boolean {
        require(item.amount.toBigDecimalOrNull()?.let { it > BigDecimal.ZERO } == true) { "مبلغ العملية المصرفية غير صحيح" }
        require(item.direction in setOf("INCOME", "EXPENSE")) { "اتجاه العملية غير صحيح" }
        require(item.providerTransactionId.isNotBlank()) { "معرّف العملية المصرفية مطلوب لمنع التكرار" }
        require(dao.getBankConnection(item.bankConnectionId) != null) { "الحساب المصرفي غير موجود" }
        return dao.insertBankImportedTransaction(item) != -1L
    }

    suspend fun importStagedBankTransaction(stagedId: Long): Boolean {
        val staged = dao.getBankImportedTransaction(stagedId) ?: return false
        if (staged.importStatus != "PENDING") return false
        val financeId = dao.insertTransaction(
            FinanceTransaction(
                type = staged.direction,
                amount = staged.amount,
                currency = staged.currency,
                category = "غير مصنف",
                dateMillis = staged.bookingDateMillis,
                description = staged.description,
                notes = "مستوردة من اتصال مصرفي"
            )
        )
        dao.updateBankImportStatus(staged.id, "IMPORTED", financeId)
        return true
    }

    suspend fun ignoreStagedBankTransaction(stagedId: Long) {
        dao.updateBankImportStatus(stagedId, "IGNORED", null)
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
