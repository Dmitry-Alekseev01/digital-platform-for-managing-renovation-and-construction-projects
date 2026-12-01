package com.supikashi.diplom.development.auth

import com.supikashi.diplom.feature.auth.data.remote.AuthUserDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.uuid.Uuid

private const val MOCK_PASSWORD_ITERATIONS = 600_000

internal class MockAuthStore(
    private val readJson: (String) -> String?,
    private val writeJson: (String, String) -> Unit,
) {
    fun readAccounts(): List<MockAccount> = read<List<MockAccount>>("accounts_v1").orEmpty()
    fun writeAccounts(accounts: List<MockAccount>) = write("accounts_v1", accounts)
    fun readSessions(): Map<String, MockSession> = read<Map<String, MockSession>>("sessions_v2").orEmpty()

    fun writeSessions(sessions: Map<String, MockSession>) = write("sessions_v2", sessions)

    private inline fun <reified T> read(key: String): T? = readJson(key)?.let { Json.decodeFromString<T>(it) }
    private inline fun <reified T> write(key: String, value: T) = writeJson(key, Json.encodeToString(value))
}

@Serializable
internal class MockAccount private constructor(
    val user: AuthUserDto,
    private val salt: String,
    private val hash: String,
    val passwordReset: MockPasswordReset? = null,
) {
    fun withPasswordReset(reset: MockPasswordReset): MockAccount = MockAccount(user, salt, hash, reset)
    fun matches(password: String): Boolean =
        mockPasswordHash(password, Base64.decode(salt), MOCK_PASSWORD_ITERATIONS).contentEquals(Base64.decode(hash))

    companion object {
        fun create(user: AuthUserDto, password: String): MockAccount {
            val salt = Uuid.random().toByteArray()
            val hash = mockPasswordHash(password, salt, MOCK_PASSWORD_ITERATIONS)
            return MockAccount(user, Base64.encode(salt), Base64.encode(hash))
        }
    }
}

internal expect fun mockPasswordHash(password: String, salt: ByteArray, iterations: Int): ByteArray
