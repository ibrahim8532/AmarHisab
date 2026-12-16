package com.amarhisab.app.data.repositories

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Result of a repository operation. Repositories never throw for expected problems
 * (bad input, record not found, blocked action); they return a Failure.
 */
sealed class RepoResult<out T> {
    data class Success<out T>(val value: T) : RepoResult<T>()
    data class Failure(val error: RepoError) : RepoResult<Nothing>()

    val isSuccess: Boolean
        get() = this is Success

    fun getOrNull(): T? = (this as? Success)?.value

    fun errorOrNull(): RepoError? = (this as? Failure)?.error
}

/**
 * What went wrong. These carry NO user-facing text: the UI maps each error to an
 * Android string resource, so Bengali and English both work.
 */
sealed class RepoError {
    data class Validation(
        val field: ValidationField,
        val problem: ValidationProblem
    ) : RepoError()

    /** The record does not exist in the active business (or was deleted). */
    object NotFound : RepoError()

    /** The action is refused to protect accounting data. */
    data class Blocked(val reason: BlockReason) : RepoError()

    /** Unexpected database or system failure. Details are never logged or shown. */
    object Unexpected : RepoError()
}

enum class ValidationField {
    NAME, PHONE, ADDRESS, NOTES, LOGO, AMOUNT, DATE, DUE_DATE,
    CATEGORY, CUSTOMER, PARTY_NAME, LANGUAGE, THEME
}

enum class ValidationProblem {
    REQUIRED, TOO_LONG, INVALID, DUPLICATE, OUT_OF_RANGE
}

enum class BlockReason {
    CUSTOMER_HAS_OUTSTANDING_DUES,
    DUE_HAS_PAYMENTS,
    PAYMENT_EXCEEDS_OUTSTANDING,
    PAYMENT_ALREADY_SAVED,
    BUSINESS_HAS_OUTSTANDING_DUES,
    BUSINESS_HAS_FINANCIAL_RECORDS,
    CATEGORY_IN_USE,

    /** The same save action (same requestId) was already saved: a retry or double tap. */
    TRANSACTION_ALREADY_SAVED,

    /**
     * The due is the credit part of a sale. Its amount and existence follow the sale,
     * so it can not be edited or deleted on its own.
     */
    DUE_LINKED_TO_SALE,

    /**
     * The transaction is a sale with a credit part (it has a linked due). It can not
     * be edited or deleted on its own, or the sale and its due would disagree.
     */
    TRANSACTION_HAS_CREDIT
}

// ---------- Small