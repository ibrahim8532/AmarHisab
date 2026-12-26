
package com.amarhisab.app.data.models

import androidx.annotation.StringRes

enum class CashDirection {
    IN,
    OUT
}

enum class CashEntrySource {
    TRANSACTION,
    DUE_PAYMENT,
    OWNER_MOVEMENT
}

data class CashbookEntry(
    val id: Long,
    @StringRes val titleRes: Int,
    val titleArg: String? = null,
    val note: String = "",
    val amountPoisha: Long,
    val direction: CashDirection,
    val dateMillis: Long,
    val source: CashEntrySource,
    val referenceId: Long,
    val balanceBeforePoisha: Long = 0L,
    val balanceAfterPoisha: Long = 0L
)

data class CashbookSummary(
    val openingBalancePoisha: Long = 0L,
    val cashInPoisha: Long = 0L,
    val cashOutPoisha: Long = 0L
) {
    val closingBalancePoisha: Long
        get() = openingBalancePoisha + cashInPoisha - cashOutPoisha
}

data class CashbookUiState(
    val isLoading: Boolean = true,
    val businessId: Long? = null,
    val selectedDateMillis: Long = System.currentTimeMillis(),
    val summary: CashbookSummary = CashbookSummary(),
    val entries: List<CashbookEntry> = emptyList(),
    val errorMessage: String? = null
)
