package com.amarhisab.app.data.backup

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Pure-Kotlin restore helpers with no Android dependencies, kept separate
 * so unit tests can load them without touching Android classes (same
 * reason as CsvBackupLogic). Public, not internal, for the test module.
 */

/** Entry names inside the backup ZIP created by [BackupExporter]. */
const val BACKUP_DB_ENTRY = "database/amar_hisab.db"
const val BACKUP_WAL_ENTRY = "database/amar_hisab.db-wal"
const val BACKUP_INFO_ENTRY = "backup-info.txt"

/** Refuse absurdly large database entries (zip-bomb guard). */
const val MAX_BACKUP_DB_BYTES: Long = 200L * 1024 * 1024

/**
 * Tables a genuine Amar Hisab database must contain. `sale_drafts`
 * (added in DB v4) is deliberately NOT required: a v3 backup has no
 * draft table and must still restore, then Room migration 3->4 creates
 * it. A v4 backup's `csv/sale_drafts.csv` is ignored by the extractor
 * whitelist below, like every other CSV.
 */
val REQUIRED_BACKUP_TABLES: List<String> = listOf(
    "businesses",
    "customers",
    "transactions",
    "due_records",
    "payments",
    "products",
    "sale_items",
    "app_settings"
)

/** True when [header] starts with the SQLite file signature. */
fun isSqliteHeader(header: ByteArray): Boolean {
    val signature = "SQLite format 3".toByteArray(Charsets.US_ASCII)
    if (header.size < signature.size + 1) return false
    for (i in signature.indices) {
        if (header[i] != signature[i]) return false
    }
    return header[signature.size] == 0.toByte()
}

/**
 * A backup can be restored when its database version is not newer than
 * the version this build of the app understands. Older versions are
 * fine: Room migrations upgrade them on first open.
 */
fun isSupportedBackupVersion(backupVersion: Int, currentVersion: Int): Boolean =
    backupVersion in 1..currentVersion

/** Files extracted from a backup ZIP, ready for validation. */
data class ExtractedBackup(
    val databaseFile: File?,
    val walFile: File?,
    val infoText: String?
)

/**
 * Extracts only the known backup entries from [input] into [destDir].
 * Every other entry is ignored, so a hostile or unrelated ZIP cannot
 * write arbitrary files. Throws [IOException] when an entry is larger
 * than [MAX_BACKUP_DB_BYTES] or the stream is not a readable ZIP.
 */
fun extractBackupEntries(input: InputStream, destDir: File): ExtractedBackup {
    if (!destDir.exists()) destDir.mkdirs()
    var databaseFile: File? = null
    var walFile: File? = null
    var infoText: String? = null

    ZipInputStream(input).use { zip ->
        var entry = zip.nextEntry
        while (entry != null) {
            when (entry.name) {
                BACKUP_DB_ENTRY -> {
                    val target = File(destDir, "amar_hisab.db")
                    copyEntryWithLimit(zip, target, MAX_BACKUP_DB_BYTES)
                    databaseFile = target
                }
                BACKUP_WAL_ENTRY -> {
                    val target = File(destDir, "amar_hisab.db-wal")
                    copyEntryWithLimit(zip, target, MAX_BACKUP_DB_BYTES)
                    walFile = target
                }
                BACKUP_INFO_ENTRY -> {
                    infoText = readEntryTextWithLimit(zip, 64 * 1024)
                }
                else -> {
                    // CSV files and anything else: not needed for restore.
                }
            }
            zip.closeEntry()
            entry = zip.nextEntry
        }
    }
    return ExtractedBackup(databaseFile, walFile, infoText)
}

private fun copyEntryWithLimit(input: InputStream, target: File, maxBytes: Long) {
    var total = 0L
    val buffer = ByteArray(64 * 1024)
    FileOutputStream(target).use { output ->
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw IOException("Backup entry too large: ${target.name}")
            }
            output.write(buffer, 0, read)
        }
    }
}

private fun readEntryTextWithLimit(input: InputStream, maxBytes: Int): String {
    val buffer = ByteArray(8 * 1024)
    val bytes = ArrayList<Byte>()
    while (bytes.size < maxBytes) {
        val read = input.read(buffer, 0, minOf(buffer.size, maxBytes - bytes.size))
        if (read < 0) break
        for (i in 0 until read) bytes.add(buffer[i])
    }
    return String(bytes.toByteArray(), Charsets.UTF_8)
}
