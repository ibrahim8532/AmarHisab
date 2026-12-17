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
            "status = CASE WHEN paidPoisha >= :
