package com.supikashi.diplom.feature.diagnostics.domain

import kotlinx.coroutines.flow.Flow

internal interface CounterRepository {
    fun observeCount(): Flow<Long>
    suspend fun increment()
    suspend fun reset()
}
