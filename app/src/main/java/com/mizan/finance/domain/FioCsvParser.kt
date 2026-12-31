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
data class CsvImportParseResult(
    val transactions: List<ParsedFioTransaction>,
    val skippedRows: List<Int>
)

/**
 * Shared CSV reader for Fio, Revolut and common bank exports.
 * It supports signed amount columns and separate debit/credit columns.
 * It never handles API tokens or bank credentials.
 */
object FioCsvParser {
    fun parse(csv: String, defaultCurrency: String = "EUR"): List<ParsedFioTransaction> =
        parseDetailed(csv, defaultCurrency).transactions

    fun parseDetailed(
        csv: String,
        defaultCurrency: String = "EUR",
        completedOnly: Boolean = false
    ): CsvImportParseResult {
        require(csv.isNotBlank()) { "ملف CSV فارغ" }
        require(defaultCurrency.matches(Regex("[A-Z]{3}"))) { "رمز العملة الافتراضية غير صالح" }
        val content = csv.removePrefix("\uFEFF")
        val firstLine = content.substringBefore('\n').trimEnd('\r')
        val delimiter = detectDelimiter(firstLine)
        val records = parseCsvRecords(content, delimiter)
        require(records.size >= 2) { "لا يحتوي الملف على عمليات مصرفية" }
        val header = records.first().map(::normalize)
        fun column(vararg aliases: String): Int =
            aliases.asSequence().map(::normalize).map { alias -> header.indexOf(alias) }.firstOrNull { it >= 0 } ?: -1

        val dateIndexes = listOf(
            column("Completed Date", "Date completed"),
            column("Started Date", "Date started"),
            column("Booking date", "Transaction date", "Datum zaúčtování", "Datum", "Date", "Value date", "Operation date", "Buchungstag")
        ).filter { it >= 0 }.distinct()
        val amountIndex = column("Částka", "Objem", "Amount", "Transaction amount", "Sum", "Value")
        val debitIndex = column(
            "Debit", "Withdrawal", "Money out", "Paid out", "Outgoing", "Expense",
            "Výdej", "Odchozí platba", "Soll", "Débit"
        )
        val creditIndex = column(
            "Credit", "Deposit", "Money in", "Paid in", "Incoming", "Income",
            "Příjem", "Příchozí platba", "Haben", "Crédit"
        )
        val currencyIndex = column("Měna", "Currency", "Currency code")
        val statusIndex = if (completedOnly) column("State", "Transaction status", "Status") else -1
        val idIndex = column("ID pohybu", "ID transakce", "Transaction ID", "Movement ID", "ID", "Reference")
        val descriptionIndexes = listOf(
            column("Název protiúčtu", "Counterparty name", "Partner name", "Payee", "Payer"),
            column("Zpráva pro příjemce", "Zpráva", "Message", "Description", "Details", "Narrative", "Message for recipient", "Remittance information"),
            column("Typ", "Type", "Transaction type"),
            column("Poznámka", "Komentář", "Note", "Comment", "Reference"),
            column("Uživatelská identifikace", "User identification", "Variable symbol")
        ).filter { it >= 0 }.distinct()

        require(dateIndexes.isNotEmpty() && (amountIndex >= 0 || debitIndex >= 0 || creditIndex >= 0)) {
            "تعذر التعرّف على أعمدة التاريخ والمبلغ أو المدين والدائن. تحقق من عناوين أعمدة CSV."
        }

        val parsed = mutableListOf<ParsedFioTransaction>()
        val skipped = mutableListOf<Int>()
        records.drop(1).forEachIndexed { index, cells ->
            val rowNumber = index + 2
            if (cells.all { it.isBlank() }) return@forEachIndexed
            if (completedOnly && statusIndex >= 0) {
                val state = cells.getOrNull(statusIndex)?.trim()?.uppercase(Locale.ROOT).orEmpty()
                if (state !in setOf("COMPLETED", "COMPLETE", "SETTLED", "BOOKED", "POSTED")) {
                    skipped += rowNumber
                    return@forEachIndexed
                }
            }
            try {
                val dateText = dateIndexes.asSequence()
                    .mapNotNull { cells.getOrNull(it)?.trim()?.takeIf(String::isNotBlank) }
                    .firstOrNull().orEmpty()
                require(dateText.isNotBlank()) { "تاريخ مفقود" }
                fun amountFromDebitCredit(): BigDecimal {
                    val debitText = cells.getOrNull(debitIndex)?.trim().orEmpty()
                    val creditText = cells.getOrNull(creditIndex)?.trim().orEmpty()
                    val debit = debitText.takeIf { it.isNotBlank() }?.let(::parseAmount) ?: BigDecimal.ZERO
                    val credit = creditText.takeIf { it.isNotBlank() }?.let(::parseAmount) ?: BigDecimal.ZERO
                    require(debit.compareTo(BigDecimal.ZERO) == 0 || credit.compareTo(BigDecimal.ZERO) == 0) {
                        "يوجد مبلغ في عمودي المدين والدائن معاً"
                    }
                    return when {
                        debit.compareTo(BigDecimal.ZERO) != 0 -> debit.abs().negate()
                        credit.compareTo(BigDecimal.ZERO) != 0 -> credit.abs()
                        else -> BigDecimal.ZERO
                    }
                }
                val amountText = cells.getOrNull(amountIndex)?.trim().orEmpty()
                val signedAmount = if (amountText.isNotBlank()) parseAmount(amountText) else amountFromDebitCredit()
                require(signedAmount.compareTo(BigDecimal.ZERO) != 0) { "المبلغ مفقود أو يساوي صفراً" }
                val date = parseDate(dateText)
                val currency = cells.getOrNull(currencyIndex)?.trim()?.uppercase(Locale.ROOT)
                    ?.takeIf { it.matches(Regex("[A-Z]{3}")) } ?: defaultCurrency
                val description = descriptionIndexes.mapNotNull { cells.getOrNull(it)?.trim()?.takeIf(String::isNotBlank) }
                    .distinct().joinToString(" • ").ifBlank { "عملية مصرفية" }
                val providerId = cells.getOrNull(idIndex)?.trim()?.takeIf { it.isNotBlank() }
                    ?: sha256(cells.joinToString("\u001f") { it.trim() })
                parsed += ParsedFioTransaction(
                    providerTransactionId = providerId,
                    amount = signedAmount.abs().stripTrailingZeros().toPlainString(),
                    currency = currency,
                    direction = if (signedAmount.signum() > 0) "INCOME" else "EXPENSE",
                    description = description,
                    bookingDateMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                )
            } catch (_: Exception) {
                skipped += rowNumber
            }
        }
        require(parsed.isNotEmpty()) {
            "لم يتم التعرّف على أي عملية صالحة. الصفوف التي تعذّر قراءتها: ${skipped.joinToString(", ")}"
        }
        return CsvImportParseResult(parsed, skipped)
    }

