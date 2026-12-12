package com.amarhisab.app.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Business::class,
            parentColumns = ["id"],
            childColumns = ["businessId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = IncomeCategory::class,
            parentColumns = ["id"],
            childColumns = ["incomeCategoryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ExpenseCategory::class,
            parentColumns = ["id"],
            childColumns = ["expenseCategoryId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("businessId"),
        Index(value = ["businessId", "transactionDate"]),
        Index(value = ["businessId", "type"]),
        Index("incomeCategoryId"),
        Index("expenseCategoryId"),
        Index("customerId")
    ]
)
data class TransactionRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long,
    val type: TransactionType,
    /** Always positive. The type says whether it is income or expense. */
    val amountPoisha: Long,
    val incomeCategoryId: Long? = null,
    val expenseCategoryId: Long? = null,
    val customerId: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    /** Description (income) or notes (expense). */
    val note: String = "",
    /** Date and time of the transaction, epoch milliseconds. */
    val transactionDate: Long,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)