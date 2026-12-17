package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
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
 * What the user fills in on the sale (income) form.
 *
 * - [quantityMilli]: parse the typed text with Quantity.parse first (thousandths).
 * - [unitPricePoisha]: parse the typed text with Validators.amountText first.
 * - [requestId]: ONE value per Save action. Create it once when the form opens
 *   (PaymentRepository.newRequestId() makes a suitable one) and reuse the same value
 *   for every retry of the same save. Saving the same value twice creates only one
 *   sale.
 * - [receivedNowPoisha]: money received at the time of the sale, from 0 to the total.
 *   Null means the whole total was received now. Less than the total means the rest
 *   is credit: a customer must be chosen, and a receivable due is created for it.
 *   0 means a full credit sale.
 * - [paymentMethod]: how the money received now was paid. Only CASH counts as
 *   physical cash in the cashbook.
 * - [creditDueDate]: optional date the customer promised to pay the credit part.
 * - The unit is NOT part of the input: it is read from the product inside the save
 *   transaction, so it can never be out of date.
 * - The total is NOT part of the input either: it is always calculated here as
 *   unit price x quantity, so the saved income can never disagree with its lines.
 * - [categoryId] must be an income category; [customerId] is optional unless there
 *   is a credit part.
 * - [transactionDate]: date and time, epoch milliseconds.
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

/**
 * What a saved sale gives back: the new income id and the total that was saved, how
 * much was received now, how much is credit, and the id of the credit due (null when
 * nothing is owed).
 */
data class SaleResult(
    val transactionId: Long,
    val totalPoisha: Long,
    val receivedNowPoisha: Long = totalPoisha,
    val creditPoisha: Long = 0L,
    val dueId: Long? = null
)

/**
 * Saves a sale as ONE income transaction for the full amount, plus its product line
 * and, when part of it is on credit, the customer's receivable due, atomically.
 *
 * Accounting rule (final): the full sale amount is income on the sale date, whether
 * it was paid in cash, bought on credit, or both. Collecting the credit later never
 * creates another income: it only reduces the receivable (see PaymentRepository) and
 * adds cash-in to the cashbook.
 *
 * - The income row is created by TransactionRepository.addWithinTransaction, so all
 *   its checks apply (business, category type, customer, date, amount, note).
 * - Income, SaleItem and due are written in the same database transaction. If any
 *   write throws, everything is rolled back, so there is never an income without its
 *   sale line, or a credit without its due, or the reverse. Checks that return a
 *   failure all happen BEFORE the first write, because a returned failure does not
 *   roll back by itself.
 * - The product's name and unit are copied into the line, so renaming the product
 *   or changing its unit later does not change old sales.
 * - The quantity must suit the product's unit (a whole number for pieces).
 * - Writes run on [ioDispatcher] through repoCall, never on the main thread.
 */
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

    /** The product lines of one income transaction (for a sale detail screen). */
    fun observeSaleItems(businessId: Long, transactionId: Long): Flow<List<SaleItem>> =
        saleItemDao.observeByTransaction(businessId, transactionId)

    // ---------- Add ----------

    /**
     * Saves a sale. Failure kinds:
     * - requestId empty or too long: Unexpected (a programming error)
     * - quantity not above 0, above the maximum, price invalid, the total is 0 or too
     *   large, or the received amount is below 0 or above the total:
     *   Validation(AMOUNT, OUT_OF_RANGE)
     * - credit part but no customer chosen: Validation(CUSTOMER, REQUIRED)
     * - the same requestId was already saved: Blocked(TRANSACTION_ALREADY_SAVED)
     * - quantity not allowed for the product's unit (for example 2.5 pieces):
     *   Validation(AMOUNT, INVALID)
     * - product missing, deleted, or from another business: NotFound
     * - anything TransactionRepository refuses (date, category, customer, note,
     *   business): passed through unchanged
     */
    suspend fun addSale(businessId: Long, input: SaleInput): RepoResult<SaleResult> =
        repoCall(ioDispatcher) {
            val requestId = input.requestId.trim()
            if (requestId.isEmpty() || requestId.length > MAX_REQUEST_ID_LENGTH) {
                return@repoCall RepoResult.Failure(RepoError.Unexpected)
            }

            if (input.quantityMilli <= 0L || input.quantityMilli > MAX_QUANTITY_MILLI) {
                return@repoCall outOfRange()
            }
            val unitPrice = Validators.positiveAmount(input.unitPricePoisha)
                .getOrElse { return@repoCall it }
            val total = Quantity.lineTotalPoisha(unitPrice, input.quantityMilli)
                ?: return@repoCall outOfRange()
            Validators.positiveAmount(total).getOrElse { return@repoCall it }

            // Cash/credit split. received + credit always equals the total exactly.
            val received = input.receivedNowPoisha ?: total
            if (received < 0L || received > total) return@repoCall outOfRange()
            val credit = Money.subtract(total, received)

            val creditDueDate = Validators.optionalDate(
                ValidationField.DUE_DATE, input.creditDueDate
            ).getOrElse { return@repoCall it }

            // The customer who owes the credit part. Required when there is credit.
            val creditCustomerId: Long? = if (credit > 0L) {
                input.customerId ?: return@repoCall RepoResult.Failure(
                    RepoError.Validation(ValidationField.CUSTOMER, ValidationProblem.REQUIRED)
                )
            } else {
                null
            }

            database.withTransaction<RepoResult<SaleResult>> {
                // A retry of an already saved sale stops here, before anything else.
                if (transactionDao.countByRequestId(businessId, requestId) > 0) {
                    return@withTransaction RepoResult.Failure(
                        RepoError.Blocked(BlockReason.TRANSACTION_ALREADY_SAVED)
                    )
                }

                val product = productDao.getById(businessId, input.productId)
                if (product == null || product.isDeleted) {
                    return@withTransaction RepoResult.Failure(RepoError.NotFound)
                }

                // The quantity must suit this product's unit (pieces: whole numbers).
                if (!product.unit.accepts(input.quantityMilli)) {
                    return@withTransaction RepoResult.Failure(
                        RepoError.Validation(ValidationField.AMOUNT, ValidationProblem.INVALID)
                    )
                }

                // 1. The one INCOME transaction, for the FULL amount. Only the cash
                //    actually received now (and only if the method is CASH) is
                //    remembered for the cashbook. This step can return a failure, but
                //    it does so before it writes anything.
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

                // 2. The credit part: a receivable due for the customer, linked to this
                //    sale. From here on every write either succeeds or throws (which
                //    rolls back the income too).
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

                // 3. The product line.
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
            RepoError.Validation(ValidationField.AMOUNT, ValidationProblem.OUT_OF_RANGE)
        )

    private companion object {
        /** 9,999,999.999 : the largest value Quantity.parse accepts (7 integer digits). */
        const val MAX_QUANTITY_MILLI = 9_999_999_999L

        const val MAX_REQUEST_ID_LENGTH = 64
    }
}