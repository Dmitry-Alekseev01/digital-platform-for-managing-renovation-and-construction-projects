package com.supikashi.diplom.feature.diagnostics.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supikashi.diplom.feature.diagnostics.domain.CounterRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class DiagnosticsViewModel(private val repository: CounterRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(DiagnosticsUiState())
    val uiState = _uiState.asStateFlow()
    private var observationJob: Job? = null

    init {
        observeCounter()
        viewModelScope.launch {
            while (isActive) {
                delay(1_000)
                _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    fun retry() = observeCounter()

    fun increment() = write { repository.increment() }

    fun reset() = write { repository.reset() }

    private fun observeCounter() {
        observationJob?.cancel()
        _uiState.update { it.copy(isLoading = true, error = null) }
        observationJob = viewModelScope.launch {
            try {
                repository.observeCount().collect { count ->
                    _uiState.update { it.copy(isLoading = false, savedCount = count) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, savedCount = null, error = DiagnosticsError.Read)
                }
            }
        }
    }

    private fun write(operation: suspend () -> Unit) {
        if (!_uiState.value.canWrite) return
        _uiState.update { it.copy(isWriting = true, error = null) }
        viewModelScope.launch {
            try {
                operation()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _uiState.update { it.copy(error = DiagnosticsError.Write) }
            } finally {
                _uiState.update { it.copy(isWriting = false) }
            }
        }
    }
}
