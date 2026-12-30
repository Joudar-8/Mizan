package com.mizan.finance.domain

import com.mizan.finance.data.FinanceTransaction
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields

object FinanceCalculations {
    fun monthBounds(monthOffset: Long = 0, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> {
        val start = today.withDayOfMonth(1).plusMonths(monthOffset)
        val endExclusive = start.plusMonths(1)
        return start.atStartOfDay(zone).toInstant().toEpochMilli() to
            endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun yearBounds(year: Int, zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> {
        val start = LocalDate.of(year, 1, 1)
        val endExclusive = start.plusYears(1)
        return start.atStartOfDay(zone).toInstant().toEpochMilli() to
            endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun balanceBefore(rows: List<FinanceTransaction>, currency: String, endExclusive: Long): BigDecimal =
        rows.asSequence()
            .filter { it.currency == currency && it.dateMillis < endExclusive }
            .fold(BigDecimal.ZERO) { total, item ->
                val amount = item.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO
                if (item.type == "INCOME") total + amount else total - amount
            }

    fun balanceBetween(rows: List<FinanceTransaction>, currency: String, startInclusive: Long, endExclusive: Long): BigDecimal =
        rows.asSequence()
            .filter { it.currency == currency && it.dateMillis >= startInclusive && it.dateMillis < endExclusive }
            .fold(BigDecimal.ZERO) { total, item ->
                val amount = item.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO
                if (item.type == "INCOME") total + amount else total - amount
            }

    fun periodBounds(period: String, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> {
        val start = when (period) {
            "اليوم" -> today
            "الأسبوع" -> today.with(WeekFields.ISO.dayOfWeek(), 1)
            else -> today.withDayOfMonth(1)
        }
        val endExclusive = when (period) {
            "اليوم" -> start.plusDays(1)
            "الأسبوع" -> start.plusWeeks(1)
            else -> start.plusMonths(1)
        }
        return start.atStartOfDay(zone).toInstant().toEpochMilli() to
            endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun sum(rows: List<FinanceTransaction>, type: String, currency: String, startInclusive: Long, endExclusive: Long): BigDecimal =
        rows.asSequence()
            .filter { it.type == type && it.currency == currency && it.dateMillis >= startInclusive && it.dateMillis < endExclusive }
            .fold(BigDecimal.ZERO) { total, item -> total + (item.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO) }

    fun expenseByCategory(rows: List<FinanceTransaction>, currency: String, startInclusive: Long, endExclusive: Long): Map<String, BigDecimal> =
        rows.asSequence()
            .filter { it.type == "EXPENSE" && it.currency == currency && it.dateMillis >= startInclusive && it.dateMillis < endExclusive }
            .groupBy { it.category }
            .mapValues { (_, items) -> items.fold(BigDecimal.ZERO) { total, item -> total + (item.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO) } }

    fun balance(rows: List<FinanceTransaction>, currency: String): BigDecimal =
        rows.asSequence()
            .filter { it.currency == currency }
            .fold(BigDecimal.ZERO) { total, item ->
                val amount = item.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO
                if (item.type == "INCOME") total + amount else total - amount
            }
}
