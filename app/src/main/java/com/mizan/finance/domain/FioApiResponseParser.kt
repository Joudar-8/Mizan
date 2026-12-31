package com.mizan.finance.domain

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

data class FioApiStatement(
    val maskedAccountReference: String,
    val currency: String,
    val transactions: List<ParsedFioTransaction>
)

/** Parses the documented Fio API Banking JSON response and masks account identifiers. */
object FioApiResponseParser {
    fun parse(json: String, zone: ZoneId = ZoneId.systemDefault()): FioApiStatement {
        val root = JSONObject(json)
        val statement = root.getJSONObject("accountStatement")
        val info = statement.getJSONObject("info")
        val accountId = info.optString("accountId", "")
        val iban = info.optString("iban", "")
        val maskedReference = when {
            iban.length >= 4 -> "••••${iban.takeLast(4)}"
            accountId.length >= 4 -> "••••${accountId.takeLast(4)}"
            else -> "Fio account"
        }
        val accountCurrency = info.optString("currency", "").uppercase()
        require(accountCurrency.matches(Regex("[A-Z]{3}"))) { "Fio response does not contain a valid account currency." }

        val rows: JSONArray = statement.optJSONObject("transactionList")?.optJSONArray("transaction") ?: JSONArray()
        val transactions = ArrayList<ParsedFioTransaction>(rows.length())
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            val id = value(row, "column22")
            val dateMillis = value(row, "column0").toLongOrNull()
                ?: throw IllegalArgumentException("Fio transaction ${index + 1} has an invalid booking date.")
            val amount = value(row, "column1").toBigDecimalOrNull()
                ?: throw IllegalArgumentException("Fio transaction ${index + 1} has an invalid amount.")
            val currency = valueOrNull(row, "column14")?.uppercase()?.takeIf { it.matches(Regex("[A-Z]{3}")) }
                ?: accountCurrency
            val description = listOf("column10", "column8", "column16", "column25", "column7", "column18")
                .mapNotNull { valueOrNull(row, it)?.trim()?.takeIf(String::isNotEmpty) }
                .distinct()
                .joinToString(" • ")
                .ifBlank { "Fio bank transaction" }
            val localDate = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate()
            val localDateMillis = localDate.atStartOfDay(zone).toInstant().toEpochMilli()
            require(id.isNotBlank()) { "Fio transaction ${index + 1} has no unique movement ID." }
            transactions += ParsedFioTransaction(
                providerTransactionId = id,
                amount = amount.abs().stripTrailingZeros().toPlainString(),
                currency = currency,
                direction = if (amount.signum() >= 0) "INCOME" else "EXPENSE",
                description = description,
                bookingDateMillis = localDateMillis
            )
        }
        return FioApiStatement(maskedReference, accountCurrency, transactions)
    }

    private fun value(row: JSONObject, column: String): String = valueOrNull(row, column) ?: ""

    private fun valueOrNull(row: JSONObject, column: String): String? {
        val cell = row.opt(column)
        if (cell == null || cell == JSONObject.NULL) return null
        if (cell !is JSONObject) return cell.toString()
        val value = cell.opt("value")
        return if (value == null || value == JSONObject.NULL) null else value.toString()
    }
}
