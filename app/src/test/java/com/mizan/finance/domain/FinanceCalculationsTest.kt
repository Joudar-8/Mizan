package com.mizan.finance.domain

import com.mizan.finance.data.FinanceTransaction
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

class FinanceCalculationsTest {
    private val zone = ZoneId.of("UTC")
    private val day1 = LocalDate.of(2026, 12, 30).atStartOfDay(zone).toInstant().toEpochMilli()
    private val day2 = LocalDate.of(2026, 12, 31).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun row(type: String, amount: String, currency: String, date: Long) =
        FinanceTransaction(type = type, amount = amount, currency = currency, category = "test", dateMillis = date)

    @Test fun sumIncludesOnlyMatchingCurrencyAndDateRange() {
        val rows = listOf(row("INCOME", "100", "EUR", day1), row("INCOME", "200", "USD", day1), row("INCOME", "50", "EUR", day2))
        assertEquals(BigDecimal("100"), FinanceCalculations.sum(rows, "INCOME", "EUR", day1, day2))
    }

    @Test fun balanceDoesNotAddDifferentCurrenciesTogether() {
        val rows = listOf(row("INCOME", "100", "EUR", day1), row("EXPENSE", "25", "EUR", day1), row("INCOME", "900", "IQD", day1))
        assertEquals(BigDecimal("75"), FinanceCalculations.balance(rows, "EUR"))
    }

    @Test fun periodBoundsExcludeNextDay() {
        val bounds = FinanceCalculations.periodBounds("اليوم", LocalDate.of(2026, 12, 30), zone)
        assertEquals(day1, bounds.first)
        assertEquals(day2, bounds.second)
    }

    @Test fun categoryReportFiltersCurrencyAndMonth() {
        val rows = listOf(row("EXPENSE", "30", "EUR", day1), row("EXPENSE", "70", "USD", day1), row("EXPENSE", "20", "EUR", day2))
        val grouped = FinanceCalculations.expenseByCategory(rows, "EUR", day1, day2)
        assertEquals(BigDecimal("30"), grouped["test"])
    }

    @Test fun monthBoundsCoverWholeCalendarMonth() {
        val bounds = FinanceCalculations.periodBounds("الشهر", LocalDate.of(2026, 12, 30), zone)
        assertEquals(LocalDate.of(2026, 12, 1).atStartOfDay(zone).toInstant().toEpochMilli(), bounds.first)
        assertEquals(LocalDate.of(2027, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli(), bounds.second)
    }
    @Test fun weekBoundsUseMondayThroughSunday() {
        val bounds = FinanceCalculations.periodBounds("الأسبوع", LocalDate.of(2026, 12, 30), zone)
        assertEquals(LocalDate.of(2026, 12, 28).atStartOfDay(zone).toInstant().toEpochMilli(), bounds.first)
        assertEquals(LocalDate.of(2027, 1, 4).atStartOfDay(zone).toInstant().toEpochMilli(), bounds.second)
    }

}
