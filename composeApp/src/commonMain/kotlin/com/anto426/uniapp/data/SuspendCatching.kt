package com.anto426.uniapp.data

import kotlinx.coroutines.CancellationException

/**
 * Coroutine-safe replacement for [runCatching] that always propagates [CancellationException].
 */
internal inline fun <T> runSuspendCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (error: Throwable) {
    Result.failure(error)
}
