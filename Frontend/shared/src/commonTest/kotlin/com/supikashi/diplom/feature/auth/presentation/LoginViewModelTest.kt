package com.supikashi.diplom.feature.auth.presentation

import com.supikashi.diplom.feature.auth.domain.AccountRole
import com.supikashi.diplom.feature.auth.domain.AuthRepository
import com.supikashi.diplom.feature.auth.domain.LoginResult
import com.supikashi.diplom.feature.auth.domain.RegisterResult
import com.supikashi.diplom.feature.auth.domain.ResetRequestResult
import com.supikashi.diplom.feature.auth.domain.ResetPasswordResult
import com.supikashi.diplom.feature.auth.domain.SessionState
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.auth_request_failed
import com.supikashi.diplom.resources.login_invalid_credentials
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    @Test
    fun duplicateSubmitSendsOneRequestAndAFailedRequestCanBeRetried() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = FakeRepository()
            val viewModel = LoginViewModel(repository)
            viewModel.submit("demo@example.com", "test-password")
            viewModel.submit("demo@example.com", "test-password")
            runCurrent()
            assertEquals(1, repository.calls)
            assertTrue(viewModel.state.value.isSubmitting)

            repository.result.complete(LoginResult.RequestFailed)
            runCurrent()
            assertFalse(viewModel.state.value.isSubmitting)
            assertEquals(Res.string.auth_request_failed, viewModel.state.value.error)

            repository.result = CompletableDeferred(LoginResult.InvalidCredentials)
            viewModel.submit("demo@example.com", "another-password")
            runCurrent()
            assertEquals(2, repository.calls)
            assertEquals(Res.string.login_invalid_credentials, viewModel.state.value.error)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class FakeRepository : AuthRepository {
        override val session = MutableStateFlow<SessionState>(SessionState.Guest)
        var result = CompletableDeferred<LoginResult>()
        var calls = 0

        override suspend fun restoreSession() = Unit
        override suspend fun logout() = Unit
        override suspend fun requestPasswordReset(email: String): ResetRequestResult = error("Unexpected recovery request")
        override suspend fun resetPassword(token: String, newPassword: String): ResetPasswordResult = error("Unexpected reset")

        override suspend fun login(email: String, password: String): LoginResult {
            calls++
            return result.await()
        }

        override suspend fun register(
            displayName: String,
            email: String,
            password: String,
            role: AccountRole,
        ): RegisterResult = error("Unexpected registration")
    }
}
