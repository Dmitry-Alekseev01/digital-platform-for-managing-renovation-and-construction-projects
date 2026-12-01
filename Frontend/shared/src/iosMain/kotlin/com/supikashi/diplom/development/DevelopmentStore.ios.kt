package com.supikashi.diplom.development

import com.supikashi.diplom.development.auth.MockAuthStore
import platform.Foundation.NSUserDefaults
import org.koin.dsl.module

internal actual val developmentStoreModule = module {
    single {
        val preferences = NSUserDefaults.standardUserDefaults
        MockAuthStore(
            readJson = { key -> preferences.stringForKey("mock_auth_$key") },
            writeJson = { key, value -> preferences.setObject(value, forKey = "mock_auth_$key") },
        )
    }
}
