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
            .map { ch ->
                when (ch) {
                    in '\u0660'..'\u0669' -> ('0'.code + (ch.code - '\u0660'.code)).toChar()
                    in '\u06F0'..'\u06F9' -> ('0'.code + (ch.code - '\u06F0'.code)).toChar()
                    '\u066B' -> '.'
                    '\u066C' -> '\u0000'
                    else -> ch
                }
            }.filter { it != '\u0000' }.joinToString("")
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
