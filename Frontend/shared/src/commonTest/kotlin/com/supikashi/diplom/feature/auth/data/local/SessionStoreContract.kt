package com.supikashi.diplom.feature.auth.data.local

import kotlin.test.assertEquals
import kotlin.test.assertNull

internal val exampleSession = StoredSession(
    accessToken = "test-access-token-first",
    refreshToken = "test-refresh-token-first",
    tokenType = "Bearer",
    expiresAtEpochSeconds = 1_800_000_000L,
    user = StoredSessionUser(id = "test-user", displayName = "Test User", role = "customer"),
)

internal suspend fun verifySessionStore(openStore: () -> SessionStore) {
    val store = openStore()
    assertNull(store.read())
    store.write(exampleSession)
    assertEquals(exampleSession, openStore().read())

    val replacement = exampleSession.copy(
        accessToken = "test-access-token-second",
        refreshToken = "test-refresh-token-second",
        expiresAtEpochSeconds = 1_800_003_600L,
    )
    store.write(replacement)
    assertEquals(replacement, openStore().read())

    store.clear()
    store.clear()
    assertNull(openStore().read())
}
