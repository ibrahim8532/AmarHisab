
package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.SaleHistoryRow
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.DueKind
import com.amarhisab.app.data.models.DueRecord
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.SaleItem
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.SaleDraft
import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.data.sale.SaleDraftEntry
import com.amarhisab.app.data.sale.SaleDraftLogic
import com.amarhisab.app.utils.Money
import com.amarhisab.app.utils.Quantity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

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

data class BatchSaleResult(
    val entryCount: Int,
    val totalPoisha: Long,
    val receivedPoisha: Long,
    val creditPoisha: Long
)

/**
 * Result of pressing Done on the batch list. On failure nothing was
 * saved (all-or-nothing) and [Failure.invalidIndex] / [Failure.invalidDraftId]
 * say which entry is wrong; invalidDraftId is null when the in-progress
 * form entry is the wrong one, and invalidIndex is -1 when no single
 * entry is to blame.
 */
sealed class BatchResult {
    data class Success(val value: BatchSaleResult) : BatchResult()
    data class Failure(
        val error: RepoError,
        val invalidIndex: Int = -1,
        val invalidDraftId: Long? = null
    ) : BatchResult()
}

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
    private val customerDao = database.customerDao()
    private val incomeCategoryDao = database.incomeCategoryDao()
    private val draftDao = database.saleDraftDao()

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
        database.withTransaction<RepoResult<SaleResult>> {
            addSaleInTransaction(businessId, input)
        }
    }

    /**
     * Validates and writes one sale. MUST be called inside
     * database.withTransaction; batch Done calls it once per entry inside
     * the single batch transaction, so accounting rules stay identical.
     */
    private suspend fun addSaleInTransaction(
        businessId: Long,
        input: MultiSaleInput
    ): RepoResult<SaleResult> {

        val requestId = input.requestId.trim()

        if (
            requestId.isEmpty() ||
            requestId.length > MAX_REQUEST_ID_LENGTH
        ) {
            return RepoResult.Failure(RepoError.Unexpected)
        }

        if (input.items.isEmpty()) {
            return outOfRange()
        }

        if (input.items.size > MAX_SALE_ITEMS) {
            return outOfRange()
        }

        val creditDueDate = Validators.optionalDate(
            ValidationField.DUE_DATE,
            input.creditDueDate
        ).getOrElse { return it }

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
                return outOfRange()
            }

            val price = Validators.positiveAmount(
                item.unitPricePoisha
            ).getOrElse { return it }

            val lineTotal = Quantity.lineTotalPoisha(
                price,
                item.quantityMilli
            ) ?: return outOfRange()

            if (
                lineTotal <= 0L ||
                lineTotal > Validators.MAX_AMOUNT_POISHA - totalPoisha
            ) {
                return outOfRange()
            }

            totalPoisha += lineTotal
        }

        Validators.positiveAmount(totalPoisha)
            .getOrElse { return it }

        val received = input.receivedNowPoisha ?: totalPoisha

        if (received < 0L || received > totalPoisha) {
            return outOfRange()
        }

        val credit = Money.subtract(totalPoisha, received)

        val creditCustomerId: Long? =
            if (credit > 0L) {
                input.customerId ?: return RepoResult.Failure(
                    RepoError.Validation(
                        ValidationField.CUSTOMER,
                        ValidationProblem.REQUIRED
                    )
                )
            } else {
                null
            }

        return run {

            // Prevent duplicate saves.
            if (
                transactionDao.countByRequestId(
                    businessId,
                    requestId
                ) > 0
            ) {
                return RepoResult.Failure(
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
                    return RepoResult.Failure(
                        RepoError.NotFound
                    )
                }

                if (!product.unit.accepts(item.quantityMilli)) {
                    return RepoResult.Failure(
                        RepoError.Validation(
                            ValidationField.AMOUNT,
                            ValidationProblem.INVALID
                        )
                    )
                }

                val lineTotal = Quantity.lineTotalPoisha(
                    item.unitPricePoisha,
                    item.quantityMilli
                ) ?: return outOfRange()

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
                is RepoResult.Failure -> return income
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

    // ---------- Batch sale drafts ----------

    /** The day's batch list, oldest first. Drafts are not in the accounts yet. */
    fun observeDraftList(businessId: Long): Flow<List<SaleDraft>> =
        draftDao.observeList(businessId)

    /** The autosaved in-progress form entry, if any. */
    fun observeInProgressDraft(businessId: Long): Flow<SaleDraft?> =
        draftDao.observeInProgress(businessId)

    /**
     * Autosaves the form being filled. At most one in-progress row per
     * business; a blank form clears it instead of storing an empty row.
     */
    suspend fun saveInProgressDraft(
        businessId: Long,
        entry: SaleDraftEntry
    ): RepoResult<Unit> = repoCall(ioDispatcher) {
        database.withTransaction<RepoResult<Unit>> {
            if (!entry.hasMeaningfulInput) {
                draftDao.deleteInProgress(businessId)
                return@withTransaction RepoResult.Success(Unit)
            }
            val now = clock.nowMillis()
            val payload = SaleDraftLogic.encode(entry)
            val existing = draftDao.getInProgress(businessId)
            if (existing == null) {
                draftDao.insert(
                    SaleDraft(
                        businessId = businessId,
                        requestId = entry.requestId,
                        isInProgress = true,
                        payload = payload,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                draftDao.update(
                    existing.copy(
                        requestId = entry.requestId,
                        payload = payload,
                        updatedAt = now
                    )
                )
            }
            RepoResult.Success(Unit)
        }
    }

    suspend fun clearInProgressDraft(businessId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            draftDao.deleteInProgress(businessId)
            RepoResult.Success(Unit)
        }

    /**
     * Moves the form entry into the batch list (or updates the list entry
     * being edited) and clears the in-progress autosave, in one
     * transaction so the entry can never exist twice or vanish.
     * Returns the list draft id.
     */
    suspend fun addDraftToList(
        businessId: Long,
        entry: SaleDraftEntry
    ): RepoResult<Long> = repoCall(ioDispatcher) {
        database.withTransaction<RepoResult<Long>> {
            val now = clock.nowMillis()
            val editingId = entry.editingDraftId
            val editing = editingId?.let { draftDao.getById(businessId, it) }
                ?.takeIf { !it.isInProgress }
            val stored = entry.copy(editingDraftId = null)
            val draftId: Long = if (editing != null) {
                // Keep the original requestId: it is this entry's identity.
                val kept = stored.copy(requestId = editing.requestId)
                draftDao.update(
                    editing.copy(
                        payload = SaleDraftLogic.encode(kept),
                        updatedAt = now
                    )
                )
                editing.id
            } else {
                draftDao.insert(
                    SaleDraft(
                        businessId = businessId,
                        requestId = entry.requestId,
                        isInProgress = false,
                        payload = SaleDraftLogic.encode(stored),
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            draftDao.deleteInProgress(businessId)
            RepoResult.Success(draftId)
        }
    }

    /** Removes one entry from the batch list. Accounts are untouched. */
    suspend fun deleteDraft(businessId: Long, draftId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            draftDao.deleteById(businessId, draftId)
            RepoResult.Success(Unit)
        }

    /** Thrown inside the Done transaction to force a full rollback. */
    private class BatchAbort(
        val index: Int,
        val draftId: Long?,
        val error: RepoError
    ) : Exception()

    /**
     * Done: saves every list entry (plus [formEntry] when the form holds
     * an entry; an edited entry is replaced, not duplicated) as separate
     * sales in ONE database transaction. New customers are created inside
     * the same transaction. Drafts are cleared only inside that
     * transaction, so any failure leaves the whole list intact and saves
     * nothing. Each entry keeps its draft requestId, so a retry after a
     * failure or restart cannot duplicate a sale.
     */
    suspend fun completeBatch(
        businessId: Long,
        formEntry: SaleDraftEntry?
    ): BatchResult = withContext(ioDispatcher) {
        try {
            database.withTransaction<BatchResult> {
                val drafts = draftDao.getList(businessId)

                // Assemble entries with their draft ids (null = form entry).
                val assembled = mutableListOf<Pair<Long?, SaleDraftEntry>>()
                drafts.forEachIndexed { index, draft ->
                    val entry = SaleDraftLogic.decode(draft.payload)
                        ?: throw BatchAbort(index, draft.id, RepoError.Unexpected)
                    assembled.add(draft.id to entry.copy(requestId = draft.requestId))
                }
                if (formEntry != null && formEntry.hasMeaningfulInput) {
                    val editingId = formEntry.editingDraftId
                    val replaceAt = assembled.indexOfFirst { it.first == editingId }
                    if (editingId != null && replaceAt >= 0) {
                        val original = assembled[replaceAt]
                        assembled[replaceAt] = original.first to
                            formEntry.copy(
                                requestId = original.second.requestId,
                                editingDraftId = null
                            )
                    } else {
                        assembled.add(null to formEntry.copy(editingDraftId = null))
                    }
                }
                if (assembled.isEmpty()) {
                    throw BatchAbort(
                        -1, null,
                        RepoError.Validation(
                            ValidationField.AMOUNT, ValidationProblem.REQUIRED
                        )
                    )
                }

                // Pre-validate everything before any write.
                val seenRequestIds = HashSet<String>()
                val prepared = ArrayList<PreparedEntry>(assembled.size)
                assembled.forEachIndexed { index, (draftId, entry) ->
                    fun abort(error: RepoError): Nothing =
                        throw BatchAbort(index, draftId, error)

                    if (entry.requestId.isBlank() ||
                        entry.requestId.length > MAX_REQUEST_ID_LENGTH ||
                        !seenRequestIds.add(entry.requestId)
                    ) {
                        abort(RepoError.Unexpected)
                    }
                    if (transactionDao.countByRequestId(
                            businessId, entry.requestId
                        ) > 0
                    ) {
                        abort(
                            RepoError.Blocked(
                                BlockReason.TRANSACTION_ALREADY_SAVED
                            )
                        )
                    }

                    val validation = SaleDraftLogic.validate(entry)
                    val amounts = validation.amounts
                    if (!validation.isValid || amounts == null) {
                        abort(
                            RepoError.Validation(
                                ValidationField.AMOUNT,
                                ValidationProblem.INVALID
                            )
                        )
                    }

                    // Products must still exist, be active and accept quantity.
                    val items = entry.filledLines.map { line ->
                        val productId = line.productId
                            ?: abort(
                                RepoError.Validation(
                                    ValidationField.AMOUNT,
                                    ValidationProblem.INVALID
                                )
                            )
                        val product = productDao.getById(businessId, productId)
                        if (product == null || product.isDeleted) {
                            abort(RepoError.NotFound)
                        }
                        val quantity = Quantity.parse(line.quantityText)
                            ?: abort(
                                RepoError.Validation(
                                    ValidationField.AMOUNT,
                                    ValidationProblem.INVALID
                                )
                            )
                        if (!product.unit.accepts(quantity)) {
                            abort(
                                RepoError.Validation(
                                    ValidationField.AMOUNT,
                                    ValidationProblem.INVALID
                                )
                            )
                        }
                        val price = com.amarhisab.app.utils.Money
                            .parse(line.unitPriceText.trim())
                            ?: abort(
                                RepoError.Validation(
                                    ValidationField.AMOUNT,
                                    ValidationProblem.INVALID
                                )
                            )
                        SaleLineInput(productId, quantity, price)
                    }

                    if (entry.customerId != null) {
                        val customer =
                            customerDao.getById(businessId, entry.customerId)
                        if (customer == null || customer.isDeleted) {
                            abort(
                                RepoError.Validation(
                                    ValidationField.CUSTOMER,
                                    ValidationProblem.INVALID
                                )
                            )
                        }
                    }
                    if (entry.categoryId != null) {
                        val category =
                            incomeCategoryDao.getById(businessId, entry.categoryId)
                        if (category == null || category.isDeleted) {
                            abort(
                                RepoError.Validation(
                                    ValidationField.CATEGORY,
                                    ValidationProblem.INVALID
                                )
                            )
                        }
                    }
                    val newName = if (entry.newCustomerName.isNotBlank()) {
                        Validators.requiredText(
                            ValidationField.NAME, entry.newCustomerName
                        ).getOrElse { abort(it.error) }
                    } else {
                        ""
                    }
                    val newPhone = if (newName.isNotEmpty()) {
                        Validators.phone(entry.newCustomerPhone)
                            .getOrElse { abort(it.error) }
                    } else {
                        ""
                    }
                    val paymentMethod = PaymentMethod.entries
                        .firstOrNull { it.name == entry.paymentMethodName }
                        ?: abort(RepoError.Unexpected)

                    val zone = ZoneId.systemDefault()
                    val timeOfDay = Instant.ofEpochMilli(clock.nowMillis())
                        .atZone(zone).toLocalTime()
                    val transactionDate = LocalDate
                        .ofEpochDay(entry.saleDateEpochDay)
                        .atTime(timeOfDay).atZone(zone)
                        .toInstant().toEpochMilli()
                    Validators.date(ValidationField.DATE, transactionDate)
                        .getOrElse { abort(it.error) }
                    val creditDueMillis =
                        if (amounts.creditPoisha > 0L) {
                            entry.creditDueDateEpochDay?.let { epochDay ->
                                LocalDate.ofEpochDay(epochDay)
                                    .atStartOfDay(zone)
                                    .toInstant().toEpochMilli()
                            }
                        } else {
                            null
                        }
                    Validators.optionalDate(
                        ValidationField.DUE_DATE, creditDueMillis
                    ).getOrElse { abort(it.error) }

                    prepared.add(
                        PreparedEntry(
                            draftId = draftId,
                            entry = entry,
                            items = items,
                            receivedPoisha = amounts.receivedPoisha,
                            totalPoisha = amounts.totalPoisha,
                            creditPoisha = amounts.creditPoisha,
                            newCustomerName = newName,
                            newCustomerPhone = newPhone,
                            paymentMethod = paymentMethod,
                            transactionDate = transactionDate,
                            creditDueMillis = creditDueMillis
                        )
                    )
                }

                // Writes. Any failure here throws, rolling back everything.
                val createdCustomers = HashMap<String, Long>()
                var totalAll = 0L
                var receivedAll = 0L
                var creditAll = 0L
                prepared.forEachIndexed { index, item ->
                    var customerId = item.entry.customerId
                    if (customerId == null && item.newCustomerName.isNotEmpty()) {
                        val key = item.newCustomerName.lowercase() + "|" +
                            item.newCustomerPhone.filter { it.isDigit() }
                        customerId = createdCustomers[key] ?: run {
                            val now = clock.nowMillis()
                            val newId = customerDao.insert(
                                Customer(
                                    businessId = businessId,
                                    name = item.newCustomerName,
                                    phone = item.newCustomerPhone,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                            createdCustomers[key] = newId
                            newId
                        }
                    }

                    val result = addSaleInTransaction(
                        businessId,
                        MultiSaleInput(
                            items = item.items,
                            transactionDate = item.transactionDate,
                            requestId = item.entry.requestId,
                            receivedNowPoisha = item.receivedPoisha,
                            creditDueDate = item.creditDueMillis,
                            categoryId = item.entry.categoryId,
                            customerId = customerId,
                            paymentMethod = item.paymentMethod,
                            note = item.entry.note
                        )
                    )
                    when (result) {
                        is RepoResult.Success -> {
                            totalAll += item.totalPoisha
                            receivedAll += item.receivedPoisha
                            creditAll += item.creditPoisha
                        }
                        is RepoResult.Failure ->
                            throw BatchAbort(index, item.draftId, result.error)
                    }
                }

                // Only now, inside the successful transaction, clear drafts.
                draftDao.deleteAll(businessId)

                BatchResult.Success(
                    BatchSaleResult(
                        entryCount = prepared.size,
                        totalPoisha = totalAll,
                        receivedPoisha = receivedAll,
                        creditPoisha = creditAll
                    )
                )
            }
        } catch (e: BatchAbort) {
            BatchResult.Failure(e.error, e.index, e.draftId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BatchResult.Failure(RepoError.Unexpected)
        }
    }

    private class PreparedEntry(
        val draftId: Long?,
        val entry: SaleDraftEntry,
        val items: List<SaleLineInput>,
        val receivedPoisha: Long,
        val totalPoisha: Long,
        val creditPoisha: Long,
        val newCustomerName: String,
        val newCustomerPhone: String,
        val paymentMethod: PaymentMethod,
        val transactionDate: Long,
        val creditDueMillis: Long?
    )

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
