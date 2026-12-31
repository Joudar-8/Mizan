package com.mizan.finance.domain

import com.mizan.finance.data.*
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class FinanceRepository(private val dao: FinanceDao) {
    val transactions: Flow<List<FinanceTransaction>> = dao.observeTransactions()
    fun categories(type: String): Flow<List<CategoryEntity>> {
        require(type in setOf("INCOME", "EXPENSE")) { "نوع التصنيف غير صحيح" }
        return dao.observeCategories(type)
    }    fun archivedCategories(type: String): Flow<List<CategoryEntity>> {
        require(type in setOf("INCOME", "EXPENSE")) { "نوع التصنيف غير صحيح" }
        return dao.observeArchivedCategories(type)
    }
    suspend fun addCategory(type: String, rawName: String): Long {
        require(type in setOf("INCOME", "EXPENSE")) { "نوع التصنيف غير صحيح" }
        val name = rawName.trim()
        require(name.isNotEmpty()) { "اسم التصنيف مطلوب" }
        require(name.length <= 40) { "اسم التصنيف طويل جداً (الحد 40 حرفاً)" }
        val normalized = name.lowercase(Locale.ROOT)
        require(dao.findCategory(type, normalized) == null) { "هذا التصنيف موجود بالفعل" }
        val id = dao.insertCategory(CategoryEntity(type = type, name = name, normalizedName = normalized))
        require(id != -1L) { "تعذر إضافة التصنيف لأنه موجود بالفعل" }
        return id
    }
    suspend fun renameCategory(id: Long, rawName: String) {
        val name = rawName.trim()
        require(name.isNotEmpty()) { "اسم التصنيف مطلوب" }
        require(name.length <= 40) { "اسم التصنيف طويل جداً (الحد 40 حرفاً)" }
        require(dao.renameCategoryAndTransactions(id, name, name.lowercase(Locale.ROOT))) {
            "التصنيف غير موجود أو يوجد تصنيف آخر بالاسم نفسه"
        }
    }
    suspend fun archiveCategory(id: Long) {
        val category = dao.getCategory(id) ?: throw IllegalArgumentException("التصنيف غير موجود")
        require(dao.countTransactionsUsingCategory(category.type, category.name) == 0) {
            "لا يمكن إخفاء تصنيف مستخدم في عمليات سابقة. غيّر تصنيف تلك العمليات أولاً."
        }
        dao.updateCategory(category.copy(isArchived = true))
    }    suspend fun restoreCategory(id: Long) {
        val category = dao.getCategory(id) ?: throw IllegalArgumentException("التصنيف غير موجود")
        dao.updateCategory(category.copy(isArchived = false))
    }
    suspend fun backupSnapshot(): FinanceBackupSnapshot = dao.createBackupSnapshot()
    suspend fun restoreBackup(snapshot: FinanceBackupSnapshot) { dao.restoreBackupSnapshot(snapshot) }
    suspend fun add(item: FinanceTransaction) {
        val amount = AmountParser.parse(item.amount)?.takeIf { it > BigDecimal.ZERO }
            ?: throw IllegalArgumentException("أدخل مبلغاً صحيحاً أكبر من صفر")
        dao.insertTransaction(item.copy(amount = amount.toPlainString()))
    }
    suspend fun update(item: FinanceTransaction) {
        val amount = AmountParser.parse(item.amount)?.takeIf { it > BigDecimal.ZERO }
            ?: throw IllegalArgumentException("أدخل مبلغاً صحيحاً أكبر من صفر")
        dao.updateTransaction(item.copy(amount = amount.toPlainString()))
    }
    suspend fun delete(item: FinanceTransaction) = dao.deleteTransaction(item)
    suspend fun deleteTransactions(ids: List<Long>): Int {
        require(ids.isNotEmpty()) { "اختر عملية واحدة على الأقل للحذف" }
        return dao.deleteTransactions(ids.distinct())
    }
    suspend fun updateIncomeCategoryForMerchant(merchant: String, category: String): Int {
        require(merchant.isNotBlank()) { "اسم التاجر مطلوب" }
        require(category.isNotBlank()) { "التصنيف مطلوب" }
        return dao.updateIncomeCategoryForMerchant(merchant.trim(), category.trim())
    }
    val bankConnections: Flow<List<BankConnectionEntity>> = dao.observeBankConnections()
    val pendingBankReviews: Flow<List<BankReviewItem>> = dao.observeAllPendingBankTransactions()

    suspend fun addBankConnection(connection: BankConnectionEntity): Long {
        require(connection.providerId in setOf("fio", "revolut", "salt_edge")) { "مزود البنك غير مدعوم" }
        require(connection.institutionName.isNotBlank()) { "اسم البنك مطلوب" }
        require(connection.currency.isNotBlank()) { "عملة الحساب مطلوبة" }
        require(connection.accountReference.length <= 80) { "مرجع الحساب طويل جداً" }
        return dao.insertBankConnection(connection)
    }


    suspend fun stageFioStatement(rows: List<ParsedFioTransaction>): Pair<Int, Int> =
        stageBankStatement("fio", "Fio banka", rows)

    suspend fun stageFioApiStatement(statement: FioApiStatement): Pair<Int, Int> {
        val institutionId = "fio-api-primary"
        val existing = dao.findBankConnection("fio", institutionId)
        val connectionId = if (existing == null) {
            dao.insertBankConnection(
                BankConnectionEntity(
                    providerId = "fio",
                    institutionId = institutionId,
                    institutionName = "Fio banka",
                    accountReference = statement.maskedAccountReference,
                    accountName = "Fio API account",
                    currency = statement.currency,
                    connectionStatus = "CONNECTED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
        } else {
            dao.updateBankConnection(
                existing.copy(
                    accountReference = statement.maskedAccountReference,
                    currency = statement.currency,
                    connectionStatus = "CONNECTED",
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            existing.id
        }
        var imported = 0
        var duplicates = 0
        statement.transactions.forEach { row ->
            if (stageBankTransaction(
                    BankImportedTransactionEntity(
                        bankConnectionId = connectionId,
                        providerTransactionId = row.providerTransactionId,
                        amount = row.amount,
                        currency = row.currency,
                        direction = row.direction,
                        description = row.description,
                        bookingDateMillis = row.bookingDateMillis
                    )
                )
            ) imported++ else duplicates++
        }
        return imported to duplicates
    }

    suspend fun disconnectFioApiConnection() {
        val existing = dao.findBankConnection("fio", "fio-api-primary") ?: return
        dao.updateBankConnection(existing.copy(connectionStatus = "DISCONNECTED"))
    }

    suspend fun stageRevolutStatement(rows: List<ParsedFioTransaction>): Pair<Int, Int> =
        stageBankStatement("revolut", "Revolut", rows)

    private suspend fun stageBankStatement(
        providerId: String,
        institutionName: String,
        rows: List<ParsedFioTransaction>
    ): Pair<Int, Int> {
        require(providerId in setOf("fio", "revolut")) { "مزود CSV غير مدعوم" }
        require(rows.isNotEmpty()) { "لم يتم العثور على عمليات قابلة للاستيراد في كشف $institutionName" }
        val institutionId = "$providerId-csv"
        val connectionId = dao.findBankConnection(providerId, institutionId)?.id
            ?: dao.insertBankConnection(
                BankConnectionEntity(
                    providerId = providerId,
                    institutionId = institutionId,
                    institutionName = institutionName,
                    accountReference = "CSV statement",
                    accountName = "استيراد كشف حساب",
                    currency = rows.first().currency,
                    connectionStatus = "STATEMENT_IMPORT"
                )
            )
        var imported = 0
        var duplicates = 0
        rows.forEach { row ->
            val inserted = stageBankTransaction(
                BankImportedTransactionEntity(
                    bankConnectionId = connectionId,
                    providerTransactionId = row.providerTransactionId,
                    amount = row.amount,
                    currency = row.currency,
                    direction = row.direction,
                    description = row.description,
                    bookingDateMillis = row.bookingDateMillis
                )
            )
            if (inserted) imported++ else duplicates++
        }
        return imported to duplicates
    }

    suspend fun stageBankTransaction(item: BankImportedTransactionEntity): Boolean {
        require(item.amount.toBigDecimalOrNull()?.let { it > BigDecimal.ZERO } == true) { "مبلغ العملية المصرفية غير صحيح" }
        require(item.direction in setOf("INCOME", "EXPENSE")) { "اتجاه العملية غير صحيح" }
        require(item.providerTransactionId.isNotBlank()) { "معرّف العملية المصرفية مطلوب لمنع التكرار" }
        val connection = dao.getBankConnection(item.bankConnectionId)
            ?: throw IllegalArgumentException("الحساب المصرفي غير موجود")
        if (connection.providerId == "fio") return dao.insertFioMovementIfNew(item)
        return dao.insertBankImportedTransaction(item) != -1L
    }

    suspend fun importStagedBankTransaction(stagedId: Long): Boolean =
        dao.commitStagedBankTransaction(stagedId) != null

    suspend fun ignoreStagedBankTransaction(stagedId: Long) {
        dao.updateBankImportStatus(stagedId, "IGNORED", null)
    }

    suspend fun setBudget(month: String, amount: String, currency: String) {
        val parsed = AmountParser.parse(amount)?.takeIf { it >= BigDecimal.ZERO }
            ?: throw IllegalArgumentException("قيمة الميزانية غير صحيحة")
        dao.putBudget(MonthlyBudget(month, parsed.toPlainString(), currency))
    }
    suspend fun budget(month: String, currency: String) = dao.getBudget(month, currency)
    suspend fun primaryCurrency(): String = dao.getSetting("primary_currency")?.value ?: "EUR"
    suspend fun darkMode(): Boolean = dao.getSetting("dark_mode")?.value?.toBooleanStrictOrNull() ?: false
    suspend fun persistDarkMode(enabled: Boolean) = dao.putSetting(AppSetting("dark_mode", enabled.toString()))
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
