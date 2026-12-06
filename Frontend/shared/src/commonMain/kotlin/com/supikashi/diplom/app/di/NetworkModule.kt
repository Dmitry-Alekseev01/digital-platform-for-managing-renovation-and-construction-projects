package com.supikashi.diplom.app.di

import com.supikashi.diplom.development.auth.MockRecoveryInbox
import com.supikashi.diplom.development.auth.createMockAuthClient
import com.supikashi.diplom.development.developmentStoreModule
import io.ktor.client.HttpClient
import org.koin.dsl.module
import org.koin.dsl.onClose
import kotlin.time.Duration.Companion.seconds

internal val networkModule = module {
    includes(developmentStoreModule)
    single<HttpClient> {
        val baseUrl = get<AuthServerSettings>().active.realBaseUrl
        if (baseUrl == null) createMockAuthClient(get(), responseDelay = 1.seconds)
        else createRealAuthClient(baseUrl)
    } onClose { it?.close() }
    single { MockRecoveryInbox(get()) }
}

internal expect fun createRealAuthClient(baseUrl: String): HttpClient
