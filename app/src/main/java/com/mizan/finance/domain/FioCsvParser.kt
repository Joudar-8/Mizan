package com.mizan.finance.domain

import java.math.BigDecimal
import java.security.MessageDigest
import java.text.Normalizer
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

data class ParsedFioTransaction(
    val providerTransactionId: String,
    val amount: String,
    val currency: String,
    val direction: String,
    val description: String,
    val bookingDateMillis: Long
)

/**
 * Imports user-exported Fio CSV statements. It never handles API tokens or bank credentials.
 * Header aliases cover common Czech, Slovak and English exports; unknown layouts fail closed.
 */
object FioCsvParser {
    fun parse(csv: String, defaultCurrency: String = "EUR"): List<ParsedFioTransaction> {
        require(csv.isNotBlank()) { "ملف كشف Fio فارغ" }
        val lines = csv.removePrefix("\uFEFF").lines().filter { it.isNotBlank() }
        require(lines.size >= 2) { "لا يحتوي الملف على عمليات مصرفية" }
        val delimiter = detectDelimiter(lines.first())
        val header = splitCsvLine(lines.first(), delimiter).map(::normalize)
        fun column(vararg aliases: String): Int = header.indexOfFirst { it in aliases.map(::normalize) }
        val dateIndex = column("Datum zaúčtování", "Datum", "Date", "Booking date", "Transaction date")
        val amountIndex = column("Částka", "Objem", "Amount", "Transaction amount")
        val currencyIndex = column("Měna", "Currency")
        val idIndex = column("ID pohybu", "ID transakce", "Transaction ID", "Movement ID", "ID")
        val descriptionIndexes = listOf(
            column("Název protiúčtu", "Counterparty name", "Partner name"),
            column("Zpráva pro příjemce", "Zpráva", "Message", "Description", "Details", "Narrative", "Message for recipient", "Remittance information"),
            column("Typ", "Type", "Transaction type"),
            column("Poznámka", "Komentář", "Note", "Comment"),
            column("Uživatelská identifikace", "User identification", "Variable symbol")
        ).filter { it >= 0 }.distinct()
        require(dateIndex >= 0 && amountIndex >= 0) {
            "تعذر التعرّف على أعمدة التاريخ والمبلغ في كشف Fio. استخدم تصدير CSV الأصلي من Fio."
        }
        return lines.drop(1).mapIndexedNotNull { rowIndex, line ->
            val cells = splitCsvLine(line, delimiter)
            val dateText = cells.getOrNull(dateIndex)?.trim().orEmpty()
            val amountText = cells.getOrNull(amountIndex)?.trim().orEmpty()
            if (dateText.isBlank() || amountText.isBlank()) return@mapIndexedNotNull null
            val signedAmount = parseAmount(amountText)
            if (signedAmount.compareTo(BigDecimal.ZERO) == 0) return@mapIndexedNotNull null
            val date = parseDate(dateText)
            val currency = cells.getOrNull(currencyIndex)?.trim()?.uppercase(Locale.ROOT)
                ?.takeIf { it.matches(Regex("[A-Z]{3}")) } ?: defaultCurrency
            require(currency.matches(Regex("[A-Z]{3}"))) { "رمز العملة غير صالح في كشف Fio" }
            val description = descriptionIndexes.mapNotNull { cells.getOrNull(it)?.trim()?.takeIf(String::isNotBlank) }
                .distinct().joinToString(" • ").ifBlank { "عملية Fio" }
            val providerId = cells.getOrNull(idIndex)?.trim()?.takeIf { it.isNotBlank() }
                ?: sha256("$dateText|$amountText|$currency|$description|$rowIndex")
            ParsedFioTransaction(
                providerTransactionId = providerId,
                amount = signedAmount.abs().stripTrailingZeros().toPlainString(),
                currency = currency,
                direction = if (signedAmount.signum() > 0) "INCOME" else "EXPENSE",
                description = description,
                bookingDateMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            )
        }
    }

    private fun parseAmount(raw: String): BigDecimal {
        var value = raw.replace("\u00A0", "").replace(" ", "").replace(Regex("[^0-9,().+\\-]"), "")
        val negativeByBrackets = value.startsWith("(") && value.endsWith(")")
        value = value.removePrefix("(").removeSuffix(")")
        if (value.contains(',') && value.contains('.')) {
            value = if (value.lastIndexOf(',') > value.lastIndexOf('.')) value.replace(".", "").replace(',', '.')
            else value.replace(",", "")
        } else if (value.contains(',')) {
            value = value.replace(',', '.')
        }
        val parsed = value.toBigDecimalOrNull() ?: throw IllegalArgumentException("مبلغ غير مفهوم في كشف Fio: $raw")
        return if (negativeByBrackets) parsed.negate() else parsed
    }

    private fun parseDate(raw: String): LocalDate {
        val formats = listOf("d.M.uuuu", "dd.MM.uuuu", "d.M.uu", "uuuu-MM-dd", "dd/MM/uuuu", "M/d/uuuu")
        for (format in formats) {
            try { return LocalDate.parse(raw.trim(), DateTimeFormatter.ofPattern(format, Locale.ROOT)) }
            catch (_: DateTimeParseException) { }
        }
        throw IllegalArgumentException("تاريخ غير مفهوم في كشف Fio: $raw")
    }

    private fun detectDelimiter(header: String): Char {
        var quoted = false
        var commas = 0
        var semicolons = 0
        header.forEach { ch ->
            if (ch == '"') quoted = !quoted
            else if (!quoted && ch == ',') commas++
            else if (!quoted && ch == ';') semicolons++
        }
        return if (semicolons > commas) ';' else ','
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> { field.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                ch == delimiter && !quoted -> { result += field.toString(); field.setLength(0) }
                else -> field.append(ch)
            }
            i++
        }
        result += field.toString()
        return result
    }

    private fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}
