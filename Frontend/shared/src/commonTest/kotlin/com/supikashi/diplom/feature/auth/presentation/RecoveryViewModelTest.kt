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
import com.supikashi.diplom.resources.login_invalid_email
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
class RecoveryViewModelTest {
    @Test
    fun validatesBeforeSendingAndCanRetryASingleFailedRequest() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val repository = FakeRepository()
            val viewModel = RecoveryViewModel(repository)
            viewModel.submit("invalid")
            assertEquals(Res.string.login_invalid_email, viewModel.state.value.emailError)
            assertTrue(repository.requests.isEmpty())

            viewModel.submit("  test@example.com ")
            viewModel.submit("  test@example.com ")
            runCurrent()
            assertTrue(viewModel.state.value.isSubmitting)
            assertEquals(listOf("test@example.com"), repository.requests)

            repository.result.complete(ResetRequestResult.RequestFailed)
            runCurrent()
            assertFalse(viewModel.state.value.isSubmitting)
            assertEquals(Res.string.auth_request_failed, viewModel.state.value.error)

            repository.result = CompletableDeferred(ResetRequestResult.Success)
            viewModel.submit("test@example.com")
            runCurrent()
            assertEquals(2, repository.requests.size)
            assertTrue(viewModel.state.value.linkRequested)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class FakeRepository : AuthRepository {
        override val session = MutableStateFlow<SessionState>(SessionState.Guest)
        var result = CompletableDeferred<ResetRequestResult>()
        val requests = mutableListOf<String>()

        override suspend fun requestPasswordReset(email: String): ResetRequestResult {
            requests.add(email)
            return result.await()
        }

        override suspend fun restoreSession() = error("Unexpected session restore")
        override suspend fun logout() = error("Unexpected logout")
        override suspend fun resetPassword(token: String, newPassword: String): ResetPasswordResult = error("Unexpected reset")
        override suspend fun login(email: String, password: String): LoginResult = error("Unexpected login")
        override suspend fun register(displayName: String, email: String, password: String, role: AccountRole): RegisterResult =
            error("Unexpected registration")
    }
}
