
package com.amarhisab.app.data.repositories

import com.amarhisab.app.data.database.CashbookAdjustmentDao
import com.amarhisab.app.data.models.CashbookAdjustment
import com.amarhisab.app.data.models.CashbookAdjustmentType
import kotlinx.coroutines.flow.Flow

class CashbookAdjustmentRepository(
    private val dao: CashbookAdjustmentDao
) {

    fun observeAll(businessId: Long): Flow<List<CashbookAdjustment>> {
        return dao.observeAll(businessId)
    }

    fun observeBefore(
        businessId: Long,
        endMillis: Long
    ): Flow<List<CashbookAdjustment>> {
        return dao.observeBefore(businessId, endMillis)
    }

    suspend fun add(
        businessId: Long,
        type: CashbookAdjustmentType,
        amountPoisha: Long,
        effectiveDate: Long,
        note: String = ""
    ): Long {
        require(businessId > 0L) {
            "Invalid business"
        }
        require(amountPoisha > 0L) {
            "Amount must be greater than zero"
        }

        // A business can have only one active opening balance.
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

    suspend fun update(
        businessId: Long,
        adjustmentId: Long,
        amountPoisha: Long,
        effectiveDate: Long,
        note: String
    ): Boolean {
        require(businessId > 0L)
        require(adjustmentId > 0L)
        require(amountPoisha > 0L)

        val old = dao.getById(businessId, adjustmentId)
            ?: return false

        val updated = old.copy(
            amountPoisha = amountPoisha,
            effectiveDate = effectiveDate,
            note = note.trim(),
            updatedAt = System.currentTimeMillis()
        )

        return dao.update(updated) > 0
    }

    suspend fun delete(
        businessId: Long,
        adjustmentId: Long
    ): Boolean {
        require(businessId > 0L)
        require(adjustmentId > 0L)

        return dao.softDelete(
            businessId = businessId,
            id = adjustmentId,
            now = System.currentTimeMillis()
        ) > 0
    }

    suspend fun restore(
        businessId: Long,
        adjustmentId: Long
    ): Boolean {
        require(businessId > 0L)
        require(adjustmentId > 0L)

        return dao.restore(
            businessId = businessId,
            id = adjustmentId,
            now = System.currentTimeMillis()
        ) > 0
    }

    suspend fun getById(
        businessId: Long,
        adjustmentId: Long
    ): CashbookAdjustment? {
        return dao.getById(businessId, adjustmentId)
    }
}
