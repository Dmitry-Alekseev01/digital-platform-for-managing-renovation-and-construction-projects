package com.supikashi.diplom

import androidx.compose.runtime.Composable
import com.supikashi.diplom.app.navigation.AppNavigation
import com.supikashi.diplom.core.designsystem.DiplomTheme

@Composable
fun App() {
    DiplomTheme {
        AppNavigation()
    }
}
