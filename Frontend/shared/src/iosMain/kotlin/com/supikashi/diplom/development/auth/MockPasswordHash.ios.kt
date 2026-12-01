package com.supikashi.diplom.development.auth

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CCKeyDerivationPBKDF
import platform.CoreCrypto.kCCPBKDF2
import platform.CoreCrypto.kCCPRFHmacAlgSHA256
import platform.CoreCrypto.kCCSuccess

@OptIn(ExperimentalForeignApi::class)
internal actual fun mockPasswordHash(password: String, salt: ByteArray, iterations: Int): ByteArray {
    val hash = ByteArray(32)
    salt.usePinned { pinnedSalt ->
        hash.usePinned { pinnedHash ->
            val status = CCKeyDerivationPBKDF(
                kCCPBKDF2,
                password,
                password.encodeToByteArray().size.toULong(),
                pinnedSalt.addressOf(0).reinterpret(),
                salt.size.toULong(),
                kCCPRFHmacAlgSHA256,
                iterations.toUInt(),
                pinnedHash.addressOf(0).reinterpret(),
                hash.size.toULong(),
            )
            check(status == kCCSuccess) { "Mock password hashing failed" }
        }
    }
    return hash
}
