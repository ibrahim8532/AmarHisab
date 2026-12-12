package com.amarhisab.app.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "app_settings",
    foreignKeys = [
        ForeignKey(
            entity = Business::class,
            parentColumns = ["id"],
            childColumns = ["activeBusinessId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("activeBusinessId")]
)
data class AppSettings(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
    val activeBusinessId: Long? = null,
    /** "bn" or "en". */
    val languageCode: String = "bn",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lastBackupAt: Long? = null
) {
    companion object {
        const val SINGLE_ROW_ID = 1
    }
}