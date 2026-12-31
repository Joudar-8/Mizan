package com.mizan.finance.data

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

data class FinanceBackupSnapshot(
    val transactions: List<FinanceTransaction>,
    val budgets: List<MonthlyBudget>,
    val settings: List<AppSetting>,
    val bankConnections: List<BankConnectionEntity>,
    val bankImportedTransactions: List<BankImportedTransactionEntity>,
    val categories: List<CategoryEntity> = emptyList()
)

object FinanceBackupCodec {
    private const val VERSION = 1

    fun encode(snapshot: FinanceBackupSnapshot): String {
        validate(snapshot)
        val root = JSONObject().put("format", "mizan-backup").put("version", VERSION)
            .put("createdAt", System.currentTimeMillis())
        root.put("transactions", JSONArray().apply { snapshot.transactions.forEach { put(JSONObject()
            .put("id", it.id).put("type", it.type).put("amount", it.amount).put("currency", it.currency)
            .put("category", it.category).put("dateMillis", it.dateMillis).put("description", it.description)
            .put("notes", it.notes).put("exchangeRateToPrimary", it.exchangeRateToPrimary)) } })
        root.put("budgets", JSONArray().apply { snapshot.budgets.forEach { put(JSONObject()
            .put("yearMonth", it.yearMonth).put("amount", it.amount).put("currency", it.currency)) } })
        root.put("settings", JSONArray().apply { snapshot.settings.forEach { put(JSONObject().put("key", it.key).put("value", it.value)) } })
        root.put("bankConnections", JSONArray().apply { snapshot.bankConnections.forEach { put(JSONObject()
            .put("id", it.id).put("providerId", it.providerId).put("institutionId", it.institutionId)
            .put("institutionName", it.institutionName).put("accountReference", it.accountReference)
            .put("accountName", it.accountName).put("currency", it.currency).put("connectionStatus", it.connectionStatus)
            .put("consentExpiresAt", it.consentExpiresAt ?: JSONObject.NULL)
            .put("lastSyncedAt", it.lastSyncedAt ?: JSONObject.NULL).put("createdAt", it.createdAt)) } })
        root.put("bankImportedTransactions", JSONArray().apply { snapshot.bankImportedTransactions.forEach { put(JSONObject()
            .put("id", it.id).put("bankConnectionId", it.bankConnectionId).put("providerTransactionId", it.providerTransactionId)
            .put("amount", it.amount).put("currency", it.currency).put("direction", it.direction)
            .put("description", it.description).put("bookingDateMillis", it.bookingDateMillis)
            .put("importStatus", it.importStatus).put("financeTransactionId", it.financeTransactionId ?: JSONObject.NULL)) } })
        root.put("categories", JSONArray().apply { snapshot.categories.forEach { put(JSONObject()
            .put("id", it.id).put("type", it.type).put("name", it.name).put("normalizedName", it.normalizedName)
            .put("createdAt", it.createdAt).put("isArchived", it.isArchived)) } })
        return root.toString(2)
    }

    fun decode(json: String): FinanceBackupSnapshot {
        require(json.length <= 20_000_000) { "ملف النسخة الاحتياطية أكبر من الحد المسموح" }
        val root = JSONObject(json)
        require(root.getString("format") == "mizan-backup") { "هذا الملف ليس نسخة احتياطية من ميزان" }
        require(root.getInt("version") == VERSION) { "إصدار النسخة الاحتياطية غير مدعوم" }
        val snapshot = FinanceBackupSnapshot(
            transactions = root.getJSONArray("transactions").objects { FinanceTransaction(
                id = getLong("id"), type = getString("type"), amount = getString("amount"),
                currency = getString("currency"), category = getString("category"), dateMillis = getLong("dateMillis"),
                description = optString("description", ""), notes = optString("notes", ""),
                exchangeRateToPrimary = optString("exchangeRateToPrimary", "1")
            ) },
            budgets = root.getJSONArray("budgets").objects { MonthlyBudget(getString("yearMonth"), getString("amount"), getString("currency")) },
            settings = root.getJSONArray("settings").objects { AppSetting(getString("key"), getString("value")) },
            bankConnections = root.getJSONArray("bankConnections").objects { BankConnectionEntity(
                id = getLong("id"), providerId = getString("providerId"), institutionId = getString("institutionId"),
                institutionName = getString("institutionName"), accountReference = getString("accountReference"),
                accountName = getString("accountName"), currency = getString("currency"),
                connectionStatus = getString("connectionStatus"),
                consentExpiresAt = nullableLong("consentExpiresAt"), lastSyncedAt = nullableLong("lastSyncedAt"),
                createdAt = getLong("createdAt")
            ) },
            bankImportedTransactions = root.getJSONArray("bankImportedTransactions").objects { BankImportedTransactionEntity(
                id = getLong("id"), bankConnectionId = getLong("bankConnectionId"),
                providerTransactionId = getString("providerTransactionId"), amount = getString("amount"),
                currency = getString("currency"), direction = getString("direction"), description = getString("description"),
                bookingDateMillis = getLong("bookingDateMillis"), importStatus = getString("importStatus"),
                financeTransactionId = nullableLong("financeTransactionId")
            ) },
            categories = (root.optJSONArray("categories") ?: JSONArray()).objects { CategoryEntity(
                id = getLong("id"), type = getString("type"), name = getString("name"),
                normalizedName = getString("normalizedName"), createdAt = getLong("createdAt"),
                isArchived = getBoolean("isArchived")
            ) }
        )
        validate(snapshot)
        return snapshot
    }

