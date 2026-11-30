package com.supikashi.diplom.app.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal interface DemoSessionStore {
    fun isActive(): Boolean
    fun setActive(active: Boolean)
}

internal const val DEMO_SESSION_KEY = "demo_session_active_v1"

internal enum class SessionState { Checking, Guest, Active, Unavailable }

internal class SessionViewModel(private val store: DemoSessionStore) : ViewModel() {
    private val mutableState = MutableStateFlow(SessionState.Checking)
    val state = mutableState.asStateFlow()

    private var operationInProgress = false

    init {
        checkSession()
    }

    fun checkSession() = resolve { store.isActive() }

    fun startDemoSession() = resolve {
        store.setActive(true)
        true
    }

    fun logout() = resolve {
        store.setActive(false)
        false
    }

    private fun resolve(operation: () -> Boolean) {
        if (operationInProgress) return
        operationInProgress = true
        mutableState.value = SessionState.Checking
        viewModelScope.launch {
            mutableState.value = try {
                if (withContext(Dispatchers.IO) { operation() }) SessionState.Active else SessionState.Guest
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                SessionState.Unavailable
            } finally {
                operationInProgress = false
            }
        }
    }
}
