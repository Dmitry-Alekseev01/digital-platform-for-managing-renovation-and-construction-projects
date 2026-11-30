package com.supikashi.diplom.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.supikashi.diplom.app.session.SessionState
import com.supikashi.diplom.app.session.SessionViewModel
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.supikashi.diplom.feature.auth.presentation.AuthDestinationScreen
import com.supikashi.diplom.feature.auth.presentation.LoginScreen
import com.supikashi.diplom.resources.*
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
            subclass(AppRoute.Login::class, AppRoute.Login.serializer())
            subclass(AppRoute.Register::class, AppRoute.Register.serializer())
            subclass(AppRoute.Recovery::class, AppRoute.Recovery.serializer())
        }
    }
}

@Composable
internal fun AppNavigation(viewModel: SessionViewModel = koinViewModel()) {
    val session by viewModel.state.collectAsStateWithLifecycle()
    when (session) {
        SessionState.Checking -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        SessionState.Unavailable -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            TextButton(onClick = viewModel::checkSession) { Text(stringResource(Res.string.retry_session)) }
        }
        SessionState.Guest -> key(AppRoute.Login) { SessionNavigation(AppRoute.Login, viewModel) }
        SessionState.Active -> key(AppRoute.Home) { SessionNavigation(AppRoute.Home, viewModel) }
    }
}

@Composable
private fun SessionNavigation(root: AppRoute, session: SessionViewModel) {
    val backStack = rememberNavBackStack(navigationStateConfiguration, root)
    fun open(route: AppRoute) {
        if (backStack.lastOrNull() != route) backStack.add(route)
    }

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
                HomeScreen(
                    onLogout = session::logout,
                    onOpenDiagnostics = { open(AppRoute.Diagnostics) },
                )
            }
            entry<AppRoute.Login> {
                LoginScreen(
                    onRegister = { open(AppRoute.Register) },
                    onRecover = { open(AppRoute.Recovery) },
                    onDemoLogin = session::startDemoSession,
                    onOpenDiagnostics = { open(AppRoute.Diagnostics) },
                )
            }
            entry<AppRoute.Register> {
                AuthDestinationScreen(Res.string.register_title, goBack) {
                    TextButton(onClick = session::startDemoSession) { Text(stringResource(Res.string.demo_register)) }
                }
            }
            entry<AppRoute.Recovery> { AuthDestinationScreen(Res.string.recovery_title, goBack) }
            entry<AppRoute.Diagnostics> { DiagnosticsRoute(onBack = goBack) }
        },
    )
}
