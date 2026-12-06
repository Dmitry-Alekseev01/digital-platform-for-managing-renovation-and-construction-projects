package com.supikashi.diplom.app.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supikashi.diplom.feature.auth.domain.AuthRepository
import kotlinx.coroutines.launch

internal class SessionViewModel(private val repository: AuthRepository) : ViewModel() {
    val state = repository.session

    init {
        checkSession()
    }

    fun checkSession() {
        viewModelScope.launch { repository.restoreSession() }
    }

    fun logout() {
        viewModelScope.launch { repository.logout() }
    }
}
