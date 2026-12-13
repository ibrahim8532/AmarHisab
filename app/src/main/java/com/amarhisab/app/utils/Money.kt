
package com.amarhisab.app.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * All money in the app is stored as Long poisha (100 poisha = 1 BDT).
 * All arithmetic goes through BigDecimal. Double/Float are never used.
 */
object Money {
    const val CURRENCY_SYMBOL = "৳"

    private const val SCALE = 2
    private const val MAX_INTEGER_DIGITS = 12
    private const val BENGALI_DIGITS = "০১২৩৪৫৬৭৮৯"

    private val AMOUNT_REGEX =
        Regex("^(?:\\d+|[1-9]\\d{0,2}(?:,\\d{3})+)(?:\\.\\d{1,2})?$")

    /** BigDecimal taka -> Long poisha (rounded half-up to 2 decimals). */
    fun toPoisha(amount: BigDecimal): Long =
        amount.setScale(SCALE, RoundingMode.HALF_UP)
            .movePointRight(SCALE)
            .longValueExact()

    /** Long poisha -> BigDecimal taka with exactly 2 decimals. */
    fun toBigDecimal(poisha: Long): BigDecimal =
        BigDecimal.valueOf(poisha, SCALE)

    /**
     * Parses user input such as "1,250.50" or "১২৫০.৫০" into poisha.
     * Returns null if the text is empty, negative, has invalid comma grouping,
     * more than 12 integer digits, more than 2 decimals, or overflows Long.
     */
    fun parse(input: String): Long? {
        val normalized = normalizeDigits(input).replace(" ", "").trim()

        // Validate comma grouping before removing commas.
        if (!AMOUNT_REGEX.matches(normalized)) return null

        val integerDigits =
            normalized.substringBefore('.').count { it.isDigit() }

        if (integerDigits > MAX_INTEGER_DIGITS) return null

        return try {
            toPoisha(BigDecimal(normalized.replace(",", "")))
        } catch (e: ArithmeticException) {
            null
        }
    }

    fun add(a: Long, b: Long): Long =
        toPoisha(toBigDecimal(a).add(toBigDecimal(b)))

    fun subtract(a: Long, b: Long): Long =
        toPoisha(toBigDecimal(a).subtract(toBigDecimal(b)))

    fun sum(values: Iterable<Long>): Long {
        var total = BigDecimal.ZERO
        for (value in values) {
            total = total.add(toBigDecimal(value))
        }
        return toPoisha(total)
    }

    /** Formats poisha as a plain number with 2 decimals, e.g. "1,250.50". */
    fun format(poisha: Long, locale: Locale = Locale.getDefault()): String {
        val formatter = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = SCALE
            maximumFractionDigits = SCALE
        }
        return formatter.format(toBigDecimal(poisha))
    }

    /** Formats poisha with the taka symbol, e.g. "৳ 1,250.50" or "-৳ 300.00". */
    fun formatWithSymbol(
        poisha: Long,
        locale: Locale = Locale.getDefault()
    ): String {
        val sign = if (poisha < 0) "-" else ""
        val absolute = toBigDecimal(poisha).abs()
        val formatter = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = SCALE
            maximumFractionDigits = SCALE
        }
        return "$sign$CURRENCY_SYMBOL ${formatter.format(absolute)}"
    }

    private fun normalizeDigits(input: String): String {
        val builder = StringBuilder(input.length)
        for (ch in input) {
            val index = BENGALI_DIGITS.indexOf(ch)
            builder.append(if (index >= 0) '0' + index else ch)
        }
        return builder.toString()
    }
}
