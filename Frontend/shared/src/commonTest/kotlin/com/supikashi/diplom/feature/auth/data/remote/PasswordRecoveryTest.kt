package com.supikashi.diplom.feature.auth.data.remote

import com.supikashi.diplom.development.auth.createMockAuthClient
import com.supikashi.diplom.development.auth.MockRecoveryInbox
import com.supikashi.diplom.feature.auth.domain.ResetRequestResult
import com.supikashi.diplom.feature.auth.domain.ResetPasswordResult
import com.supikashi.diplom.feature.auth.domain.LoginResult
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class PasswordRecoveryTest {
    @Test
    fun onlyExistingAddressesReceiveMailAndPasswordResetSurvivesRestart() = runTest {
        val fixture = MockAccountFixture()
        val inbox = MockRecoveryInbox(fixture.store())
        val email = "reset@example.com"
        val token = createMockAuthClient(fixture.store()).use { client ->
            val api = AuthApi(client)
            assertIs<AuthReply.Granted>(api.register("Reset", email, "original-password", "customer"))
            assertEquals(ResetRequestResult.InvalidEmail, api.requestPasswordReset("invalid"))
            assertEquals(ResetRequestResult.Success, api.requestPasswordReset("missing@example.com"))
            assertTrue(inbox.read().isEmpty())
            assertEquals(ResetRequestResult.Success, api.requestPasswordReset("RESET@example.com"))
            val message = inbox.read().single()
            assertEquals(email, message.address)
            message.token
        }

        createMockAuthClient(fixture.store()).use { client ->
            val api = AuthApi(client)
            assertEquals(ResetPasswordResult.InvalidPassword, api.resetPassword(token, "short"))
            val outcomes = listOf(
                async { api.resetPassword(token, "changed-password") },
                async { api.resetPassword(token, "changed-password") },
            ).map { it.await() }
            assertEquals(setOf(ResetPasswordResult.Success, ResetPasswordResult.InvalidLink), outcomes.toSet())
        }

        createMockAuthClient(fixture.store()).use { client ->
            val api = AuthApi(client)
            assertTrue(inbox.read().isEmpty())
            assertEquals(ResetPasswordResult.InvalidLink, api.resetPassword(token, "different-password"))
            assertEquals(LoginResult.InvalidCredentials, assertIs<AuthReply.Rejected<*>>(api.login(email, "original-password")).reason)
            assertIs<AuthReply.Granted>(api.login(email, "changed-password"))
        }
    }

    @Test
    fun replacingALinkAndExpirationInvalidateOldTokens() = runTest {
        val fixture = MockAccountFixture()
        val inbox = MockRecoveryInbox(fixture.store())
        val email = "contractor@example.com"
        var seconds = 100L
        val clock = object : Clock {
            override fun now() = Instant.fromEpochSeconds(seconds)
        }

        createMockAuthClient(fixture.store(), clock).use { client ->
            val api = AuthApi(client)
            assertEquals(ResetRequestResult.Success, api.requestPasswordReset(email))
            val first = inbox.read().single().token
            assertEquals(ResetRequestResult.Success, api.requestPasswordReset(email))
            val replacement = inbox.read().single().token
            assertNotEquals(first, replacement)
            assertEquals(ResetPasswordResult.InvalidLink, api.resetPassword(first, "changed-password"))

            seconds += 30 * 60
            assertEquals(ResetPasswordResult.InvalidLink, api.resetPassword(replacement, "changed-password"))
            assertIs<AuthReply.Granted>(api.login(email, "contractor-demo"))
            assertEquals(ResetRequestResult.Success, api.requestPasswordReset(email))
            assertEquals(ResetPasswordResult.Success, api.resetPassword(inbox.read().single().token, "changed-password"))
            assertEquals(LoginResult.InvalidCredentials, assertIs<AuthReply.Rejected<*>>(api.login(email, "contractor-demo")).reason)
            assertIs<AuthReply.Granted>(api.login(email, "changed-password"))
        }
    }
}
