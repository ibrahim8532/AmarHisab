package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.amarhisab.app.data.models.DueDirection
import com.amarhisab.app.data.models.DueKind
import com.amarhisab.app.data.models.Payment
import com.amarhisab.app.utils.Money
import kotlinx.coroutines.flow.Flow

/** A payment with details of the due it belongs to, for history screens and ledgers. */
data class PaymentHistoryItem(
    @Embedded val payment: Payment,
    val dueDirection: DueDirection,
    val dueKind: DueKind,
    val duePartyName: String,
    /** Null when the due has no customer (e.g. a loan from a person). */
    val customerName: String?
)

/** Outcome of [PaymentDao.addPayment]. Nothing is written unless this is [Success]. */
sealed class AddPaymentResult {
    data class Success(val paymentId: Long) : AddPaymentResult()
    /** The same requestId was already saved. No second record was created. */
    object Duplicate : AddPaymentResult()
    object InvalidAmount : AddPaymentResult()
    /** The due does not exist in this business, or it was deleted. */
    object DueNotFound : AddPaymentResult()
    /** The amount is more than what is still unpaid. */
    data class ExceedsOutstanding(val outstandingPoisha: Long) : AddPaymentResult()
}

/** Outcome of [PaymentDao.voidPayment]. */
sealed class VoidPaymentResult {
    object Success : VoidPaymentResult()
    object NotFound : VoidPaymentResult()
    object AlreadyVoided : VoidPaymentResult()
}

/** Sum of the non-voided payments of one due (used inside SQL below). */
private const val PAID_SUM_SUBQUERY =
    "(SELECT COALESCE(SUM(p.amountPoisha), 0) FROM payments p " +
        "WHERE p.dueRecordId = due_records.id AND p.businessId = due_records.businessId " +
        "AND p.isVoided = 0)"

private const val PAYMENT_HISTORY_SELECT =
    "SELECT p.*, d.direction AS dueDirection, d.kind AS dueKind, " +
        "d.partyName AS duePartyName, c.name AS customerName " +
        "FROM payments p " +
        "INNER JOIN due_records d ON d.id = p.dueRecordId AND d.businessId = p.businessId " +
        "LEFT JOIN customers c ON c.id = d.customerId AND c.businessId = d.businessId "

/**
 * Payments are NEVER hard-deleted: there is no @Delete. A mistaken payment is voided.
 *
 * Consistency rule (always true after every write here):
 *   due.paidPoisha == SUM(amountPoisha of this due's payments where isVoided = 0)
 *   due.status     == PAID / PARTIAL / OPEN derived from that sum and the principal
 *
 * Always call [addPayment], [voidPayment] and [restorePayments]. Do not call the
 * "Raw" methods directly: they skip the balance update.
 */
@Dao
abstract class PaymentDao {

    // ---------- Low-level pieces (used by the transactions below) ----------

    /** Returns -1 when the requestId (or id) already exists. Do not call directly. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertRaw(payment: Payment): Long

    /** Returns -1 for rows that were skipped. Do not call directly. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertAllRaw(payments: List<Payment>): List<Long>

    @Query("SELECT COUNT(*) FROM payments WHERE requestId = :requestId")
    abstract suspend fun countByRequestId(requestId: String): Int

    @Query(
        "SELECT principalPoisha, paidPoisha FROM due_records " +
            "WHERE businessId = :businessId AND id = :dueId AND isDeleted = 0"
    )
    abstract suspend fun getDueAmounts(businessId: Long, dueId: Long): DueAmounts?

    @Query(
        "UPDATE payments SET isVoided = 1, voidedAt = :now " +
            "WHERE businessId = :businessId AND id = :paymentId AND isVoided = 0"
    )
    abstract suspend fun markVoidedRaw(businessId: Long, paymentId: Long, now: Long): Int

    /**
     * Recomputes paidPoisha and status of one due from its non-voided payments,
     * in a single SQL statement. This is what keeps balances consistent.
     */
    @Query(
        "UPDATE due_records SET " +
            "paidPoisha = " + PAID_SUM_SUBQUERY + ", " +
            "status = CASE " +
            "WHEN " + PAID_SUM_SUBQUERY + " >= principalPoisha THEN 'PAID' " +
            "WHEN " + PAID_SUM_SUBQUERY + " > 0 THEN 'PARTIAL' " +
            "ELSE 'OPEN' END, " +
            "updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :dueId"
    )
    abstract suspend fun recalculateDue(businessId: Long, dueId: Long, now: Long): Int

    // ---------- Atomic operations ----------

    /**
     * Saves a payment and updates the due's paidPoisha and status in ONE database
     * transaction. If anything fails, nothing is saved.
     *
     * Duplicate protection: payment.requestId must be generated once per "Save" action.
     * Saving the same requestId again returns [AddPaymentResult.Duplicate].
     * payment.businessId must be the active business; the due is looked up inside it.
     */
    @Transaction
    open suspend fun addPayment(payment: Payment, now: Long): AddPaymentResult {
        if (payment.amountPoisha <= 0L) return AddPaymentResult.InvalidAmount

        // Duplicate check first, so a retry after success reports Duplicate
        // (not "exceeds outstanding").
        if (countByRequestId(payment.requestId) > 0) return AddPaymentResult.Duplicate

        val due = getDueAmounts(payment.businessId, payment.dueRecordId)
            ?: return AddPaymentResult.DueNotFound

        val outstanding = Money.subtract(due.principalPoisha, due.paidPoisha)
        if (payment.amountPoisha > outstanding) {
            return AddPaymentResult.ExceedsOutstanding(outstanding)
        }

        val newId = insertRaw(
            payment.copy(id = 0L, isVoided = false, voidedAt = null)
        )
        if (newId == -1L) return AddPaymentResult.Duplicate

        recalculateDue(payment.businessId, payment.dueRecordId, now)
        return AddPaymentResult.Success(newId)
    }

