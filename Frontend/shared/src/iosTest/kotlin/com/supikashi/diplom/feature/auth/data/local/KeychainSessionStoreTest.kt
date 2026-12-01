package com.supikashi.diplom.feature.auth.data.local

import platform.Security.errSecInteractionNotAllowed
import platform.Security.errSecItemNotFound
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class KeychainSessionStoreTest {
    @Test
    fun distinguishesMissingItemFromLockedKeychain() {
        assertFalse(keychainItemFound(errSecItemNotFound, "read"))
        assertFailsWith<IllegalStateException> { keychainItemFound(errSecInteractionNotAllowed, "read") }
    }
}
