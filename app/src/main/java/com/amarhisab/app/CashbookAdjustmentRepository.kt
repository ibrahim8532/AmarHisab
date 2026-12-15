
package com.amarhisab.app.data.repositories

import com.amarhisab.app.data.database.CashbookAdjustmentDao
import com.amarhisab.app.data.models.CashbookAdjustment
import com.amarhisab.app.data.models.CashbookAdjustmentType
import kotlinx.coroutines.flow.Flow

class CashbookAdjustmentRepository(
    private val dao: CashbookAdjustmentDao
) {
    fun observeAll(businessId: Long): Flow<List<CashbookAdjustment>> =
        dao.observeAll(businessId)

    fun observeBefore(
        businessId: Long,
        endMillis: Long
    ): Flow<List<CashbookAdjustment>> =
        dao.observeBefore(businessId, endMillis)

    suspend fun add(
        businessId: Long,
        type: CashbookAdjustmentType,
        amountPoisha: Long,
        effectiveDate: Long,
        note: String = ""
    ): Long {
        require(businessId > 0L)
        require(amountPoisha > 0L)

        if (type == CashbookAdjustmentType.OPENING_BALANCE) {
            val alreadyExists = dao.getAllIncludingDeleted(businessId)
                .any {
                    it.type == CashbookAdjustmentType.OPENING_BALANCE &&
                    !it.isDeleted
                }

            require(!alreadyExists) {
                "Opening balance already exists"
            }
        }

        val now = System.currentTimeMillis()

        return dao.insert(
            CashbookAdjustment(
                businessId = businessId,
                type = type,
                amountPoisha = amountPoisha,
                effectiveDate = effectiveDate,
                note = note.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun delete(
        businessId: Long,
        adjustmentId: Long
    ): Boolean =
        dao.softDelete(
            businessId,
            adjustmentId,
            System.currentTimeMillis()
        ) > 0

    suspend fun restore(
        businessId: Long,
        adjustmentId: Long
    ): Boolean =
        dao.restore(
            businessId,
            adjustmentId,
            System.currentTimeMillis()
        ) > 0

    suspend fun getById(
        businessId: Long,
        adjustmentId: Long
    ): CashbookAdjustment? =
        dao.getById(businessId, adjustmentId)
}
