package com.supikashi.diplom.app.di

import android.content.Context
import com.supikashi.diplom.app.session.DEMO_SESSION_KEY
import com.supikashi.diplom.app.session.DemoSessionStore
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
    single<DemoSessionStore> {
        val preferences = androidContext().getSharedPreferences("auth_demo", Context.MODE_PRIVATE)
        object : DemoSessionStore {
            override fun isActive() = preferences.getBoolean(DEMO_SESSION_KEY, false)
            override fun setActive(active: Boolean) {
                check(preferences.edit().putBoolean(DEMO_SESSION_KEY, active).commit())
            }
        }
    }
    single { createDatabaseBuilder(androidContext()) }
}
