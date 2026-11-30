package com.supikashi.diplom

import android.app.Application
import com.supikashi.diplom.app.di.initKoin
import org.koin.android.ext.koin.androidContext

class DiplomApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin { androidContext(this@DiplomApplication) }
    }
}
