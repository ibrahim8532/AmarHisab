package com.amarhisab.app.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "products",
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
        Index(value = ["businessId", "name"])
    ]
)
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long,
    val name: String,
    /**
     * Optional usual price per unit, in poisha. The sale form uses it to fill the
     * price automatically; the user can still change it for each sale.
     */
    val defaultUnitPricePoisha: Long? = null,
    /** The unit this product is sold in. Right now every product is sold by the piece. */
    val unit: ProductUnit = ProductUnit.PIECE,
    /** Soft delete: the row stays so old sales keep a valid product reference. */
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)