package com.supikashi.diplom

import androidx.compose.ui.window.ComposeUIViewController
import com.supikashi.diplom.app.di.initKoin
import com.supikashi.diplom.app.navigation.PasswordResetLinks

fun initializeKoin() {
    initKoin()
}

fun MainViewController(passwordResetLinks: PasswordResetLinks) = ComposeUIViewController { App(passwordResetLinks) }
