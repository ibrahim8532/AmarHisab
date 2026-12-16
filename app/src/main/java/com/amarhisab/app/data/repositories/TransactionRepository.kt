package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.TransactionTotals
import com.amarhisab.app.data.models.PaymentMethod
import com.amarhisab.app.data.models.TransactionRecord
import com.amarhisab.app.data.models.TransactionType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * What the user fills in on the add / edit income or expense form.
 *
 * - [amountPoisha]: parse the typed text with Validators.amountText first.
 * - [categoryId]: an income category id for income, an expense category id for
 *   expense. Null means "no category".
 * - [customerId]: optional link to a customer.
 * - [transactionDate]: date and time, epoch milliseconds.
 */
data class TransactionInput(
    val amountPoisha: Long,
    val transactionDate: Long,
    val categoryId: Long? = null,
    val customerId: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val note: String? = null
)

/**
 * Add, edit, list, observe, search, delete (soft) and restore income and expense
 * transactions.
 *
 * - Every call takes a businessId and every DAO call is scoped by it.
 * - Categories and customers must exist in the same business and not be archived/deleted.
 * - A transaction's type is fixed when it is created and cannot be changed by an edit.
 * - Transactions are never hard-deleted. Deleting sets isDeleted and deletedAt.
 * - Income, expense and profit always use amountPoisha (the full amount).
 *   paidAtEntryPoisha is the cash actually received/paid at the time and is read
 *   only by the cashbook.
 * - A sale with a credit part is created only by SaleRepository (through
 *   [addWithinTransaction]) together with its due. Such a transaction can not be
 *   edited or deleted on its own.
 * - Writes run on [ioDispatcher] through repoCall, never on the main thread.
 */
class TransactionRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: AppClock = AppClock.System
) {
    private val transactionDao = database.transactionDao()
    private val incomeDao = database.incomeCategoryDao()
    private val expenseDao = database.expenseCategoryDao()
    private val customerDao = database.customerDao()
    private val businessDao = database.businessDao()
    private val dueDao = database.dueRecordDao()

    // ---------- Observe ----------

    /** Newest first. [limit] is kept between 1 and 500. For "recent transactions". */
    fun observeRecent(businessId: Long, limit: Int = 10): Flow<List<TransactionRecord>> =
        transactionDao.observeRecent(businessId, limit.coerceIn(1, MAX_RECENT))

    /**
     * Full history, newest first. Pass a [type] for income history or expense history,
     * or leave it null for both together.
     */
    fun observeTransactions(
        businessId: Long,
        type: TransactionType? = null
    ): Flow<List<TransactionRecord>> =
        if (type == null) {
            transactionDao.observeInRange(
                businessId,
                Validators.MIN_DATE_MILLIS,
                Validators.MAX_DATE_MILLIS
            )
        } else {
            transactionDao.observeByType(businessId, type)
        }

    /**
     * Transactions in a date range (start inclusive, end exclusive, epoch milliseconds),
     * newest first. Pass a [type] to see only income or only expenses.
     */
    fun observeInRange(
        businessId: Long,
        startMillis: Long,
        endMillis: Long,
        type: TransactionType? = null
    ): Flow<List<TransactionRecord>> =
        if (type == null) {
            transactionDao.observeInRange(businessId, startMillis, endMillis)
        } else {
            transactionDao.observeInRangeByType(businessId, type, startMillis, endMillis)
        }

    /**
     * Finds transactions whose note contains [query] (ignoring letter case). A blank
     * query returns everything. Newest first.
     */
    fun searchTransactions(
        businessId: Long,
        query: String,
        type: TransactionType? = null
    ): Flow<List<TransactionRecord>> {
        val text = query.trim().take(Validators.MAX_NAME_LENGTH)
        val all = observeTransactions(businessId, type)
        if (text.isEmpty()) return all
        return all.map { list -> list.filter { it.note.contains(text, ignoreCase = true) } }
    }

    /** One transaction, or null if it does not exist in this business or was deleted. */
    fun observeTransaction(businessId: Long, transactionId: Long): Flow<TransactionRecord?> =
        transactionDao.observeById(businessId, transactionId).map { record ->
            if (record == null || record.isDeleted) null else record
        }

    /** Transactions linked to one customer, newest first (part of the customer ledger). */
    fun observeByCustomer(businessId: Long, customerId: Long): Flow<List<TransactionRecord>> =
        transactionDao.observeByCustomer(businessId, customerId)

    /** Number of transactions in a range, e.g. "today's transactions". */
    fun observeCountInRange(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<Int> = transactionDao.observeCountInRange(businessId, startMillis, endMillis)

    /** Income, expense and profit/loss for a range. */
    fun observeTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<TransactionTotals> = transactionDao.observeTotals(businessId, startMillis, endMillis)

    /** All-time income, expense and balance, for the Home screen. */
    fun observeAllTimeTotals(businessId: Long): Flow<TransactionTotals> =
        transactionDao.observeAllTimeTotals(businessId)

    // ---------- Read ----------

    suspend fun getTransaction(
        businessId: Long,
        transactionId: Long
    ): RepoResult<TransactionRecord> = repoCall(ioDispatcher) {
        val record = transactionDao.getById(businessId, transactionId)
        if (record == null || record.isDeleted) notFound() else RepoResult.Success(record)
    }

    // ---------- Add ----------

    /**
     * Adds an income or expense transaction and returns its new id. The whole amount
     * counts as received/paid at once: for the CASH method paidAtEntryPoisha is the
     * full amount, for any other method it is 0 (it does not touch physical cash).
     * For a sale with a credit part use SaleRepository.
     */
    suspend fun addTransaction(
        businessId: Long,
        type: TransactionType,
        input: TransactionInput
    ): RepoResult<Long> = repoCall(ioDispatcher) {
        database.withTransaction<RepoResult<Long>> {
            addWithinTransaction(
                businessId = businessId,
                type = type,
                input = input,
                paidAtEntryPoisha = cashPart(input.paymentMethod, input.amountPoisha),
                requestId = null
            )
        }
    }

    /**
     * Saves one transaction with an explicit cash-received amount and a requestId.
     * Used by SaleRepository for sales (including the credit part of a sale).
     *
     * MUST be called inside database.withTransaction: it does not start its own
     * transaction, so the caller can save the sale item and the due in the same one.
     *
     * - [paidAtEntryPoisha]: cash received at the time, from 0 up to the amount. The
     *   caller works it out with [cashPart]. For EXPENSE only the full-payment value
     *   is accepted (credit purchases are not supported yet).
     * - [requestId]: one value per save action; the same value again returns
     *   Blocked(TRANSACTION_ALREADY_SAVED) and saves nothing. Pass null to skip.
     */
    internal suspend fun addWithinTransaction(
        businessId: Long,
        type: TransactionType,
        input: TransactionInput,
        paidAtEntryPoisha: Long,
        requestId: String?
    ): RepoResult<Long> {
        val clean = validate(input).getOrElse { return it }

        if (paidAtEntryPoisha < 0L || paidAtEntryPoisha > clean.amountPoisha) {
            return RepoResult.Failure(
                RepoError.Validation(ValidationField.AMOUNT, ValidationProblem.OUT_OF_RANGE)
            )
        }
        if (type == TransactionType.EXPENSE &&
            paidAtEntryPoisha != cashPart(clean.paymentMethod, clean.amountPoisha)
        ) {
            return RepoResult.Failure(
                RepoError.Validation(ValidationField.AMOUNT, ValidationProblem.INVALID)
            )
        }

        val cleanRequestId: String? = if (requestId == null) {
            null
        } else {
            val trimmed = requestId.trim()
            if (trimmed.isEmpty() || trimmed.length > MAX_REQUEST_ID_LENGTH) {
                // A missing or oversized requestId is a programming error: without it
                // the duplicate protection would not work.
                return RepoResult.Failure(RepoError.Unexpected)
            }
            trimmed
        }

        if (!businessIsUsable(businessId)) return notFound()

        if (cleanRequestId != null &&
            transactionDao.countByRequestId(businessId, cleanRequestId) > 0
        ) {
            return RepoResult.Failure(
                RepoError.Blocked(BlockReason.TRANSACTION_ALREADY_SAVED)
            )
        }

        checkReferences(
            businessId = businessId,
            type = type,
            categoryId = clean.categoryId,
            customerId = clean.customerId,
            keepCategoryId = null,
            keepCustomerId = null
        ).getOrElse { return it }

        val now = clock.nowMillis()
        val newId = transactionDao.insert(
            TransactionRecord(
                businessId = businessId,
                type = type,
                amountPoisha = clean.amountPoisha,
                incomeCategoryId = if (type == TransactionType.INCOME) clean.categoryId else null,
                expenseCategoryId = if (type == TransactionType.EXPENSE) clean.categoryId else null,
                customerId = clean.customerId,
                paymentMethod = clean.paymentMethod,
                note = clean.note,
                transactionDate = clean.transactionDate,
                createdAt = now,
                updatedAt = now,
                paidAtEntryPoisha = paidAtEntryPoisha,
                requestId = cleanRequestId
            )
        )
        return RepoResult.Success(newId)
    }

    // ---------- Edit ----------

    /**
     * Edits a transaction. Its type and business never change. If the transaction
     * already uses a category or customer that has since been archived or deleted,
     * keeping that same one is allowed; choosing a different one must be a current one.
     *
     * Refused (Blocked, TRANSACTION_HAS_CREDIT) for a sale that has a credit part,
     * because its amount and its due must stay consistent.
     */
    suspend fun updateTransaction(
        businessId: Long,
        transactionId: Long,
        input: TransactionInput
    ): RepoResult<Unit> = repoCall(ioDispatcher) {
        val clean = validate(input).getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Unit>> {
            val existing = transactionDao.getById(businessId, transactionId)
            if (existing == null || existing.isDeleted) return@withTransaction notFound()

            if (dueDao.getByTransactionId(businessId, transactionId) != null) {
                return@withTransaction creditBlocked()
            }

            val keepCategoryId = when (existing.type) {
                TransactionType.INCOME -> existing.incomeCategoryId
                TransactionType.EXPENSE -> existing.expenseCategoryId
            }

            checkReferences(
                businessId = businessId,
                type = existing.type,
                categoryId = clean.categoryId,
                customerId = clean.customerId,
                keepCategoryId = keepCategoryId,
                keepCustomerId = existing.customerId
            ).getOrElse { return@withTransaction it }

            transactionDao.update(
                existing.copy(
                    amountPoisha = clean.amountPoisha,
                    incomeCategoryId =
                        if (existing.type == TransactionType.INCOME) clean.categoryId else null,
                    expenseCategoryId =
                        if (existing.type == TransactionType.EXPENSE) clean.categoryId else null,
                    customerId = clean.customerId,
                    paymentMethod = clean.paymentMethod,
                    note = clean.note,
                    transactionDate = clean.transactionDate,
                    updatedAt = clock.nowMillis(),
                    paidAtEntryPoisha = cashPart(clean.paymentMethod, clean.amountPoisha)
                )
            )
            RepoResult.Success(Unit)
        }
    }

    // ---------- Delete (soft) and restore ----------

    /**
     * Soft-deletes a transaction. The row stays in the database (flagged with
     * isDeleted and deletedAt), disappears from lists and totals, and can be restored.
     * Use restore for an "Undo" action right after deleting.
     *
     * Refused (Blocked, TRANSACTION_HAS_CREDIT) for a sale that has a credit part.
     */
    suspend fun deleteTransaction(businessId: Long, transactionId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                val existing = transactionDao.getById(businessId, transactionId)
                if (existing == null || existing.isDeleted) return@withTransaction notFound()

                if (dueDao.getByTransactionId(businessId, transactionId) != null) {
                    return@withTransaction creditBlocked()
                }

                transactionDao.softDelete(businessId, transactionId, clock.nowMillis())
                RepoResult.Success(Unit)
            }
        }

    /**
     * Brings a soft-deleted transaction back exactly as it was. It is restored even
     * if its category or customer was archived/deleted in the meantime, so history
     * is never lost; the screens still show the archived name.
     */
    suspend fun restoreTransaction(businessId: Long, transactionId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                if (!businessIsUsable(businessId)) return@withTransaction notFound()

                val existing = transactionDao.getById(businessId, transactionId)
                if (existing == null || !existing.isDeleted) return@withTransaction notFound()

                transactionDao.restore(businessId, transactionId, clock.nowMillis())
                RepoResult.Success(Unit)
            }
        }

    // ---------- Helpers ----------

    /** Cleaned input, ready to save. */
    private class CleanInput(
        val amountPoisha: Long,
        val transactionDate: Long,
        val categoryId: Long?,
        val customerId: Long?,
        val paymentMethod: PaymentMethod,
        val note: String
    )

    private fun validate(input: TransactionInput): RepoResult<CleanInput> {
        val amount = Validators.positiveAmount(input.amountPoisha)
            .getOrElse { return it }
        val date = Validators.date(ValidationField.DATE, input.transactionDate)
            .getOrElse { return it }
        val note = Validators.optionalText(
            ValidationField.NOTES, input.note, Validators.MAX_NOTES_LENGTH, multiline = true
        ).getOrElse { return it }

        return RepoResult.Success(
            CleanInput(
                amountPoisha = amount,
                transactionDate = date,
                categoryId = input.categoryId,
                customerId = input.customerId,
                paymentMethod = input.paymentMethod,
                note = note
            )
        )
    }

    /**
     * Checks that the category (looked up only in the table that matches [type]) and
     * the customer exist in this business and are not archived/deleted.
     * [keepCategoryId] / [keepCustomerId] are the values an edited transaction already
     * has: those may stay even if archived/deleted since.
     */
    private suspend fun checkReferences(
        businessId: Long,
        type: TransactionType,
        categoryId: Long?,
        customerId: Long?,
        keepCategoryId: Long?,
        keepCustomerId: Long?
    ): RepoResult<Unit> {
        if (categoryId != null) {
            val usable = when (type) {
                TransactionType.INCOME ->
                    incomeDao.getById(businessId, categoryId)
                        ?.let { !it.isDeleted || categoryId == keepCategoryId }
                TransactionType.EXPENSE ->
                    expenseDao.getById(businessId, categoryId)
                        ?.let { !it.isDeleted || categoryId == keepCategoryId }
            } ?: false
            if (!usable) return invalid(ValidationField.CATEGORY)
        }

        if (customerId != null) {
            val customer = customerDao.getById(businessId, customerId)
            val usable = customer != null && (!customer.isDeleted || customerId == keepCustomerId)
            if (!usable) return invalid(ValidationField.CUSTOMER)
        }

        return RepoResult.Success(Unit)
    }

    /** True when the business exists and has not been deleted. */
    private suspend fun businessIsUsable(businessId: Long): Boolean {
        val business = businessDao.getById(businessId)
        return business != null && !business.isDeleted
    }

    private fun notFound(): RepoResult.Failure = RepoResult.Failure(RepoError.NotFound)

    private fun invalid(field: ValidationField): RepoResult.Failure =
        RepoResult.Failure(RepoError.Validation(field, ValidationProblem.INVALID))

    private fun creditBlocked(): RepoResult.Failure =
        RepoResult.Failure(RepoError.Blocked(BlockReason.TRANSACTION_HAS_CREDIT))

    companion object {
        private const val MAX_RECENT = 500
        private const val MAX_REQUEST_ID_LENGTH = 64

        /**
         * The part of [receivedPoisha] that is physical cash: all of it for the CASH
         * method, nothing for bKash, Nagad, Rocket, bank, card or other. This is what
         * goes into paidAtEntryPoisha, and the cashbook adds it up.
         */
        fun cashPart(method: PaymentMethod, receivedPoisha: Long): Long =
            if (method == PaymentMethod.CASH) receivedPoisha else 0L
    }
}