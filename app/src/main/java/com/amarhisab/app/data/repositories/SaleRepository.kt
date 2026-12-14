package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.SaleItem
import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.utils.Quantity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow

/**
 * What the user fills in on the sale (income) form.
 *
 * - [quantityMilli]: parse the typed text with Quantity.parse first (thousandths).
 * - [unitPricePoisha]: parse the typed text with Validators.amountText first.
 * - The unit is NOT part of the input: it is read from the product inside the save
 *   transaction, so it can never be out of date.
 * - The total is NOT part of the input either: it is always calculated here as
 *   unit price x quantity, so the saved income can never disagree with its lines.
 * - [categoryId] must be an income category; [customerId] is optional.
 * - [transactionDate]: date and time, epoch milliseconds.
 */
data class SaleInput(
    val productId: Long,
    val quantityMilli: Long,
    val unitPricePoisha: Long,
    val transactionDate: Long,
    val categoryId: Long? = null,
    val customerId: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val note: String? = null
)

/** What a saved sale gives back: the new income id and the total that was saved. */
data class SaleResult(
    val transactionId: Long,
    val totalPoisha: Long
)

/**
 * Saves a sale as an INCOME transaction plus its product line, atomically.
 *
 * - The income row is created by TransactionRepository.addTransaction, so all its
 *   checks apply (business, category type, customer, date, amount, note).
 * - The product line (SaleItem) is written in the same database transaction. If it
 *   fails for any reason, the income row is rolled back too, so there is never an
 *   income without its sale line, or the reverse.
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

    // ---------- Observe ----------

    /** The product lines of one income transaction (for a sale detail screen). */
    fun observeSaleItems(businessId: Long, transactionId: Long): Flow<List<SaleItem>> =
        saleItemDao.observeByTransaction(businessId, transactionId)

    /**
     * Observe sale history between two timestamps.
     * Results are newest first.
     */
    fun observeSalesInRange(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<com.amarhisab.app.data.database.SaleHistoryRow>> =
        saleItemDao.observeSalesInRange(
            businessId = businessId,
            startMillis = startMillis,
            endMillis = endMillis
        )

    // ---------- Add ----------

    /**
     * Saves a sale. Failure kinds:
     * - quantity not above 0, above the maximum, price invalid, or the total is 0 or too
     *   large: Validation(AMOUNT, OUT_OF_RANGE)
     * - quantity not allowed for the product's unit (for example 2.5 pieces):
     *   Validation(AMOUNT, INVALID)
     * - product missing, deleted, or from another business: NotFound
     * - anything TransactionRepository.addTransaction refuses (date, category,
     *   customer, note, business): passed through unchanged
     */
    suspend fun addSale(businessId: Long, input: SaleInput): RepoResult<SaleResult> =
        repoCall(ioDispatcher) {
            if (input.quantityMilli <= 0L || input.quantityMilli > MAX_QUANTITY_MILLI) {
                return@repoCall outOfRange()
            }
            val unitPrice = Validators.positiveAmount(input.unitPricePoisha)
                .getOrElse { return@repoCall it }
            val total = Quantity.lineTotalPoisha(unitPrice, input.quantityMilli)
                ?: return@repoCall outOfRange()
            Validators.positiveAmount(total).getOrElse { return@repoCall it }

            database.withTransaction<RepoResult<SaleResult>> {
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

                val income = transactionRepository.addTransaction(
                    businessId = businessId,
                    type = TransactionType.INCOME,
                    input = TransactionInput(
                        amountPoisha = total,
                        transactionDate = input.transactionDate,
                        categoryId = input.categoryId,
                        customerId = input.customerId,
                        paymentMethod = input.paymentMethod,
                        note = input.note
                    )
                )
                val transactionId = when (income) {
                    is RepoResult.Success -> income.value
                    is RepoResult.Failure -> return@withTransaction income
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
                        createdAt = clock.nowMillis()
                    )
                )

                RepoResult.Success(SaleResult(transactionId, total))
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
    }
}