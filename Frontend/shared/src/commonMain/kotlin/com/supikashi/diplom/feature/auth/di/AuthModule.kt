package com.supikashi.diplom.feature.auth.di

import com.supikashi.diplom.feature.auth.data.DefaultAuthRepository
import com.supikashi.diplom.feature.auth.data.SessionManager
import com.supikashi.diplom.feature.auth.data.remote.AuthApi
import com.supikashi.diplom.feature.auth.data.remote.AuthenticatedClient
import com.supikashi.diplom.feature.auth.domain.AuthRepository
import com.supikashi.diplom.feature.auth.presentation.LoginViewModel
import com.supikashi.diplom.feature.auth.presentation.RecoveryViewModel
import com.supikashi.diplom.feature.auth.presentation.RegisterViewModel
import com.supikashi.diplom.feature.auth.presentation.ResetPasswordViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

internal val authModule = module {
    single { AuthApi(get()) }
    single { SessionManager(get()) }
    single { AuthenticatedClient(get(), get(), get()) }
    single<AuthRepository> { DefaultAuthRepository(get(), get()) }
    viewModelOf(::LoginViewModel)
    viewModelOf(::RegisterViewModel)
    viewModelOf(::RecoveryViewModel)
    viewModelOf(::ResetPasswordViewModel)
}
