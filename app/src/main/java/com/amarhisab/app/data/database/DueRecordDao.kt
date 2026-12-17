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

/** A due with the customer's name (null when the due has no customer). */
data class DueListItem(
    @Embedded val due: DueRecord,
    val customerName: String?
) {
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
 * No @Update and no @Delete: paidPoisha and status change only through PaymentDao,
 * and removal is a soft delete only.
 */
@Dao
interface DueRecordDao {

    @Insert
    suspend fun insert(due: DueRecord): Long

    @Insert
    suspend fun insertAll(dues: List<DueRecord>): List<Long>

    @Query(
        "UPDATE due_records SET partyName = :partyName, principalPoisha = :newPrincipalPoisha, " +
            "dueDate = :dueDate, note = :note, " +
            "status = CASE WHEN paidPoisha >= :newPrincipalPoisha THEN 'PAID' " +
            "WHEN paidPoisha > 0 THEN 'PARTIAL' ELSE 'OPEN' END, " +
            "updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id AND isDeleted = 0 " +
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

    @Query("SELECT * FROM due_records WHERE businessId = :businessId AND id = :id")
    suspend fun getById(businessId: Long, id: Long): DueRecord?

    @Query(DUE_LIST_SELECT + "WHERE d.businessId = :businessId AND d.id = :id")
    fun observeItem(businessId: Long, id: Long): Flow<DueListItem?>

    /** The due created from the credit part of a sale, or null if there is none. */
    @Query(
        "SELECT * FROM due_records WHERE businessId = :businessId " +
            "AND transactionId = :transactionId"
    )
    suspend fun getByTransactionId(businessId: Long, transactionId: Long): DueRecord?

    @Query(
        DUE_LIST_SELECT +
            "WHERE d.businessId = :businessId AND d.isDeleted = 0 AND d.direction = :direction " +
            "ORDER BY d.issueDate DESC, d.id DESC"
    )
    fun observeByDirection(businessId: Long, direction: DueDirection): Flow<List<DueListItem>>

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

    @Query(
        DUE_LIST_SELECT +
            "WHERE d.businessId = :businessId AND d.isDeleted = 0 AND d.status != 'PAID' " +
            "AND d.dueDate IS NOT NULL AND d.dueDate < :nowMillis " +
            "ORDER BY d.dueDate ASC, d.id ASC"
    )
    fun observeOverdue(businessId: Long, nowMillis: Long): Flow<List<DueListItem>>

    @Query(
        DUE_LIST_SELECT +
            "WHERE d.businessId = :businessId AND d.customerId = :customerId AND d.isDeleted = 0 " +
            "ORDER BY d.issueDate DESC, d.id DESC"
    )
    fun observeByCustomer(businessId: Long, customerId: Long): Flow<List<DueListItem>>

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

    @Query(
        DUE_TOTALS_SELECT +
            "WHERE businessId = :businessId AND customerId = :customerId AND isDeleted = 0 " +
            "AND direction = 'RECEIVABLE'"
    )
    fun observeCustomerTotals(businessId: Long, customerId: Long): Flow<DueTotals>

    @Query(
        "SELECT COUNT(*) FROM due_records WHERE businessId = :businessId " +
            "AND customerId = :customerId AND isDeleted = 0 AND status != 'PAID'"
    )
    suspend fun countOutstandingForCustomer(businessId: Long, customerId: Long): Int

    @Query("SELECT * FROM due_records WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAllIncludingDeleted(businessId: Long): List<DueRecord>
}