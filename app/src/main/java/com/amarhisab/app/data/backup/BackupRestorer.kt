package com.amarhisab.app.data.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.amarhisab.app.data.database.AmarHisabDatabase
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Restores the app database from a backup ZIP created by [BackupExporter].
 *
 * Safety rules, in order:
 * 1. [inspect] only reads. It extracts the database copy from the ZIP,
 *    checks the SQLite signature, the database version, the required
 *    tables and SQLite's own integrity check. Nothing on the phone
 *    changes during inspection, so a wrong or damaged file is harmless.
 * 2. [restore] first keeps a safety copy of the current database inside
 *    the app cache, then closes Room, replaces the database file and
 *    rolls back to the safety copy if anything fails midway.
 * 3. After a restore attempt the app must restart its process, because
 *    repositories still hold the old (now closed) database instance.
 *    The UI asks the user to restart in both success and failure cases.
 */
class BackupRestorer(
    context: Context,
    private val database: AmarHisabDatabase
) {

    private val appContext: Context = context.applicationContext

    enum class RestoreError {
        /** The picked file is not an Amar Hisab backup ZIP. */
        NOT_A_BACKUP,

        /** The backup was made by a newer version of the app. */
        DATABASE_TOO_NEW,

        /** The database inside the backup is damaged. */
        CORRUPT,

        /** Reading or writing files failed. */
        IO
    }

    class RestoreException(val error: RestoreError, cause: Throwable? = null) :
        Exception(error.name, cause)

    /** A validated backup, ready for the user to confirm. */
    data class InspectedBackup(
        val databaseFile: File,
        val walFile: File?,
        val infoText: String?,
        val databaseVersion: Int,
        val businessCount: Int,
        val transactionCount: Int,
        val customerCount: Int
    )

    /**
     * Reads and validates the backup at [uri] without changing any data.
     * Throws [RestoreException] with a user-presentable reason.
     */
    suspend fun inspect(uri: Uri): InspectedBackup = withContext(Dispatchers.IO) {
        val workDir = File(appContext.cacheDir, "restore-inspect").apply {
            deleteRecursively()
            mkdirs()
        }

        val extracted = try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw RestoreException(RestoreError.IO)
            input.use { extractBackupEntries(it, workDir) }
        } catch (e: RestoreException) {
            throw e
        } catch (e: Exception) {
            throw RestoreException(RestoreError.NOT_A_BACKUP, e)
        }

        val dbFile = extracted.databaseFile
            ?: throw RestoreException(RestoreError.NOT_A_BACKUP)
        if (dbFile.length() == 0L) {
            throw RestoreException(RestoreError.CORRUPT)
        }

        val header = ByteArray(16)
        val headerRead = FileInputStream(dbFile).use { it.read(header) }
        if (headerRead < header.size || !isSqliteHeader(header)) {
            throw RestoreException(RestoreError.NOT_A_BACKUP)
        }

        validateDatabase(dbFile, extracted)
    }

    private fun validateDatabase(
        dbFile: File,
        extracted: ExtractedBackup
    ): InspectedBackup {
        val sqlite = try {
            SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
        } catch (e: Exception) {
            throw RestoreException(RestoreError.CORRUPT, e)
        }

        try {
            val version = sqlite.version
            if (!isSupportedBackupVersion(version, AmarHisabDatabase.CURRENT_VERSION)) {
                throw RestoreException(RestoreError.DATABASE_TOO_NEW)
            }

            val integrity = sqlite.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            if (!integrity.equals("ok", ignoreCase = true)) {
                throw RestoreException(RestoreError.CORRUPT)
            }

            val tables = HashSet<String>()
            sqlite.rawQuery(
                "SELECT name FROM sqlite_master WHERE type = 'table'",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) tables.add(cursor.getString(0))
            }
            if (!tables.containsAll(REQUIRED_BACKUP_TABLES)) {
                throw RestoreException(RestoreError.NOT_A_BACKUP)
            }

            return InspectedBackup(
                databaseFile = dbFile,
                walFile = extracted.walFile,
                infoText = extracted.infoText,
                databaseVersion = version,
                businessCount = countRows(sqlite, "businesses"),
                transactionCount = countRows(sqlite, "transactions"),
                customerCount = countRows(sqlite, "customers")
            )
        } catch (e: RestoreException) {
            throw e
        } catch (e: Exception) {
            throw RestoreException(RestoreError.CORRUPT, e)
        } finally {
            sqlite.close()
        }
    }

    private fun countRows(sqlite: SQLiteDatabase, table: String): Int =
        sqlite.rawQuery("SELECT COUNT(*) FROM \"$table\"", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }

    /**
     * Replaces the current database with the inspected backup.
     * Returns the safety-copy file of the previous database.
     * The caller must restart the app process afterwards either way.
     */
    suspend fun restore(backup: InspectedBackup): File = withContext(Dispatchers.IO) {
        val dbFile = appContext.getDatabasePath(AmarHisabDatabase.DATABASE_NAME)
        val walFile = File(dbFile.path + "-wal")
        val shmFile = File(dbFile.path + "-shm")

        // Flush the write-ahead log so the safety copy below really
        // contains the newest records.
        try {
            database.openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(FULL)")
                .use { cursor -> cursor.moveToFirst() }
        } catch (e: Exception) {
            // Continue: the safety copy is still the best available.
        }

        // 1) Safety copy of the current data before touching anything.
        val safetyDir = File(appContext.cacheDir, "restore-safety").apply { mkdirs() }
        val safetyFile = File(
            safetyDir,
            "amar_hisab-before-restore-${System.currentTimeMillis()}.db"
        )
        try {
            if (dbFile.exists()) copyFile(dbFile, safetyFile)
        } catch (e: Exception) {
            throw RestoreException(RestoreError.IO, e)
        }

        // 2) Close Room so no open connection writes into the old file.
        AmarHisabDatabase.closeInstance()

        // 3) Swap files, rolling back to the safety copy on any failure.
        try {
            copyFile(backup.databaseFile, dbFile)
            if (backup.walFile != null && backup.walFile.length() > 0) {
                copyFile(backup.walFile, walFile)
            } else {
                walFile.delete()
            }
            shmFile.delete()
            if (!dbFile.exists() || dbFile.length() == 0L) {
                throw IOException("Restored database file is missing")
            }
        } catch (e: Exception) {
            try {
                if (safetyFile.exists()) copyFile(safetyFile, dbFile)
                walFile.delete()
                shmFile.delete()
            } catch (rollbackError: Exception) {
                // Nothing more can be done here; the safety copy remains
                // in the cache for manual recovery.
            }
            throw RestoreException(RestoreError.IO, e)
        }

        safetyFile
    }

    private fun copyFile(from: File, to: File) {
        to.parentFile?.mkdirs()
        FileInputStream(from).use { input ->
            FileOutputStream(to).use { output -> input.copyTo(output) }
        }
    }
}
