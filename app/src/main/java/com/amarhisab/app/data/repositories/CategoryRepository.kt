package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.models.ExpenseCategory
import com.amarhisab.app.data.models.IncomeCategory
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow

/** How many default categories were created by [CategoryRepository.seedDefaultCategories]. */
data class SeedResult(
    val incomeAdded: Int,
    val expenseAdded: Int
)

/**
 * Income and expense categories: observe, list, add, edit, delete (archive) and restore.
 *
 * - Every call takes a businessId and every DAO call is scoped by it.
 * - Categories are never hard-deleted. "Delete" archives the category (isDeleted = 1),
 *   and is refused while transactions still use it.
 * - Names must be unique within a business and type, ignoring letter case, among
 *   categories that are not archived.
 * - Writes run on [ioDispatcher] through repoCall, never on the main thread.
 */
class CategoryRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: AppClock = AppClock.System
) {
    private val incomeDao = database.incomeCategoryDao()
    private val expenseDao = database.expenseCategoryDao()
    private val transactionDao = database.transactionDao()
    private val businessDao = database.businessDao()

    // =====================================================================
    // Income categories
    // =====================================================================

    /** Income categories that are not archived, in display order. */
    fun observeIncomeCategories(businessId: Long): Flow<List<IncomeCategory>> =
        incomeDao.observeActive(businessId)

    /**
     * Every income category including archived ones. Use it to show the category
     * name on old transactions whose category was archived later.
     */
    suspend fun getAllIncomeCategories(businessId: Long): RepoResult<List<IncomeCategory>> =
        repoCall(ioDispatcher) { RepoResult.Success(incomeDao.getAll(businessId)) }

    suspend fun getIncomeCategory(
        businessId: Long,
        categoryId: Long
    ): RepoResult<IncomeCategory> = repoCall(ioDispatcher) {
        val category = incomeDao.getById(businessId, categoryId)
        if (category == null) notFound() else RepoResult.Success(category)
    }

    /** Adds an income category and returns its id. It goes to the end of the list. */
    suspend fun addIncomeCategory(businessId: Long, name: String?): RepoResult<Long> =
        repoCall(ioDispatcher) {
            val cleanName = Validators.requiredText(ValidationField.NAME, name)
                .getOrElse { return@repoCall it }

            database.withTransaction<RepoResult<Long>> {
                if (!businessIsUsable(businessId)) return@withTransaction notFound()

                Validators.notDuplicate(
                    ValidationField.NAME,
                    incomeDao.countByName(businessId, cleanName, excludeId = 0L)
                ).getOrElse { return@withTransaction it }

                val nextSort = (incomeDao.getAll(businessId).maxOfOrNull { it.sortOrder } ?: -1) + 1
                val newId = incomeDao.insert(
                    IncomeCategory(
                        businessId = businessId,
                        name = cleanName,
                        sortOrder = nextSort,
                        createdAt = clock.nowMillis()
                    )
                )
                RepoResult.Success(newId)
            }
        }

    /** Renames an income category. Old transactions keep pointing to it. */
    suspend fun renameIncomeCategory(
        businessId: Long,
        categoryId: Long,
        name: String?
    ): RepoResult<Unit> = repoCall(ioDispatcher) {
        val cleanName = Validators.requiredText(ValidationField.NAME, name)
            .getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Unit>> {
            val existing = incomeDao.getById(businessId, categoryId)
            if (existing == null || existing.isDeleted) return@withTransaction notFound()

            Validators.notDuplicate(
                ValidationField.NAME,
                incomeDao.countByName(businessId, cleanName, excludeId = categoryId)
            ).getOrElse { return@withTransaction it }

            incomeDao.update(existing.copy(name = cleanName))
            RepoResult.Success(Unit)
        }
    }

    /**
     * Archives an income category. Refused (Blocked) while transactions still use it,
     * so every transaction keeps a visible category.
     */
    suspend fun deleteIncomeCategory(businessId: Long, categoryId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                val existing = incomeDao.getById(businessId, categoryId)
                if (existing == null || existing.isDeleted) return@withTransaction notFound()

                if (transactionDao.countByIncomeCategory(businessId, categoryId) > 0) {
                    return@withTransaction categoryInUse()
                }

                incomeDao.softDelete(businessId, categoryId)
                RepoResult.Success(Unit)
            }
        }

    /** Brings an archived income category back. Refused if its name is now taken. */
    suspend fun restoreIncomeCategory(businessId: Long, categoryId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                val existing = incomeDao.getById(businessId, categoryId)
                if (existing == null || !existing.isDeleted) return@withTransaction notFound()

                Validators.notDuplicate(
                    ValidationField.NAME,
                    incomeDao.countByName(businessId, existing.name, excludeId = categoryId)
                ).getOrElse { return@withTransaction it }

                incomeDao.restore(businessId, categoryId)
                RepoResult.Success(Unit)
            }
        }

    // =====================================================================
    // Expense categories
    // =====================================================================

    /** Expense categories that are not archived, in display order. */
    fun observeExpenseCategories(businessId: Long): Flow<List<ExpenseCategory>> =
        expenseDao.observeActive(businessId)

    /** Every expense category including archived ones (for names on old transactions). */
    suspend fun getAllExpenseCategories(businessId: Long): RepoResult<List<ExpenseCategory>> =
        repoCall(ioDispatcher) { RepoResult.Success(expenseDao.getAll(businessId)) }

    suspend fun getExpenseCategory(
        businessId: Long,
        categoryId: Long
    ): RepoResult<ExpenseCategory> = repoCall(ioDispatcher) {
        val category = expenseDao.getById(businessId, categoryId)
        if (category == null) notFound() else RepoResult.Success(category)
    }

    /** Adds an expense category and returns its id. It goes to the end of the list. */
    suspend fun addExpenseCategory(businessId: Long, name: String?): RepoResult<Long> =
        repoCall(ioDispatcher) {
            val cleanName = Validators.requiredText(ValidationField.NAME, name)
                .getOrElse { return@repoCall it }

            database.withTransaction<RepoResult<Long>> {
                if (!businessIsUsable(businessId)) return@withTransaction notFound()

                Validators.notDuplicate(
                    ValidationField.NAME,
                    expenseDao.countByName(businessId, cleanName, excludeId = 0L)
                ).getOrElse { return@withTransaction it }

                val nextSort = (expenseDao.getAll(businessId).maxOfOrNull { it.sortOrder } ?: -1) + 1
                val newId = expenseDao.insert(
                    ExpenseCategory(
                        businessId = businessId,
                        name = cleanName,
                        sortOrder = nextSort,
                        createdAt = clock.nowMillis()
                    )
                )
                RepoResult.Success(newId)
            }
        }

    /** Renames an expense category. Old transactions keep pointing to it. */
    suspend fun renameExpenseCategory(
        businessId: Long,
        categoryId: Long,
        name: String?
    ): RepoResult<Unit> = repoCall(ioDispatcher) {
        val cleanName = Validators.requiredText(ValidationField.NAME, name)
            .getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Unit>> {
            val existing = expenseDao.getById(businessId, categoryId)
            if (existing == null || existing.isDeleted) return@withTransaction notFound()

            Validators.notDuplicate(
                ValidationField.NAME,
                expenseDao.countByName(businessId, cleanName, excludeId = categoryId)
            ).getOrElse { return@withTransaction it }

            expenseDao.update(existing.copy(name = cleanName))
            RepoResult.Success(Unit)
        }
    }

    /** Archives an expense category. Refused (Blocked) while transactions still use it. */
    suspend fun deleteExpenseCategory(businessId: Long, categoryId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                val existing = expenseDao.getById(businessId, categoryId)
                if (existing == null || existing.isDeleted) return@withTransaction notFound()

                if (transactionDao.countByExpenseCategory(businessId, categoryId) > 0) {
                    return@withTransaction categoryInUse()
                }

                expenseDao.softDelete(businessId, categoryId)
                RepoResult.Success(Unit)
            }
        }

    /** Brings an archived expense category back. Refused if its name is now taken. */
    suspend fun restoreExpenseCategory(businessId: Long, categoryId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                val existing = expenseDao.getById(businessId, categoryId)
                if (existing == null || !existing.isDeleted) return@withTransaction notFound()

                Validators.notDuplicate(
                    ValidationField.NAME,
                    expenseDao.countByName(businessId, existing.name, excludeId = categoryId)
                ).getOrElse { return@withTransaction it }

                expenseDao.restore(businessId, categoryId)
                RepoResult.Success(Unit)
            }
        }

    // =====================================================================
    // Default categories for a new business
    // =====================================================================

    /**
     * Creates the given default categories for a business, in one transaction.
     * Pass the names already translated (from Android string resources).
     *
     * Safe to call more than once: a name the business already has (compared
     * ignoring letter case, archived categories included) is skipped, and repeated
     * names inside the lists are only created once. Nothing is overwritten.
     * If any name is invalid, nothing is created.
     */
    suspend fun seedDefaultCategories(
        businessId: Long,
        incomeNames: List<String>,
        expenseNames: List<String>
    ): RepoResult<SeedResult> = repoCall(ioDispatcher) {
        val cleanIncome = cleanNames(incomeNames).getOrElse { return@repoCall it }
        val cleanExpense = cleanNames(expenseNames).getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<SeedResult>> {
            if (!businessIsUsable(businessId)) return@withTransaction notFound()

            val now = clock.nowMillis()

            val existingIncome = incomeDao.getAll(businessId)
            val incomeKeys = existingIncome.map { nameKey(it.name) }.toHashSet()
            val incomeStart = (existingIncome.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val newIncome = cleanIncome
                .filter { nameKey(it) !in incomeKeys }
                .mapIndexed { index, name ->
                    IncomeCategory(
                        businessId = businessId,
                        name = name,
                        sortOrder = incomeStart + index,
                        createdAt = now
                    )
                }
            if (newIncome.isNotEmpty()) incomeDao.insertAll(newIncome)

            val existingExpense = expenseDao.getAll(businessId)
            val expenseKeys = existingExpense.map { nameKey(it.name) }.toHashSet()
            val expenseStart = (existingExpense.maxOfOrNull { it.sortOrder } ?: -1) + 1
            val newExpense = cleanExpense
                .filter { nameKey(it) !in expenseKeys }
                .mapIndexed { index, name ->
                    ExpenseCategory(
                        businessId = businessId,
                        name = name,
                        sortOrder = expenseStart + index,
                        createdAt = now
                    )
                }
            if (newExpense.isNotEmpty()) expenseDao.insertAll(newExpense)

            RepoResult.Success(SeedResult(newIncome.size, newExpense.size))
        }
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    /** Validates every name and removes repeats (ignoring case). Keeps the first spelling. */
    private fun cleanNames(raw: List<String>): RepoResult<List<String>> {
        val seen = HashSet<String>()
        val cleaned = ArrayList<String>()
        for (item in raw) {
            val name = Validators.requiredText(ValidationField.NAME, item)
                .getOrElse { return it }
            if (seen.add(nameKey(name))) cleaned.add(name)
        }
        return RepoResult.Success(cleaned)
    }

    private fun nameKey(name: String): String = name.lowercase(Locale.ROOT)

    /** True when the business exists and has not been deleted. */
    private suspend fun businessIsUsable(businessId: Long): Boolean {
        val business = businessDao.getById(businessId)
        return business != null && !business.isDeleted
    }

    private fun notFound(): RepoResult.Failure = RepoResult.Failure(RepoError.NotFound)

    private fun categoryInUse(): RepoResult.Failure =
        RepoResult.Failure(RepoError.Blocked(BlockReason.CATEGORY_IN_USE))
}