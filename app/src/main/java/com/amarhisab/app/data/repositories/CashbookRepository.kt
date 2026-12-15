
package com.amarhisab.app.data.repositories

import com.amarhisab.app.data.database.PaymentHistoryItem
import com.amarhisab.app.data.models.CashDirection
import com.amarhisab.app.data.models.CashEntrySource
import com.amarhisab.app.data.models.CashbookEntry
import com.amarhisab.app.data.models.CashbookSummary
import com.amarhisab.app.data.models.CashbookUiState
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.TransactionType
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Builds the cashbook from existing CASH transactions and CASH due payments.
 *
 * No financial rows are copied or duplicated.
 * Non-cash transactions and voided payments are excluded.
 */
class CashbookRepository(
    private val transactionRepository: TransactionRepository,
    private val paymentRepository: PaymentRepository
) {

    /**
     * Observes the cashbook for the selected local calendar day.
     *
     * Opening balance = all earlier cash-in minus cash-out.
     * Closing balance = opening balance + today's cash-in - today's cash-out.
     */
    fun observeDay(
        businessId: Long,
        selectedDateMillis: Long
    ): Flow<CashbookUiState> {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = selectedDateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val startMillis = calendar.timeInMillis
        calendar.add(Calendar.DAY_OF_MONTH, 1)
        val endMillis = calendar.timeInMillis

        val transactionsFlow =
            transactionRepository.observeTransactions(businessId)

        // Read the full payment history up to the selected day's end.
        val paymentsFlow =
            paymentRepository.observeHistoryInRange(
                businessId = businessId,
                startMillis = 0L,
                endMillis = endMillis
            )

        return combine(
            transactionsFlow,
            paymentsFlow
        ) { transactions, paymentItems ->
            val entries = mutableListOf<CashbookEntry>()

            var openingIn = 0L
            var openingOut = 0L
            var todayIn = 0L
            var todayOut = 0L

            transactions.forEach { transaction ->
                if (transaction.paymentMethod != PaymentMethod.CASH) {
                    return@forEach
                }

                val isToday =
                    transaction.transactionDate >= startMillis &&
                    transaction.transactionDate < endMillis

                val direction =
                    if (transaction.type == TransactionType.INCOME) {
                        CashDirection.IN
                    } else {
                        CashDirection.OUT
                    }

                if (isToday) {
                    if (direction == CashDirection.IN) {
                        todayIn += transaction.amountPoisha
                    } else {
                        todayOut += transaction.amountPoisha
                    }

                    entries.add(
                        CashbookEntry(
                            id = transaction.id,
                            title = if (direction == CashDirection.IN) {
                                "নগদ জমা"
                            } else {
                                "নগদ খরচ"
                            },
                            note = transaction.note,
                            amountPoisha = transaction.amountPoisha,
                            direction = direction,
                            dateMillis = transaction.transactionDate,
                            source = CashEntrySource.TRANSACTION,
                            referenceId = transaction.id
                        )
                    )
                } else if (transaction.transactionDate < startMillis) {
                    if (direction == CashDirection.IN) {
                        openingIn += transaction.amountPoisha
                    } else {
                        openingOut += transaction.amountPoisha
                    }
                }
            }

            paymentItems.forEach { item: PaymentHistoryItem ->
                val payment = item.payment

                if (payment.isVoided ||
                    payment.paymentMethod != PaymentMethod.CASH
                ) {
                    return@forEach
                }

                val direction =
                    if (item.dueDirection == DueDirection.RECEIVABLE) {
                        CashDirection.IN
                    } else {
                        CashDirection.OUT
                    }

                val isToday =
                    payment.paymentDate >= startMillis &&
                    payment.paymentDate < endMillis

                if (isToday) {
                    if (direction == CashDirection.IN) {
                        todayIn += payment.amountPoisha
                    } else {
                        todayOut += payment.amountPoisha
                    }

                    entries.add(
                        CashbookEntry(
                            id = -payment.id,
                            title = if (direction == CashDirection.IN) {
                                "বাকি আদায়"
                            } else {
                                "পেমেন্ট দেওয়া"
                            },
                            note = payment.note.ifBlank {
                                item.duePartyName
                            },
                            amountPoisha = payment.amountPoisha,
                            direction = direction,
                            dateMillis = payment.paymentDate,
                            source = CashEntrySource.DUE_PAYMENT,
                            referenceId = payment.id
                        )
                    )
                } else if (payment.paymentDate < startMillis) {
                    if (direction == CashDirection.IN) {
                        openingIn += payment.amountPoisha
                    } else {
                        openingOut += payment.amountPoisha
                    }
                }
            }

            val summary = CashbookSummary(
                openingBalancePoisha = openingIn - openingOut,
                cashInPoisha = todayIn,
                cashOutPoisha = todayOut
            )

            CashbookUiState(
                isLoading = false,
                businessId = businessId,
                selectedDateMillis = startMillis,
                summary = summary,
                entries = entries.sortedByDescending { it.dateMillis }
            )
        }
    }
}
