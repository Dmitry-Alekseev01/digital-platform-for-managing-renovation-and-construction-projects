package com.supikashi.diplom

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.supikashi.diplom.app.navigation.AppNavigation
import com.supikashi.diplom.app.navigation.PasswordResetLinks
import com.supikashi.diplom.core.designsystem.DiplomTheme

@Composable
fun App(passwordResetLinks: PasswordResetLinks) {
    DiplomTheme {
        Surface(Modifier.fillMaxSize()) {
            AppNavigation(passwordResetLinks)
        }
    }
}
