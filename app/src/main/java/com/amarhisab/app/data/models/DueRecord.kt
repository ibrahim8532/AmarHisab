package com.amarhisab.app.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "due_records",
    foreignKeys = [
        ForeignKey(
            entity = Business::class,
            parentColumns = ["id"],
            childColumns = ["businessId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = TransactionRecord::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index("businessId"),
        Index("customerId"),
        Index(value = ["businessId", "direction", "status"]),
        Index("dueDate"),
        Index(value = ["transactionId"], unique = true)
    ]
)
data class DueRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long,
    val direction: DueDirection,
    val kind: DueKind = DueKind.DUE,
    /** Set when the due belongs to a customer; otherwise use partyName. */
    val customerId: Long? = null,
    /** Name of the other person when there is no customer (lender, supplier...). */
    val partyName: String = "",
    val principalPoisha: Long,
    /** Sum of all non-voided payments. Never edited outside a DB transaction. */
    val paidPoisha: Long = 0,
    val status: DueStatus = DueStatus.OPEN,
    val issueDate: Long,
    val dueDate: Long? = null,
    val note: String = "",
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /**
     * Set only for the credit part of a sale: the INCOME transaction this due came
     * from. Null for dues and loans entered by hand. The unique index means one sale
     * can have at most one due, so a retry can never create a second one.
     *
     * For a sale-linked due, principalPoisha = the sale total minus the cash received
     * at the time of sale, and it must not be edited or deleted on its own, because
     * the sale and its due have to stay consistent.
     */
    val transactionId: Long? = null
)