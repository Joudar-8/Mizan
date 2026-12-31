package com.mizan.finance.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FioCsvParserTest {
    @Test fun parsesCzechSemicolonExportAndNegativeAmounts() {
        val csv = "Datum zaúčtování;Částka;Měna;ID pohybu;Název protiúčtu;Zpráva pro příjemce\n" +
            "30.12.2026;1 250,50;EUR;98765;ACME s.r.o.;Invoice 12\n" +
            "29.12.2026;-25,90;EUR;98766;Coffee Shop;Card payment"
        val rows = FioCsvParser.parse(csv)
        assertEquals(2, rows.size)
        assertEquals("1250.5", rows[0].amount)
        assertEquals("INCOME", rows[0].direction)
        assertEquals("98765", rows[0].providerTransactionId)
        assertTrue(rows[0].description.contains("Invoice 12"))
        assertEquals("25.9", rows[1].amount)
        assertEquals("EXPENSE", rows[1].direction)
    }

    @Test fun parsesQuotedCommaDelimitedExportAndParentheses() {
        val csv = "Date,Amount,Currency,Transaction ID,Message\n" +
            "2026-12-30,\"(1,234.56)\",USD,abc,\"Shop, downtown\"" 
        val row = FioCsvParser.parse(csv).single()
        assertEquals("1234.56", row.amount)
        assertEquals("EXPENSE", row.direction)
        assertEquals("Shop, downtown", row.description)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownStatementLayout() {
        FioCsvParser.parse("foo;bar\nx;y")
    }
    @Test
    fun parsesQuotedFieldContainingEmbeddedNewline() {
        val csv = """Date,Amount,Currency,Transaction ID,Description
2026-01-02,-12.50,EUR,embedded-1,"Shop
branch 2"
"""
        val result = FioCsvParser.parse(csv)
        assertEquals(1, result.size)
        assertEquals("Shop\nbranch 2", result.single().description)
    }

    @Test
    fun parsesRevolutCsvWithCompletedTimestampAndSignedAmounts() {
        val csv = """Started Date,Completed Date,Description,Amount,Fee,Currency,State,Balance,ID
2026-12-29 08:15:00,2026-12-29 08:16:32,Salary payment,2100.00,0.00,EUR,COMPLETED,2100.00,rev-001
2026-12-30 11:10:00,2026-12-30 11:11:12,Coffee shop,-4.50,0.00,EUR,COMPLETED,2095.50,rev-002
"""
        val rows = FioCsvParser.parse(csv)
        assertEquals(2, rows.size)
        assertEquals("INCOME", rows[0].direction)
        assertEquals("2100", rows[0].amount)
        assertEquals("rev-001", rows[0].providerTransactionId)
        assertEquals("EXPENSE", rows[1].direction)
        assertEquals("4.5", rows[1].amount)
        assertEquals("Coffee shop", rows[1].description)
    }

    @Test
    fun fallsBackToStartedDateAndDebitCreditWhenCompletedDateAndAmountAreBlank() {
        val csv = """Started Date,Completed Date,Description,Amount,Debit,Credit,Currency
31/12/2026 10:30:00,,Salary,,,"1250,50",EUR

30.12.2026 11:15,,Groceries,,45.75,,EUR
"""
        val result = FioCsvParser.parseDetailed(csv)
        assertEquals(2, result.transactions.size)
        assertEquals("INCOME", result.transactions[0].direction)
        assertEquals("1250.5", result.transactions[0].amount)
        assertEquals("EXPENSE", result.transactions[1].direction)
        assertEquals("45.75", result.transactions[1].amount)
    }

    @Test
    fun preservesOriginalCsvRowNumbersWhenBlankLinesArePresent() {
        val csv = """Date,Description,Amount,Currency,ID
2026-12-29,Salary,2100.00,EUR,good-1

not-a-date,Invalid row,-5.00,EUR,bad-1
2026-12-30,Coffee,-4.50,EUR,good-2
"""
        val result = FioCsvParser.parseDetailed(csv)
        assertEquals(2, result.transactions.size)
        assertEquals(listOf(4), result.skippedRows)
    }

    @Test
    fun rejectsUnclosedQuotedCsvField() {
        val csv = """Date,Amount,Currency,Transaction ID,Description
2026-01-02,-12.50,EUR,broken,"Unclosed
"""
        try {
            FioCsvParser.parse(csv)
            throw AssertionError("Expected malformed CSV to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("اقتباس"))
        }
    }

    @Test
    fun parsesSeparateDebitAndCreditColumns() {
        val csv = """Date,Description,Debit,Credit,Currency,Reference
2026-12-29,Salary,,2100.00,EUR,in-1
2026-12-30,Groceries,45.75,,EUR,out-1
"""
        val result = FioCsvParser.parse(csv)
        assertEquals(2, result.size)
        assertEquals("INCOME", result[0].direction)
        assertEquals("2100", result[0].amount)
        assertEquals("EXPENSE", result[1].direction)
        assertEquals("45.75", result[1].amount)
    }

    @Test
    fun reportsRowsThatCannotBeParsedWithoutDroppingValidRows() {
        val csv = """Date,Description,Amount,Currency,ID
2026-12-29,Salary,2100.00,EUR,good-1
not-a-date,Invalid row,-5.00,EUR,bad-1
2026-12-30,Coffee,-4.50,EUR,good-2
"""
        val result = FioCsvParser.parseDetailed(csv)
        assertEquals(2, result.transactions.size)
        assertEquals(listOf(3), result.skippedRows)
    }


    @Test
    fun revolutImportKeepsOnlyCompletedRowsAndReportsPendingOrRevertedRows() {
        val csv = """Started Date,Completed Date,Description,Amount,Currency,State,ID
2026-12-29 08:15:00,2026-12-29 08:16:32,Salary,2100.00,EUR,COMPLETED,rev-001
2026-12-30 11:10:00,,Pending card payment,-14.00,EUR,PENDING,rev-002
2026-12-30 12:10:00,,Cancelled card payment,-22.00,EUR,REVERTED,rev-003
"""
        val result = FioCsvParser.parseDetailed(csv, completedOnly = true)

        assertEquals(1, result.transactions.size)
        assertEquals("rev-001", result.transactions.single().providerTransactionId)
        assertEquals(listOf(3, 4), result.skippedRows)
    }

}
