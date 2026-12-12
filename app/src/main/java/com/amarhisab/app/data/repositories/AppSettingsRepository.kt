package com.amarhisab.app.data.repositories

import androidx.room.withTransaction
import com.amarhisab.app.data.database.AmarHisabDatabase
import com.amarhisab.app.data.models.AppSettings
import com.amarhisab.app.data.models.Business
import com.amarhisab.app.data.models.ThemeMode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Reads and changes the app settings: active business, language, theme and the
 * last-backup time. The settings table always holds exactly one row; every write
 * here makes sure that row exists first, so a change can never be silently lost.
 *
 * - Writes run on [ioDispatcher] through repoCall, never on the main thread.
 * - Changing the language only saves the choice. Applying it to the screen
 *   (AppCompatDelegate.setApplicationLocales) is done by the UI layer in Part 7.
 * - The PIN is not stored here. It is handled by the security code in Part 7.
 */
class AppSettingsRepository(
    private val database: AmarHisabDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: AppClock = AppClock.System
) {
    private val appSettingsDao = database.appSettingsDao()
    private val businessDao = database.businessDao()

    // ---------- Observe ----------

    /** Current settings. If the row is somehow missing, the defaults are emitted. */
    fun observeSettings(): Flow<AppSettings> =
        appSettingsDao.observe().map { it ?: AppSettings() }

    /**
     * The active business, or null when none is chosen or it was deleted. Updates
     * when the choice changes and when that business is edited.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeActiveBusiness(): Flow<Business?> =
        observeSettings()
            .map { it.activeBusinessId }
            .distinctUntilChanged()
            .flatMapLatest { businessId ->
                if (businessId == null) {
                    flowOf<Business?>(null)
                } else {
                    businessDao.observeById(businessId).map { business ->
                        if (business == null || business.isDeleted) null else business
                    }
                }
            }

    // ---------- Read ----------

    /** One-time read. Creates the settings row first if it is missing. */
    suspend fun getSettings(): RepoResult<AppSettings> = repoCall(ioDispatcher) {
        database.withTransaction<RepoResult<AppSettings>> {
            RepoResult.Success(loadOrCreateSettings())
        }
    }

    // ---------- Active business ----------

    /**
     * Makes [businessId] the active business. Fails with NotFound when that business
     * does not exist or has been deleted, so the app can never point at a deleted one.
     */
    suspend fun setActiveBusiness(businessId: Long): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            database.withTransaction<RepoResult<Unit>> {
                val business = businessDao.getById(businessId)
                if (business == null || business.isDeleted) {
                    return@withTransaction RepoResult.Failure(RepoError.NotFound)
                }
                loadOrCreateSettings()
                appSettingsDao.setActiveBusiness(businessId)
                RepoResult.Success(Unit)
            }
        }

    // ---------- Language ----------

    /** Saves the language. [languageCode] must be "bn" (বাংলা) or "en" (English). */
    suspend fun setLanguage(languageCode: String?): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            val code = Validators.language(languageCode).getOrElse { return@repoCall it }
            database.withTransaction<RepoResult<Unit>> {
                loadOrCreateSettings()
                appSettingsDao.setLanguage(code)
                RepoResult.Success(Unit)
            }
        }

    // ---------- Theme ----------

    /** Saves the theme from its name: "SYSTEM", "LIGHT" or "DARK" (any letter case). */
    suspend fun setTheme(themeName: String?): RepoResult<Unit> =
        repoCall(ioDispatcher) {
            val mode = Validators.theme(themeName).getOrElse { return@repoCall it }
            saveTheme(mode)
        }

    /** Saves the theme. Use this one when the UI already has a ThemeMode value. */
    suspend fun setThemeMode(mode: ThemeMode): RepoResult<Unit> =
        repoCall(ioDispatcher) { saveTheme(mode) }

    // ---------- Backup time ----------

    /** Call after a backup file has been saved successfully. Stores the current time. */
    suspend fun recordBackupCompleted(): RepoResult<Long> = repoCall(ioDispatcher) {
        val now = clock.nowMillis()
        database.withTransaction<RepoResult<Long>> {
            loadOrCreateSettings()
            appSettingsDao.setLastBackupAt(now)
            RepoResult.Success(now)
        }
    }

    // ---------- Helpers ----------

    private suspend fun saveTheme(mode: ThemeMode): RepoResult<Unit> =
        database.withTransaction<RepoResult<Unit>> {
            loadOrCreateSettings()
            appSettingsDao.setThemeMode(mode)
            RepoResult.Success(Unit)
        }

    /**
     * Returns the single settings row, creating it with defaults if it is missing.
     * Must be called inside a transaction.
     */
    private suspend fun loadOrCreateSettings(): AppSettings {
        appSettingsDao.insertIfAbsent(AppSettings())
        return appSettingsDao.get() ?: AppSettings()
    }
}