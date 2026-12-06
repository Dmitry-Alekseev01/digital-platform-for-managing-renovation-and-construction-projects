package com.supikashi.diplom.app.di

import androidx.room.Room
import androidx.room.RoomDatabase
import com.supikashi.diplom.app.database.AppDatabase
import com.supikashi.diplom.app.database.DATABASE_NAME
import com.supikashi.diplom.feature.auth.data.local.KeychainSessionStore
import com.supikashi.diplom.feature.auth.data.local.SessionStore
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.dsl.module
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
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

internal actual val platformModule = module {
    single<SessionStore> { KeychainSessionStore("com.supikashi.diplom.auth") }
    single { createDatabaseBuilder() }
}
