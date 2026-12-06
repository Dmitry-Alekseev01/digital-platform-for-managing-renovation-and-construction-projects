package com.supikashi.diplom.feature.auth.data

import kotlinx.coroutines.CancellationException

internal inline fun <T> authAttempt(operation: () -> T): Result<T> = try {
    Result.success(operation())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    Result.failure(failure)
}
