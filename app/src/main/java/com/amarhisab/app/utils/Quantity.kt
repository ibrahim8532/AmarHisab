package com.amarhisab.app.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Quantities are stored as Long thousandths (milli-units):
 * 5 pieces = 5000, 2.5 kg = 2500, 0.25 kg = 250.
 * All arithmetic goes through BigDecimal. Double/Float are never used.
 */
object Quantity {
    private const val SCALE = 3
    private const val MAX_INTEGER_DIGITS = 7
    private const val BENGALI_DIGITS = "০১২৩৪৫৬৭৮৯"

    /**
     * Accepted shapes (after Bengali digits are converted):
     *  - plain digits:        "5", "1000", "0.25", "1250.5"
     *  - thousands grouping:  "1,000", "10,000", "1,000,000", "1,000.5"
     * Grouping must be exact: 1 to 3 digits (not starting with 0), then groups of
     * exactly 3 digits. Commas are never allowed after the decimal point.
     * The decimal part has 1 to 3 digits. The integer part has at most 7 digits
     * (checked separately below).
     */
    private val QUANTITY_REGEX =
        Regex("^(?:\\d+|[1-9]\\d{0,2}(?:,\\d{3})+)(?:\\.\\d{1,3})?$")

    /**
     * Parses what the user typed ("5", "2.5", "২.৫", "1,000", "১,০০০") into thousandths.
     * Returns null when the text is empty, is not a plain number, has a wrong comma
     * grouping ("1,00", "1,,000", "12,00"), has more than 3 decimals, has more than
     * 7 integer digits, or is zero. Negative numbers are not accepted.
     */
    fun parse(input: String): Long? {
        val normalized = normalizeDigits(input).replace(" ", "").trim()

        // Check the grouping BEFORE the commas are removed.
        if (!QUANTITY_REGEX.matches(normalized)) return null

        val integerDigits = normalized.substringBefore('.').count { it.isDigit() }
        if (integerDigits > MAX_INTEGER_DIGITS) return null

        val milli = try {
            BigDecimal(normalized.replace(",", "")).movePointRight(SCALE).longValueExact()
        } catch (e: ArithmeticException) {
            return null
        }
        return if (milli > 0L) milli else null
    }

    /**
     * Total price in poisha = unit price x quantity, rounded half-up to the nearest
     * poisha. Example: price 10.00 (1000 poisha) x 2.5 = 2500 poisha (25.00).
     * Returns null when either value is not above 0 or the result does not fit a Long.
     * The caller must still check the result with Validators.positiveAmount.
     */
    fun lineTotalPoisha(unitPricePoisha: Long, quantityMilli: Long): Long? {
        if (unitPricePoisha <= 0L || quantityMilli <= 0L) return null
        return try {
            BigDecimal.valueOf(unitPricePoisha)
                .multiply(toBigDecimal(quantityMilli))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (e: ArithmeticException) {
            null
        }
    }

    /** Thousandths -> BigDecimal with exactly 3 decimals. */
    fun toBigDecimal(quantityMilli: Long): BigDecimal = BigDecimal.valueOf(quantityMilli, SCALE)

    /** For showing on screen, in the current language: "5", "2.5" or "০.২৫". */
    fun format(quantityMilli: Long, locale: Locale = Locale.getDefault()): String {
        val formatter = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = SCALE
        }
        return formatter.format(toBigDecimal(quantityMilli))
    }

    /** Plain English digits without trailing zeros, for filling an edit field: "2.5". */
    fun toInputText(quantityMilli: Long): String =
        toBigDecimal(quantityMilli).stripTrailingZeros().toPlainString()

    private fun normalizeDigits(input: String): String {
        val builder = StringBuilder(input.length)
        for (ch in input) {
            val index = BENGALI_DIGITS.indexOf(ch)
            builder.append(if (index >= 0) '0' + index else ch)
        }
        return builder.toString()
    }
}