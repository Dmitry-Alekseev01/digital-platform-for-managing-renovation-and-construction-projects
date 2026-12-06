package com.supikashi.diplom.feature.auth.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
private const val IV_BYTES = 12
private const val TAG_BITS = 128

internal class AndroidSessionStore(private val file: File, private val keyAlias: String) : SessionStore {
    override suspend fun read(): StoredSession? = withContext(Dispatchers.IO) {
        val encrypted = try {
            Files.readAllBytes(file.toPath())
        } catch (_: NoSuchFileException) {
            return@withContext null
        }
        check(encrypted.size > IV_BYTES + TAG_BITS / Byte.SIZE_BITS) { "Invalid encrypted session" }
        val key = checkNotNull(readKey()) { "Session encryption key unavailable" }
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, encrypted, 0, IV_BYTES))
        }
        val payload = cipher.doFinal(encrypted, IV_BYTES, encrypted.size - IV_BYTES)
        Json.decodeFromString<StoredSession>(payload.decodeToString(throwOnInvalidSequence = true))
    }

    override suspend fun write(session: StoredSession) {
        withContext(Dispatchers.IO) {
            val key = readKey() ?: generateKey()
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
            check(cipher.iv.size == IV_BYTES) { "Unexpected session IV size" }
            val payload = Json.encodeToString(session).encodeToByteArray()
            replaceFile(cipher.iv + cipher.doFinal(payload))
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            Files.deleteIfExists(file.toPath())
        }
    }

    private fun readKey(): SecretKey? = KeyStore.getInstance(KEYSTORE_PROVIDER).run {
        load(null)
        getKey(keyAlias, null) as SecretKey?
    }

    private fun generateKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER).run {
        init(
            KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        generateKey()
    }

    private fun replaceFile(encrypted: ByteArray) {
        val target = file.toPath().toAbsolutePath()
        val temporary = Files.createTempFile(target.parent, "session-", ".tmp")
        try {
            FileOutputStream(temporary.toFile()).use { stream ->
                stream.write(encrypted)
                stream.fd.sync()
            }
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }
}
