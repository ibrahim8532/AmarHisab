package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.amarhisab.app.data.models.ExpenseCategory
import com.amarhisab.app.data.models.IncomeCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface IncomeCategoryDao {

    @Insert
    suspend fun insert(category: IncomeCategory): Long

    @Insert
    suspend fun insertAll(categories: List<IncomeCategory>): List<Long>

    @Update
    suspend fun update(category: IncomeCategory): Int

    /** Archive only, so old transactions keep their category. */
    @Query("UPDATE income_categories SET isDeleted = 1 WHERE businessId = :businessId AND id = :id")
    suspend fun softDelete(businessId: Long, id: Long): Int

    @Query("UPDATE income_categories SET isDeleted = 0 WHERE businessId = :businessId AND id = :id")
    suspend fun restore(businessId: Long, id: Long): Int

    @Query("SELECT * FROM income_categories WHERE businessId = :businessId AND id = :id")
    suspend fun getById(businessId: Long, id: Long): IncomeCategory?

    @Query(
        "SELECT * FROM income_categories WHERE businessId = :businessId AND isDeleted = 0 " +
            "ORDER BY sortOrder ASC, name COLLATE NOCASE ASC"
    )
    fun observeActive(businessId: Long): Flow<List<IncomeCategory>>

    @Query("SELECT COUNT(*) FROM income_categories WHERE businessId = :businessId AND isDeleted = 0")
    suspend fun countActive(businessId: Long): Int

    /** Duplicate-name check. Pass excludeId = 0 when adding a new category. */
    @Query(
        "SELECT COUNT(*) FROM income_categories WHERE businessId = :businessId " +
            "AND isDeleted = 0 AND name = :name COLLATE NOCASE AND id != :excludeId"
    )
    suspend fun countByName(businessId: Long, name: String, excludeId: Long): Int

    /** Includes archived rows. Used by backup. */
    @Query("SELECT * FROM income_categories WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAll(businessId: Long): List<IncomeCategory>
}

@Dao
interface ExpenseCategoryDao {

    @Insert
    suspend fun insert(category: ExpenseCategory): Long

    @Insert
    suspend fun insertAll(categories: List<ExpenseCategory>): List<Long>

    @Update
    suspend fun update(category: ExpenseCategory): Int

    @Query("UPDATE expense_categories SET isDeleted = 1 WHERE businessId = :businessId AND id = :id")
    suspend fun softDelete(businessId: Long, id: Long): Int

    @Query("UPDATE expense_categories SET isDeleted = 0 WHERE businessId = :businessId AND id = :id")
    suspend fun restore(businessId: Long, id: Long): Int

    @Query("SELECT * FROM expense_categories WHERE businessId = :businessId AND id = :id")
    suspend fun getById(businessId: Long, id: Long): ExpenseCategory?

    @Query(
        "SELECT * FROM expense_categories WHERE businessId = :businessId AND isDeleted = 0 " +
            "ORDER BY sortOrder ASC, name COLLATE NOCASE ASC"
    )
    fun observeActive(businessId: Long): Flow<List<ExpenseCategory>>

    @Query("SELECT COUNT(*) FROM expense_categories WHERE businessId = :businessId AND isDeleted = 0")
    suspend fun countActive(businessId: Long): Int

    @Query(
        "SELECT COUNT(*) FROM expense_categories WHERE businessId = :businessId " +
            "AND isDeleted = 0 AND name = :name COLLATE NOCASE AND id != :excludeId"
    )
    suspend fun countByName(businessId: Long, name: String, excludeId: Long): Int

    @Query("SELECT * FROM expense_categories WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAll(businessId: Long): List<ExpenseCategory>
}