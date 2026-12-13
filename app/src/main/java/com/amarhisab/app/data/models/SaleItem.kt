package com.amarhisab.app.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Details of one sale: which product, how many, at what price per unit.
 * It belongs to an INCOME row in the transactions table, whose amountPoisha is the
 * total (quantity x unit price, rounded to the nearest poisha). The transaction
 * stays the single source of truth for the money; this row explains it.
 */
@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = Business::class,
            parentColumns = ["id"],
            childColumns = ["businessId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TransactionRecord::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("businessId"),
        Index("transactionId"),
        Index("productId")
    ]
)
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long,
    val transactionId: Long,
    val productId: Long,
    /** The product's name at the time of the sale, so renaming it later changes nothing. */
    val productName: String,
    /**
     * The product's unit at the time of the sale, so changing the product's unit
     * later does not change old sales. Always set explicitly (no default).
     */
    val unit: ProductUnit,
    /** Quantity in thousandths: 2.5 kg is stored as 2500, 5 pieces as 5000. */
    val quantityMilli: Long,
    /** Price of one unit, in poisha. */
    val unitPricePoisha: Long,
    val createdAt: Long = System.currentTimeMillis()
)