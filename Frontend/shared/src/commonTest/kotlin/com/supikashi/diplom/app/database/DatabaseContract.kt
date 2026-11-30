package com.supikashi.diplom.app.database

import androidx.room.RoomDatabase
import com.supikashi.diplom.app.di.appModule
import com.supikashi.diplom.feature.diagnostics.di.diagnosticsModule
import com.supikashi.diplom.feature.diagnostics.domain.CounterRepository
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertSame

internal suspend fun verifyDatabaseContract(builder: () -> RoomDatabase.Builder<AppDatabase>) {
    fun openGraph() = koinApplication {
        modules(appModule, diagnosticsModule, module { single { builder() } })
    }

    val firstGraph = openGraph()
    try {
        val repository = firstGraph.koin.get<CounterRepository>()
        assertSame(repository, firstGraph.koin.get<CounterRepository>())
        assertSame(firstGraph.koin.get<AppDatabase>(), firstGraph.koin.get<AppDatabase>())
        assertEquals(0L, repository.observeCount().first())
        coroutineScope { repeat(8) { launch { repository.increment() } } }
        assertEquals(8L, repository.observeCount().first())
    } finally {
        firstGraph.close()
    }

    val reopenedGraph = openGraph()
    try {
        val repository = reopenedGraph.koin.get<CounterRepository>()
        assertEquals(8L, repository.observeCount().first())
        repository.reset()
        assertEquals(0L, repository.observeCount().first())
    } finally {
        reopenedGraph.close()
    }
}
