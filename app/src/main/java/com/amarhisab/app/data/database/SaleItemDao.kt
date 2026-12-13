package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.amarhisab.app.data.models.SaleItem
import kotlinx.coroutines.flow.Flow

/**
 * Sale details are history: there is no @Update and no @Delete here, so a saved
 * sale line can not be changed or erased by accident. The transaction it belongs to
 * is soft-deleted through TransactionRepository, and these rows stay.
 * Every query takes a businessId, so one business never sees another's sales.
 */
@Dao
interface SaleItemDao {

    // ---------- Write ----------

    /** Called by SaleRepository inside the same database transaction as the income row. */
    @Insert
    suspend fun insert(item: SaleItem): Long

    /** Used by backup restore only. */
    @Insert
    suspend fun insertAll(items: List<SaleItem>): List<Long>

    // ---------- Read ----------

    /** The product lines of one income transaction. */
    @Query(
        "SELECT * FROM sale_items WHERE businessId = :businessId " +
            "AND transactionId = :transactionId ORDER BY id ASC"
    )
    suspend fun getByTransaction(businessId: Long, transactionId: Long): List<SaleItem>

    @Query(
        "SELECT * FROM sale_items WHERE businessId = :businessId " +
            "AND transactionId = :transactionId ORDER BY id ASC"
    )
    fun observeByTransaction(businessId: Long, transactionId: Long): Flow<List<SaleItem>>

    // ---------- Backup ----------

    /** Every sale line of the business, so a backup is complete. */
    @Query("SELECT * FROM sale_items WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAll(businessId: Long): List<SaleItem>
}