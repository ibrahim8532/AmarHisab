package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.models.Customer
import com.amarhisab.app.data.models.CustomerBalance
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Add, edit, list, observe, delete (soft) and restore customers.
 *
 * - Every call takes a businessId and every DAO call is scoped by it, so a customer
 *   of one business can never be read or changed through another business.
 * - Customers are never hard-deleted. Deleting is refused while the customer still
 *   has unpaid dues, using DueRecordDao.countOutstandingForCustomer.
 * - Writes run on [ioDispatcher] through repoCall, never on the main thread.
 * - Several customers may share a name (two people called "Rahim" is normal), so
 *   names are not required to be unique.
 */
class CustomerRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: AppClock = AppClock.System
) {
    private val customerDao = database.customerDao()
    private val dueRecordDao = database.dueRecordDao()
    private val businessDao = database.businessDao()

    // ---------- Observe ----------

    /** All customers of the business that are not deleted, sorted by name. */
    fun observeCustomers(businessId: Long): Flow<List<Customer>> =
        customerDao.observeActive(businessId)

    /**
     * Customers whose name or phone contains [query]. A blank query returns all
     * customers. The text is trimmed and cut to the maximum name length.
     */
    fun searchCustomers(businessId: Long, query: String): Flow<List<Customer>> {
        val text = query.trim().take(Validators.MAX_NAME_LENGTH)
        return if (text.isEmpty()) {
            customerDao.observeActive(businessId)
        } else {
            customerDao.search(businessId, text)
        }
    }

    /** One customer, or null if it does not exist in this business or was deleted. */
    fun observeCustomer(businessId: Long, customerId: Long): Flow<Customer?> =
        customerDao.observeById(businessId, customerId).map { customer ->
            if (customer == null || customer.isDeleted) null else customer
        }

    /** Number of customers (not deleted) in the business. */
    fun observeCustomerCount(businessId: Long): Flow<Int> =
        customerDao.observeActiveCount(businessId)

    /** Customer list with total due and total received for each. */
    fun observeBalances(businessId: Long): Flow<List<CustomerBalance>> =
        customerDao.observeBalances(businessId)

    /** Totals for one customer, for the top of the customer ledger. */
    fun observeBalance(businessId: Long, customerId: Long): Flow<CustomerBalance?> =
        customerDao.observeBalance(businessId, customerId)

    // ---------- Read ----------

    suspend fun getCustomer(businessId: Long, customerId: Long): RepoResult<Customer> =
        repoCall(ioDispatcher) {
            val customer = customerDao.getById(businessId, customerId)
            if (customer == null || customer.isDeleted) {
                notFound()
            } else {
                RepoResult.Success(customer)
            }
        }

    suspend fun getBalance(businessId: Long, customerId: Long): RepoResult<CustomerBalance> =
        repoCall(ioDispatcher) {
            val customer = customerDao.getById(businessId, customerId)
            if (customer == null || customer.isDeleted) {
                return@repoCall notFound()
            }
            val balance = customerDao.getBalance(businessId, customerId)
            if (balance == null) notFound() else RepoResult.Success(balance)
        }

    // ---------- Add ----------

    /** Adds a customer to the business and returns the new customer id. */
    suspend fun addCustomer(
        businessId: Long,
        name: String?,
        phone: String? = null,
        address: String? = null,
        notes: String? = null
    ): RepoResult<Long> = repoCall(ioDispatcher) {
        val cleanName = Validators.requiredText(ValidationField.NAME, name)
            .getOrElse { return@repoCall it }
        val cleanPhone = Validators.phone(phone)
            .getOrElse { return@repoCall it }
        val cleanAddress = Validators.optionalText(
            ValidationField.ADDRESS, address, Validators.MAX_ADDRESS_LENGTH
        ).getOrElse { return@repoCall it }
        val cleanNotes = Validators.optionalText(
            ValidationField.NOTES, notes, Validators.MAX_NOTES_LENGTH, multiline = true
        ).getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Long>> {
            if (!businessIsUsable(businessId)) {
                return@withTransaction notFound()
            }

            val now = clock.nowMillis()
            val newId = customerDao.insert(
                Customer(
                    businessId = businessId,
                    name = cleanName,
                    phone = cleanPhone,
                    address = cleanAddress,
                    notes = cleanNotes,
                    createdAt = now,
                    updatedAt = now
                )
            )
            RepoResult.Success(newId)
        }
    }

    // ---------- Edit ----------

    /** Edits a customer. The customer always stays in the same business. */
    suspend fun updateCustomer(
        businessId: Long,
        customerId: Long,
        name: String?,
        phone: String? = null,
        address: String? = null,
        notes: String? = null
    ): RepoResult<Unit> = repoCall(ioDispatcher) {
        val cleanName = Validators.requiredText(ValidationField.NAME, name)
            .getOrElse { return@repoCall it }
        val cleanPhone = Validators.phone(phone)
            .getOrElse { return@repoCall it }
        val cleanAddress = Validators.optionalText(
            ValidationField.ADDRESS, address, Validators.MAX_ADDRESS_LENGTH
        ).getOrElse { return@repoCall it }
        val cleanNotes = Validators.optionalText(
            ValidationField.NOTES, notes, Validators.MAX_NOTES_LENGTH, multiline = true
        ).getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Unit>> {
            val existing = customerDao.getById(businessId, customerId)
            if (existing == null || existing.isDeleted) {
                return@withTransaction notFound()
            }

            customerDao.update(
                existing.copy(
                    name = cleanName,
                    phone = cleanPhone,
                    address = cleanAddress,
                    notes = cleanNotes,
                    updatedAt = clock.nowMillis()
                )
            )
            RepoResult.Success(Unit)
        }
    }

    // ---------- Delete (soft) and restore ----------

    /**
     * Soft-deletes a customer. Refused (Blocked) while the customer still has unpaid
     * or partly paid dues. The customer row, their transactions, dues and payments
     * all stay in the database, so history and reports are unchanged.
     */
    suspend fun deleteCustomer(businessId: Long, customerId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                val customer = customerDao.getById(businessId, customerId)
                if (customer == null || customer.isDeleted) {
                    return@withTransaction notFound()
                }

                if (dueRecordDao.countOutstandingForCustomer(businessId, customerId) > 0) {
                    return@withTransaction RepoResult.Failure(
                        RepoError.Blocked(BlockReason.CUSTOMER_HAS_OUTSTANDING_DUES)
                    )
                }

                customerDao.softDelete(businessId, customerId, clock.nowMillis())
                RepoResult.Success(Unit)
            }
        }

    /** Brings a soft-deleted customer back. */
    suspend fun restoreCustomer(businessId: Long, customerId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                if (!businessIsUsable(businessId)) {
                    return@withTransaction notFound()
                }
                val customer = customerDao.getById(businessId, customerId)
                if (customer == null || !customer.isDeleted) {
                    return@withTransaction notFound()
                }

                customerDao.restore(businessId, customerId, clock.nowMillis())
                RepoResult.Success(Unit)
            }
        }

    // ---------- Helpers ----------

    /** True when the business exists and has not been deleted. */
    private suspend fun businessIsUsable(businessId: Long): Boolean {
        val business = businessDao.getById(businessId)
        return business != null && !business.isDeleted
    }

    private fun notFound(): RepoResult.Failure = RepoResult.Failure(RepoError.NotFound)
}