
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

/**
 * One product line in a sale.
 * All money values are in poisha.
 */
data class SaleLineInput(
    val productId: Long,
    val quantityMilli: Long,
    val unitPricePoisha: Long
)

/**
 * Input for a sale containing one or more products.
 */
data class MultiSaleInput(
    val items: List<SaleLineInput>,
    val transactionDate: Long,
    val requestId: String,
    val receivedNowPoisha: Long? = null,
    val creditDueDate: Long? = null,
    val categoryId: Long? = null,
    val customerId: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val note: String? = null
)

/**
 * Kept for compatibility with existing single-product callers.
 */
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

    // ---------- Backward-compatible single-product sale ----------

    suspend fun addSale(
        businessId: Long,
        input: SaleInput
    ): RepoResult<SaleResult> =
        addSale(
            businessId,
            MultiSaleInput(
                items = listOf(
                    SaleLineInput(
                        productId = input.productId,
                        quantityMilli = input.quantityMilli,
                        unitPricePoisha = input.unitPricePoisha
                    )
                ),
                transactionDate = input.transactionDate,
                requestId = input.requestId,
                receivedNowPoisha = input.receivedNowPoisha,
                creditDueDate = input.creditDueDate,
                categoryId = input.categoryId,
                customerId = input.customerId,
                paymentMethod = input.paymentMethod,
                note = input.note
            )
        )

    // ---------- Multiple-product sale ----------

    suspend fun addSale(
        businessId: Long,
        input: MultiSaleInput
    ): RepoResult<SaleResult> = repoCall(ioDispatcher) {

        val requestId = input.requestId.trim()

        if (
            requestId.isEmpty() ||
            requestId.length > MAX_REQUEST_ID_LENGTH
        ) {
            return@repoCall RepoResult.Failure(RepoError.Unexpected)
        }

        if (input.items.isEmpty()) {
            return@repoCall outOfRange()
        }

        if (input.items.size > MAX_SALE_ITEMS) {
            return@repoCall outOfRange()
        }

        val creditDueDate = Validators.optionalDate(
            ValidationField.DUE_DATE,
            input.creditDueDate
        ).getOrElse { return@repoCall it }

        /*
         * Validate every line and calculate the total.
         * Product existence and unit are checked again inside the DB transaction.
         */
        var totalPoisha = 0L

        for (item in input.items) {

            if (
                item.quantityMilli <= 0L ||
                item.quantityMilli > MAX_QUANTITY_MILLI
            ) {
                return@repoCall outOfRange()
            }

            val price = Validators.positiveAmount(
                item.unitPricePoisha
            ).getOrElse { return@repoCall it }

            val lineTotal = Quantity.lineTotalPoisha(
                price,
                item.quantityMilli
            ) ?: return@repoCall outOfRange()

            if (
                lineTotal <= 0L ||
                lineTotal > Validators.MAX_AMOUNT_POISHA - totalPoisha
            ) {
                return@repoCall outOfRange()
            }

            totalPoisha += lineTotal
        }

        Validators.positiveAmount(totalPoisha)
            .getOrElse { return@repoCall it }

        val received = input.receivedNowPoisha ?: totalPoisha

        if (received < 0L || received > totalPoisha) {
            return@repoCall outOfRange()
        }

        val credit = Money.subtract(totalPoisha, received)

        val creditCustomerId: Long? =
            if (credit > 0L) {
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

            // Prevent duplicate saves.
            if (
                transactionDao.countByRequestId(
                    businessId,
                    requestId
                ) > 0
            ) {
                return@withTransaction RepoResult.Failure(
                    RepoError.Blocked(
                        BlockReason.TRANSACTION_ALREADY_SAVED
                    )
                )
            }

            /*
             * Load and validate all products before creating the transaction.
             */
            val products = mutableListOf<com.amarhisab.app.data.models.Product>()
            val lineTotals = mutableListOf<Long>()

            for (item in input.items) {

                val product = productDao.getById(
                    businessId,
                    item.productId
                )

                if (product == null || product.isDeleted) {
                    return@withTransaction RepoResult.Failure(
                        RepoError.NotFound
                    )
                }

                if (!product.unit.accepts(item.quantityMilli)) {
                    return@withTransaction RepoResult.Failure(
                        RepoError.Validation(
                            ValidationField.AMOUNT,
                            ValidationProblem.INVALID
                        )
                    )
                }

                val lineTotal = Quantity.lineTotalPoisha(
                    item.unitPricePoisha,
                    item.quantityMilli
                ) ?: return@withTransaction outOfRange()

                products.add(product)
                lineTotals.add(lineTotal)
            }

            /*
             * One income transaction for the complete sale.
             * All sale items will be linked to this transaction.
             */
            val income = transactionRepository.addWithinTransaction(
                businessId = businessId,
                type = TransactionType.INCOME,
                input = TransactionInput(
                    amountPoisha = totalPoisha,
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

            /*
             * Create one due for the unpaid part of the complete sale.
             * A fully paid sale creates no due.
             */
            val dueId: Long? =
                if (creditCustomerId != null) {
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

            /*
             * Save every product line under the same transaction.
             */
            for (index in input.items.indices) {

                val item = input.items[index]
                val product = products[index]

                saleItemDao.insert(
                    SaleItem(
                        businessId = businessId,
                        transactionId = transactionId,
                        productId = product.id,
                        productName = product.name,
                        unit = product.unit,
                        quantityMilli = item.quantityMilli,
                        unitPricePoisha = item.unitPricePoisha,
                        createdAt = now
                    )
                )
            }

            RepoResult.Success(
                SaleResult(
                    transactionId = transactionId,
                    totalPoisha = totalPoisha,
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
        const val MAX_SALE_ITEMS = 100
    }
}
