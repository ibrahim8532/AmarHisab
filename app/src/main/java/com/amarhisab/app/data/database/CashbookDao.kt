package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Query
import com.amarhisab.app.utils.Money
import kotlinx.coroutines.flow.Flow

/**
 * Physical cash that came in and went out in a period (sums of Long poisha).
 * Only the CASH payment method counts: bKash, Nagad, Rocket, bank, card and other
 * methods never change the cashbook.
 *
 * The four parts come from different tables, so nothing is counted twice:
 *  - [incomeCashInPoisha]: cash received AT THE TIME of an income / sale
 *    (transactions.paidAtEntryPoisha). For a credit sale this is only the part paid now.
 *  - [collectionsCashInPoisha]: cash collected LATER on receivable dues (payments).
 *    A collection never creates income; it only appears here.
 *  - [expenseCashOutPoisha]: cash paid out for expenses.
 *  - [payablePaymentsCashOutPoisha]: cash paid later on payable dues.
 */
data class CashbookTotals(
    val incomeCashInPoisha: Long,
    val collectionsCashInPoisha: Long,
    val expenseCashOutPoisha: Long,
    val payablePaymentsCashOutPoisha: Long
) {
    val totalCashInPoisha: Long
        get() = Money.add(incomeCashInPoisha, collectionsCashInPoisha)

    val totalCashOutPoisha: Long
        get() = Money.add(expenseCashOutPoisha, payablePaymentsCashOutPoisha)

    /** Cash-in minus cash-out. Positive = more cash came in than went out. */
    val netCashPoisha: Long
        get() = Money.subtract(totalCashInPoisha, totalCashOutPoisha)
}

/**
 * One row with the four sums. Dates are half-open: startMillis (inclusive) to
 * endMillis (exclusive), epoch milliseconds, like TransactionDao. A transaction is
 * placed by its transactionDate, a payment by its paymentDate.
 */
private const val CASHBOOK_TOTALS_SELECT =
    "SELECT " +
        "COALESCE((SELECT SUM(t.paidAtEntryPoisha) FROM transactions t " +
        "WHERE t.businessId = :businessId AND t.isDeleted = 0 " +
        "AND t.type = 'INCOME' AND t.paymentMethod = 'CASH' " +
        "AND t.transactionDate >= :startMillis AND t.transactionDate < :endMillis), 0) " +
        "AS incomeCashInPoisha, " +
        "COALESCE((SELECT SUM(p.amountPoisha) FROM payments p " +
        "INNER JOIN due_records d ON d.id = p.dueRecordId AND d.businessId = p.businessId " +
        "WHERE p.businessId = :businessId AND p.isVoided = 0 " +
        "AND p.paymentMethod = 'CASH' AND d.direction = 'RECEIVABLE' " +
        "AND p.paymentDate >= :startMillis AND p.paymentDate < :endMillis), 0) " +
        "AS collectionsCashInPoisha, " +
        "COALESCE((SELECT SUM(t.paidAtEntryPoisha) FROM transactions t " +
        "WHERE t.businessId = :businessId AND t.isDeleted = 0 " +
        "AND t.type = 'EXPENSE' AND t.paymentMethod = 'CASH' " +
        "AND t.transactionDate >= :startMillis AND t.transactionDate < :endMillis), 0) " +
        "AS expenseCashOutPoisha, " +
        "COALESCE((SELECT SUM(p.amountPoisha) FROM payments p " +
        "INNER JOIN due_records d ON d.id = p.dueRecordId AND d.businessId = p.businessId " +
        "WHERE p.businessId = :businessId AND p.isVoided = 0 " +
        "AND p.paymentMethod = 'CASH' AND d.direction = 'PAYABLE' " +
        "AND p.paymentDate >= :startMillis AND p.paymentDate < :endMillis), 0) " +
        "AS payablePaymentsCashOutPoisha"

/**
 * Read-only cashbook queries. There is no @Insert, @Update or @Delete here: the
 * cashbook is always calculated from transactions and payments, never stored.
 * Every query takes a businessId, so one business never sees another's cash.
 */
@Dao
interface CashbookDao {

    /** Cash-in and cash-out for a period, updating when transactions or payments change. */
    @Query(CASHBOOK_TOTALS_SELECT)
    fun observeTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<CashbookTotals>

    /** One-time read of the same totals (for reports and tests). */
    @Query(CASHBOOK_TOTALS_SELECT)
    suspend fun getTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): CashbookTotals
}