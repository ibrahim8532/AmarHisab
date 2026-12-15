
package com.amarhisab.app.data.models

/**
 * Cash movement direction.
 * IN = cash received.
 * OUT = cash paid.
 */
enum class CashDirection {
    IN,
    OUT
}

/**
 * Origin of a cashbook entry.
 */
enum class CashEntrySource {
    TRANSACTION,
    DUE_PAYMENT,
    OWNER_MOVEMENT
}

/**
 * A display-ready cashbook row.
 *
 * This is a Kotlin model, not a Room entity.
 * Existing transaction and payment records remain the source of truth.
 */
data class CashbookEntry(
    val id: Long,
    val title: String,
    val note: String = "",
    val amountPoisha: Long,
    val direction: CashDirection,
    val dateMillis: Long,
    val source: CashEntrySource,
    val referenceId: Long
)

/**
 * Daily cashbook summary.
 * All amounts are stored in poisha.
 */
data class CashbookSummary(
    val openingBalancePoisha: Long = 0L,
    val cashInPoisha: Long = 0L,
    val cashOutPoisha: Long = 0L
) {
    val closingBalancePoisha: Long
        get() = openingBalancePoisha + cashInPoisha - cashOutPoisha
}

/**
 * UI state for the cashbook screen.
 */
data class CashbookUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val selectedDateMillis: Long = System.currentTimeMillis(),
    val summary: CashbookSummary = CashbookSummary(),
    val entries: List<CashbookEntry> = emptyList(),
    val errorMessage: String? = null
)
