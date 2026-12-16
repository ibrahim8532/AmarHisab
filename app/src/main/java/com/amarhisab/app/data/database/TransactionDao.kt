package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.amarhisab.app.data.models.TransactionRecord
import com.amarhisab.app.data.models.TransactionType
import com.amarhisab.app.utils.Money
import kotlinx.coroutines.flow.Flow

/**
 * Income and expense totals for a period (sums of Long poisha).
 * Profit/loss is calculated with BigDecimal through Money.
 */
data class TransactionTotals(
    val totalIncomePoisha: Long,
    val totalExpensePoisha: Long
) {
    /** Positive = profit, negative = loss. */
    val netPoisha: Long
        get() = Money.subtract(totalIncomePoisha, totalExpensePoisha)
}

/** Totals for one calendar day. day is formatted "yyyy-MM-dd". */
data class DailyTotal(
    val day: String,
    val totalIncomePoisha: Long,
    val totalExpensePoisha: Long
) {
    val netPoisha: Long
        get() = Money.subtract(totalIncomePoisha, totalExpensePoisha)
}

/** Totals for one calendar month. month is formatted "yyyy-MM". */
data class MonthlyTotal(
    val month: String,
    val totalIncomePoisha: Long,
    val totalExpensePoisha: Long
) {
    val netPoisha: Long
        get() = Money.subtract(totalIncomePoisha, totalExpensePoisha)
}

/** Total for one category in a period. categoryId/categoryName are null if uncategorised. */
data class CategoryTotal(
    val categoryId: Long?,
    val categoryName: String?,
    val totalPoisha: Long
)

private const val RANGE_FILTER =
    "WHERE businessId = :businessId AND isDeleted = 0 " +
        "AND transactionDate >= :startMillis AND transactionDate < :endMillis "

private const val TOTALS_SELECT =
    "SELECT " +
        "COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountPoisha ELSE 0 END), 0) " +
        "AS totalIncomePoisha, " +
        "COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountPoisha ELSE 0 END), 0) " +
        "AS totalExpensePoisha " +
        "FROM transactions "

/**
 * Date ranges are half-open: startMillis (inclusive) to endMillis (exclusive),
 * in epoch milliseconds. The caller computes them in the device time zone, e.g.
 * "today" = start of today to start of tomorrow.
 *
 * tzOffsetMillis (daily/monthly grouping) is the device UTC offset in milliseconds,
 * so days and months are grouped by local time. Bangladesh is UTC+6 with no DST.
 *
 * Income, expense and profit always use amountPoisha (the full amount). A credit sale
 * is counted in full on its sale date. paidAtEntryPoisha is only for the cashbook.
 */
@Dao
interface TransactionDao {

    // ---------- Write ----------

    @Insert
    suspend fun insert(transaction: TransactionRecord): Long

    @Update
    suspend fun update(transaction: TransactionRecord): Int

    /** Soft delete only. The row stays so history and backups remain complete. */
    @Query(
        "UPDATE transactions SET isDeleted = 1, deletedAt = :now, updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id AND isDeleted = 0"
    )
    suspend fun softDelete(businessId: Long, id: Long, now: Long): Int

    @Query(
        "UPDATE transactions SET isDeleted = 0, deletedAt = NULL, updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id AND isDeleted = 1"
    )
    suspend fun restore(businessId: Long, id: Long, now: Long): Int

    // ---------- Duplicate protection ----------

    /**
     * How many transactions of this business were saved with this requestId (deleted
     * ones included). Above 0 means this save action already happened, so a retry or
     * double tap must not create a second record. The unique index on requestId is the
     * final safety net behind this check.
     */
    @Query(
        "SELECT COUNT(*) FROM transactions " +
            "WHERE businessId = :businessId AND requestId = :requestId"
    )
    suspend fun countByRequestId(businessId: Long, requestId: String): Int

    // ---------- Single record ----------

    @Query("SELECT * FROM transactions WHERE businessId = :businessId AND id = :id")
    suspend fun getById(businessId: Long, id: Long): TransactionRecord?

