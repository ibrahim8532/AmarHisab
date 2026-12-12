package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AddPaymentResult
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.PaymentHistoryItem
import com.amarhisab.app.data.database.VoidPaymentResult
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.Payment
import com.amarhisab.app.data.models.PaymentMethod
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow

data class PaymentInput(
    val dueId: Long,
    val amountPoisha: Long,
    val paymentDate: Long,
    val requestId: String,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val note: String? = null
)

class PaymentRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: AppClock = AppClock.System
) {
    private val paymentDao = database.paymentDao()
    private val businessDao = database.businessDao()

    fun observePaymentsForDue(
        businessId: Long,
        dueId: Long
    ): Flow<List<Payment>> =
        paymentDao.observeByDue(businessId, dueId)

    fun observeActivePaymentsForDue(
        businessId: Long,
        dueId: Long
    ): Flow<List<Payment>> =
        paymentDao.observeActiveByDue(businessId, dueId)

    fun observeHistory(
        businessId: Long,
        limit: Int = 50
    ): Flow<List<PaymentHistoryItem>> =
        paymentDao.observeHistory(businessId, limit.coerceIn(1, MAX_HISTORY))

    fun observeHistoryInRange(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<PaymentHistoryItem>> =
        paymentDao.observeHistoryInRange(businessId, startMillis, endMillis)

    fun observeHistoryForCustomer(
        businessId: Long,
        customerId: Long
    ): Flow<List<PaymentHistoryItem>> =
        paymentDao.observeByCustomer(businessId, customerId)

    fun observeTotalInRange(
        businessId: Long,
        direction: DueDirection,
        startMillis: Long,
        endMillis: Long
    ): Flow<Long> =
        paymentDao.observeTotalInRange(
            businessId,
            direction,
            startMillis,
            endMillis
        )

    suspend fun getPayment(
        businessId: Long,
        paymentId: Long
    ): RepoResult<Payment> =
        repoCall(ioDispatcher) {
            val payment = paymentDao.getById(businessId, paymentId)
            if (payment == null) notFound()
            else RepoResult.Success(payment)
        }

    suspend fun addPayment(
        businessId: Long,
        input: PaymentInput
    ): RepoResult<Long> =
        repoCall(ioDispatcher) {
            val amount = Validators.positiveAmount(input.amountPoisha)
                .getOrElse { return@repoCall it }

            val date = Validators.date(
                ValidationField.DATE,
                input.paymentDate
            ).getOrElse { return@repoCall it }

            val note = Validators.optionalText(
                ValidationField.NOTES,
                input.note,
                Validators.MAX_NOTES_LENGTH,
                multiline = true
            ).getOrElse { return@repoCall it }

            val requestId = input.requestId.trim()

            if (requestId.isEmpty() ||
                requestId.length > MAX_REQUEST_ID_LENGTH
            ) {
                return@repoCall RepoResult.Failure(RepoError.Unexpected)
            }

            database.withTransaction<RepoResult<Long>> {
                val business = businessDao.getById(businessId)

                if (business == null || business.isDeleted) {
                    return@withTransaction notFound()
                }

                val payment = Payment(
                    businessId = businessId,
                    dueRecordId = input.dueId,
                    amountPoisha = amount,
                    paymentDate = date,
                    paymentMethod = input.paymentMethod,
                    note = note,
                    requestId = requestId,
                    createdAt = clock.nowMillis()
                )

                when (
                    val result = paymentDao.addPayment(
                        payment,
                        clock.nowMillis()
                    )
                ) {
                    is AddPaymentResult.Success ->
                        RepoResult.Success(result.paymentId)

                    AddPaymentResult.Duplicate ->
                        RepoResult.Failure(
                            RepoError.Blocked(
                                BlockReason.PAYMENT_ALREADY_SAVED
                            )
                        )

                    AddPaymentResult.InvalidAmount ->
                        RepoResult.Failure(
                            RepoError.Validation(
                                ValidationField.AMOUNT,
                                ValidationProblem.OUT_OF_RANGE
                            )
                        )

                    AddPaymentResult.DueNotFound -> notFound()

                    is AddPaymentResult.ExceedsOutstanding ->
                        RepoResult.Failure(
                            RepoError.Blocked(
                                BlockReason.PAYMENT_EXCEEDS_OUTSTANDING
                            )
                        )
                }
            }
        }

    suspend fun voidPayment(
        businessId: Long,
        paymentId: Long
    ): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                when (
                    paymentDao.voidPayment(
                        businessId,
                        paymentId,
                        clock.nowMillis()
                    )
                ) {
                    VoidPaymentResult.Success ->
                        RepoResult.Success(Unit)

                    VoidPaymentResult.AlreadyVoided ->
                        RepoResult.Success(Unit)

                    VoidPaymentResult.NotFound -> notFound()
                }
            }
        }

    suspend fun countInconsistentDues(
        businessId: Long
    ): RepoResult<Int> =
        repoCall(ioDispatcher) {
            RepoResult.Success(
                paymentDao.countInconsistentDues(businessId)
            )
        }

    private fun notFound(): RepoResult.Failure =
        RepoResult.Failure(RepoError.NotFound)

    companion object {
        private const val MAX_HISTORY = 500
        private const val MAX_REQUEST_ID_LENGTH = 64

        fun newRequestId(): String =
            UUID.randomUUID().toString()
    }
}