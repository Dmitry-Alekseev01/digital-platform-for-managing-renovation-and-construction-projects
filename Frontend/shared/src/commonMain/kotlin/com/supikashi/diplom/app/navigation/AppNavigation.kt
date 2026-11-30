package com.supikashi.diplom.app.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.supikashi.diplom.feature.diagnostics.presentation.DiagnosticsRoute
import com.supikashi.diplom.feature.home.presentation.HomeScreen
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

private val navigationStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(AppRoute.Home::class, AppRoute.Home.serializer())
            subclass(AppRoute.Diagnostics::class, AppRoute.Diagnostics.serializer())
        }
    }
}

@Composable
internal fun AppNavigation() {
    val backStack = rememberNavBackStack(navigationStateConfiguration, AppRoute.Home)
    val goBack: () -> Unit = {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }
    NavDisplay(
        backStack = backStack,
        onBack = goBack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<AppRoute.Home> {
                HomeScreen(onOpenDiagnostics = {
                    if (backStack.lastOrNull() != AppRoute.Diagnostics) {
                        backStack.add(AppRoute.Diagnostics)
                    }
                })
            }
            entry<AppRoute.Diagnostics> { DiagnosticsRoute(onBack = goBack) }
        },
    )
}
