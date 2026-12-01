package com.supikashi.diplom.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.supikashi.diplom.app.database.AppDatabase
import com.supikashi.diplom.app.database.DATABASE_NAME
import com.supikashi.diplom.feature.auth.data.local.AndroidSessionStore
import com.supikashi.diplom.feature.auth.data.local.SessionStore
import java.io.File
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

internal fun createDatabaseBuilder(context: Context): RoomDatabase.Builder<AppDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<AppDatabase>(
        context = appContext,
        name = appContext.getDatabasePath(DATABASE_NAME).absolutePath,
    )
}

internal actual val platformModule = module {
    single<SessionStore> {
        AndroidSessionStore(File(androidContext().noBackupFilesDir, "session-v1.bin"), "diplom.session.v1")
    }
    single { createDatabaseBuilder(androidContext()) }
}
