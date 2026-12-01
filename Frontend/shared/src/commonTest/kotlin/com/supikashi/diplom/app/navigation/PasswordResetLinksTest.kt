package com.supikashi.diplom.app.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PasswordResetLinksTest {
    @Test
    fun rejectsForeignPathsAndMissingOrAmbiguousTokens() {
        val links = PasswordResetLinks()
        for (url in listOf(
            "https://auth/password/reset?token=abc",
            "diplom://elsewhere/password/reset?token=abc",
            "diplom://auth/password/forgot?token=abc",
            "diplom://auth/password/reset",
            "diplom://auth/password/reset?token=",
            "diplom://auth/password/reset?token=%20",
            "diplom://auth/password/reset?token=abc&token=def",
            "diplom://auth/password/reset?token=abc#fragment",
        )) {
            links.open(url)
            assertNull(links.active.value, url)
        }
    }

    @Test
    fun closingAnOldLinkPreservesTheNewScreen() {
        val links = PasswordResetLinks()
        links.open(passwordResetUrl("a+/b=#&%"))
        val first = assertNotNull(links.active.value)
        assertEquals("a+/b=#&%", first.token)

        links.open(passwordResetUrl(first.token))
        assertEquals(first, links.active.value)

        links.open(passwordResetUrl("new-token"))
        assertFalse(links.close(first))
        val second = assertNotNull(links.active.value)
        assertEquals("new-token", second.token)
        assertTrue(links.close(second))
        assertNull(links.active.value)
    }
}
