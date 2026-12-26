
package com.amarhisab.app.data.repositories

import com.amarhisab.app.R
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.CashbookTotals
import com.amarhisab.app.data.models.CashDirection
import com.amarhisab.app.data.models.CashEntrySource
import com.amarhisab.app.data.models.CashbookAdjustmentType
import com.amarhisab.app.data.models.CashbookEntry
import com.amarhisab.app.data.models.CashbookSummary
import com.amarhisab.app.data.models.CashbookUiState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import java.util.Calendar

/**
 * Daily physical cashbook.
 *
 * Cash received at sale time is counted once.
 * Later due collections only increase cash, not income.
 * Only CASH payment methods affect physical cash.
 */
class CashbookRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val cashbookDao = database.cashbookDao()
    private val adjustmentDao = database.cashbookAdjustmentDao()
    private val businessDao = database.businessDao()

    fun observeTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<CashbookTotals> {
        return if (endMillis <= startMillis) {
            flowOf(EMPTY_TOTALS)
        } else {
            cashbookDao.observeTotals(businessId, startMillis, endMillis)
        }
    }

    fun observeAllTimeTotals(businessId: Long): Flow<CashbookTotals> {
        return observeTotals(
            businessId,
            Validators.MIN_DATE_MILLIS,
            Validators.MAX_DATE_MILLIS
        )
    }

    /**
     * Observes one complete local calendar day.
     *
     * Opening balance =
     * previous cash movements + opening balance + previous owner movements.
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

        val previousTotals = observeTotals(
            businessId,
            Validators.MIN_DATE_MILLIS,
            startMillis
        )

        val dayTotals = observeTotals(
            businessId,
            startMillis,
            endMillis
        )

        val transactions = cashbookDao.observeTransactionEntries(
            businessId,
            startMillis,
            endMillis
        )

        val payments = cashbookDao.observePaymentEntries(
            businessId,
            startMillis,
            endMillis
        )

        val adjustments = adjustmentDao.observeBefore(
            businessId,
            endMillis
        )

        return combine(
            previousTotals,
            dayTotals,
            transactions,
            payments,
            adjustments
        ) { previous, today, transactionRows, paymentRows, adjustmentRows ->

            val openingAdjustment = adjustmentRows
                .filter {
                    it.type == CashbookAdjustmentType.OPENING_BALANCE
                }
                .sumOf { it.amountPoisha }

            val previousOwnerDeposits = adjustmentRows
                .filter {
                    it.type == CashbookAdjustmentType.OWNER_DEPOSIT &&
                        it.effectiveDate < startMillis
                }
                .sumOf { it.amountPoisha }

            val previousOwnerWithdrawals = adjustmentRows
                .filter {
                    it.type == CashbookAdjustmentType.OWNER_WITHDRAWAL &&
                        it.effectiveDate < startMillis
                }
                .sumOf { it.amountPoisha }

            val openingBalance =
                previous.netCashPoisha +
                openingAdjustment +
                previousOwnerDeposits -
                previousOwnerWithdrawals

            val dayEntries = mutableListOf<CashbookEntry>()

            transactionRows.forEach { row ->
                val isIncome = row.type == "INCOME"

                dayEntries.add(
                    CashbookEntry(
                        id = row.id,
                        titleRes = if (isIncome) {
                            R.string.cashbook_entry_cash_income
                        } else {
                            R.string.cashbook_entry_cash_expense
                        },
                        note = row.note,
                        amountPoisha = row.amountPoisha,
                        direction = if (isIncome) {
                            CashDirection.IN
                        } else {
                            CashDirection.OUT
                        },
                        dateMillis = row.transactionDate,
                        source = CashEntrySource.TRANSACTION,
                        referenceId = row.id
                    )
                )
            }

            paymentRows.forEach { row ->
                val isCollection = row.direction == "RECEIVABLE"

                dayEntries.add(
                    CashbookEntry(
                        id = -row.id,
                        titleRes = when {
                            isCollection && row.partyName.isBlank() ->
                                R.string.cashbook_entry_due_collection
                            isCollection ->
                                R.string.cashbook_entry_due_collection_from
                            row.partyName.isBlank() ->
                                R.string.cashbook_entry_payable_payment
                            else ->
                                R.string.cashbook_entry_payable_payment_to
                        },
                        titleArg = row.partyName.takeIf { it.isNotBlank() },
                        note = row.note,
                        amountPoisha = row.amountPoisha,
                        direction = if (isCollection) {
                            CashDirection.IN
                        } else {
                            CashDirection.OUT
                        },
                        dateMillis = row.paymentDate,
                        source = CashEntrySource.DUE_PAYMENT,
                        referenceId = row.id
                    )
                )
            }

            adjustmentRows
                .filter {
                    it.type != CashbookAdjustmentType.OPENING_BALANCE &&
                        it.effectiveDate >= startMillis &&
                        it.effectiveDate < endMillis
                }
                .forEach { adjustment ->

                    val isDeposit =
                        adjustment.type == CashbookAdjustmentType.OWNER_DEPOSIT

                    dayEntries.add(
                        CashbookEntry(
                            id = Long.MIN_VALUE + adjustment.id,
                            titleRes = if (isDeposit) {
                                R.string.cashbook_entry_owner_deposit
                            } else {
                                R.string.cashbook_entry_owner_withdrawal
                            },
                            note = adjustment.note,
                            amountPoisha = adjustment.amountPoisha,
                            direction = if (isDeposit) {
                                CashDirection.IN
                            } else {
                                CashDirection.OUT
                            },
                            dateMillis = adjustment.effectiveDate,
                            source = CashEntrySource.OWNER_MOVEMENT,
                            referenceId = adjustment.id
                        )
                    )
                }

            val sortedEntries = dayEntries.sortedWith(
                compareBy<CashbookEntry> { it.dateMillis }
                    .thenBy { it.id }
            )

            var runningBalance = openingBalance

            val entriesWithBalance = sortedEntries.map { entry ->
                val before = runningBalance

                runningBalance = if (entry.direction == CashDirection.IN) {
                    runningBalance + entry.amountPoisha
                } else {
                    runningBalance - entry.amountPoisha
                }

                entry.copy(
                    balanceBeforePoisha = before,
                    balanceAfterPoisha = runningBalance
                )
            }

            val todayOwnerDeposits = adjustmentRows
                .filter {
                    it.type == CashbookAdjustmentType.OWNER_DEPOSIT &&
                        it.effectiveDate >= startMillis &&
                        it.effectiveDate < endMillis
                }
                .sumOf { it.amountPoisha }

            val todayOwnerWithdrawals = adjustmentRows
                .filter {
                    it.type == CashbookAdjustmentType.OWNER_WITHDRAWAL &&
                        it.effectiveDate >= startMillis &&
                        it.effectiveDate < endMillis
                }
                .sumOf { it.amountPoisha }

            val cashIn =
                today.totalCashInPoisha + todayOwnerDeposits

            val cashOut =
                today.totalCashOutPoisha + todayOwnerWithdrawals

            CashbookUiState(
                isLoading = false,
                businessId = businessId,
                selectedDateMillis = selectedDateMillis,
                summary = CashbookSummary(
                    openingBalancePoisha = openingBalance,
                    cashInPoisha = cashIn,
                    cashOutPoisha = cashOut
                ),
                entries = entriesWithBalance
            )
        }.flowOn(ioDispatcher)
    }

    suspend fun getTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): RepoResult<CashbookTotals> = repoCall(ioDispatcher) {

        if (endMillis <= startMillis) {
            return@repoCall RepoResult.Failure(
                RepoError.Validation(
                    ValidationField.DATE,
                    ValidationProblem.INVALID
                )
            )
        }

        val business = businessDao.getById(businessId)

        if (business == null || business.isDeleted) {
            return@repoCall RepoResult.Failure(RepoError.NotFound)
        }

        RepoResult.Success(
            cashbookDao.getTotals(
                businessId,
                startMillis,
                endMillis
            )
        )
    }

    suspend fun getAllTimeTotals(
        businessId: Long
    ): RepoResult<CashbookTotals> {
        return getTotals(
            businessId,
            Validators.MIN_DATE_MILLIS,
            Validators.MAX_DATE_MILLIS
        )
    }

    private companion object {
        val EMPTY_TOTALS = CashbookTotals(
            incomeCashInPoisha = 0L,
            collectionsCashInPoisha = 0L,
            expenseCashOutPoisha = 0L,
            payablePaymentsCashOutPoisha = 0L
        )
    }
}
