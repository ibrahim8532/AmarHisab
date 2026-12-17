package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.DueKind
import com.amarhisab.app.data.models.DueRecord
import com.amarhisab.app.utils.Money
import kotlinx.coroutines.flow.Flow

/** A due with the customer's name (null when the due has no customer, e.g. a loan). */
data class DueListItem(
    @Embedded val due: DueRecord,
    val customerName: String?
) {
    /** Amount still unpaid, calculated with BigDecimal through Money. */
    val outstandingPoisha: Long
        get() = Money.subtract(due.principalPoisha, due.paidPoisha)
}

/** Sums for a group of dues. Outstanding = principal - paid. */
data class DueTotals(
    val totalPrincipalPoisha: Long,
    val totalPaidPoisha: Long
) {
    val outstandingPoisha: Long
        get() = Money.subtract(totalPrincipalPoisha, totalPaidPoisha)
}

private const val DUE_LIST_SELECT =
    "SELECT d.*, c.name AS customerName FROM due_records d " +
        "LEFT JOIN customers c ON c.id = d.customerId AND c.businessId = d.businessId "

private const val DUE_TOTALS_SELECT =
    "SELECT COALESCE(SUM(principalPoisha), 0) AS totalPrincipalPoisha, " +
        "COALESCE(SUM(paidPoisha), 0) AS totalPaidPoisha FROM due_records "

/**
 * There is deliberately no @Update and no @Delete here.
 *  - paidPoisha and status may only change through PaymentDao (atomic with the payment row).
 *  - direction, kind and customer are fixed after creation, so ledgers never shift.
 *  - Removal is a soft delete only.
 */
@Dao
interface DueRecordDao {

    // ---------- Write ----------

    @Insert
    suspend fun insert(due: DueRecord): Long

    /** Used by restore only. */
    @Insert
    suspend fun insertAll(dues: List<DueRecord>): List<Long>

    /**
     * Edits the safe fields. Refuses (returns 0) if the new principal is below the amount
     * already paid. Status is recalculated from the paid amount.
     */
        @Query(
        "UPDATE due_records SET partyName = :partyName, principalPoisha = :newPrincipalPoisha, " +
            "dueDate = :dueDate, note = :note, " +
            "status = CASE WHEN paidPoisha >= :newPrincipalPoisha THEN 'PAID' " +
            "WHEN paidPoisha > 0 THEN 'PARTIAL' ELSE 'OPEN' END, " +
            "updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id AND isDeleted = 0 " +
            "AND transactionId IS NULL " +
            "AND :newPrincipalPoisha >= paidPoisha AND :newPrincipalPoisha > 0"
    )
    suspend fun updateDetails(
        businessId: Long,
        id: Long,
        partyName: String,
        newPrincipalPoisha: Long,
        dueDate: Long?,
        note: String,
        now: Long
    ): Int

        /** Soft delete only. Payments stay in the database. */
    @Query(
        "UPDATE due_records SET isDeleted = 1, updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id AND isDeleted = 0"
    )
    suspend fun softDelete(businessId: Long, id: Long, now: Long): Int

    @Query(
        "UPDATE due_records SET isDeleted = 0, updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id AND isDeleted = 1"
    )
    suspend fun restore(businessId: Long, id: Long, now: Long): Int

    // ---------- Single record ----------

    @Query("SELECT * FROM due_records WHERE businessId = :businessId AND id = :id")
    suspend fun getById(businessId: Long, id: Long): DueRecord?

    @Query(DUE_LIST_SELECT + "WHERE d.businessId = :businessId AND d.id = :id")
    fun observeItem(businessId: Long, id: Long): Flow<DueListItem?>

    /**
     * The due created from the credit part of a sale, or null when the transaction has
     * none (a full cash sale, or any other transaction). Soft-deleted dues are included.
     * The unique index on transactionId means there is at most one.
     */
    @Query(
        "SELECT * FROM due_records WHERE businessId = :businessId " +
            "AND transactionId = :transactionId"
    )
    suspend fun getByTransactionId(businessId: Long, transactionId: Long): DueRecord?

    // ---------- Lists ----------

