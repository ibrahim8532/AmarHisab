package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.models.AppSettings
import com.amarhisab.app.data.models.Business
import com.amarhisab.app.data.models.DueDirection
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Create, edit, list, observe, delete (soft) and restore businesses.
 *
 * - All writes run on [ioDispatcher] through repoCall, never on the main thread.
 * - Multi-step changes use one database transaction, so they succeed or fail together.
 * - Deleting is a soft delete, and is refused while the business has dues or records.
 * - The Flow functions are safe to collect on the main thread (Room runs the queries
 *   on its own background executor).
 */
class BusinessRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: AppClock = AppClock.System
) {
    private val businessDao = database.businessDao()
    private val dueRecordDao = database.dueRecordDao()
    private val transactionDao = database.transactionDao()
    private val appSettingsDao = database.appSettingsDao()

    // ---------- Observe ----------

    /** All businesses that are not deleted, sorted by name. */
    fun observeBusinesses(): Flow<List<Business>> = businessDao.observeActive()

    /** One business, or null if it does not exist or was deleted. */
    fun observeBusiness(id: Long): Flow<Business?> =
        businessDao.observeById(id).map { business ->
            if (business == null || business.isDeleted) null else business
        }

    // ---------- Read ----------

    suspend fun getBusiness(id: Long): RepoResult<Business> = repoCall(ioDispatcher) {
        val business = businessDao.getById(id)
        if (business == null || business.isDeleted) {
            RepoResult.Failure(RepoError.NotFound)
        } else {
            RepoResult.Success(business)
        }
    }

    suspend fun getBusinesses(): RepoResult<List<Business>> = repoCall(ioDispatcher) {
        RepoResult.Success(businessDao.getActive())
    }

    // ---------- Add ----------

    /**
     * Adds a business and returns its new id. If no business is active yet (first
     * business, or the active one was deleted) the new one becomes the active business.
     */
    suspend fun addBusiness(
        name: String?,
        address: String? = null,
        phone: String? = null,
        logoUri: String? = null
    ): RepoResult<Long> = repoCall(ioDispatcher) {
        val cleanName = Validators.requiredText(ValidationField.NAME, name)
            .getOrElse { return@repoCall it }
        val cleanAddress = Validators.optionalText(
            ValidationField.ADDRESS, address, Validators.MAX_ADDRESS_LENGTH
        ).getOrElse { return@repoCall it }
        val cleanPhone = Validators.phone(phone)
            .getOrElse { return@repoCall it }
        val cleanLogo = Validators.optionalUri(ValidationField.LOGO, logoUri)
            .getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Long>> {
            if (isNameTaken(cleanName, excludeId = 0L)) {
                return@withTransaction duplicateName()
            }

            val now = clock.nowMillis()
            val newId = businessDao.insert(
                Business(
                    name = cleanName,
                    address = cleanAddress,
                    phone = cleanPhone,
                    logoUri = cleanLogo,
                    createdAt = now,
                    updatedAt = now
                )
            )

            appSettingsDao.insertIfAbsent(AppSettings())
            val activeId = appSettingsDao.get()?.activeBusinessId
            val activeIsUsable = activeId != null &&
                businessDao.getById(activeId)?.isDeleted == false
            if (!activeIsUsable) {
                appSettingsDao.setActiveBusiness(newId)
            }

            RepoResult.Success(newId)
        }
    }

    // ---------- Edit ----------

    suspend fun updateBusiness(
        id: Long,
        name: String?,
        address: String? = null,
        phone: String? = null,
        logoUri: String? = null
    ): RepoResult<Unit> = repoCall(ioDispatcher) {
        val cleanName = Validators.requiredText(ValidationField.NAME, name)
            .getOrElse { return@repoCall it }
        val cleanAddress = Validators.optionalText(
            ValidationField.ADDRESS, address, Validators.MAX_ADDRESS_LENGTH
        ).getOrElse { return@repoCall it }
        val cleanPhone = Validators.phone(phone)
            .getOrElse { return@repoCall it }
        val cleanLogo = Validators.optionalUri(ValidationField.LOGO, logoUri)
            .getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Unit>> {
            val existing = businessDao.getById(id)
            if (existing == null || existing.isDeleted) {
                return@withTransaction RepoResult.Failure(RepoError.NotFound)
            }
            if (isNameTaken(cleanName, excludeId = id)) {
                return@withTransaction duplicateName()
            }

            businessDao.update(
                existing.copy(
                    name = cleanName,
                    address = cleanAddress,
                    phone = cleanPhone,
                    logoUri = cleanLogo,
                    updatedAt = clock.nowMillis()
                )
            )
            RepoResult.Success(Unit)
        }
    }

    // ---------- Delete (soft) and restore ----------

    /**
     * Soft-deletes a business. Refused (Blocked) when:
     *  - it still has outstanding dues (money owed to or by the business), or
     *  - it has any other financial record (transactions or dues).
     * Nothing is ever erased, and a deleted business can be restored.
     * If the deleted business was the active one, another business becomes active
     * (or none, if no business is left).
     */
    suspend fun deleteBusiness(id: Long): RepoResult<Unit> = repoCall(ioDispatcher) {
        database.withTransaction<RepoResult<Unit>> {
            val business = businessDao.getById(id)
            if (business == null || business.isDeleted) {
                return@withTransaction RepoResult.Failure(RepoError.NotFound)
            }

            val receivable = dueRecordDao.getTotals(id, DueDirection.RECEIVABLE)
            val payable = dueRecordDao.getTotals(id, DueDirection.PAYABLE)
            if (receivable.outstandingPoisha > 0L || payable.outstandingPoisha > 0L) {
                return@withTransaction RepoResult.Failure(
                    RepoError.Blocked(BlockReason.BUSINESS_HAS_OUTSTANDING_DUES)
                )
            }

            val totals = transactionDao.getAllTimeTotals(id)
            val hasRecords = totals.totalIncomePoisha > 0L ||
                totals.totalExpensePoisha > 0L ||
                receivable.totalPrincipalPoisha > 0L ||
                payable.totalPrincipalPoisha > 0L
            if (hasRecords) {
                return@withTransaction RepoResult.Failure(
                    RepoError.Blocked(BlockReason.BUSINESS_HAS_FINANCIAL_RECORDS)
                )
            }

            businessDao.softDelete(id, clock.nowMillis())

            if (appSettingsDao.get()?.activeBusinessId == id) {
                val replacement = businessDao.getActive().firstOrNull()
                appSettingsDao.setActiveBusiness(replacement?.id)
            }

            RepoResult.Success(Unit)
        }
    }

    /** Brings a soft-deleted business back. Refused if another business uses its name. */
    suspend fun restoreBusiness(id: Long): RepoResult<Unit> = repoCall(ioDispatcher) {
        database.withTransaction<RepoResult<Unit>> {
            val business = businessDao.getById(id)
            if (business == null || !business.isDeleted) {
                return@withTransaction RepoResult.Failure(RepoError.NotFound)
            }
            if (isNameTaken(business.name, excludeId = id)) {
                return@withTransaction duplicateName()
            }

            businessDao.restore(id, clock.nowMillis())
            RepoResult.Success(Unit)
        }
    }

    // ---------- Helpers ----------

    /** True if another non-deleted business already uses this name (ignoring case). */
    private suspend fun isNameTaken(name: String, excludeId: Long): Boolean =
        businessDao.getActive().any { other ->
            other.id != excludeId && other.name.equals(name, ignoreCase = true)
        }

    private fun duplicateName(): RepoResult.Failure =
        RepoResult.Failure(
            RepoError.Validation(ValidationField.NAME, ValidationProblem.DUPLICATE)
        )
}