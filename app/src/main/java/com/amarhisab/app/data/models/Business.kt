
package com.amarhisab.app.data.models

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey

@Entity(tableName = "businesses")
data class Business(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val address: String = "",
    val phone: String = "",
    val logoUri: String? = null,
    @ColumnInfo(defaultValue = "'OTHER'")
val businessType: String = "OTHER",
    /** Soft delete: the row stays so accounting history is never lost. */
    val isDeleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
