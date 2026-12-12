package com.amarhisab.app.data.repositories

import com.amarhisab.app.data.models.ThemeMode
import com.amarhisab.app.utils.Money
import java.util.Locale

/**
 * Reusable input checks for repositories. Every function returns a RepoResult
 * and never throws for bad user input. Success values are cleaned (trimmed,
 * control characters removed) and are what the repository should save.
 */
object Validators {

    // ---------- Limits ----------
    const val MAX_NAME_LENGTH = 100
    const val MAX_ADDRESS_LENGTH = 250
    const val MAX_NOTES_LENGTH = 1000
    const val MAX_PHONE_LENGTH = 20
    const val MIN_PHONE_DIGITS = 6
    const val MAX_PHONE_DIGITS = 15
    const val MAX_URI_LENGTH = 2048

    /** Largest single amount: 9,999,999,999.99 BDT, so sums can never overflow a Long. */
    const val MAX_AMOUNT_POISHA = 999_999_999_999L

    /** 2000-01-01 00:00 UTC and 2100-01-01 00:00 UTC, in epoch milliseconds. */
    const val MIN_DATE_MILLIS = 946_684_800_000L
    const val MAX_DATE_MILLIS = 4_102_444_800_000L

    /** Language codes the app supports: Bengali and English. */
    val SUPPORTED_LANGUAGES: Set<String> = setOf("bn", "en")

    private val WHITESPACE_RUN = Regex("[\\s\\u00A0]+")

    // ---------- Text ----------

    /**
     * Required text on one line (names). Trims, collapses repeated spaces and
     * removes control characters. Empty -> REQUIRED, too long -> TOO_LONG.
     */
    fun requiredText(
        field: ValidationField,
        raw: String?,
        maxLength: Int = MAX_NAME_LENGTH
    ): RepoResult<String> {
        val text = cleanSingleLine(raw)
        if (text.isEmpty()) return fail(field, ValidationProblem.REQUIRED)
        if (text.length > maxLength) return fail(field, ValidationProblem.TOO_LONG)
        return RepoResult.Success(text)
    }

    /**
     * Optional text. Empty or null becomes "". Set multiline = true for notes so
     * line breaks are kept; leave it false for single-line fields like address.
     */
    fun optionalText(
        field: ValidationField,
        raw: String?,
        maxLength: Int = MAX_NOTES_LENGTH,
        multiline: Boolean = false
    ): RepoResult<String> {
        val text = if (multiline) cleanMultiline(raw) else cleanSingleLine(raw)
        if (text.length > maxLength) return fail(field, ValidationProblem.TOO_LONG)
        return RepoResult.Success(text)
    }

