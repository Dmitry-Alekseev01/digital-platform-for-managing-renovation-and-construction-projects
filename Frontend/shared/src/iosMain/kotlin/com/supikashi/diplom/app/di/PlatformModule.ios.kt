package com.supikashi.diplom.app.di

import com.supikashi.diplom.app.session.DEMO_SESSION_KEY
import com.supikashi.diplom.app.session.DemoSessionStore
import androidx.room.Room
import androidx.room.RoomDatabase
import com.supikashi.diplom.app.database.AppDatabase
import com.supikashi.diplom.app.database.DATABASE_NAME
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

internal actual val platformModule = module {
    single<DemoSessionStore> {
        object : DemoSessionStore {
            override fun isActive() = NSUserDefaults.standardUserDefaults.boolForKey(DEMO_SESSION_KEY)
            override fun setActive(active: Boolean) {
                NSUserDefaults.standardUserDefaults.setBool(active, forKey = DEMO_SESSION_KEY)
            }
        }
    }
    single { createDatabaseBuilder() }
}
