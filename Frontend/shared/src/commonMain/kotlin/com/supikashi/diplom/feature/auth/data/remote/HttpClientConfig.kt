package com.supikashi.diplom.feature.auth.data.remote

import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal fun HttpClientConfig<*>.configureHttpClient(baseUrl: String) {
    followRedirects = false
    install(HttpTimeout) { requestTimeoutMillis = 30_000 }
    defaultRequest { url(baseUrl) }
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
}
