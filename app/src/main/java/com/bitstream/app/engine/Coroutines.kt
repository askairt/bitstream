package com.bitstream.app.engine

import kotlinx.coroutines.CancellationException

/**
 * Like `runCatching`, but lets coroutine cancellation pass through. A plain
 * `runCatching` swallows [CancellationException], so a cancelled producer keeps
 * running and can write stale state after the caller has moved on.
 */
inline fun <T> catchingCancellation(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (c: CancellationException) {
        throw c
    } catch (t: Throwable) {
        Result.failure(t)
    }