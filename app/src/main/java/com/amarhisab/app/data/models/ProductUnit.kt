package com.amarhisab.app.data.models

/**
 * The unit a product is sold in. Right now every product is sold by the piece.
 *
 * Room stores this by its name ("PIECE"). To add another unit later (for example
 * KG with allowsFraction = true), just add a value here and its label string:
 * the database column already exists, so no migration is needed.
 *
 * Quantities are stored as Long thousandths (5 pieces = 5000), see utils/Quantity.kt.
 */
enum class ProductUnit(val allowsFraction: Boolean) {
    PIECE(allowsFraction = false);

    /**
     * True when [quantityMilli] is a valid amount for this unit: above 0, and a whole
     * number (a multiple of 1000) for units that do not allow fractions.
     */
    fun accepts(quantityMilli: Long): Boolean =
        quantityMilli > 0L && (allowsFraction || quantityMilli % MILLI_PER_UNIT == 0L)

    companion object {
        const val MILLI_PER_UNIT = 1000L
    }
}