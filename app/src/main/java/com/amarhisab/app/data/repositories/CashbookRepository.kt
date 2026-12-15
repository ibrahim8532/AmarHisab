
package com.amarhisab.app.data.repositories

import com.amarhisab.app.data.database.PaymentHistoryItem
import com.amarhisab.app.data.models.CashDirection
import com.amarhisab.app.data.models.CashEntrySource
import com.amarhisab.app.data.models.CashbookAdjustmentType
import com.amarhisab.app.data.models.CashbookEntry
import com.amarhisab.app.data.models.CashbookSummary
import com.amarhisab.app.data.models.CashbookUiState
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.TransactionType
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class CashbookRepository(
    private val transactionRepository: TransactionRepository,
    private val paymentRepository: PaymentRepository,
    private val adjustmentRepository: CashbookAdjustmentRepository
) {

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

        val paymentsFlow =
            paymentRepository.observeHistoryInRange(
                businessId = businessId,
                startMillis = 0L,
                endMillis = endMillis
            )

        val adjustmentsFlow =
            adjustmentRepository.observeBefore(
                businessId = businessId,
                endMillis = endMillis
            )

        return combine(
            transactionsFlow,
            paymentsFlow,
            adjustmentsFlow
        ) { transactions, paymentItems, adjustments ->

            val entries = mutableListOf<CashbookEntry>()

            var openingIn = 0L
            var openingOut = 0L
            var todayIn = 0L
            var todayOut = 0L

            // Cash income and expenses.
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

            // Cash received from customers and paid to suppliers.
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

            // Opening balance and owner's cash movements.
            adjustments.forEach { adjustment ->

                when (adjustment.type) {

                    CashbookAdjustmentType.OPENING_BALANCE -> {
                        // Opening balance applies from its effective date.
                        openingIn += adjustment.amountPoisha
                    }

                    CashbookAdjustmentType.OWNER_DEPOSIT -> {

                        if (adjustment.effectiveDate < startMillis) {

                            openingIn += adjustment.amountPoisha

                        } else if (adjustment.effectiveDate < endMillis) {

                            todayIn += adjustment.amountPoisha

                            entries.add(
                                CashbookEntry(
                                    id = Long.MIN_VALUE + adjustment.id,
                                    title = "মালিকের জমা",
                                    note = adjustment.note,
                                    amountPoisha = adjustment.amountPoisha,
                                    direction = CashDirection.IN,
                                    dateMillis = adjustment.effectiveDate,
                                    source = CashEntrySource.OWNER_MOVEMENT,
                                    referenceId = adjustment.id
                                )
                            )
                        }
                    }

                    CashbookAdjustmentType.OWNER_WITHDRAWAL -> {

                        if (adjustment.effectiveDate < startMillis) {

                            openingOut += adjustment.amountPoisha

                        } else if (adjustment.effectiveDate < endMillis) {

                            todayOut += adjustment.amountPoisha

                            entries.add(
                                CashbookEntry(
                                    id = Long.MIN_VALUE + adjustment.id,
                                    title = "মালিকের উত্তোলন",
                                    note = adjustment.note,
                                    amountPoisha = adjustment.amountPoisha,
                                    direction = CashDirection.OUT,
                                    dateMillis = adjustment.effectiveDate,
                                    source = CashEntrySource.OWNER_MOVEMENT,
                                    referenceId = adjustment.id
                                )
                            )
                        }
                    }
                }
            }

            // Calculate balance before and after every transaction.
            var runningBalance = openingIn - openingOut

            val entriesWithBalance = entries
                .sortedWith(
                    compareBy<CashbookEntry> { it.dateMillis }
                        .thenBy { it.source.ordinal }
                        .thenBy { it.referenceId }
                )
                .map { entry ->

                    val before = runningBalance

                    runningBalance =
                        if (entry.direction == CashDirection.IN) {
                            runningBalance + entry.amountPoisha
                        } else {
                            runningBalance - entry.amountPoisha
                        }

                    entry.copy(
                        balanceBeforePoisha = before,
                        balanceAfterPoisha = runningBalance
                    )
                }

            CashbookUiState(
                isLoading = false,
                businessId = businessId,
                selectedDateMillis = startMillis,
                summary = CashbookSummary(
                    openingBalancePoisha = openingIn - openingOut,
                    cashInPoisha = todayIn,
                    cashOutPoisha = todayOut
                ),
                entries = entriesWithBalance.sortedByDescending {
                    it.dateMillis
                }
            )
        }
    }
}
