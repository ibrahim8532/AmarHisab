package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.models.Product
import com.amarhisab.app.data.models.ProductUnit
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * A default product for a new business: its name (already translated, from Android
 * string resources) and the unit it is sold in.
 */
data class DefaultProduct(
    val name: String,
    val unit: ProductUnit = ProductUnit.PIECE
)

/**
 * The product list: add, edit, delete (soft), restore, and default products for a
 * new business.
 *
 * - Every call takes a businessId and every DAO call is scoped by it.
 * - Products are never hard-deleted. Deleting only hides a product from the list;
 *   old sales keep their own copy of the name and unit, so history never changes.
 * - Names must be unique inside a business (ignoring letter case) among products
 *   that are not deleted.
 * - Writes run on [ioDispatcher] through repoCall, never on the main thread.
 */
class ProductRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: AppClock = AppClock.System
) {
    private val productDao = database.productDao()
    private val businessDao = database.businessDao()

    // ---------- Observe ----------

    /** Products that are not deleted, in the order they were created. */
    fun observeProducts(businessId: Long): Flow<List<Product>> =
        productDao.observeActive(businessId)

    /** One product, or null if it does not exist in this business or was deleted. */
    fun observeProduct(businessId: Long, productId: Long): Flow<Product?> =
        productDao.observeById(businessId, productId).map { product ->
            if (product == null || product.isDeleted) null else product
        }

    // ---------- Read ----------

    suspend fun getProduct(businessId: Long, productId: Long): RepoResult<Product> =
        repoCall(ioDispatcher) {
            val product = productDao.getById(businessId, productId)
            if (product == null || product.isDeleted) notFound() else RepoResult.Success(product)
        }

    // ---------- Add ----------

    /**
     * Adds a product and returns its new id.
     * [defaultUnitPricePoisha] is optional (null = no usual price). When given it must
     * be above 0; parse the typed text with Validators.amountText first.
     * [unit] is the unit the product is sold in (every product is PIECE for now).
     */
    suspend fun addProduct(
        businessId: Long,
        name: String?,
        defaultUnitPricePoisha: Long? = null,
        unit: ProductUnit = ProductUnit.PIECE
    ): RepoResult<Long> = repoCall(ioDispatcher) {
        val cleanName = Validators.requiredText(ValidationField.NAME, name)
            .getOrElse { return@repoCall it }
        val cleanPrice: Long? = if (defaultUnitPricePoisha == null) {
            null
        } else {
            Validators.positiveAmount(defaultUnitPricePoisha)
                .getOrElse { return@repoCall it }
        }

        database.withTransaction<RepoResult<Long>> {
            if (!businessIsUsable(businessId)) return@withTransaction notFound()

            Validators.notDuplicate(
                ValidationField.NAME,
                productDao.countByName(businessId, cleanName, excludeId = 0L)
            ).getOrElse { return@withTransaction it }

            val now = clock.nowMillis()
            val newId = productDao.insert(
                Product(
                    businessId = businessId,
                    name = cleanName,
                    defaultUnitPricePoisha = cleanPrice,
                    unit = unit,
                    createdAt = now,
                    updatedAt = now
                )
            )
            RepoResult.Success(newId)
        }
    }

    // ---------- Edit ----------

    /**
     * Changes a product's name and usual price. Passing null for the price removes
     * the usual price. Passing null for [unit] keeps the product's current unit.
     * Sales already recorded keep the old name, price and unit.
     */
    suspend fun updateProduct(
        businessId: Long,
        productId: Long,
        name: String?,
        defaultUnitPricePoisha: Long? = null,
        unit: ProductUnit? = null
    ): RepoResult<Unit> = repoCall(ioDispatcher) {
        val cleanName = Validators.requiredText(ValidationField.NAME, name)
            .getOrElse { return@repoCall it }
        val cleanPrice: Long? = if (defaultUnitPricePoisha == null) {
            null
        } else {
            Validators.positiveAmount(defaultUnitPricePoisha)
                .getOrElse { return@repoCall it }
        }

        database.withTransaction<RepoResult<Unit>> {
            if (!businessIsUsable(businessId)) return@withTransaction notFound()

            val existing = productDao.getById(businessId, productId)
            if (existing == null || existing.isDeleted) return@withTransaction notFound()

            Validators.notDuplicate(
                ValidationField.NAME,
                productDao.countByName(businessId, cleanName, excludeId = productId)
            ).getOrElse { return@withTransaction it }

            productDao.update(
                existing.copy(
                    name = cleanName,
                    defaultUnitPricePoisha = cleanPrice,
                    unit = unit ?: existing.unit,
                    updatedAt = clock.nowMillis()
                )
            )
            RepoResult.Success(Unit)
        }
    }

    // ---------- Delete (soft) and restore ----------

    /**
     * Hides a product from the list. Always allowed, because old sales keep their own
     * copy of the product name and unit. The row stays in the database and can be
     * restored.
     */
    suspend fun deleteProduct(businessId: Long, productId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                if (!businessIsUsable(businessId)) return@withTransaction notFound()

                val existing = productDao.getById(businessId, productId)
                if (existing == null || existing.isDeleted) return@withTransaction notFound()

                productDao.softDelete(businessId, productId, clock.nowMillis())
                RepoResult.Success(Unit)
            }
        }

    /** Brings a deleted product back. Refused if another product now uses its name. */
    suspend fun restoreProduct(businessId: Long, productId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                if (!businessIsUsable(businessId)) return@withTransaction notFound()

                val existing = productDao.getById(businessId, productId)
                if (existing == null || !existing.isDeleted) return@withTransaction notFound()

                Validators.notDuplicate(
                    ValidationField.NAME,
                    productDao.countByName(businessId, existing.name, excludeId = productId)
                ).getOrElse { return@withTransaction it }

                productDao.restore(businessId, productId, clock.nowMillis())
                RepoResult.Success(Unit)
            }
        }

    // ---------- Default products for a new business ----------

    /**
     * Creates the given default products in one transaction, each with its own unit,
     * and returns how many were created. Pass the names from Android string resources.
     *
     * Safe to call more than once: a name the business already has (ignoring letter
     * case, deleted products included) is skipped, so a default product the user
     * deleted does not come back. If any name is invalid, nothing is created.
     */
    suspend fun seedDefaultProductsWithUnit(
        businessId: Long,
        products: List<DefaultProduct>
    ): RepoResult<Int> = repoCall(ioDispatcher) {
        val cleanList = cleanProducts(products).getOrElse { return@repoCall it }

        database.withTransaction<RepoResult<Int>> {
            if (!businessIsUsable(businessId)) return@withTransaction notFound()

            val existingKeys = productDao.getAll(businessId)
                .map { nameKey(it.name) }
                .toHashSet()
            val now = clock.nowMillis()
            val newProducts = cleanList
                .filter { nameKey(it.name) !in existingKeys }
                .map { item ->
                    Product(
                        businessId = businessId,
                        name = item.name,
                        unit = item.unit,
                        createdAt = now,
                        updatedAt = now
                    )
                }
            if (newProducts.isNotEmpty()) productDao.insertAll(newProducts)

            RepoResult.Success(newProducts.size)
        }
    }

    /**
     * Same as [seedDefaultProductsWithUnit] for a plain list of names; every product
     * is created with the PIECE unit. Kept for existing callers.
     */
    suspend fun seedDefaultProducts(
        businessId: Long,
        names: List<String>
    ): RepoResult<Int> =
        seedDefaultProductsWithUnit(businessId, names.map { DefaultProduct(it) })

    // ---------- Helpers ----------

    /**
     * Validates every name and removes repeats (ignoring case). Keeps the first
     * spelling and its unit.
     */
    private fun cleanProducts(raw: List<DefaultProduct>): RepoResult<List<DefaultProduct>> {
        val seen = HashSet<String>()
        val cleaned = ArrayList<DefaultProduct>()
        for (item in raw) {
            val name = Validators.requiredText(ValidationField.NAME, item.name)
                .getOrElse { return it }
            if (seen.add(nameKey(name))) cleaned.add(DefaultProduct(name, item.unit))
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
}