package com.supikashi.diplom.feature.diagnostics.di

import com.supikashi.diplom.feature.diagnostics.data.RoomCounterRepository
import com.supikashi.diplom.feature.diagnostics.domain.CounterRepository
import com.supikashi.diplom.feature.diagnostics.presentation.DiagnosticsViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

internal val diagnosticsModule = module {
    single<CounterRepository> { RoomCounterRepository(get()) }
    viewModelOf(::DiagnosticsViewModel)
}
