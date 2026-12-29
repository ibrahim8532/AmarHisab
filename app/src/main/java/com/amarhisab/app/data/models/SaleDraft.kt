package com.amarhisab.app.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One unsaved batch sale entry (one customer), kept durably so the day's
 * list survives closing the app. Nothing here is in the accounts yet:
 * rows become real sales only when Done saves them all in one
 * transaction, which also deletes these draft rows.
 *
 * [isInProgress] rows hold the form currently being filled (autosaved on
 * every change, at most one per business); other rows are the list.
 * [payload] is the entry serialized by SaleDraftLogic; [requestId] is
 * the stable duplicate-prevention id the sale will carry.
 */
@Entity(
    tableName = "sale_drafts",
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
        Index(value = ["businessId", "isInProgress"])
    ]
)
data class SaleDraft(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long,
    val requestId: String,
    val isInProgress: Boolean = false,
    val payload: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
