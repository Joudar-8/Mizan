package com.mizan.finance.domain

import java.math.BigDecimal

/**
 * Parses decimal amounts entered with common European or Arabic keyboard conventions.
 * When both separators exist, the last separator is treated as the decimal separator.
 */
object AmountParser {
    fun parse(raw: String): BigDecimal? {
        val compact = raw.trim()
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace("'", "")
        if (compact.isEmpty()) return null

        val normalized = when {
            compact.contains(',') && compact.contains('.') -> {
                if (compact.lastIndexOf(',') > compact.lastIndexOf('.')) {
                    compact.replace(".", "").replace(',', '.')
                } else {
                    compact.replace(",", "")
                }
            }
            compact.contains(',') -> compact.replace(',', '.')
            else -> compact
        }
        return normalized.toBigDecimalOrNull()
    }
}
