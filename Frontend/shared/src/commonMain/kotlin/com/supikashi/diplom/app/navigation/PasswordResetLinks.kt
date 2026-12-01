package com.supikashi.diplom.app.navigation

import androidx.navigation3.runtime.NavKey
import io.ktor.http.encodeURLParameter
import io.ktor.http.parseQueryString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.asStateFlow

private const val RESET_URL = "diplom://auth/password/reset?"

internal class PasswordResetLink(val token: String) : NavKey

class PasswordResetLinks {
    private val mutableActive = MutableStateFlow<PasswordResetLink?>(null)
    internal val active = mutableActive.asStateFlow()

    fun open(url: String) {
        if (!url.startsWith(RESET_URL) || '#' in url) return
        val token = runCatching { parseQueryString(url.removePrefix(RESET_URL)).getAll("token")?.singleOrNull() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return
        mutableActive.update { current -> if (current?.token == token) current else PasswordResetLink(token) }
    }

    internal fun close(link: PasswordResetLink): Boolean = mutableActive.compareAndSet(link, null)
}

internal fun passwordResetUrl(token: String): String = RESET_URL + "token=${token.encodeURLParameter()}"
