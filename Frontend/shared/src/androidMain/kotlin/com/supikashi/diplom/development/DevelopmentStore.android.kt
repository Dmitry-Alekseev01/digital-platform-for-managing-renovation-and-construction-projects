package com.supikashi.diplom.development

import com.supikashi.diplom.development.auth.MockAuthStore
import android.content.Context
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

internal actual val developmentStoreModule = module {
    single {
        val preferences = androidContext().getSharedPreferences("mock_accounts", Context.MODE_PRIVATE)
        MockAuthStore(
            readJson = { key -> preferences.getString(key, null) },
            writeJson = { key, value -> check(preferences.edit().putString(key, value).commit()) },
        )
    }
}
