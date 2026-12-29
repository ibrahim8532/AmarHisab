package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.amarhisab.app.data.models.SaleDraft
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleDraftDao {

    /** The batch list (not the in-progress form), oldest first. */
    @Query(
        "SELECT * FROM sale_drafts WHERE businessId = :businessId " +
            "AND isInProgress = 0 ORDER BY id ASC"
    )
    fun observeList(businessId: Long): Flow<List<SaleDraft>>

    @Query(
        "SELECT * FROM sale_drafts WHERE businessId = :businessId " +
            "AND isInProgress = 0 ORDER BY id ASC"
    )
    suspend fun getList(businessId: Long): List<SaleDraft>

    /** The autosaved in-progress form entry, if any. */
    @Query(
        "SELECT * FROM sale_drafts WHERE businessId = :businessId " +
            "AND isInProgress = 1 ORDER BY id ASC LIMIT 1"
    )
    fun observeInProgress(businessId: Long): Flow<SaleDraft?>

    @Query(
        "SELECT * FROM sale_drafts WHERE businessId = :businessId " +
            "AND isInProgress = 1 ORDER BY id ASC LIMIT 1"
    )
    suspend fun getInProgress(businessId: Long): SaleDraft?

    @Query("SELECT * FROM sale_drafts WHERE businessId = :businessId AND id = :id")
    suspend fun getById(businessId: Long, id: Long): SaleDraft?

    @Insert
    suspend fun insert(draft: SaleDraft): Long

    @Update
    suspend fun update(draft: SaleDraft): Int

    @Query("DELETE FROM sale_drafts WHERE businessId = :businessId AND id = :id")
    suspend fun deleteById(businessId: Long, id: Long): Int

    @Query(
        "DELETE FROM sale_drafts WHERE businessId = :businessId AND isInProgress = 1"
    )
    suspend fun deleteInProgress(businessId: Long): Int

    /** Clears the whole list plus the in-progress form. Done transaction only. */
    @Query("DELETE FROM sale_drafts WHERE businessId = :businessId")
    suspend fun deleteAll(businessId: Long): Int
}