    private inline fun <reified T> JSONArray.objects(make: JSONObject.() -> T): List<T> =
        (0 until length()).map { index -> getJSONObject(index).make() }

    private fun JSONObject.nullableLong(key: String): Long? = if (isNull(key)) null else getLong(key)

    private fun validate(s: FinanceBackupSnapshot) {
        require(s.transactions.all { it.id > 0 && it.type in setOf("INCOME", "EXPENSE") &&
            it.amount.toBigDecimalOrNull()?.let { n -> n > BigDecimal.ZERO } == true &&
            it.currency.isNotBlank() && it.category.isNotBlank() &&
            it.exchangeRateToPrimary.toBigDecimalOrNull()?.let { n -> n > BigDecimal.ZERO } == true }) {
            "توجد عملية مالية غير صالحة في النسخة الاحتياطية"
        }
        require(s.transactions.map { it.id }.distinct().size == s.transactions.size) { "معرّفات العمليات مكررة" }
        require(s.budgets.map { it.yearMonth to it.currency }.distinct().size == s.budgets.size &&
            s.budgets.all { it.yearMonth.matches(Regex("\\d{4}-\\d{2}")) &&
            it.yearMonth.substringAfter("-").toIntOrNull()?.let { month -> month in 1..12 } == true &&
            it.amount.toBigDecimalOrNull()?.let { n -> n >= BigDecimal.ZERO } == true && it.currency.isNotBlank() }) {
            "توجد ميزانية غير صالحة في النسخة الاحتياطية"
        }
        require(s.settings.map { it.key }.distinct().size == s.settings.size && s.settings.all { it.key.isNotBlank() }) {
            "توجد إعدادات غير صالحة أو مكررة"
        }
        require(s.categories.map { it.id }.distinct().size == s.categories.size &&
            s.categories.map { it.type to it.normalizedName }.distinct().size == s.categories.size &&
            s.categories.all { it.id > 0 && it.type in setOf("INCOME", "EXPENSE") &&
                it.name.isNotBlank() && it.normalizedName == it.name.trim().lowercase() }) {
            "توجد تصنيفات غير صالحة أو مكررة في النسخة الاحتياطية"
        }
        require(s.bankConnections.map { it.id }.distinct().size == s.bankConnections.size &&
            s.bankConnections.all { it.id > 0 && it.providerId in setOf("fio", "revolut", "salt_edge") &&
                it.institutionId.isNotBlank() && it.institutionName.isNotBlank() && it.currency.isNotBlank() }) {
            "توجد بيانات حساب مصرفي غير صالحة"
        }
        val connectionIds = s.bankConnections.map { it.id }.toSet()
        val transactionIds = s.transactions.map { it.id }.toSet()
        require(s.bankImportedTransactions.map { it.id }.distinct().size == s.bankImportedTransactions.size &&
            s.bankImportedTransactions.map { it.bankConnectionId to it.providerTransactionId }.distinct().size == s.bankImportedTransactions.size &&
            s.bankImportedTransactions.all { it.id > 0 && it.bankConnectionId in connectionIds &&
                it.providerTransactionId.isNotBlank() && it.amount.toBigDecimalOrNull()?.let { n -> n > BigDecimal.ZERO } == true &&
                it.currency.isNotBlank() && it.direction in setOf("INCOME", "EXPENSE") &&
                it.importStatus in setOf("PENDING", "IMPORTED", "IGNORED") &&
                (if (it.importStatus == "IMPORTED") it.financeTransactionId != null && it.financeTransactionId in transactionIds else it.financeTransactionId == null) }) {
            "توجد عمليات مصرفية غير صالحة أو ارتباطات مفقودة"
        }
    }
}