    /** RECEIVABLE or PAYABLE, newest first. Includes paid dues (history). */
    @Query(
        DUE_LIST_SELECT +
            "WHERE d.businessId = :businessId AND d.isDeleted = 0 AND d.direction = :direction " +
            "ORDER BY d.issueDate DESC, d.id DESC"
    )
    fun observeByDirection(businessId: Long, direction: DueDirection): Flow<List<DueListItem>>

    /** Direction + kind: e.g. RECEIVABLE + LOAN = lent money, PAYABLE + LOAN = borrowed. */
    @Query(
        DUE_LIST_SELECT +
            "WHERE d.businessId = :businessId AND d.isDeleted = 0 AND d.direction = :direction " +
            "AND d.kind = :kind ORDER BY d.issueDate DESC, d.id DESC"
    )
    fun observeByDirectionAndKind(
        businessId: Long,
        direction: DueDirection,
        kind: DueKind
    ): Flow<List<DueListItem>>

    /** Only unpaid or partly paid dues; earliest due date first, no-date last. */
    @Query(
        DUE_LIST_SELECT +
            "WHERE d.businessId = :businessId AND d.isDeleted = 0 AND d.direction = :direction " +
            "AND d.status != 'PAID' " +
            "ORDER BY (d.dueDate IS NULL) ASC, d.dueDate ASC, d.id DESC"
    )
    fun observeOutstandingByDirection(
        businessId: Long,
        direction: DueDirection
    ): Flow<List<DueListItem>>

    /** Unpaid dues whose due date has passed. nowMillis = current time. */
    @Query(
        DUE_LIST_SELECT +
            "WHERE d.businessId = :businessId AND d.isDeleted = 0 AND d.status != 'PAID' " +
            "AND d.dueDate IS NOT NULL AND d.dueDate < :nowMillis " +
            "ORDER BY d.dueDate ASC, d.id ASC"
    )
    fun observeOverdue(businessId: Long, nowMillis: Long): Flow<List<DueListItem>>

    /** Customer due history (all dues of one customer), newest first. */
    @Query(
        DUE_LIST_SELECT +
            "WHERE d.businessId = :businessId AND d.customerId = :customerId AND d.isDeleted = 0 " +
            "ORDER BY d.issueDate DESC, d.id DESC"
    )
    fun observeByCustomer(businessId: Long, customerId: Long): Flow<List<DueListItem>>

    // ---------- Totals / outstanding balances ----------

    /** Dashboard: total receivables (RECEIVABLE) or total payables (PAYABLE). */
    @Query(
        DUE_TOTALS_SELECT +
            "WHERE businessId = :businessId AND isDeleted = 0 AND direction = :direction"
    )
    fun observeTotals(businessId: Long, direction: DueDirection): Flow<DueTotals>

    @Query(
        DUE_TOTALS_SELECT +
            "WHERE businessId = :businessId AND isDeleted = 0 AND direction = :direction"
    )
    suspend fun getTotals(businessId: Long, direction: DueDirection): DueTotals

    @Query(
        DUE_TOTALS_SELECT +
            "WHERE businessId = :businessId AND isDeleted = 0 AND direction = :direction " +
            "AND kind = :kind"
    )
    fun observeTotalsByKind(
        businessId: Long,
        direction: DueDirection,
        kind: DueKind
    ): Flow<DueTotals>

    /** Totals for one customer (receivables only, matching CustomerBalance). */
    @Query(
        DUE_TOTALS_SELECT +
            "WHERE businessId = :businessId AND customerId = :customerId AND isDeleted = 0 " +
            "AND direction = 'RECEIVABLE'"
    )
    fun observeCustomerTotals(businessId: Long, customerId: Long): Flow<DueTotals>

    // ---------- Safety checks ----------

    /** Used to block deleting a customer who still owes or is owed money. */
    @Query(
        "SELECT COUNT(*) FROM due_records WHERE businessId = :businessId " +
            "AND customerId = :customerId AND isDeleted = 0 AND status != 'PAID'"
    )
    suspend fun countOutstandingForCustomer(businessId: Long, customerId: Long): Int

    // ---------- Backup ----------

    /** Includes soft-deleted rows so a backup is complete. */
    @Query("SELECT * FROM due_records WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAllIncludingDeleted(businessId: Long): List<DueRecord>
}
