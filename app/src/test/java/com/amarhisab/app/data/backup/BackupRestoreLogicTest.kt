package com.amarhisab.app.data.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupRestoreLogicTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun isSqliteHeader_acceptsRealSignature() {
        val header = "SQLite format 3".toByteArray(Charsets.US_ASCII) + byteArrayOf(0)
        assertTrue(isSqliteHeader(header))
    }

    @Test
    fun isSqliteHeader_rejectsOtherFiles() {
        assertFalse(isSqliteHeader("PK\u0003\u0004zip file content".toByteArray()))
        assertFalse(isSqliteHeader(ByteArray(0)))
        assertFalse(isSqliteHeader("SQLite format 3".toByteArray()))
    }

    @Test
    fun isSupportedBackupVersion_allowsOlderAndCurrent() {
        assertTrue(isSupportedBackupVersion(1, 4))
        // A v3 backup (no sale_drafts table) must still restore into v4.
        assertTrue(isSupportedBackupVersion(3, 4))
        assertTrue(isSupportedBackupVersion(4, 4))
    }

    @Test
    fun isSupportedBackupVersion_rejectsNewerAndInvalid() {
        assertFalse(isSupportedBackupVersion(5, 4))
        assertFalse(isSupportedBackupVersion(0, 4))
        assertFalse(isSupportedBackupVersion(-1, 4))
    }

    @Test
    fun extractBackupEntries_extractsOnlyKnownEntries() {
        val zipBytes = makeZip(
            mapOf(
                BACKUP_DB_ENTRY to "fake-db".toByteArray(),
                BACKUP_WAL_ENTRY to "fake-wal".toByteArray(),
                BACKUP_INFO_ENTRY to "Amar Hisab backup".toByteArray(),
                "csv/transactions.csv" to "id,amount".toByteArray(),
                "csv/sale_drafts.csv" to "id,payload".toByteArray(),
                "../evil.txt" to "evil".toByteArray()
            )
        )
        val destDir = tempFolder.newFolder("restore")

        val extracted = extractBackupEntries(ByteArrayInputStream(zipBytes), destDir)

        assertEquals("fake-db", extracted.databaseFile?.readText())
        assertEquals("fake-wal", extracted.walFile?.readText())
        assertEquals("Amar Hisab backup", extracted.infoText)
        // The path-traversal entry must not be written anywhere.
        assertFalse(File(destDir.parentFile, "evil.txt").exists())
        assertFalse(File(destDir, "evil.txt").exists())
    }

    @Test
    fun extractBackupEntries_missingDatabaseReturnsNull() {
        val zipBytes = makeZip(
            mapOf("csv/transactions.csv" to "id,amount".toByteArray())
        )
        val destDir = tempFolder.newFolder("restore-empty")

        val extracted = extractBackupEntries(ByteArrayInputStream(zipBytes), destDir)

        assertNull(extracted.databaseFile)
        assertNull(extracted.walFile)
        assertNull(extracted.infoText)
    }

    private fun makeZip(entries: Map<String, ByteArray>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }
}
