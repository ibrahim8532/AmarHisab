
package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.amarhisab.app.data.models.SaleItem
import kotlinx.coroutines.flow.Flow

/**
 * One row for each saved sale line, with its income transaction details.
 */
data class SaleHistoryRow(
    val id: Long,
    val transactionId: Long,
    val productName: String,
    val quantityMilli: Long,
    val unitPricePoisha: Long,
    val amountPoisha: Long,
    val transactionDate: Long,
    val paymentMethod: String,
    val note: String
)

/**
 * Sale details are history. There is no @Update and no @Delete here.
 * Every query is scoped by businessId.
 */
@Dao
interface SaleItemDao {

    // ---------- Write ----------

    /** Called inside the same database transaction as the income row. */
    @Insert
    suspend fun insert(item: SaleItem): Long

    /** Used by backup restore only. */
    @Insert
    suspend fun insertAll(items: List<SaleItem>): List<Long>

    // ---------- Read ----------

    /** Product lines of one income transaction. */
    @Query(
        "SELECT * FROM sale_items " +
            "WHERE businessId = :businessId " +
            "AND transactionId = :transactionId " +
            "ORDER BY id ASC"
    )
    suspend fun getByTransaction(
        businessId: Long,
        transactionId: Long
    ): List<SaleItem>

    @Query(
        "SELECT * FROM sale_items " +
            "WHERE businessId = :businessId " +
            "AND transactionId = :transactionId " +
            "ORDER BY id ASC"
    )
    fun observeByTransaction(
        businessId: Long,
        transactionId: Long
    ): Flow<List<SaleItem>>

    // ---------- Daily and date-range sale history ----------

    /**
     * Returns sale lines joined with their income transaction.
     * Deleted transactions are excluded.
     * Results are newest first.
     */
    @Query(
        "SELECT " +
            "s.id AS id, " +
            "s.transactionId AS transactionId, " +
            "s.productName AS productName, " +
            "s.quantityMilli AS quantityMilli, " +
            "s.unitPricePoisha AS unitPricePoisha, " +
            "t.amountPoisha AS amountPoisha, " +
            "t.transactionDate AS transactionDate, " +
            "t.paymentMethod AS paymentMethod, " +
            "t.note AS note " +
            "FROM sale_items AS s " +
            "INNER JOIN transactions AS t " +
            "ON t.id = s.transactionId " +
            "AND t.businessId = s.businessId " +
            "WHERE s.businessId = :businessId " +
            "AND t.isDeleted = 0 " +
            "AND t.transactionDate >= :startMillis " +
            "AND t.transactionDate < :endMillis " +
            "ORDER BY t.transactionDate DESC, " +
            "t.id DESC, s.id ASC"
    )
    fun observeSalesInRange(
        businessId: Long,
        startMillis: Long,
        endMillis: Long
    ): Flow<List<SaleHistoryRow>>

    // ---------- Backup ----------

    /** Every sale line of the business, including lines of deleted transactions. */
    @Query(
        "SELECT * FROM sale_items " +
            "WHERE businessId = :businessId " +
            "ORDER BY id ASC"
    )
    suspend fun getAll(businessId: Long): List<SaleItem>
}
