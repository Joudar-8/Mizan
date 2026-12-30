package com.mizan.finance.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class AmountParserTest {
    @Test fun parsesDecimalComma() {
        assertEquals(BigDecimal("12.50"), AmountParser.parse("12,50"))
    }
    @Test fun parsesEuropeanThousandsAndDecimalSeparators() {
        assertEquals(BigDecimal("1234.56"), AmountParser.parse("1.234,56"))
    }
    @Test fun parsesEnglishThousandsAndDecimalSeparators() {
        assertEquals(BigDecimal("1234.56"), AmountParser.parse("1,234.56"))
    }
    @Test fun parsesArabicIndicDigitsAndDecimalSeparator() {
        assertEquals(BigDecimal("12.50"), AmountParser.parse("١٢٫٥٠"))
    }
    @Test fun parsesArabicThousandsSeparator() {
        assertEquals(BigDecimal("1000"), AmountParser.parse("١٬٠٠٠"))
    }
    @Test fun parsesPersianDigits() {
        assertEquals(BigDecimal("12.5"), AmountParser.parse("۱۲٫۵"))
    }
    @Test fun rejectsEmptyAndMalformedAmounts() {
        assertNull(AmountParser.parse(""))
        assertNull(AmountParser.parse("12,3,4"))
    }
}
