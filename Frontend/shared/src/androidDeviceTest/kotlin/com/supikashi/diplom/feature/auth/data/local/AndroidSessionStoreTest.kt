package com.supikashi.diplom.feature.auth.data.local

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

@RunWith(AndroidJUnit4::class)
class AndroidSessionStoreTest {
    @Test
    fun encryptsPersistsReplacesAndDeletesSession(): Unit = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val alias = "test.session.${System.nanoTime()}"
        val file = File(context.noBackupFilesDir, "$alias.bin")
        val store = AndroidSessionStore(file, alias)
        try {
            verifySessionStore { AndroidSessionStore(file, alias) }
            store.write(exampleSession)
            val encrypted = file.readBytes()
            val content = encrypted.decodeToString()
            assertFalse(exampleSession.accessToken in content)
            assertFalse(exampleSession.refreshToken in content)
            assertFalse(exampleSession.user.displayName in content)

            encrypted[12] = (encrypted[12].toInt() xor 1).toByte()
            file.writeBytes(encrypted)
            assertFailsWith<AEADBadTagException> { AndroidSessionStore(file, alias).read() }
        } finally {
            store.clear()
            KeyStore.getInstance("AndroidKeyStore").run {
                load(null)
                deleteEntry(alias)
            }
        }
    }
}
