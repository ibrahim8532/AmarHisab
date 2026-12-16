package com.amarhisab.app.data.models

import androidx.room.ColumnInfo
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
        Index("customerId"),
        Index(value = ["requestId"], unique = true)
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
    val updatedAt: Long = System.currentTimeMillis(),
    /**
     * The amount actually received (income) or paid (expense) in CASH at the time of
     * the transaction. The cashbook reads this field. It is NOT used to calculate
     * income, expense or profit: those always use [amountPoisha].
     *
     * The Kotlin default (= amountPoisha) is only a fallback for code that builds a
     * record directly. Repositories must always set this field explicitly, because
     * for a non-CASH payment method the correct value is 0, and for a credit sale it
     * is the amount received immediately.
     *
     * The database default is 0 (used only when a migration adds this column).
     */
    @ColumnInfo(defaultValue = "0")
    val paidAtEntryPoisha: Long = amountPoisha,
    /**
     * Unique key of one save action, so saving the same sale twice (double tap, retry)
     * creates only one record. Null for old transactions. New sales must always get a
     * non-empty value, created once when the form opens and reused for every retry of
     * the same save.
     */
    val requestId: String? = null
)