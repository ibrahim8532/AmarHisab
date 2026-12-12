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

    /** Adds an income or expense transaction and returns its new id. */
    suspend fun addTransaction(
        businessId: Long,
        type: TransactionType,
        input: TransactionInput
    ): RepoResult<Long> = repoCall(ioDispatcher) {
        val clean = validate(input).getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Long>> {
            if (!businessIsUsable(businessId)) return@withTransaction notFound()

            checkReferences(
                businessId = businessId,
                type = type,
                categoryId = clean.categoryId,
                customerId = clean.customerId,
                keepCategoryId = null,
                keepCustomerId = null
            ).getOrElse { return@withTransaction it }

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
                    updatedAt = now
                )
            )
            RepoResult.Success(newId)
        }
    }

    // ---------- Edit ----------

    /**
     * Edits a transaction. Its type and business never change. If the transaction
     * already uses a category or customer that has since been archived or deleted,
     * keeping that same one is allowed; choosing a different one must be a current one.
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
                    updatedAt = clock.nowMillis()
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
     */
    suspend fun deleteTransaction(businessId: Long, transactionId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                val existing = transactionDao.getById(businessId, transactionId)
                if (existing == null || existing.isDeleted) return@withTransaction notFound()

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

    private companion object {
        const val MAX_RECENT = 500
    }
}