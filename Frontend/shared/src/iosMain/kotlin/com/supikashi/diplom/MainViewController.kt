package com.supikashi.diplom

import androidx.compose.ui.window.ComposeUIViewController
import com.supikashi.diplom.app.di.initKoin

fun initializeKoin() {
    initKoin()
}

fun MainViewController() = ComposeUIViewController { App() }
