package com.supikashi.diplom.app.di

import com.supikashi.diplom.development.auth.MockRecoveryInbox
import com.supikashi.diplom.development.auth.createMockAuthClient
import com.supikashi.diplom.development.developmentStoreModule
import org.koin.dsl.module
import org.koin.dsl.onClose
import kotlin.time.Duration.Companion.seconds

internal val networkModule = module {
    includes(developmentStoreModule)
    single { createMockAuthClient(get(), responseDelay = 1.seconds) } onClose { it?.close() }
    single { MockRecoveryInbox(get()) }
}
