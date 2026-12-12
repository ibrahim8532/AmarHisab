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
    CATEGORY_IN_USE
}

// ---------- Small helpers for chaining results ----------

inline fun <T, R> RepoResult<T>.map(transform: (T) -> R): RepoResult<R> = when (this) {
    is RepoResult.Success -> RepoResult.Success(transform(value))
    is RepoResult.Failure -> this
}

inline fun <T, R> RepoResult<T>.flatMap(transform: (T) -> RepoResult<R>): RepoResult<R> =
    when (this) {
        is RepoResult.Success -> transform(value)
        is RepoResult.Failure -> this
    }

/**
 * Gives the value on success. On failure it runs [onFailure], which normally returns
 * the failure to the caller, e.g.:
 *
 *     val name = Validators.requiredText(...).getOrElse { return@repoCall it }
 */
inline fun <T> RepoResult<T>.getOrElse(onFailure: (RepoResult.Failure) -> T): T =
    when (this) {
        is RepoResult.Success -> value
        is RepoResult.Failure -> onFailure(this)
    }

// ---------- Running repository work safely ----------

/**
 * Runs [block] on [dispatcher] (never the main thread) and turns any unexpected
 * exception into RepoResult.Failure(Unexpected). Coroutine cancellation is passed
 * through untouched. Nothing is logged, so no financial data can leak into logs.
 */
suspend fun <T> repoCall(
    dispatcher: CoroutineDispatcher,
    block: suspend () -> RepoResult<T>
): RepoResult<T> = withContext(dispatcher) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        RepoResult.Failure(RepoError.Unexpected)
    }
}

// ---------- Clock ----------

/** Source of "now" in epoch milliseconds. Tests can supply a fixed time. */
fun interface AppClock {
    fun nowMillis(): Long

    companion object {
        val System: AppClock = AppClock { java.lang.System.currentTimeMillis() }
    }
}