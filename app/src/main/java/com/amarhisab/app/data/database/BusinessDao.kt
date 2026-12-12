package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.amarhisab.app.data.models.Business
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessDao {

    @Insert
    suspend fun insert(business: Business): Long

    @Update
    suspend fun update(business: Business): Int

    /** Soft delete only. The row and all its accounting history stay. */
    @Query("UPDATE businesses SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long): Int

    @Query("UPDATE businesses SET isDeleted = 0, updatedAt = :now WHERE id = :id")
    suspend fun restore(id: Long, now: Long): Int

    @Query("SELECT * FROM businesses WHERE id = :id")
    suspend fun getById(id: Long): Business?

    @Query("SELECT * FROM businesses WHERE id = :id")
    fun observeById(id: Long): Flow<Business?>

    @Query("SELECT * FROM businesses WHERE isDeleted = 0 ORDER BY name COLLATE NOCASE ASC")
    fun observeActive(): Flow<List<Business>>

    @Query("SELECT * FROM businesses WHERE isDeleted = 0 ORDER BY name COLLATE NOCASE ASC")
    suspend fun getActive(): List<Business>

    @Query("SELECT COUNT(*) FROM businesses WHERE isDeleted = 0")
    suspend fun countActive(): Int

    /** Includes soft-deleted rows. Used by backup. */
    @Query("SELECT * FROM businesses ORDER BY id ASC")
    suspend fun getAllIncludingDeleted(): List<Business>
}