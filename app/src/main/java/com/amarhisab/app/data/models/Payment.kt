package com.amarhisab.app.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = Business::class,
            parentColumns = ["id"],
            childColumns = ["businessId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = DueRecord::class,
            parentColumns = ["id"],
            childColumns = ["dueRecordId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("businessId"),
        Index("dueRecordId"),
        Index(value = ["requestId"], unique = true)
    ]
)
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long,
    val dueRecordId: Long,
    /** Always positive. */
    val amountPoisha: Long,
    val paymentDate: Long,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val note: String = "",
    /** Unique per save action; blocks duplicate payment records. */
    val requestId: String,
    val isVoided: Boolean = false,
    val voidedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)