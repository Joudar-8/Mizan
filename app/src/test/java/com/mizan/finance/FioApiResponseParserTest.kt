package com.mizan.finance

import com.mizan.finance.domain.FioApiResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FioApiResponseParserTest {
    private val sample = """
        {
          "accountStatement": {
            "info": {
              "accountId": "1234567890",
              "currency": "EUR",
              "iban": "SK1209000000001234567890"
            },
            "transactionList": {
              "transaction": [
                {
                  "column22": {"value": 987654321, "name": "ID pohybu", "id": 22},
                  "column0": {"value": "2025-01-01+01:00", "name": "Datum", "id": 0},
                  "column1": {"value": 125.5, "name": "Objem", "id": 1},
                  "column14": {"value": "EUR", "name": "Měna", "id": 14},
                  "column10": {"value": "Employer", "name": "Název protiúčtu", "id": 10},
                  "column8": {"value": "Incoming transfer", "name": "Typ", "id": 8},
                  "column16": null
                },
                {
                  "column22": {"value": 987654322, "name": "ID pohybu", "id": 22},
                  "column0": {"value": "2025-01-01+01:00", "name": "Datum", "id": 0},
                  "column1": {"value": -20.25, "name": "Objem", "id": 1},
                  "column14": {"value": "EUR", "name": "Měna", "id": 14},
                  "column10": {"value": "Supermarket", "name": "Název protiúčtu", "id": 10},
                  "column8": {"value": "Card payment", "name": "Typ", "id": 8}
                }
              ]
            }
          }
        }
    """.trimIndent()

    @Test
    fun parsesSignedAmountsDirectionsAndStableMovementIds() {
        val result = FioApiResponseParser.parse(sample, ZoneId.of("UTC"))
        assertEquals(2, result.transactions.size)
        assertEquals("987654321", result.transactions[0].providerTransactionId)
        assertEquals("125.5", result.transactions[0].amount)
        assertEquals("INCOME", result.transactions[0].direction)
        assertEquals(
            LocalDate.of(2025, 1, 1),
            Instant.ofEpochMilli(result.transactions[0].bookingDateMillis).atZone(ZoneId.of("UTC")).toLocalDate()
        )
        assertEquals("987654322", result.transactions[1].providerTransactionId)
        assertEquals("20.25", result.transactions[1].amount)
        assertEquals("EXPENSE", result.transactions[1].direction)
    }

    @Test
    fun masksIbanAndDoesNotReturnFullAccountIdentifier() {
        val result = FioApiResponseParser.parse(sample, ZoneId.of("UTC"))
        assertEquals("••••7890", result.maskedAccountReference)
        assertTrue(result.maskedAccountReference != "SK1209000000001234567890")
    }

    @Test
    fun handlesEmptyTransactionList() {
        val empty = """{"accountStatement":{"info":{"accountId":"1234567890","currency":"EUR"},"transactionList":{"transaction":[]}}}"""
        assertTrue(FioApiResponseParser.parse(empty, ZoneId.of("UTC")).transactions.isEmpty())
    }
}
