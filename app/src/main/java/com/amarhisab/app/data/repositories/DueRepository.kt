package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.database.DueListItem
import com.amarhisab.app.data.database.DueTotals
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.DueKind
import com.amarhisab.app.data.models.DueRecord
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * What the user fills in on the "Add due / loan" form.
 *
 * - RECEIVABLE + DUE = customer owes me, RECEIVABLE + LOAN = I lent money,
 *   PAYABLE + DUE = I owe others, PAYABLE + LOAN = I borrowed money.
 * - [principalPoisha]: parse the typed text with Validators.amountText first.
 * - [customerId]: only for RECEIVABLE dues. When set, the customer is the other party.
 * - [partyName]: required when there is no customer (lender, supplier, borrower...).
 * - [issueDate] / [dueDate]: epoch milliseconds. dueDate is optional.
 */
data class DueInput(
    val direction: DueDirection,
    val kind: DueKind = DueKind.DUE,
    val principalPoisha: Long,
    val issueDate: Long,
    val dueDate: Long? = null,
    val customerId: Long? = null,
    val partyName: String? = null,
    val note: String? = null
)

/**
 * Create, edit, observe, list, search, delete (soft) and restore dues and loans.
 *
 * - Every call takes a businessId and every DAO call is scoped by it.
 * - paidPoisha and status are never written here: PaymentDao is the only authority.
 * - Direction, kind, customer and issue date are fixed after creation.
 * - Dues are never hard-deleted, and a due that has counted payments can not be deleted.
 * - The credit part of a sale is a due linked to that sale (transactionId is set). It
 *   is created only by SaleRepository, together with the sale, and can not be edited
 *   or deleted here, so the sale and its due always agree.
 * - Writes run on [ioDispatcher] through repoCall, never on the main thread.
 */
class DueRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: AppClock = AppClock.System
) {
    private val dueDao = database.dueRecordDao()
    private val customerDao = database.customerDao()
    private val businessDao = database.businessDao()

    // ---------- Observe ----------

    /**
     * All dues of one direction (newest first), paid ones included. Pass a [kind] to
     * see only dues or only loans.
     */
    fun observeDues(
        businessId: Long,
        direction: DueDirection,
        kind: DueKind? = null
    ): Flow<List<DueListItem>> =
        if (kind == null) {
            dueDao.observeByDirection(businessId, direction)
        } else {
            dueDao.observeByDirectionAndKind(businessId, direction, kind)
        }

    /** Only unpaid or partly paid dues, earliest due date first. */
    fun observeOutstanding(
        businessId: Long,
        direction: DueDirection
    ): Flow<List<DueListItem>> = dueDao.observeOutstandingByDirection(businessId, direction)

    /**
     * Unpaid dues whose due date has passed. [nowMillis] is fixed for the life of the
     * Flow, so collect again (or call again) to move the "now" forward.
     */
    fun observeOverdue(
        businessId: Long,
        nowMillis: Long = clock.nowMillis()
    ): Flow<List<DueListItem>> = dueDao.observeOverdue(businessId, nowMillis)

    /** All dues of one customer (customer due history), newest first. */
    fun observeByCustomer(businessId: Long, customerId: Long): Flow<List<DueListItem>> =
        dueDao.observeByCustomer(businessId, customerId)

    /** One due with its customer name, or null if it does not exist or was deleted. */
    fun observeDue(businessId: Long, dueId: Long): Flow<DueListItem?> =
        dueDao.observeItem(businessId, dueId).map { item ->
            if (item == null || item.due.isDeleted) null else item
        }

    /**
     * Finds dues of one direction whose customer name, party name or note contains
     * [query] (ignoring letter case). A blank query returns everything.
     */
    fun searchDues(
        businessId: Long,
        direction: DueDirection,
        query: String,
        kind: DueKind? = null
    ): Flow<List<DueListItem>> {
        val text = query.trim().take(Validators.MAX_NAME_LENGTH)
        val all = observeDues(businessId, direction, kind)
        if (text.isEmpty()) return all
        return all.map { list ->
            list.filter { item ->
                (item.customerName?.contains(text, ignoreCase = true) == true) ||
                    item.due.partyName.contains(text, ignoreCase = true) ||
                    item.due.note.contains(text, ignoreCase = true)
            }
        }
    }

    // ---------- Totals ----------

    /** Total receivables (RECEIVABLE) or total payables (PAYABLE): principal, paid, outstanding. */
    fun observeTotals(businessId: Long, direction: DueDirection): Flow<DueTotals> =
        dueDao.observeTotals(businessId, direction)

    /** Same, for one kind: for example lent money only (RECEIVABLE + LOAN). */
    fun observeTotalsByKind(
        businessId: Long,
        direction: DueDirection,
        kind: DueKind
    ): Flow<DueTotals> = dueDao.observeTotalsByKind(businessId, direction, kind)

    /** Receivable totals for one customer. */
    fun observeCustomerTotals(businessId: Long, customerId: Long): Flow<DueTotals> =
        dueDao.observeCustomerTotals(businessId, customerId)

    // ---------- Read ----------

    suspend fun getDue(businessId: Long, dueId: Long): RepoResult<DueRecord> =
        repoCall(ioDispatcher) {
            val due = dueDao.getById(businessId, dueId)
            if (due == null || due.isDeleted) notFound() else RepoResult.Success(due)
        }

    // ---------- Add ----------

    /**
     * Creates a due or loan entered by hand and returns its new id. It starts with
     * nothing paid (paidPoisha = 0, status OPEN); payments are added through
     * PaymentRepository. It is not linked to any sale (transactionId stays null).
     * The credit part of a sale is created by SaleRepository, not here.
     */
    suspend fun addDue(businessId: Long, input: DueInput): RepoResult<Long> =
        repoCall(ioDispatcher) {
            val principal = Validators.positiveAmount(input.principalPoisha)
                .getOrElse { return@repoCall it }
            val issueDate = Validators.date(ValidationField.DATE, input.issueDate)
                .getOrElse { return@repoCall it }
            val dueDate = Validators.optionalDate(ValidationField.DUE_DATE, input.dueDate)
                .getOrElse { return@repoCall it }
            val note = Validators.optionalText(
                ValidationField.NOTES, input.note, Validators.MAX_NOTES_LENGTH, multiline = true
            ).getOrElse { return@repoCall it }

            database.withTransaction<RepoResult<Long>> {
                if (!businessIsUsable(businessId)) return@withTransaction notFound()

                val partyName: String
                if (input.customerId != null) {
                    // A customer can only be linked to money the customer owes.
                    if (input.direction != DueDirection.RECEIVABLE) {
                        return@withTransaction invalid(ValidationField.CUSTOMER)
                    }
                    val customer = customerDao.getById(businessId, input.customerId)
                    if (customer == null || customer.isDeleted) {
                        return@withTransaction invalid(ValidationField.CUSTOMER)
                    }
                    partyName = ""
                } else {
                    partyName = Validators.requiredText(ValidationField.PARTY_NAME, input.partyName)
                        .getOrElse { return@withTransaction it }
                }

                val now = clock.nowMillis()
                val newId = dueDao.insert(
                    DueRecord(
                        businessId = businessId,
                        direction = input.direction,
                        kind = input.kind,
                        customerId = input.customerId,
                        partyName = partyName,
                        principalPoisha = principal,
                        issueDate = issueDate,
                        dueDate = dueDate,
                        note = note,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                RepoResult.Success(newId)
            }
        }

    // ---------- Edit ----------

    /**
     * Edits the amount, party name, due date and note of a due. Direction, kind,
     * customer and issue date do not change.
     *
     * Refused (Blocked, DUE_LINKED_TO_SALE) for the credit part of a sale.
     * The new principal must be above 0 and not below what has already been paid
     * (otherwise Validation AMOUNT / OUT_OF_RANGE). The status is re-derived by the
     * database from the paid amount; this function never sets it.
     * [partyName] is required for dues without a customer and ignored for customer dues.
     */
    suspend fun updateDue(
        businessId: Long,
        dueId: Long,
        principalPoisha: Long,
        partyName: String? = null,
        dueDate: Long? = null,
        note: String? = null
    ): RepoResult<Unit> = repoCall(ioDispatcher) {
        val principal = Validators.positiveAmount(principalPoisha)
            .getOrElse { return@repoCall it }
        val cleanDueDate = Validators.optionalDate(ValidationField.DUE_DATE, dueDate)
            .getOrElse { return@repoCall it }
        val cleanNote = Validators.optionalText(
            ValidationField.NOTES, note, Validators.MAX_NOTES_LENGTH, multiline = true
        ).getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Unit>> {
            val existing = dueDao.getById(businessId, dueId)
            if (existing == null || existing.isDeleted) return@withTransaction notFound()

            if (existing.transactionId != null) return@withTransaction linkedToSale()

            if (principal < existing.paidPoisha) {
                return@withTransaction RepoResult.Failure(
                    RepoError.Validation(ValidationField.AMOUNT, ValidationProblem.OUT_OF_RANGE)
                )
            }

            val cleanParty = if (existing.customerId != null) {
                ""
            } else {
                Validators.requiredText(ValidationField.PARTY_NAME, partyName)
                    .getOrElse { return@withTransaction it }
            }

            val rows = dueDao.updateDetails(
                businessId = businessId,
                id = dueId,
                partyName = cleanParty,
                newPrincipalPoisha = principal,
                dueDate = cleanDueDate,
                note = cleanNote,
                now = clock.nowMillis()
            )
            if (rows == 0) {
                RepoResult.Failure(RepoError.Unexpected)
            } else {
                RepoResult.Success(Unit)
            }
        }
    }

    // ---------- Delete (soft) and restore ----------

    /**
     * Soft-deletes a due. Refused while the due is the credit part of a sale
     * (Blocked, DUE_LINKED_TO_SALE), and while any payment still counts toward it
     * (Blocked, DUE_HAS_PAYMENTS, paidPoisha > 0), so recorded money is never hidden.
     * To remove such a due, void its payments first. The row always stays in the
     * database.
     */
    suspend fun deleteDue(businessId: Long, dueId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                val existing = dueDao.getById(businessId, dueId)
                if (existing == null || existing.isDeleted) return@withTransaction notFound()

                if (existing.transactionId != null) return@withTransaction linkedToSale()

                if (existing.paidPoisha > 0L) {
                    return@withTransaction RepoResult.Failure(
                        RepoError.Blocked(BlockReason.DUE_HAS_PAYMENTS)
                    )
                }

                dueDao.softDelete(businessId, dueId, clock.nowMillis())
                RepoResult.Success(Unit)
            }
        }

    /**
     * Brings a soft-deleted due back. Refused if its customer has been deleted in the
     * meantime, so an unpaid due never sits under a deleted customer.
     */
    suspend fun restoreDue(businessId: Long, dueId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                if (!businessIsUsable(businessId)) return@withTransaction notFound()

                val existing = dueDao.getById(businessId, dueId)
                if (existing == null || !existing.isDeleted) return@withTransaction notFound()

                if (existing.customerId != null) {
                    val customer = customerDao.getById(businessId, existing.customerId)
                    if (customer == null || customer.isDeleted) {
                        return@withTransaction invalid(ValidationField.CUSTOMER)
                    }
                }

                dueDao.restore(businessId, dueId, clock.nowMillis())
                RepoResult.Success(Unit)
            }
        }

    // ---------- Helpers ----------

    /** True when the business exists and has not been deleted. */
    private suspend fun businessIsUsable(businessId: Long): Boolean {
        val business = businessDao.getById(businessId)
        return business != null && !business.isDeleted
    }

    private fun notFound(): RepoResult.Failure = RepoResult.Failure(RepoError.NotFound)

    private fun invalid(field: ValidationField): RepoResult.Failure =
        RepoResult.Failure(RepoError.Validation(field, ValidationProblem.INVALID))

    private fun linkedToSale(): RepoResult.Failure =
        RepoResult.Failure(RepoError.Blocked(BlockReason.DUE_LINKED_TO_SALE))
}