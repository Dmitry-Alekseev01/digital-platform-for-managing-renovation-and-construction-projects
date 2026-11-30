package com.supikashi.diplom.feature.diagnostics.data

import com.supikashi.diplom.feature.diagnostics.data.local.CounterDao
import com.supikashi.diplom.feature.diagnostics.domain.CounterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class RoomCounterRepository(private val dao: CounterDao) : CounterRepository {
    override fun observeCount(): Flow<Long> =
        dao.observeCount().map { it ?: 0L }.distinctUntilChanged()

    override suspend fun increment() = dao.increment()

    override suspend fun reset() = dao.reset()
}
