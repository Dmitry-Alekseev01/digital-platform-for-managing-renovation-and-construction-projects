package com.supikashi.diplom.development.auth

import com.supikashi.diplom.feature.auth.data.remote.configureHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig

internal fun createMockHttpClient(
    baseUrl: String,
    configureEngine: MockEngineConfig.() -> Unit,
): HttpClient = HttpClient(MockEngine) {
    engine(configureEngine)
    configureHttpClient(baseUrl)
}
