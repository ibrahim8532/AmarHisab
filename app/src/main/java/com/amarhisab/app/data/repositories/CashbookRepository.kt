package com.amarhisab.app.data.repositories

import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.CashbookTotals
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * The cashbook: how much physical cash came in and went out in a period.
 *
 * It only reads. Nothing is stored: the numbers are calculated from transactions
 * (cash received or paid at the time) and payments (cash collected or paid later), so
 * they can never drift from the real records, and an income is never counted twice.
 * Only the CASH payment method counts; bKash, Nagad, Rocket, bank, card and other
 * methods never change the cashbook.
 *
 * - Every call takes a businessId and every query is scoped by it.
 * - Dates are half-open: [startMillis] inclusive, [endMillis] exclusive, epoch
 *   milliseconds, computed in the device time zone like the other repositories.
 * - Database work runs on [ioDispatcher] through repoCall, never on the main thread.
 *
 * Not included yet: opening balance and owner deposits/withdrawals (they need their
 * own tables, added with the cash reconciliation group).
 */
class CashbookRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val cashbookDao = database.cashbookDao()
    private val businessDao = database.businessDao()

    // ---------- Observe ----------

    /**
     * Cash-in and cash-out for a period; updates when transactions or payments change.
     * An empty or reversed range (end not after start) gives all zeros.
     */
    fun observeTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<CashbookTotals> =
        if (endMillis <= startMillis) {
            flowOf(EMPTY_TOTALS)
        } else {
            cashbookDao.observeTotals(businessId, startMillis, endMillis)
        }

    /** Cash-in and cash-out since the beginning, for the Home screen "cash balance". */
    fun observeAllTimeTotals(businessId: Long): Flow<CashbookTotals> =
        observeTotals(businessId, Validators.MIN_DATE_MILLIS, Validators.MAX_DATE_MILLIS)

    // ---------- Read ----------

    /**
     * One-time read of the totals for a period (for reports). Failure kinds:
     * - end not after start: Validation(DATE, INVALID)
     * - business missing or deleted: NotFound
     */
    suspend fun getTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): RepoResult<CashbookTotals> = repoCall(ioDispatcher) {
        if (endMillis <= startMillis) {
            return@repoCall RepoResult.Failure(
                RepoError.Validation(ValidationField.DATE, ValidationProblem.INVALID)
            )
        }

        val business = businessDao.getById(businessId)
        if (business == null || business.isDeleted) {
            return@repoCall RepoResult.Failure(RepoError.NotFound)
        }

        RepoResult.Success(cashbookDao.getTotals(businessId, startMillis, endMillis))
    }

    /** One-time read of the totals since the beginning. */
    suspend fun getAllTimeTotals(businessId: Long): RepoResult<CashbookTotals> =
        getTotals(businessId, Validators.MIN_DATE_MILLIS, Validators.MAX_DATE_MILLIS)

    private companion object {
        val EMPTY_TOTALS = CashbookTotals(
            incomeCashInPoisha = 0L,
            collectionsCashInPoisha = 0L,
            expenseCashOutPoisha = 0L,
            payablePaymentsCashOutPoisha = 0L
        )
    }
}