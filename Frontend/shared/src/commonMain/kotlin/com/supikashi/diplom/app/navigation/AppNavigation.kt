package com.supikashi.diplom.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.supikashi.diplom.app.session.SessionCheckingScreen
import com.supikashi.diplom.app.session.SessionState
import com.supikashi.diplom.app.session.SessionUnavailableScreen
import com.supikashi.diplom.app.session.SessionViewModel
import com.supikashi.diplom.feature.auth.presentation.LoginScreen
import com.supikashi.diplom.feature.auth.presentation.RecoveryScreen
import com.supikashi.diplom.feature.auth.presentation.RegisterScreen
import com.supikashi.diplom.feature.diagnostics.presentation.DiagnosticsRoute
import com.supikashi.diplom.feature.home.presentation.HomeScreen
import com.supikashi.diplom.feature.showcase.presentation.ShowcaseScreen
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.koin.compose.viewmodel.koinViewModel

private val navigationStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(AppRoute.Showcase::class, AppRoute.Showcase.serializer())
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
        SessionState.Checking -> SessionCheckingScreen()
        SessionState.Unavailable -> SessionUnavailableScreen(onRetry = viewModel::checkSession)
        SessionState.Guest -> SessionNavigation(AppRoute.Login, viewModel)
        SessionState.Active -> SessionNavigation(AppRoute.Home, viewModel)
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
            entry<AppRoute.Register> { RegisterScreen(onBack = goBack, onDemoRegister = session::startDemoSession) }
            entry<AppRoute.Recovery> { RecoveryScreen(onBack = goBack) }
            entry<AppRoute.Diagnostics> { DiagnosticsRoute(onBack = goBack, onShowcase = { open(AppRoute.Showcase) }) }
            entry<AppRoute.Showcase> { ShowcaseScreen(onBack = goBack) }
        },
    )
}
