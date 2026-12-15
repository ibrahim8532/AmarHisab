
package com.amarhisab.app.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class CashbookAdjustmentType {
    OPENING_BALANCE,
    OWNER_DEPOSIT,
    OWNER_WITHDRAWAL
}

@Entity(
    tableName = "cashbook_adjustments",
    foreignKeys = [
        ForeignKey(
            entity = Business::class,
            parentColumns = ["id"],
            childColumns = ["businessId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("businessId"),
        Index(value = ["businessId", "effectiveDate"])
    ]
)
data class CashbookAdjustment(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val businessId: Long,

    val type: CashbookAdjustmentType,

    // Amount is always positive and stored in poisha.
    val amountPoisha: Long,

    // Date from which this balance or movement takes effect.
    val effectiveDate: Long,

    val note: String = "",

    val isDeleted: Boolean = false,

    val deletedAt: Long? = null,

    val createdAt: Long = System.currentTimeMillis(),

    val updatedAt: Long = System.currentTimeMillis()
)
