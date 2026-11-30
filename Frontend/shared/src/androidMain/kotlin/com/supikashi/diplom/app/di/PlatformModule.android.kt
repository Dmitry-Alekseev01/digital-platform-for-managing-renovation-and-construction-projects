package com.supikashi.diplom.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.supikashi.diplom.app.database.AppDatabase
import com.supikashi.diplom.app.database.DATABASE_NAME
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
    single { createDatabaseBuilder(androidContext()) }
}
