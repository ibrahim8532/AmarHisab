package com.amarhisab.app.data.backup

import android.content.Context
import android.database.Cursor
import android.util.Base64
import androidx.sqlite.db.SupportSQLiteDatabase
import com.amarhisab.app.data.database.AmarHisabDatabase
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Creates a backup ZIP file that the user saves wherever they choose
 * (phone storage, Google Drive, etc.) through the system file picker.
 *
 * The ZIP contains:
 * - `csv/<table>.csv` for every data table, so the records can be opened
 *   in Excel / Google Sheets even without the app.
 * - `database/amar_hisab.db`, a copy of the full Room database, which the
 *   future restore feature will use to bring everything back exactly.
 * - `backup-info.txt` describing when the backup was made and how many
 *   rows each table held.
 *
 * No new library is needed: ZIP and CSV writing use only the Android /
 * Java standard library, keeping the app free to build and run.
 */
class BackupExporter(
    context: Context,
    private val database: AmarHisabDatabase
) {
    private val appContext: Context = context.applicationContext

    data class ExportResult(
        val tableCount: Int,
        val rowCount: Int,
        val createdAtMillis: Long
    )

    /** Writes the backup ZIP to [output]. The caller owns and closes [output]. */
    suspend fun exportTo(output: OutputStream): ExportResult =
        withContext(Dispatchers.IO) { exportBlocking(output) }

    private fun exportBlocking(output: OutputStream): ExportResult {
        val createdAtMillis = System.currentTimeMillis()

        // Flush the write-ahead log into the main database file first, so the
        // copied .db file holds the newest records too.
        checkpointWal()

        val sqlite = database.openHelper.readableDatabase
        val tables = readTableNames(sqlite)
        val rowCounts = LinkedHashMap<String, Int>()
        var totalRows = 0

        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            for (table in tables) {
                zip.putNextEntry(ZipEntry("csv/$table.csv"))
                val rows = writeTableCsv(sqlite, table, zip)
                zip.closeEntry()
                rowCounts[table] = rows
                totalRows += rows
            }

            val dbFile = appContext.getDatabasePath(AmarHisabDatabase.DATABASE_NAME)
            if (dbFile.exists()) {
                addFileToZip(zip, dbFile, "database/${AmarHisabDatabase.DATABASE_NAME}")
                // If a WAL file still holds data after the checkpoint, keep it
                // next to the database copy so nothing is lost.
                val walFile = File(dbFile.path + "-wal")
                if (walFile.exists() && walFile.length() > 0) {
                    addFileToZip(zip, walFile, "database/${AmarHisabDatabase.DATABASE_NAME}-wal")
                }
            }

            zip.putNextEntry(ZipEntry("backup-info.txt"))
            zip.write(
                backupInfoText(createdAtMillis, sqlite.version, rowCounts)
                    .toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()
        }

        return ExportResult(
            tableCount = tables.size,
            rowCount = totalRows,
            createdAtMillis = createdAtMillis
        )
    }

    private fun checkpointWal() {
        try {
            database.openHelper.writableDatabase
                .query("PRAGMA wal_checkpoint(FULL)")
                .use { cursor -> cursor.moveToFirst() }
        } catch (e: Exception) {
            // The CSV export below still works from the live database.
            // The -wal file is also copied into the ZIP when present.
        }
    }

    private fun readTableNames(sqlite: SupportSQLiteDatabase): List<String> {
        val tables = mutableListOf<String>()
        sqlite.query(
            "SELECT name FROM sqlite_master " +
                "WHERE type = 'table' " +
                "AND name NOT LIKE 'sqlite_%' " +
                "AND name NOT IN ('android_metadata', 'room_master_table') " +
                "ORDER BY name"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                tables.add(cursor.getString(0))
            }
        }
        return tables
    }

    /** Writes one table as CSV into [zip] and returns how many rows it held. */
    private fun writeTableCsv(
        sqlite: SupportSQLiteDatabase,
        table: String,
        zip: ZipOutputStream
    ): Int {
        val quotedTable = "\"" + table.replace("\"", "\"\"") + "\""
        var rowCount = 0

        sqlite.query("SELECT * FROM $quotedTable").use { cursor ->
            // UTF-8 BOM so Excel shows Bengali text correctly.
            zip.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            zip.writeCsvLine(cursor.columnNames.asList())

            while (cursor.moveToNext()) {
                val cells = ArrayList<String>(cursor.columnCount)
                for (index in 0 until cursor.columnCount) {
                    cells.add(cellText(cursor, index))
                }
                zip.writeCsvLine(cells)
                rowCount++
            }
        }
        return rowCount
    }

    private fun cellText(cursor: Cursor, index: Int): String =
        when (cursor.getType(index)) {
            Cursor.FIELD_TYPE_NULL -> ""
            Cursor.FIELD_TYPE_BLOB ->
                Base64.encodeToString(cursor.getBlob(index), Base64.NO_WRAP)
            Cursor.FIELD_TYPE_STRING ->
                neutralizeSpreadsheetFormula(cursor.getString(index) ?: "")
            else -> cursor.getString(index) ?: ""
        }

    private fun ZipOutputStream.writeCsvLine(cells: List<String>) {
        val line = cells.joinToString(",") { csvEscape(it) }
        write((line + "\r\n").toByteArray(Charsets.UTF_8))
    }

    private fun addFileToZip(zip: ZipOutputStream, file: File, entryName: String) {
        zip.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { input -> input.copyTo(zip) }
        zip.closeEntry()
    }

    private fun backupInfoText(
        createdAtMillis: Long,
        databaseVersion: Int,
        rowCounts: Map<String, Int>
    ): String {
        val createdAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
            .format(Date(createdAtMillis))
        val builder = StringBuilder()
        builder.appendLine("Amar Hisab backup")
        builder.appendLine("Created at: $createdAt")
        builder.appendLine("Database version: $databaseVersion")
        builder.appendLine()
        builder.appendLine("Rows per table:")
        for ((table, rows) in rowCounts) {
            builder.appendLine("- $table: $rows")
        }
        builder.appendLine()
        builder.appendLine("The csv/ folder can be opened in Excel or Google Sheets.")
        builder.appendLine("Keep this file in a safe place: it contains your full business records.")
        return builder.toString()
    }
}

/** Suggested file name for the system save dialog, e.g. amar-hisab-backup-20261226-0320.zip */
internal fun backupFileName(nowMillis: Long): String =
    SimpleDateFormat("'amar-hisab-backup-'yyyyMMdd-HHmm'.zip'", Locale.US)
        .format(Date(nowMillis))

/** Escapes one CSV cell following RFC 4180. */
internal fun csvEscape(value: String): String =
    if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
        "\"" + value.replace("\"", "\"\"") + "\""
    } else {
        value
    }

/**
 * Stops a text cell from being treated as a formula when the CSV is opened
 * in a spreadsheet (for example a customer name starting with "=").
 * Numeric cells never pass through here, so amounts stay untouched.
 */
internal fun neutralizeSpreadsheetFormula(value: String): String =
    if (value.isNotEmpty() && value[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
        "'$value"
    } else {
        value
    }
