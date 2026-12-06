package com.supikashi.diplom.app.di

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.room.RoomDatabase
import com.supikashi.diplom.app.database.AppDatabase
import com.supikashi.diplom.app.database.DATABASE_NAME
import com.supikashi.diplom.feature.auth.data.local.AndroidSessionStore
import com.supikashi.diplom.feature.auth.data.local.SessionStore
import com.supikashi.diplom.feature.auth.data.remote.configureHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.Url
import java.io.File
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.dsl.module

private const val ANDROID_EMULATOR_HOST = "10.0.2.2"
private const val AUTH_BASE_URL_METADATA = "com.supikashi.diplom.AUTH_BASE_URL"

fun isLocalAuthServerActive(): Boolean {
    val settings = GlobalContext.get().get<AuthServerSettings>()
    val baseUrl = settings.active.realBaseUrl ?: return false
    return settings.isEditable && Url(baseUrl).host == ANDROID_EMULATOR_HOST
}

internal fun createDatabaseBuilder(context: Context): RoomDatabase.Builder<AppDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<AppDatabase>(
        context = appContext,
        name = appContext.getDatabasePath(DATABASE_NAME).absolutePath,
    )
}

internal actual val platformModule = module {
    single {
        val context = androidContext()
        val preferences = context.getSharedPreferences("auth_server", Context.MODE_PRIVATE)
        val isEditable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        @Suppress("DEPRECATION")
        val fixedBaseUrl = if (isEditable) null else checkNotNull(
            context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
                .metaData?.getString(AUTH_BASE_URL_METADATA),
        ) { "AUTH_BASE_URL is missing from the release manifest." }
        AuthServerSettings(
            isEditable = isEditable,
            localBaseUrl = "http://$ANDROID_EMULATOR_HOST:8001/api/v1/",
            read = { preferences.getString("selection", null) },
            write = { selection -> check(preferences.edit().putString("selection", selection).commit()) },
            fixedBaseUrl = fixedBaseUrl,
        )
    }
    single<SessionStore> {
        val suffix = get<AuthServerSettings>().active.sessionSuffix
        AndroidSessionStore(File(androidContext().noBackupFilesDir, "session-v1${suffix}.bin"), "diplom.session.v1$suffix")
    }
    single { createDatabaseBuilder(androidContext()) }
}

internal actual fun createRealAuthClient(baseUrl: String): HttpClient =
    HttpClient(OkHttp) { configureHttpClient(baseUrl) }
