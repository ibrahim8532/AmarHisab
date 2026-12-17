
package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.SaleHistoryRow
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.DueKind
import com.amarhisab.app.data.models.DueRecord
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.SaleItem
import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.utils.Money
import com.amarhisab.app.utils.Quantity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow

data class SaleInput(
    val productId: Long,
    val quantityMilli: Long,
    val unitPricePoisha: Long,
    val transactionDate: Long,
    val requestId: String,
    val receivedNowPoisha: Long? = null,
    val creditDueDate: Long? = null,
    val categoryId: Long? = null,
    val customerId: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val note: String? = null
)

data class SaleResult(
    val transactionId: Long,
    val totalPoisha: Long,
    val receivedNowPoisha: Long = totalPoisha,
    val creditPoisha: Long = 0L,
    val dueId: Long? = null
)

class SaleRepository(
    private val database: AmarHisabDatabase,
    private val transactionRepository: TransactionRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: AppClock = AppClock.System
) {
    private val productDao = database.productDao()
    private val saleItemDao = database.saleItemDao()
    private val transactionDao = database.transactionDao()
    private val dueDao = database.dueRecordDao()

    // ---------- Observe ----------

    fun observeSaleItems(
        businessId: Long,
        transactionId: Long
    ): Flow<List<SaleItem>> =
        saleItemDao.observeByTransaction(businessId, transactionId)

    fun observeSalesInRange(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<SaleHistoryRow>> =
        saleItemDao.observeSalesInRange(
            businessId,
            startMillis,
            endMillis
        )

    // ---------- Add ----------

    suspend fun addSale(
        businessId: Long,
        input: SaleInput
    ): RepoResult<SaleResult> = repoCall(ioDispatcher) {

        val requestId = input.requestId.trim()

        if (requestId.isEmpty() || requestId.length > MAX_REQUEST_ID_LENGTH) {
            return@repoCall RepoResult.Failure(RepoError.Unexpected)
        }

        if (
            input.quantityMilli <= 0L ||
            input.quantityMilli > MAX_QUANTITY_MILLI
        ) {
            return@repoCall outOfRange()
        }

        val unitPrice = Validators.positiveAmount(input.unitPricePoisha)
            .getOrElse { return@repoCall it }

        val total = Quantity.lineTotalPoisha(
            unitPrice,
            input.quantityMilli
        ) ?: return@repoCall outOfRange()

        Validators.positiveAmount(total)
            .getOrElse { return@repoCall it }

        val received = input.receivedNowPoisha ?: total

        if (received < 0L || received > total) {
            return@repoCall outOfRange()
        }

        val credit = Money.subtract(total, received)

        val creditDueDate = Validators.optionalDate(
            ValidationField.DUE_DATE,
            input.creditDueDate
        ).getOrElse { return@repoCall it }

        val creditCustomerId: Long? = if (credit > 0L) {
            input.customerId ?: return@repoCall RepoResult.Failure(
                RepoError.Validation(
                    ValidationField.CUSTOMER,
                    ValidationProblem.REQUIRED
                )
            )
        } else {
            null
        }

        database.withTransaction<RepoResult<SaleResult>> {

            if (transactionDao.countByRequestId(businessId, requestId) > 0) {
                return@withTransaction RepoResult.Failure(
                    RepoError.Blocked(
                        BlockReason.TRANSACTION_ALREADY_SAVED
                    )
                )
            }

            val product = productDao.getById(
                businessId,
                input.productId
            )

            if (product == null || product.isDeleted) {
                return@withTransaction RepoResult.Failure(
                    RepoError.NotFound
                )
            }

            if (!product.unit.accepts(input.quantityMilli)) {
                return@withTransaction RepoResult.Failure(
                    RepoError.Validation(
                        ValidationField.AMOUNT,
                        ValidationProblem.INVALID
                    )
                )
            }

            val income = transactionRepository.addWithinTransaction(
                businessId = businessId,
                type = TransactionType.INCOME,
                input = TransactionInput(
                    amountPoisha = total,
                    transactionDate = input.transactionDate,
                    categoryId = input.categoryId,
                    customerId = input.customerId,
                    paymentMethod = input.paymentMethod,
                    note = input.note
                ),
                paidAtEntryPoisha = TransactionRepository.cashPart(
                    input.paymentMethod,
                    received
                ),
                requestId = requestId
            )

            val transactionId = when (income) {
                is RepoResult.Success -> income.value
                is RepoResult.Failure -> return@withTransaction income
            }

            val now = clock.nowMillis()

            val dueId: Long? = if (creditCustomerId != null) {
                dueDao.insert(
                    DueRecord(
                        businessId = businessId,
                        direction = DueDirection.RECEIVABLE,
                        kind = DueKind.DUE,
                        customerId = creditCustomerId,
                        partyName = "",
                        principalPoisha = credit,
                        issueDate = input.transactionDate,
                        dueDate = creditDueDate,
                        createdAt = now,
                        updatedAt = now,
                        transactionId = transactionId
                    )
                )
            } else {
                null
            }

            saleItemDao.insert(
                SaleItem(
                    businessId = businessId,
                    transactionId = transactionId,
                    productId = product.id,
                    productName = product.name,
                    unit = product.unit,
                    quantityMilli = input.quantityMilli,
                    unitPricePoisha = unitPrice,
                    createdAt = now
                )
            )

            RepoResult.Success(
                SaleResult(
                    transactionId = transactionId,
                    totalPoisha = total,
                    receivedNowPoisha = received,
                    creditPoisha = credit,
                    dueId = dueId
                )
            )
        }
    }

    // ---------- Helpers ----------

    private fun outOfRange(): RepoResult.Failure =
        RepoResult.Failure(
            RepoError.Validation(
                ValidationField.AMOUNT,
                ValidationProblem.OUT_OF_RANGE
            )
        )

    private companion object {
        const val MAX_QUANTITY_MILLI = 9_999_999_999L
        const val MAX_REQUEST_ID_LENGTH = 64
    }
}
