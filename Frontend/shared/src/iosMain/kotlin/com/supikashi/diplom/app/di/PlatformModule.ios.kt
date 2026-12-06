package com.supikashi.diplom.app.di

import androidx.room.Room
import androidx.room.RoomDatabase
import com.supikashi.diplom.app.database.AppDatabase
import com.supikashi.diplom.app.database.DATABASE_NAME
import com.supikashi.diplom.feature.auth.data.local.KeychainSessionStore
import com.supikashi.diplom.feature.auth.data.local.SessionStore
import com.supikashi.diplom.feature.auth.data.remote.configureHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.dsl.module
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalForeignApi::class)
internal fun createDatabaseBuilder(): RoomDatabase.Builder<AppDatabase> {
    val directory = NSFileManager.defaultManager.URLForDirectory(
        directory = NSApplicationSupportDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    val directoryPath = requireNotNull(directory?.path) { "Application Support is unavailable" }
    return Room.databaseBuilder<AppDatabase>(name = "$directoryPath/$DATABASE_NAME")
}

@OptIn(ExperimentalNativeApi::class)
internal actual val platformModule = module {
    single {
        val preferences = NSUserDefaults.standardUserDefaults
        AuthServerSettings(
            isEditable = Platform.isDebugBinary,
            localBaseUrl = "http://127.0.0.1:8001/api/v1/",
            read = { preferences.stringForKey("auth_server_selection") },
            write = { selection -> preferences.setObject(selection, forKey = "auth_server_selection") },
        )
    }
    single<SessionStore> {
        val suffix = get<AuthServerSettings>().active.sessionSuffix
        KeychainSessionStore("com.supikashi.diplom.auth$suffix")
    }
    single { createDatabaseBuilder() }
}

internal actual fun createRealAuthClient(baseUrl: String): HttpClient =
    HttpClient(Darwin) { configureHttpClient(baseUrl) }
