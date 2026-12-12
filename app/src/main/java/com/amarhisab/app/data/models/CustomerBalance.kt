package com.amarhisab.app.data.models

import com.amarhisab.app.utils.Money

/**
 * Receivable totals for one customer (sums of Long poisha, exact integer math).
 * totalDuePoisha      = everything the customer owes in total
 * totalReceivedPoisha = everything the customer has paid so far
 */
data class CustomerBalance(
    val customerId: Long,
    val name: String,
    val phone: String,
    val totalDuePoisha: Long,
    val totalReceivedPoisha: Long
) {
    /** Still unpaid. Calculated with BigDecimal through Money. */
    val outstandingPoisha: Long
        get() = Money.subtract(totalDuePoisha, totalReceivedPoisha)
}