    /**
     * Voids a payment (the record stays, flagged as voided) and recalculates the due,
     * atomically. Voiding again does nothing.
     */
    @Transaction
    open suspend fun voidPayment(
        businessId: Long,
        paymentId: Long,
        now: Long
    ): VoidPaymentResult {
        val payment = getById(businessId, paymentId) ?: return VoidPaymentResult.NotFound
        if (payment.isVoided) return VoidPaymentResult.AlreadyVoided

        markVoidedRaw(businessId, paymentId, now)
        recalculateDue(businessId, payment.dueRecordId, now)
        return VoidPaymentResult.Success
    }

    /**
     * Restores payments from a backup, voided ones included, exactly as saved.
     * Rows that already exist (same id or same requestId) are skipped, never
     * overwritten. Rows belonging to another business are ignored.
     *
     * The due_records for these payments must already exist (restore dues first);
     * otherwise the foreign key fails and the whole restore is rolled back.
     * Afterwards every affected due is recalculated so balances stay correct.
     *
     * @return how many payments were newly inserted.
     */
    @Transaction
    open suspend fun restorePayments(
        businessId: Long,
        payments: List<Payment>,
        now: Long
    ): Int {
        val ownPayments = payments.filter { it.businessId == businessId }
        if (ownPayments.isEmpty()) return 0

        val results = insertAllRaw(ownPayments)
        val insertedCount = results.count { it != -1L }

        ownPayments
            .map { it.dueRecordId }
            .distinct()
            .forEach { dueId -> recalculateDue(businessId, dueId, now) }

        return insertedCount
    }

    // ---------- Single record ----------

    @Query("SELECT * FROM payments WHERE businessId = :businessId AND id = :paymentId")
    abstract suspend fun getById(businessId: Long, paymentId: Long): Payment?

    // ---------- History by due ----------

    /** Full payment history of one due, voided payments included (shown flagged). */
    @Query(
        "SELECT * FROM payments WHERE businessId = :businessId AND dueRecordId = :dueId " +
            "ORDER BY paymentDate DESC, id DESC"
    )
    abstract fun observeByDue(businessId: Long, dueId: Long): Flow<List<Payment>>

    /** Only payments that count toward the balance. */
    @Query(
        "SELECT * FROM payments WHERE businessId = :businessId AND dueRecordId = :dueId " +
            "AND isVoided = 0 ORDER BY paymentDate DESC, id DESC"
    )
    abstract fun observeActiveByDue(businessId: Long, dueId: Long): Flow<List<Payment>>

    // ---------- History by business / customer ----------

    /** Recent payments across all dues of the business, newest first. */
    @Query(
        PAYMENT_HISTORY_SELECT +
            "WHERE p.businessId = :businessId AND d.isDeleted = 0 " +
            "ORDER BY p.paymentDate DESC, p.id DESC LIMIT :limit"
    )
    abstract fun observeHistory(businessId: Long, limit: Int): Flow<List<PaymentHistoryItem>>

    /** Payments in a date range (half-open: start inclusive, end exclusive), for reports. */
    @Query(
        PAYMENT_HISTORY_SELECT +
            "WHERE p.businessId = :businessId AND d.isDeleted = 0 " +
            "AND p.paymentDate >= :startMillis AND p.paymentDate < :endMillis " +
            "ORDER BY p.paymentDate DESC, p.id DESC"
    )
    abstract fun observeHistoryInRange(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<PaymentHistoryItem>>

    /** Payments on the dues of one customer (customer ledger). */
    @Query(
        PAYMENT_HISTORY_SELECT +
            "WHERE p.businessId = :businessId AND d.customerId = :customerId AND d.isDeleted = 0 " +
            "ORDER BY p.paymentDate DESC, p.id DESC"
    )
    abstract fun observeByCustomer(
        businessId: Long,
        customerId: Long
    ): Flow<List<PaymentHistoryItem>>

    // ---------- Totals ----------

    /**
     * Total non-voided payments in a range for RECEIVABLE (money received) or
     * PAYABLE (money paid out).
     */
    @Query(
        "SELECT COALESCE(SUM(p.amountPoisha), 0) FROM payments p " +
            "INNER JOIN due_records d ON d.id = p.dueRecordId AND d.businessId = p.businessId " +
            "WHERE p.businessId = :businessId AND p.isVoided = 0 AND d.isDeleted = 0 " +
            "AND d.direction = :direction " +
            "AND p.paymentDate >= :startMillis AND p.paymentDate < :endMillis"
    )
    abstract fun observeTotalInRange(
        businessId: Long,
        direction: DueDirection,
        startMillis: Long,
        endMillis: Long
    ): Flow<Long>

    // ---------- Integrity check ----------

    /**
     * Number of dues whose paidPoisha does not equal the sum of their non-voided
     * payments. Should always be 0. Used to validate data after a restore.
     */
    @Query(
        "SELECT COUNT(*) FROM due_records WHERE businessId = :businessId " +
            "AND paidPoisha != " + PAID_SUM_SUBQUERY
    )
    abstract suspend fun countInconsistentDues(businessId: Long): Int

    // ---------- Backup ----------

    /** Every payment of the business, voided ones included, so a backup is complete. */
    @Query("SELECT * FROM payments WHERE businessId = :businessId ORDER BY id ASC")
    abstract suspend fun getAllIncludingVoided(businessId: Long): List<Payment>
}

/** Small query result used by [PaymentDao.addPayment]. */
data class DueAmounts(
    val principalPoisha: Long,
    val paidPoisha: Long
)