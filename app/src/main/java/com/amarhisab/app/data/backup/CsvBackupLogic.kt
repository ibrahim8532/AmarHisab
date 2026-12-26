package com.amarhisab.app.data.backup

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure-Kotlin backup helpers (CSV escaping, file naming) with no Android
 * dependencies, kept in their own file so unit tests can load them without
 * touching Android classes. They are public (not internal) because the
 * unit-test module is compiled separately and may not see internal
 * declarations from the main module.
 */

/** Suggested file name for the system save dialog, e.g. amar-hisab-backup-20261226-0320.zip */
fun backupFileName(nowMillis: Long): String =
    SimpleDateFormat("'amar-hisab-backup-'yyyyMMdd-HHmm'.zip'", Locale.US)
        .format(Date(nowMillis))

/** Escapes one CSV cell following RFC 4180. */
fun csvEscape(value: String): String =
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
fun neutralizeSpreadsheetFormula(value: String): String =
    if (value.isNotEmpty() && value[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
        "'$value"
    } else {
        value
    }
