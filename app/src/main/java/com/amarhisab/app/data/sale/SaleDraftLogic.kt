package com.amarhisab.app.data.sale

import com.amarhisab.app.utils.Money
import com.amarhisab.app.utils.Quantity
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Pure-Kotlin batch sale draft logic: no Android or Room types, so unit
 * tests can load it directly (same pattern as CsvBackupLogic).
 *
 * A draft entry is one customer's sale that has NOT entered the accounts
 * yet. Drafts are persisted durably (Room `sale_drafts` table) and only
 * become real sales when the user presses Done, which saves every entry
 * in one database transaction and clears the drafts in that same
 * transaction.
 */

enum class DraftPaymentMode { CASH, CREDIT, PARTIAL }

data class DraftLine(
    val productId: Long? = null,
    val quantityText: String = "",
    val unitPriceText: String = ""
) {
    val isBlank: Boolean
        get() = productId == null && quantityText.isBlank() && unitPriceText.isBlank()
}

/**
 * One customer's draft sale. [requestId] is created with the draft and
 * never changes, so retrying Done after a failure or an app restart can
 * never save the same entry twice.
 *
 * A brand-new customer is carried as [newCustomerName]/[newCustomerPhone]
 * only; the customer row is created inside the Done transaction, so an
 * abandoned draft never leaves an orphan customer behind.
 */
data class SaleDraftEntry(
    val requestId: String,
    val lines: List<DraftLine> = emptyList(),
    val customerId: Long? = null,
    val newCustomerName: String = "",
    val newCustomerPhone: String = "",
    val paymentMode: DraftPaymentMode = DraftPaymentMode.CASH,
    val receivedNowText: String = "",
    /** Sale date as epoch day (LocalDate.toEpochDay). */
    val saleDateEpochDay: Long,
    /** Due date as epoch day, or null when not set. */
    val creditDueDateEpochDay: Long? = null,
    /** PaymentMethod enum name, e.g. "CASH", "BKASH". */
    val paymentMethodName: String = "CASH",
    val categoryId: Long? = null,
    val categoryTouched: Boolean = false,
    val note: String = "",
    /** Id of the list draft being edited in the form, if any (in-progress only). */
    val editingDraftId: Long? = null
) {
    val filledLines: List<DraftLine>
        get() = lines.filter { !it.isBlank }

    /** True when the form holds something the user would lose if ignored. */
    val hasMeaningfulInput: Boolean
        get() = filledLines.isNotEmpty() ||
            customerId != null ||
            newCustomerName.isNotBlank() ||
            note.isNotBlank()
}

enum class DraftError {
    NO_PRODUCT,
    INVALID_LINE,
    RECEIVED_INVALID,
    RECEIVED_OUT_OF_RANGE,
    CUSTOMER_REQUIRED,
    NEW_CUSTOMER_INVALID,
    NOTE_TOO_LONG
}

data class DraftAmounts(
    val totalPoisha: Long,
    val receivedPoisha: Long,
    val creditPoisha: Long
)

data class DraftValidation(
    val error: DraftError?,
    val amounts: DraftAmounts?
) {
    val isValid: Boolean get() = error == null && amounts != null
}

data class BatchTotals(
    val entryCount: Int,
    val totalPoisha: Long,
    val receivedPoisha: Long,
    val creditPoisha: Long,
    /** Indices (into the input list) of entries that are not valid. */
    val invalidIndices: List<Int>
)

object SaleDraftLogic {

    const val MAX_AMOUNT_POISHA = 999_999_999_999L
    const val MAX_NOTE_LENGTH = 1000
    const val MAX_NAME_LENGTH = 100
    const val MAX_PHONE_LENGTH = 20
    const val MAX_LINES = 100

    /**
     * Validates one draft entry. [validProductIds] is the set of product
     * ids that currently exist (not deleted); pass null to skip the
     * existence check. Unit-acceptance is checked again against the
     * database inside the Done transaction.
     */
    fun validate(
        entry: SaleDraftEntry,
        validProductIds: Set<Long>? = null
    ): DraftValidation {
        val lines = entry.filledLines
        if (lines.isEmpty()) return DraftValidation(DraftError.NO_PRODUCT, null)
        if (lines.size > MAX_LINES) return DraftValidation(DraftError.INVALID_LINE, null)

        var total = 0L
        for (line in lines) {
            val productId = line.productId
                ?: return DraftValidation(DraftError.INVALID_LINE, null)
            if (validProductIds != null && productId !in validProductIds) {
                return DraftValidation(DraftError.INVALID_LINE, null)
            }
            val quantity = Quantity.parse(line.quantityText)
                ?: return DraftValidation(DraftError.INVALID_LINE, null)
            val price = Money.parse(line.unitPriceText.trim())
                ?: return DraftValidation(DraftError.INVALID_LINE, null)
            if (price <= 0L || price > MAX_AMOUNT_POISHA) {
                return DraftValidation(DraftError.INVALID_LINE, null)
            }
            val lineTotal = Quantity.lineTotalPoisha(price, quantity)
                ?: return DraftValidation(DraftError.INVALID_LINE, null)
            if (lineTotal <= 0L || lineTotal > MAX_AMOUNT_POISHA - total) {
                return DraftValidation(DraftError.INVALID_LINE, null)
            }
            total += lineTotal
        }
        if (total <= 0L || total > MAX_AMOUNT_POISHA) {
            return DraftValidation(DraftError.INVALID_LINE, null)
        }

        val received: Long = when (entry.paymentMode) {
            DraftPaymentMode.CASH -> total
            DraftPaymentMode.CREDIT -> 0L
            DraftPaymentMode.PARTIAL -> {
                val text = entry.receivedNowText.trim()
                if (text.isEmpty()) {
                    return DraftValidation(DraftError.RECEIVED_INVALID, null)
                }
                val parsed = Money.parse(text)
                    ?: return DraftValidation(DraftError.RECEIVED_INVALID, null)
                // Partial means part now, part due.
                if (parsed <= 0L || parsed >= total) {
                    return DraftValidation(DraftError.RECEIVED_OUT_OF_RANGE, null)
                }
                parsed
            }
        }
        val credit = Money.subtract(total, received)

        if (entry.newCustomerName.isNotBlank()) {
            if (entry.newCustomerName.trim().length > MAX_NAME_LENGTH ||
                !isValidPhone(entry.newCustomerPhone)
            ) {
                return DraftValidation(DraftError.NEW_CUSTOMER_INVALID, null)
            }
        }
        if (credit > 0L && entry.customerId == null &&
            entry.newCustomerName.isBlank()
        ) {
            return DraftValidation(DraftError.CUSTOMER_REQUIRED, null)
        }
        if (entry.note.length > MAX_NOTE_LENGTH) {
            return DraftValidation(DraftError.NOTE_TOO_LONG, null)
        }

        return DraftValidation(
            error = null,
            amounts = DraftAmounts(
                totalPoisha = total,
                receivedPoisha = received,
                creditPoisha = credit
            )
        )
    }