    /**
     * Optional reference such as the business logo URI. Empty or null becomes null.
     * Spaces and control characters are not allowed inside it.
     */
    fun optionalUri(field: ValidationField, raw: String?): RepoResult<String?> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return RepoResult.Success(null)
        if (text.length > MAX_URI_LENGTH) return fail(field, ValidationProblem.TOO_LONG)
        if (text.any { it.isWhitespace() || it.isISOControl() }) {
            return fail(field, ValidationProblem.INVALID)
        }
        return RepoResult.Success(text)
    }

    // ---------- Phone ----------

    /**
     * Phone number: digits (English or Bengali), plus an optional leading "+", and
     * spaces, "-", "(" ")". Must contain 6 to 15 digits. Empty is allowed unless
     * [required] is true.
     */
    fun phone(raw: String?, required: Boolean = false): RepoResult<String> {
        val text = cleanSingleLine(raw)
        if (text.isEmpty()) {
            return if (required) {
                fail(ValidationField.PHONE, ValidationProblem.REQUIRED)
            } else {
                RepoResult.Success("")
            }
        }
        if (text.length > MAX_PHONE_LENGTH) {
            return fail(ValidationField.PHONE, ValidationProblem.TOO_LONG)
        }
        var digitCount = 0
        for ((index, ch) in text.withIndex()) {
            when {
                ch.isDigit() -> digitCount++
                ch == '+' && index == 0 -> Unit
                ch == ' ' || ch == '-' || ch == '(' || ch == ')' -> Unit
                else -> return fail(ValidationField.PHONE, ValidationProblem.INVALID)
            }
        }
        if (digitCount < MIN_PHONE_DIGITS || digitCount > MAX_PHONE_DIGITS) {
            return fail(ValidationField.PHONE, ValidationProblem.INVALID)
        }
        return RepoResult.Success(text)
    }

    // ---------- Amount (always Long poisha, never floating point) ----------

    /**
     * Parses what the user typed ("1,250.50" or "১২৫০.৫০") into poisha through
     * Money.parse (BigDecimal inside). Empty -> REQUIRED, not a plain number or
     * more than 2 decimals -> INVALID, zero or above the maximum -> OUT_OF_RANGE.
     */
    fun amountText(raw: String?): RepoResult<Long> {
        if (raw.isNullOrBlank()) return fail(ValidationField.AMOUNT, ValidationProblem.REQUIRED)
        val poisha = Money.parse(raw)
            ?: return fail(ValidationField.AMOUNT, ValidationProblem.INVALID)
        return positiveAmount(poisha)
    }

    /** Checks an amount that is already in poisha: must be above 0 and within the maximum. */
    fun positiveAmount(poisha: Long): RepoResult<Long> {
        if (poisha <= 0L || poisha > MAX_AMOUNT_POISHA) {
            return fail(ValidationField.AMOUNT, ValidationProblem.OUT_OF_RANGE)
        }
        return RepoResult.Success(poisha)
    }

    // ---------- Dates (epoch milliseconds) ----------

    /** A date must fall between the years 2000 and 2100. */
    fun date(field: ValidationField, millis: Long): RepoResult<Long> {
        if (millis < MIN_DATE_MILLIS || millis >= MAX_DATE_MILLIS) {
            return fail(field, ValidationProblem.OUT_OF_RANGE)
        }
        return RepoResult.Success(millis)
    }

    /** Same range check, but null is allowed (for example a due date that is not set). */
    fun optionalDate(field: ValidationField, millis: Long?): RepoResult<Long?> {
        if (millis == null) return RepoResult.Success(null)
        return when (val checked = date(field, millis)) {
            is RepoResult.Success -> RepoResult.Success(checked.value)
            is RepoResult.Failure -> checked
        }
    }

    // ---------- Settings ----------

    /** Language code must be "bn" or "en" (case-insensitive). Returns it lowercase. */
    fun language(raw: String?): RepoResult<String> {
        val code = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (code.isEmpty()) return fail(ValidationField.LANGUAGE, ValidationProblem.REQUIRED)
        if (code !in SUPPORTED_LANGUAGES) {
            return fail(ValidationField.LANGUAGE, ValidationProblem.INVALID)
        }
        return RepoResult.Success(code)
    }

    /** Turns a stored theme name ("SYSTEM", "LIGHT", "DARK") into ThemeMode. */
    fun theme(raw: String?): RepoResult<ThemeMode> {
        val name = raw?.trim().orEmpty()
        if (name.isEmpty()) return fail(ValidationField.THEME, ValidationProblem.REQUIRED)
        val mode = ThemeMode.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: return fail(ValidationField.THEME, ValidationProblem.INVALID)
        return RepoResult.Success(mode)
    }

    // ---------- Duplicates ----------

    /**
     * Turns the result of a DAO "countByName" query into a validation result.
     * existingCount > 0 means the name is already used.
     */
    fun notDuplicate(field: ValidationField, existingCount: Int): RepoResult<Unit> {
        if (existingCount > 0) return fail(field, ValidationProblem.DUPLICATE)
        return RepoResult.Success(Unit)
    }

    // ---------- Internal helpers ----------

    private fun fail(field: ValidationField, problem: ValidationProblem): RepoResult.Failure =
        RepoResult.Failure(RepoError.Validation(field, problem))

    /** One line: control characters removed, runs of spaces/line breaks become one space. */
    private fun cleanSingleLine(raw: String?): String =
        raw.orEmpty()
            .filter { !it.isISOControl() || it.isWhitespace() }
            .replace(WHITESPACE_RUN, " ")
            .trim()

    /** Several lines: keeps line breaks and tabs, removes other control characters. */
    private fun cleanMultiline(raw: String?): String =
        raw.orEmpty()
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .filter { it == '\n' || it == '\t' || !it.isISOControl() }
            .trim()
}