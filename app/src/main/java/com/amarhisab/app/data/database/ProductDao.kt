package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.amarhisab.app.data.models.Product
import kotlinx.coroutines.flow.Flow

/**
 * No @Delete here: products are never hard-deleted. "Delete" only sets isDeleted = 1,
 * so old sales (SaleItem rows) always keep a valid product reference.
 * Every query takes a businessId, so one business can never see another's products.
 */
@Dao
interface ProductDao {

    // ---------- Write ----------

    @Insert
    suspend fun insert(product: Product): Long

    /** Used when creating the default products of a new business. */
    @Insert
    suspend fun insertAll(products: List<Product>): List<Long>

    @Update
    suspend fun update(product: Product): Int

    @Query(
        "UPDATE products SET isDeleted = 1, updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id AND isDeleted = 0"
    )
    suspend fun softDelete(businessId: Long, id: Long, now: Long): Int

    @Query(
        "UPDATE products SET isDeleted = 0, updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id AND isDeleted = 1"
    )
    suspend fun restore(businessId: Long, id: Long, now: Long): Int

    // ---------- Read ----------

    @Query("SELECT * FROM products WHERE businessId = :businessId AND id = :id")
    suspend fun getById(businessId: Long, id: Long): Product?

    @Query("SELECT * FROM products WHERE businessId = :businessId AND id = :id")
    fun observeById(businessId: Long, id: Long): Flow<Product?>

    /** Products that are not deleted, in the order they were created. */
    @Query(
        "SELECT * FROM products WHERE businessId = :businessId AND isDeleted = 0 " +
            "ORDER BY id ASC"
    )
    fun observeActive(businessId: Long): Flow<List<Product>>

    @Query("SELECT COUNT(*) FROM products WHERE businessId = :businessId AND isDeleted = 0")
    suspend fun countActive(businessId: Long): Int

    /** Duplicate-name check. Pass excludeId = 0 when adding a new product. */
    @Query(
        "SELECT COUNT(*) FROM products WHERE businessId = :businessId " +
            "AND isDeleted = 0 AND name = :name COLLATE NOCASE AND id != :excludeId"
    )
    suspend fun countByName(businessId: Long, name: String, excludeId: Long): Int

    /** Every product including deleted ones. Used by backup and default seeding. */
    @Query("SELECT * FROM products WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAll(businessId: Long): List<Product>
}