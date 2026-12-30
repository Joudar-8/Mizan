package com.mizan.finance.domain

import com.mizan.finance.data.FinanceTransaction
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneOffset

class FinanceCalculationsTest {
    private val utc = ZoneOffset.UTC

    @Test
    fun dayBoundsAreHalfOpen() {
        val today = LocalDate.of(2026, 12, 30)
        val (start, end) = FinanceCalculations.periodBounds("اليوم", today, utc)
        assertEquals(today.atStartOfDay(utc).toInstant().toEpochMilli(), start)
        assertEquals(today.plusDays(1).atStartOfDay(utc).toInstant().toEpochMilli(), end)
    }

    @Test
    fun weekBoundsUseIsoMondayThroughNextMonday() {
        val (start, end) = FinanceCalculations.periodBounds("الأسبوع", LocalDate.of(2026, 12, 30), utc)
        assertEquals(LocalDate.of(2026, 12, 28).atStartOfDay(utc).toInstant().toEpochMilli(), start)
        assertEquals(LocalDate.of(2027, 1, 4).atStartOfDay(utc).toInstant().toEpochMilli(), end)
    }

    @Test
    fun monthBoundsHandleYearBoundary() {
        val (start, end) = FinanceCalculations.periodBounds("الشهر", LocalDate.of(2026, 12, 30), utc)
        assertEquals(LocalDate.of(2026, 12, 1).atStartOfDay(utc).toInstant().toEpochMilli(), start)
        assertEquals(LocalDate.of(2027, 1, 1).atStartOfDay(utc).toInstant().toEpochMilli(), end)
    }

    @Test
    fun monthBoundsSupportPreviousMonthAcrossYearBoundary() {
        val (start, end) = FinanceCalculations.monthBounds(-1, LocalDate.of(2027, 1, 15), utc)
        assertEquals(LocalDate.of(2026, 12, 1).atStartOfDay(utc).toInstant().toEpochMilli(), start)
        assertEquals(LocalDate.of(2027, 1, 1).atStartOfDay(utc).toInstant().toEpochMilli(), end)
    }

    @Test
    fun yearBoundsCoverCalendarYear() {
        val (start, end) = FinanceCalculations.yearBounds(2025, utc)
        assertEquals(LocalDate.of(2025, 1, 1).atStartOfDay(utc).toInstant().toEpochMilli(), start)
        assertEquals(LocalDate.of(2026, 1, 1).atStartOfDay(utc).toInstant().toEpochMilli(), end)
    }

    @Test
    fun cumulativeBalanceIncludesOnlyTransactionsBeforeSelectedDayEnd() {
        val rows = listOf(
            tx("INCOME", "100.00", "EUR", 1_000L),
            tx("EXPENSE", "25.00", "EUR", 2_000L),
            tx("INCOME", "50.00", "EUR", 3_000L),
            tx("INCOME", "900.00", "USD", 1_500L)
        )
        assertEquals(BigDecimal("75.00"), FinanceCalculations.balanceBefore(rows, "EUR", 3_000L))
        assertEquals(BigDecimal("50.00"), FinanceCalculations.balanceBetween(rows, "EUR", 2_000L, 4_000L))
    }

    @Test
    fun totalsExcludeOtherCurrenciesAndEndBoundary() {
        val rows = listOf(
            tx("INCOME", "100.25", "EUR", 1_000L),
            tx("INCOME", "900.00", "USD", 1_100L),
            tx("EXPENSE", "20.25", "EUR", 1_500L),
            tx("INCOME", "50.00", "EUR", 2_000L)
        )
        assertEquals(BigDecimal("100.25"), FinanceCalculations.sum(rows, "INCOME", "EUR", 1_000L, 2_000L))
        assertEquals(BigDecimal("20.25"), FinanceCalculations.sum(rows, "EXPENSE", "EUR", 1_000L, 2_000L))
    }

    @Test
    fun balanceAndCategoryTotalsUseExactDecimalArithmetic() {
        val rows = listOf(
            tx("INCOME", "100.10", "EUR", 1_000L, "Salary"),
            tx("EXPENSE", "12.05", "EUR", 1_100L, "Food"),
            tx("EXPENSE", "7.95", "EUR", 1_200L, "Food"),
            tx("EXPENSE", "10.00", "EUR", 1_300L, "Transport")
        )
        assertEquals(BigDecimal("70.10"), FinanceCalculations.balance(rows, "EUR"))
        val groups = FinanceCalculations.expenseByCategory(rows, "EUR", 0L, 2_000L)
        assertEquals(BigDecimal("20.00"), groups["Food"])
        assertEquals(BigDecimal("10.00"), groups["Transport"])
    }

    private fun tx(type: String, amount: String, currency: String, date: Long, category: String = "Other") =
        FinanceTransaction(type = type, amount = amount, currency = currency, category = category, dateMillis = date)
}