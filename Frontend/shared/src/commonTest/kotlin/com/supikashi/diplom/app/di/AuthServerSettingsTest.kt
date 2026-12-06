package com.supikashi.diplom.app.di

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

class AuthServerSettingsTest {
    private var persisted: String? = null

    private fun settings(debug: Boolean = true, fixedBaseUrl: String? = null) = AuthServerSettings(
        isEditable = debug,
        localBaseUrl = "http://10.0.2.2:8001/api/v1/",
        read = { persisted },
        write = { persisted = it },
        fixedBaseUrl = fixedBaseUrl,
    )

    @Test
    fun modeChangesOnRestartAndEachServerHasItsOwnSession() = runTest {
        val mock = settings()
        assertEquals("", mock.active.sessionSuffix)
        assertEquals(SaveAuthServerResult.Saved, mock.save(true, "http://10.0.2.2:8001"))
        assertFalse(mock.active.useReal)

        val local = settings()
        assertEquals("http://10.0.2.2:8001/api/v1/", local.active.realBaseUrl)
        assertNotEquals(mock.active.sessionSuffix, local.active.sessionSuffix)
        assertEquals(SaveAuthServerResult.Saved, local.save(true, "https://API.example.com/staging/api/v1"))

        val staging = settings()
        assertEquals("https://api.example.com/staging/api/v1/", staging.active.realBaseUrl)
        assertNotEquals(local.active.sessionSuffix, staging.active.sessionSuffix)
        assertEquals(SaveAuthServerResult.Saved, staging.save(false, ""))
        assertEquals(mock.active.sessionSuffix, settings().active.sessionSuffix)
        assertEquals(staging.active.baseUrl, settings().active.baseUrl)
    }

    @Test
    fun onlyDebugCanSelectAValidServer() = runTest {
        val debug = settings()
        assertEquals(SaveAuthServerResult.InvalidUrl, debug.save(true, "http://api.example.com/api/v1/"))
        assertEquals(SaveAuthServerResult.InvalidUrl, debug.save(true, "https://a:b@api.example.com"))
        assertEquals(SaveAuthServerResult.InvalidUrl, debug.save(true, "https://api.example.com?key=value"))
        assertEquals(SaveAuthServerResult.Saved, debug.save(true, "https://api.example.com"))

        val release = settings(debug = false)
        assertFalse(release.active.useReal)
        assertEquals(SaveAuthServerResult.WriteFailed, release.save(false, ""))
        assertEquals("https://api.example.com/api/v1/", settings().active.realBaseUrl)
    }

    @Test
    fun releaseUsesConfiguredHttpsServerAndIgnoresSavedDebugSelection() = runTest {
        assertEquals(SaveAuthServerResult.Saved, settings().save(true, "http://10.0.2.2:8001"))

        val release = settings(debug = false, fixedBaseUrl = "https://api.example.com")
        assertEquals("https://api.example.com/api/v1/", release.active.realBaseUrl)
        assertEquals(SaveAuthServerResult.WriteFailed, release.save(false, ""))
        assertFailsWith<IllegalArgumentException> {
            settings(debug = false, fixedBaseUrl = "http://10.0.2.2:8001")
        }
    }
}