    @Query("SELECT * FROM transactions WHERE businessId = :businessId AND id = :id")
    fun observeById(businessId: Long, id: Long): Flow<TransactionRecord?>

    // ---------- Lists ----------

    /** Newest first. Used by the Home screen "recent transactions". */
    @Query(
        "SELECT * FROM transactions WHERE businessId = :businessId AND isDeleted = 0 " +
            "ORDER BY transactionDate DESC, id DESC LIMIT :limit"
    )
    fun observeRecent(businessId: Long, limit: Int): Flow<List<TransactionRecord>>

    /** Full history of one type (income history or expense history). */
    @Query(
        "SELECT * FROM transactions WHERE businessId = :businessId AND isDeleted = 0 " +
            "AND type = :type ORDER BY transactionDate DESC, id DESC"
    )
    fun observeByType(businessId: Long, type: TransactionType): Flow<List<TransactionRecord>>

    /** All transactions in a range. Covers today, yesterday, week, month and custom range. */
    @Query(
        "SELECT * FROM transactions " + RANGE_FILTER +
            "ORDER BY transactionDate DESC, id DESC"
    )
    fun observeInRange(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<TransactionRecord>>

    @Query(
        "SELECT * FROM transactions " + RANGE_FILTER + "AND type = :type " +
            "ORDER BY transactionDate DESC, id DESC"
    )
    fun observeInRangeByType(
        businessId: Long,
        type: TransactionType,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<TransactionRecord>>

    /** One-time read, oldest first. Used when generating PDF reports. */
    @Query(
        "SELECT * FROM transactions " + RANGE_FILTER +
            "ORDER BY transactionDate ASC, id ASC"
    )
    suspend fun getInRange(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): List<TransactionRecord>

    /** Number of transactions in a range, e.g. "today's transactions" on the dashboard. */
    @Query("SELECT COUNT(*) FROM transactions " + RANGE_FILTER)
    fun observeCountInRange(businessId: Long, startMillis: Long, endMillis: Long): Flow<Int>

    // ---------- Totals and profit/loss ----------

    /** Totals for a period. Net profit/loss is TransactionTotals.netPoisha. */
    @Query(TOTALS_SELECT + RANGE_FILTER)
    fun observeTotals(businessId: Long, startMillis: Long, endMillis: Long): Flow<TransactionTotals>

    @Query(TOTALS_SELECT + RANGE_FILTER)
    suspend fun getTotals(businessId: Long, startMillis: Long, endMillis: Long): TransactionTotals

    /** All-time totals, for the Home screen "total balance / income / expenses". */
    @Query(TOTALS_SELECT + "WHERE businessId = :businessId AND isDeleted = 0")
    fun observeAllTimeTotals(businessId: Long): Flow<TransactionTotals>

    @Query(TOTALS_SELECT + "WHERE businessId = :businessId AND isDeleted = 0")
    suspend fun getAllTimeTotals(businessId: Long): TransactionTotals

    // ---------- Daily and monthly summaries ----------

    /** One row per day that has transactions, oldest first. For daily lists and charts. */
    @Query(
        "SELECT strftime('%Y-%m-%d', (transactionDate + :tzOffsetMillis) / 1000, 'unixepoch') " +
            "AS day, " +
            "COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountPoisha ELSE 0 END), 0) " +
            "AS totalIncomePoisha, " +
            "COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountPoisha ELSE 0 END), 0) " +
            "AS totalExpensePoisha " +
            "FROM transactions " + RANGE_FILTER +
            "GROUP BY day ORDER BY day ASC"
    )
    fun observeDailyTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long,
        tzOffsetMillis: Long
    ): Flow<List<DailyTotal>>

    @Query(
        "SELECT strftime('%Y-%m-%d', (transactionDate + :tzOffsetMillis) / 1000, 'unixepoch') " +
            "AS day, " +
            "COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountPoisha ELSE 0 END), 0) " +
            "AS totalIncomePoisha, " +
            "COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountPoisha ELSE 0 END), 0) " +
            "AS totalExpensePoisha " +
            "FROM transactions " + RANGE_FILTER +
            "GROUP BY day ORDER BY day ASC"
    )
    suspend fun getDailyTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long,
        tzOffsetMillis: Long
    ): List<DailyTotal>

