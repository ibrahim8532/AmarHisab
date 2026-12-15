
package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.amarhisab.app.data.models.CashbookAdjustment
import kotlinx.coroutines.flow.Flow

@Dao
interface CashbookAdjustmentDao {

    @Insert
    suspend fun insert(adjustment: CashbookAdjustment): Long

    @Update
    suspend fun update(adjustment: CashbookAdjustment): Int

    @Query(
        """
        SELECT * FROM cashbook_adjustments
        WHERE businessId = :businessId
          AND isDeleted = 0
        ORDER BY effectiveDate DESC, id DESC
        """
    )
    fun observeAll(businessId: Long): Flow<List<CashbookAdjustment>>

    @Query(
        """
        SELECT * FROM cashbook_adjustments
        WHERE businessId = :businessId
          AND id = :id
          AND isDeleted = 0
        LIMIT 1
        """
    )
    suspend fun getById(
        businessId: Long,
        id: Long
    ): CashbookAdjustment?

    @Query(
        """
        SELECT * FROM cashbook_adjustments
        WHERE businessId = :businessId
          AND effectiveDate < :endMillis
          AND isDeleted = 0
        ORDER BY effectiveDate ASC, id ASC
        """
    )
    fun observeBefore(
        businessId: Long,
        endMillis: Long
    ): Flow<List<CashbookAdjustment>>

    @Query(
        """
        UPDATE cashbook_adjustments
        SET isDeleted = 1,
            deletedAt = :now,
            updatedAt = :now
        WHERE businessId = :businessId
          AND id = :id
          AND isDeleted = 0
        """
    )
    suspend fun softDelete(
        businessId: Long,
        id: Long,
        now: Long
    ): Int

    @Query(
        """
        UPDATE cashbook_adjustments
        SET isDeleted = 0,
            deletedAt = NULL,
            updatedAt = :now
        WHERE businessId = :businessId
          AND id = :id
          AND isDeleted = 1
        """
    )
    suspend fun restore(
        businessId: Long,
        id: Long,
        now: Long
    ): Int

    @Query(
        """
        SELECT * FROM cashbook_adjustments
        WHERE businessId = :businessId
        ORDER BY id ASC
        """
    )
    suspend fun getAllIncludingDeleted(
        businessId: Long
    ): List<CashbookAdjustment>
}
