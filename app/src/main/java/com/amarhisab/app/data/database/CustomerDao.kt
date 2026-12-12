package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.CustomerBalance
import kotlinx.coroutines.flow.Flow

private const val CUSTOMER_BALANCE_SELECT =
    "SELECT c.id AS customerId, c.name AS name, c.phone AS phone, " +
        "COALESCE((SELECT SUM(d.principalPoisha) FROM due_records d " +
        "WHERE d.businessId = c.businessId AND d.customerId = c.id " +
        "AND d.isDeleted = 0 AND d.direction = 'RECEIVABLE'), 0) AS totalDuePoisha, " +
        "COALESCE((SELECT SUM(d.paidPoisha) FROM due_records d " +
        "WHERE d.businessId = c.businessId AND d.customerId = c.id " +
        "AND d.isDeleted = 0 AND d.direction = 'RECEIVABLE'), 0) AS totalReceivedPoisha " +
        "FROM customers c "

@Dao
interface CustomerDao {

    @Insert
    suspend fun insert(customer: Customer): Long

    @Update
    suspend fun update(customer: Customer): Int

    /** Soft delete only. The repository blocks this while money is still outstanding. */
    @Query(
        "UPDATE customers SET isDeleted = 1, updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id"
    )
    suspend fun softDelete(businessId: Long, id: Long, now: Long): Int

    @Query(
        "UPDATE customers SET isDeleted = 0, updatedAt = :now " +
            "WHERE businessId = :businessId AND id = :id"
    )
    suspend fun restore(businessId: Long, id: Long, now: Long): Int

    @Query("SELECT * FROM customers WHERE businessId = :businessId AND id = :id")
    suspend fun getById(businessId: Long, id: Long): Customer?

    @Query("SELECT * FROM customers WHERE businessId = :businessId AND id = :id")
    fun observeById(businessId: Long, id: Long): Flow<Customer?>

    @Query(
        "SELECT * FROM customers WHERE businessId = :businessId AND isDeleted = 0 " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    fun observeActive(businessId: Long): Flow<List<Customer>>

    @Query(
        "SELECT * FROM customers WHERE businessId = :businessId AND isDeleted = 0 " +
            "AND (name LIKE '%' || :query || '%' OR phone LIKE '%' || :query || '%') " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    fun search(businessId: Long, query: String): Flow<List<Customer>>

    @Query("SELECT COUNT(*) FROM customers WHERE businessId = :businessId AND isDeleted = 0")
    fun observeActiveCount(businessId: Long): Flow<Int>

    /** Includes soft-deleted rows. Used by backup. */
    @Query("SELECT * FROM customers WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAll(businessId: Long): List<Customer>

    /** Customer list with due / received totals, for the Customers screen. */
    @Query(
        CUSTOMER_BALANCE_SELECT +
            "WHERE c.businessId = :businessId AND c.isDeleted = 0 " +
            "ORDER BY c.name COLLATE NOCASE ASC"
    )
    fun observeBalances(businessId: Long): Flow<List<CustomerBalance>>

    /** Totals for a single customer, for the customer ledger header. */
    @Query(
        CUSTOMER_BALANCE_SELECT +
            "WHERE c.businessId = :businessId AND c.id = :customerId"
    )
    fun observeBalance(businessId: Long, customerId: Long): Flow<CustomerBalance?>

    @Query(
        CUSTOMER_BALANCE_SELECT +
            "WHERE c.businessId = :businessId AND c.id = :customerId"
    )
    suspend fun getBalance(businessId: Long, customerId: Long): CustomerBalance?
}