package com.supikashi.diplom.app.di

import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.encodedPath
import io.ktor.util.sha256
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class AuthServerSelection(val useReal: Boolean, val baseUrl: String) {
    val realBaseUrl: String? get() = baseUrl.takeIf { useReal }
    val sessionSuffix: String
        get() = realBaseUrl?.let { ".real-${sha256(it.encodeToByteArray()).toHexString()}" }.orEmpty()
}

internal enum class SaveAuthServerResult { Saved, InvalidUrl, WriteFailed }

internal class AuthServerSettings(
    val isEditable: Boolean,
    localBaseUrl: String,
    read: () -> String?,
    private val write: (String) -> Unit,
    fixedBaseUrl: String? = null,
) {
    private val localHost = URLBuilder(localBaseUrl).host
    val active: AuthServerSelection = when {
        isEditable -> runCatching { read()?.let { Json.decodeFromString<AuthServerSelection>(it) } }.getOrNull()
            ?.let { selection -> normalizeUrl(selection.baseUrl)?.let { selection.copy(baseUrl = it) } }
        fixedBaseUrl != null -> AuthServerSelection(
            useReal = true,
            baseUrl = requireNotNull(normalizeUrl(fixedBaseUrl, allowLocalHttp = false)) {
                "The release auth server must use HTTPS."
            },
        )
        else -> null
    } ?: AuthServerSelection(useReal = false, baseUrl = localBaseUrl)

    private val pending = MutableStateFlow(active)
    val saved = pending.asStateFlow()

    suspend fun save(useReal: Boolean, baseUrl: String): SaveAuthServerResult {
        if (!isEditable) return SaveAuthServerResult.WriteFailed
        val normalized = if (useReal) {
            normalizeUrl(baseUrl) ?: return SaveAuthServerResult.InvalidUrl
        } else saved.value.baseUrl
        val selection = AuthServerSelection(useReal, normalized)
        return withContext(Dispatchers.IO) {
            try {
                write(Json.encodeToString(selection))
                pending.value = selection
                SaveAuthServerResult.Saved
            } catch (_: IllegalStateException) {
                SaveAuthServerResult.WriteFailed
            }
        }
    }

    private fun normalizeUrl(value: String, allowLocalHttp: Boolean = true): String? {
        val input = value.trim()
        val authority = input.substringAfter("://", missingDelimiterValue = "").substringBefore('/')
        if (authority.isBlank() || '@' in authority || input.any { it.isWhitespace() || it in "?#\\" }) return null
        return runCatching {
            URLBuilder(input).apply {
                host = host.lowercase()
                require(host.isNotBlank())
                require(protocol == URLProtocol.HTTPS || (allowLocalHttp && protocol == URLProtocol.HTTP && host == localHost))
                val path = encodedPath.trimEnd('/').ifEmpty { "/api/v1" }
                encodedPath = "$path/"
            }.buildString()
        }.getOrNull()
    }
}
