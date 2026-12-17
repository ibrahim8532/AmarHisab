package com.amarhisab.app.data.repositories

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

inline fun <T, R> RepoResult<T>.map(transform: (T) -> R): RepoResult<R> = when (this) {
    is RepoResult.Success -> RepoResult.Success(transform(value))
    is RepoResult.Failure -> this
}

inline fun <T, R> RepoResult<T>.flatMap(transform: (T) -> RepoResult<R>): RepoResult<R> =
    when (this) {
        is RepoResult.Success -> transform(value)
        is RepoResult.Failure -> this
    }

inline fun <T> RepoResult<T>.getOrElse(onFailure: (RepoResult.Failure) -> T): T =
    when (this) {
        is RepoResult.Success -> value
        is RepoResult.Failure -> onFailure(this)
    }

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

fun interface AppClock {
    fun nowMillis(): Long

    companion object {
        val System: AppClock = AppClock { java.lang.System.currentTimeMillis() }
    }
}