    /** Same phone rule as Validators.phone: optional, 6-15 digits. */
    fun isValidPhone(raw: String): Boolean {
        val text = raw.trim()
        if (text.isEmpty()) return true
        if (text.length > MAX_PHONE_LENGTH) return false
        var digits = 0
        for ((index, ch) in text.withIndex()) {
            when {
                ch.isDigit() -> digits++
                ch == '+' && index == 0 -> Unit
                ch == ' ' || ch == '-' || ch == '(' || ch == ')' -> Unit
                else -> return false
            }
        }
        return digits in 6..15
    }

    /**
     * Totals over the valid entries only; invalid entries are reported by
     * index so the UI can mark exactly which entry is wrong.
     */
    fun batchTotals(
        entries: List<SaleDraftEntry>,
        validProductIds: Set<Long>? = null
    ): BatchTotals {
        var total = 0L
        var received = 0L
        var credit = 0L
        val invalid = mutableListOf<Int>()
        entries.forEachIndexed { index, entry ->
            val result = validate(entry, validProductIds)
            val amounts = result.amounts
            if (!result.isValid || amounts == null) {
                invalid.add(index)
            } else {
                total += amounts.totalPoisha
                received += amounts.receivedPoisha
                credit += amounts.creditPoisha
            }
        }
        return BatchTotals(
            entryCount = entries.size,
            totalPoisha = total,
            receivedPoisha = received,
            creditPoisha = credit,
            invalidIndices = invalid
        )
    }

    // -----------------------------------------------------------------
    // Serialization (stored in the sale_drafts.payload column)
    // -----------------------------------------------------------------

    private const val VERSION = "v1"
    private const val FIELD = "|"
    private const val LINE_SEP = ";"
    private const val PART = ","

    fun encode(entry: SaleDraftEntry): String {
        val lines = entry.lines.joinToString(LINE_SEP) { line ->
            listOf(
                line.productId?.toString().orEmpty(),
                enc(line.quantityText),
                enc(line.unitPriceText)
            ).joinToString(PART)
        }
        return listOf(
            VERSION,
            enc(entry.requestId),
            entry.customerId?.toString().orEmpty(),
            enc(entry.newCustomerName),
            enc(entry.newCustomerPhone),
            entry.paymentMode.name,
            enc(entry.receivedNowText),
            entry.saleDateEpochDay.toString(),
            entry.creditDueDateEpochDay?.toString().orEmpty(),
            enc(entry.paymentMethodName),
            entry.categoryId?.toString().orEmpty(),
            if (entry.categoryTouched) "1" else "0",
            enc(entry.note),
            entry.editingDraftId?.toString().orEmpty(),
            lines
        ).joinToString(FIELD)
    }

    /** Returns null for anything that is not a well-formed v1 payload. */
    fun decode(payload: String): SaleDraftEntry? {
        return try {
            val fields = payload.split(FIELD)
            if (fields.size != 15 || fields[0] != VERSION) return null
            val mode = DraftPaymentMode.entries
                .firstOrNull { it.name == fields[5] } ?: return null
            val linesText = fields[14]
            val lines = if (linesText.isEmpty()) {
                emptyList()
            } else {
                linesText.split(LINE_SEP).map { part ->
                    val pieces = part.split(PART)
                    if (pieces.size != 3) return null
                    DraftLine(
                        productId = pieces[0].toLongOrNull()
                            ?.takeIf { pieces[0].isNotEmpty() },
                        quantityText = dec(pieces[1]),
                        unitPriceText = dec(pieces[2])
                    )
                }
            }
            SaleDraftEntry(
                requestId = dec(fields[1]),
                customerId = fields[2].toLongOrNull(),
                newCustomerName = dec(fields[3]),
                newCustomerPhone = dec(fields[4]),
                paymentMode = mode,
                receivedNowText = dec(fields[6]),
                saleDateEpochDay = fields[7].toLongOrNull() ?: return null,
                creditDueDateEpochDay = fields[8].toLongOrNull(),
                paymentMethodName = dec(fields[9]).ifBlank { "CASH" },
                categoryId = fields[10].toLongOrNull(),
                categoryTouched = fields[11] == "1",
                note = dec(fields[12]),
                editingDraftId = fields[13].toLongOrNull(),
                lines = lines
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun dec(value: String): String =
        URLDecoder.decode(value, Charsets.UTF_8.name())
}
