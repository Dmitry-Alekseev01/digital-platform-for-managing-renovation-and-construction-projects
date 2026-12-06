package com.supikashi.diplom.feature.auth.data

import com.supikashi.diplom.feature.auth.data.local.SessionStore
import com.supikashi.diplom.feature.auth.data.remote.AuthApi
import com.supikashi.diplom.feature.auth.data.remote.AuthenticatedClient
import io.ktor.client.HttpClient
import kotlin.time.Clock

internal class AuthFixture(client: HttpClient, store: SessionStore, clock: Clock) {
    private val api = AuthApi(client)
    private val sessions = SessionManager(store)
    val repository = DefaultAuthRepository(api, sessions, clock)
    val protectedClient = AuthenticatedClient(client, api, sessions, clock)
}
