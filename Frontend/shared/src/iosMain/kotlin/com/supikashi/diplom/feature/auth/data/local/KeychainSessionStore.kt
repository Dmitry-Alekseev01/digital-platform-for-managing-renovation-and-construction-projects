package com.supikashi.diplom.feature.auth.data.local

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleWhenUnlockedThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

@OptIn(ExperimentalForeignApi::class)
internal class KeychainSessionStore(private val service: String) : SessionStore {
    override suspend fun read(): StoredSession? = withContext(Dispatchers.IO) {
        withItemQuery { query ->
            memScoped {
                CFDictionarySetValue(query, kSecReturnData, kCFBooleanTrue)
                val result = alloc<CFTypeRefVar>()
                if (!keychainItemFound(SecItemCopyMatching(query, result.ptr), "read")) return@memScoped null

                val data: CFDataRef = checkNotNull(result.value).reinterpret()
                try {
                    val size = CFDataGetLength(data).toInt()
                    val bytes = checkNotNull(CFDataGetBytePtr(data)).readBytes(size)
                    Json.decodeFromString<StoredSession>(bytes.decodeToString(throwOnInvalidSequence = true))
                } finally {
                    CFRelease(data)
                }
            }
        }
    }

    override suspend fun write(session: StoredSession) {
        withContext(Dispatchers.IO) {
            val encoded = Json.encodeToString(session).encodeToByteArray()
            val data = encoded.usePinned {
                checkNotNull(CFDataCreate(null, it.addressOf(0).reinterpret(), encoded.size.toLong()))
            }
            try {
                withItemQuery { query ->
                    val updated = withDictionary { attributes ->
                        CFDictionarySetValue(attributes, kSecValueData, data)
                        keychainItemFound(SecItemUpdate(query, attributes), "update")
                    }
                    if (!updated) {
                        CFDictionarySetValue(query, kSecValueData, data)
                        CFDictionarySetValue(query, kSecAttrAccessible, kSecAttrAccessibleWhenUnlockedThisDeviceOnly)
                        val status = SecItemAdd(query, null)
                        check(status == errSecSuccess) { "Keychain add failed (OSStatus ${status})" }
                    }
                }
            } finally {
                CFRelease(data)
            }
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            withItemQuery { query -> keychainItemFound(SecItemDelete(query), "delete") }
        }
    }

    private fun <T> withItemQuery(block: (CFMutableDictionaryRef) -> T): T =
        withString(service) { serviceValue ->
            withString("session-v1") { accountValue ->
                withDictionary { query ->
                    CFDictionarySetValue(query, kSecClass, kSecClassGenericPassword)
                    CFDictionarySetValue(query, kSecAttrService, serviceValue)
                    CFDictionarySetValue(query, kSecAttrAccount, accountValue)
                    block(query)
                }
            }
        }

    private fun <T> withDictionary(block: (CFMutableDictionaryRef) -> T): T {
        val dictionary = checkNotNull(CFDictionaryCreateMutable(null, 0, null, null))
        return try {
            block(dictionary)
        } finally {
            CFRelease(dictionary)
        }
    }

    private fun <T> withString(value: String, block: (CFStringRef) -> T): T {
        val string = checkNotNull(CFStringCreateWithCString(null, value, kCFStringEncodingUTF8))
        return try {
            block(string)
        } finally {
            CFRelease(string)
        }
    }
}

internal fun keychainItemFound(status: Int, operation: String): Boolean = when (status) {
    errSecSuccess -> true
    errSecItemNotFound -> false
    else -> error("Keychain ${operation} failed (OSStatus ${status})")
}