    /** One row per month that has transactions, oldest first. For the monthly chart. */
    @Query(
        "SELECT strftime('%Y-%m', (transactionDate + :tzOffsetMillis) / 1000, 'unixepoch') " +
            "AS month, " +
            "COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountPoisha ELSE 0 END), 0) " +
            "AS totalIncomePoisha, " +
            "COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountPoisha ELSE 0 END), 0) " +
            "AS totalExpensePoisha " +
            "FROM transactions " + RANGE_FILTER +
            "GROUP BY month ORDER BY month ASC"
    )
    fun observeMonthlyTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long,
        tzOffsetMillis: Long
    ): Flow<List<MonthlyTotal>>

    @Query(
        "SELECT strftime('%Y-%m', (transactionDate + :tzOffsetMillis) / 1000, 'unixepoch') " +
            "AS month, " +
            "COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amountPoisha ELSE 0 END), 0) " +
            "AS totalIncomePoisha, " +
            "COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amountPoisha ELSE 0 END), 0) " +
            "AS totalExpensePoisha " +
            "FROM transactions " + RANGE_FILTER +
            "GROUP BY month ORDER BY month ASC"
    )
    suspend fun getMonthlyTotals(
        businessId: Long,
        startMillis: Long,
        endMillis: Long,
        tzOffsetMillis: Long
    ): List<MonthlyTotal>

    // ---------- Category breakdown (report charts) ----------

    @Query(
        "SELECT t.incomeCategoryId AS categoryId, ic.name AS categoryName, " +
            "SUM(t.amountPoisha) AS totalPoisha " +
            "FROM transactions t " +
            "LEFT JOIN income_categories ic " +
            "ON ic.id = t.incomeCategoryId AND ic.businessId = t.businessId " +
            "WHERE t.businessId = :businessId AND t.isDeleted = 0 AND t.type = 'INCOME' " +
            "AND t.transactionDate >= :startMillis AND t.transactionDate < :endMillis " +
            "GROUP BY t.incomeCategoryId ORDER BY totalPoisha DESC"
    )
    fun observeIncomeByCategory(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<CategoryTotal>>

    @Query(
        "SELECT t.expenseCategoryId AS categoryId, ec.name AS categoryName, " +
            "SUM(t.amountPoisha) AS totalPoisha " +
            "FROM transactions t " +
            "LEFT JOIN expense_categories ec " +
            "ON ec.id = t.expenseCategoryId AND ec.businessId = t.businessId " +
            "WHERE t.businessId = :businessId AND t.isDeleted = 0 AND t.type = 'EXPENSE' " +
            "AND t.transactionDate >= :startMillis AND t.transactionDate < :endMillis " +
            "GROUP BY t.expenseCategoryId ORDER BY totalPoisha DESC"
    )
    fun observeExpenseByCategory(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<CategoryTotal>>

    // ---------- Customer link ----------

    /** Transactions linked to one customer (part of the customer ledger). */
    @Query(
        "SELECT * FROM transactions WHERE businessId = :businessId AND customerId = :customerId " +
            "AND isDeleted = 0 ORDER BY transactionDate DESC, id DESC"
    )
    fun observeByCustomer(businessId: Long, customerId: Long): Flow<List<TransactionRecord>>

    // ---------- Category usage checks (used before archiving a category) ----------

    @Query(
        "SELECT COUNT(*) FROM transactions WHERE businessId = :businessId " +
            "AND isDeleted = 0 AND incomeCategoryId = :categoryId"
    )
    suspend fun countByIncomeCategory(businessId: Long, categoryId: Long): Int

    @Query(
        "SELECT COUNT(*) FROM transactions WHERE businessId = :businessId " +
            "AND isDeleted = 0 AND expenseCategoryId = :categoryId"
    )
    suspend fun countByExpenseCategory(businessId: Long, categoryId: Long): Int

    // ---------- Backup ----------

    /** Includes soft-deleted rows so a backup is complete. */
    @Query("SELECT * FROM transactions WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAllIncludingDeleted(businessId: Long): List<TransactionRecord>
}