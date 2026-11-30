package com.supikashi.diplom.feature.diagnostics.presentation

internal data class DiagnosticsUiState(
    val isLoading: Boolean = true,
    val savedCount: Long? = null,
    val elapsedSeconds: Long = 0,
    val isWriting: Boolean = false,
    val error: DiagnosticsError? = null,
) {
    val canWrite: Boolean get() = !isLoading && !isWriting && savedCount != null
}

internal enum class DiagnosticsError { Read, Write }
