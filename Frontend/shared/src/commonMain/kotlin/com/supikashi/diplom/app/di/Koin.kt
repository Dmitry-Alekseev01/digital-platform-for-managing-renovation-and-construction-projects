package com.supikashi.diplom.app.di

import com.supikashi.diplom.app.database.AppDatabase
import com.supikashi.diplom.app.database.createDatabase
import com.supikashi.diplom.feature.auth.di.authModule
import com.supikashi.diplom.feature.diagnostics.di.diagnosticsModule
import com.supikashi.diplom.app.session.SessionViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import org.koin.dsl.onClose
import org.koin.core.module.Module

internal expect val platformModule: Module

internal val appModule = module {
    viewModelOf(::SessionViewModel)
    single { createDatabase(get()) } onClose { it?.close() }
    single { get<AppDatabase>().counterDao() }
}

fun initKoin(configuration: KoinAppDeclaration = {}): KoinApplication = startKoin {
    configuration()
    modules(platformModule, appModule, networkModule, authModule, diagnosticsModule)
}
