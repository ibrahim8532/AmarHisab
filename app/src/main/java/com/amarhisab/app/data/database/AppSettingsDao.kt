package com.amarhisab.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.amarhisab.app.data.models.AppSettings
import com.amarhisab.app.data.models.ThemeMode
import kotlinx.coroutines.flow.Flow

@Dao
interface AppSettingsDao {

    /** Creates the single settings row only if it does not exist yet. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(settings: AppSettings): Long

    @Update
    suspend fun update(settings: AppSettings): Int

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun get(): AppSettings?

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observe(): Flow<AppSettings?>

    @Query("UPDATE app_settings SET activeBusinessId = :businessId WHERE id = 1")
    suspend fun setActiveBusiness(businessId: Long?): Int

    @Query("UPDATE app_settings SET languageCode = :languageCode WHERE id = 1")
    suspend fun setLanguage(languageCode: String): Int

    @Query("UPDATE app_settings SET themeMode = :themeMode WHERE id = 1")
    suspend fun setThemeMode(themeMode: ThemeMode): Int

    @Query("UPDATE app_settings SET lastBackupAt = :timestamp WHERE id = 1")
    suspend fun setLastBackupAt(timestamp: Long?): Int
}