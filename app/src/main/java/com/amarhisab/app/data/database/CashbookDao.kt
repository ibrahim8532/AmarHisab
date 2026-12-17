
package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Query
import com.amarhisab.app.utils.Money
import kotlinx.coroutines.flow.Flow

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

    val netCashPoisha: Long
        get() = Money.subtract(totalCashInPoisha, totalCashOutPoisha)
}

data class CashbookTransactionRow(
    val id: Long,
    val type: String,
    val amountPoisha: Long,
    val transactionDate: Long,
    val note: String
)

data class CashbookPaymentRow(
    val id: Long,
    val amountPoisha: Long,
    val paymentDate: Long,
    val direction: String,
    val partyName: String,
    val note: String
)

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
        "AND d.isDeleted = 0 AND p.paymentMethod = 'CASH' " +
        "AND d.direction = 'RECEIVABLE' " +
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
        "AND d.isDeleted = 0 AND p.paymentMethod = 'CASH' " +
        "AND d.direction = 'PAYABLE' " +
        "AND p.paymentDate >= :startMillis AND p.paymentDate < :endMillis), 0) " +
        "AS payablePaymentsCashOutPoisha"

@Dao
interface CashbookDao {

    @Query(CASHBOOK_TOTALS_SELECT)
    fun observeTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<CashbookTotals>

    @Query(CASHBOOK_TOTALS_SELECT)
    suspend fun getTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): CashbookTotals

    @Query(
        """
        SELECT
            id,
            type,
            paidAtEntryPoisha AS amountPoisha,
            transactionDate,
            note
        FROM transactions
        WHERE businessId = :businessId
          AND isDeleted = 0
          AND paymentMethod = 'CASH'
          AND paidAtEntryPoisha > 0
          AND transactionDate >= :startMillis
          AND transactionDate < :endMillis
        ORDER BY transactionDate ASC, id ASC
        """
    )
    fun observeTransactionEntries(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<CashbookTransactionRow>>

    @Query(
        """
        SELECT
            p.id AS id,
            p.amountPoisha AS amountPoisha,
            p.paymentDate AS paymentDate,
            d.direction AS direction,
            d.partyName AS partyName,
            p.note AS note
        FROM payments p
        INNER JOIN due_records d
            ON d.id = p.dueRecordId
            AND d.businessId = p.businessId
        WHERE p.businessId = :businessId
          AND p.isVoided = 0
          AND d.isDeleted = 0
          AND p.paymentMethod = 'CASH'
          AND p.paymentDate >= :startMillis
          AND p.paymentDate < :endMillis
        ORDER BY p.paymentDate ASC, p.id ASC
        """
    )
    fun observePaymentEntries(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<CashbookPaymentRow>>
}