    private fun parseAmount(raw: String): BigDecimal {
        var value = raw.trim().replace("\u00A0", "").replace(" ", "")
            .replace(Regex("[^0-9,().+\\-]"), "")
        require(value.isNotBlank()) { "مبلغ فارغ" }
        val negativeByBrackets = value.startsWith("(") && value.endsWith(")")
        value = value.removePrefix("(").removeSuffix(")")
        if (value.contains(',') && value.contains('.')) {
            value = if (value.lastIndexOf(',') > value.lastIndexOf('.')) value.replace(".", "").replace(',', '.')
            else value.replace(",", "")
        } else if (value.contains(',')) {
            val decimals = value.substringAfterLast(',').length
            value = if (decimals in 1..2) value.replace(',', '.') else value.replace(",", "")
        }
        val parsed = value.toBigDecimalOrNull() ?: throw IllegalArgumentException("مبلغ غير مفهوم: $raw")
        return if (negativeByBrackets) parsed.negate() else parsed
    }

    private fun parseDate(raw: String): LocalDate {
        val value = raw.trim()
        val candidates = buildList {
            add(value)
            add(value.substringBefore('T'))
            add(value.substringBefore(' '))
            if (value.length >= 10 && value[4] == '-' && value[7] == '-') add(value.substring(0, 10))
        }.filter { it.isNotBlank() }.distinct()
        val formats = listOf(
            "d.M.uuuu", "dd.MM.uuuu", "d.M.uu", "uuuu-MM-dd",
            "dd/MM/uuuu", "d/M/uuuu", "M/d/uuuu", "MM/dd/uuuu",
            "dd-MM-uuuu", "d-M-uuuu"
        )
        for (candidate in candidates) {
            for (format in formats) {
                try { return LocalDate.parse(candidate, DateTimeFormatter.ofPattern(format, Locale.ROOT)) }
                catch (_: DateTimeParseException) { }
            }
        }
        throw IllegalArgumentException("تاريخ غير مفهوم: $raw")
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

    /** RFC-4180-style reader; line breaks inside quoted cells are preserved. */
    private fun parseCsvRecords(csv: String, delimiter: Char): List<List<String>> {
        val records = mutableListOf<List<String>>()
        val cells = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < csv.length) {
            val ch = csv[i]
            when {
                ch == '"' && quoted && i + 1 < csv.length && csv[i + 1] == '"' -> {
                    field.append('"')
                    i++
                }
                ch == '"' -> quoted = !quoted
                ch == delimiter && !quoted -> {
                    cells += field.toString()
                    field.setLength(0)
                }
                (ch == '\n' || ch == '\r') && !quoted -> {
                    if (ch == '\r' && i + 1 < csv.length && csv[i + 1] == '\n') i++
                    cells += field.toString()
                    field.setLength(0)
                    records += cells.toList()
                    cells.clear()
                }
                else -> field.append(ch)
            }
            i++
        }
        require(!quoted) { "ملف CSV يحتوي على حقل نصي غير مكتمل بين علامتي اقتباس" }
        if (field.isNotEmpty() || cells.isNotEmpty()) {
            cells += field.toString()
            records += cells.toList()
        }
        return records
    }

    private fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}
