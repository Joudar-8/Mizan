package com.mizan.finance.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FioApiResponseParserTest {
    private val zone = ZoneId.of("Europe/Bratislava")

    @Test
    fun parsesDocumentedJsonCellsAndMasksAccountIdentifiers() {
        val json = """
            {
              "accountStatement": {
                "info": {
                  "accountId": "123456789",
                  "iban": "CZ6508000000192000145399",
                  "currency": "CZK"
                },
                "transactionList": {
                  "transaction": [
                    {
                      "column0": {"value": "2026-12-30+01:00"},
                      "column1": {"value": "-123.45"},
                      "column10": {"value": "Grocery shop"},
                      "column14": {"value": "CZK"},
                      "column22": {"value": "987654"}
                    },
                    {
                      "column0": {"value": "2026-12-31+01:00"},
                      "column1": {"value": "250.00"},
                      "column14": {"value": "CZK"},
                      "column22": {"value": "987655"}
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val result = FioApiResponseParser.parse(json, zone)

        assertEquals("••••5399", result.maskedAccountReference)
        assertEquals("CZK", result.currency)
        assertEquals(2, result.transactions.size)
        assertEquals("987654", result.transactions[0].providerTransactionId)
        assertEquals("123.45", result.transactions[0].amount)
        assertEquals("EXPENSE", result.transactions[0].direction)
        assertEquals("Grocery shop", result.transactions[0].description)
        assertEquals(LocalDate.of(2026, 12, 30).atStartOfDay(zone).toInstant().toEpochMilli(),
            result.transactions[0].bookingDateMillis)
        assertEquals("INCOME", result.transactions[1].direction)
        assertEquals("250", result.transactions[1].amount)
    }

    @Test
    fun fallsBackToAccountCurrencyAndAcceptsEpochMillisDate() {
        val millis = LocalDate.of(2026, 12, 29).atStartOfDay(zone).toInstant().toEpochMilli()
        val json = """
            {
              "accountStatement": {
                "info": {"accountId": "1234", "currency": "EUR"},
                "transactionList": {
                  "transaction": [{
                    "column0": {"value": "$millis"},
                    "column1": {"value": "10.00"},
                    "column22": {"value": "movement-1"}
                  }]
                }
              }
            }
        """.trimIndent()

        val result = FioApiResponseParser.parse(json, zone)

        assertEquals("••••1234", result.maskedAccountReference)
        assertEquals("EUR", result.transactions.single().currency)
        assertEquals(millis, result.transactions.single().bookingDateMillis)
    }

    @Test
    fun rejectsTransactionsWithoutStableMovementIds() {
        val json = """
            {
              "accountStatement": {
                "info": {"currency": "EUR"},
                "transactionList": {
                  "transaction": [{
                    "column0": {"value": "2026-12-30+01:00"},
                    "column1": {"value": "10.00"}
                  }]
                }
              }
            }
        """.trimIndent()

        assertThrows(IllegalArgumentException::class.java) {
            FioApiResponseParser.parse(json, zone)
        }
    }

    @Test
    fun rejectsInvalidAccountCurrency() {
        val json = """
            {"accountStatement":{"info":{"currency":"EURO"},"transactionList":{"transaction":[]}}}
        """.trimIndent()

        assertThrows(IllegalArgumentException::class.java) {
            FioApiResponseParser.parse(json, zone)
        }
    }
}
