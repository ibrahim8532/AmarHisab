package com.amarhisab.app.data.backup

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupExporterTest {

    @Test
    fun csvEscape_plainTextUnchanged() {
        assertEquals("Mola Singara", csvEscape("Mola Singara"))
        assertEquals("মোলা সিঙ্গারা", csvEscape("মোলা সিঙ্গারা"))
        assertEquals("", csvEscape(""))
    }

    @Test
    fun csvEscape_quotesCommasQuotesAndNewlines() {
        assertEquals("\"rice, dal\"", csvEscape("rice, dal"))
        assertEquals("\"say \"\"hi\"\"\"", csvEscape("say \"hi\""))
        assertEquals("\"line1\nline2\"", csvEscape("line1\nline2"))
    }

    @Test
    fun neutralizeSpreadsheetFormula_prefixesFormulaLikeText() {
        assertEquals("'=SUM(A1:A2)", neutralizeSpreadsheetFormula("=SUM(A1:A2)"))
        assertEquals("'+8801712345678", neutralizeSpreadsheetFormula("+8801712345678"))
        assertEquals("'@customer", neutralizeSpreadsheetFormula("@customer"))
    }

    @Test
    fun neutralizeSpreadsheetFormula_leavesNormalTextAlone() {
        assertEquals("Rahim Uddin", neutralizeSpreadsheetFormula("Rahim Uddin"))
        assertEquals("", neutralizeSpreadsheetFormula(""))
    }

    @Test
    fun backupFileName_usesDateAndZipExtension() {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka"))
        calendar.set(2026, Calendar.DECEMBER, 26, 3, 20, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        val name = backupFileName(calendar.timeInMillis)

        assertTrue(name.startsWith("amar-hisab-backup-"))
        assertTrue(name.endsWith(".zip"))
        // The exact digits depend on the device timezone, so only the
        // shape (yyyyMMdd-HHmm) is checked here.
        assertTrue(
            name.matches(Regex("amar-hisab-backup-\\d{8}-\\d{4}\\.zip"))
        )
    }
}
