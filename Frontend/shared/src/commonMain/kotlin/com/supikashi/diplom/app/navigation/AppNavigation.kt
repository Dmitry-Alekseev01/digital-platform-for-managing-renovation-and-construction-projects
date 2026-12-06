package com.supikashi.diplom.app.navigation

import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultTransitionSpec
import com.supikashi.diplom.app.di.AuthServerSettings
import com.supikashi.diplom.app.session.SessionCheckingScreen
import com.supikashi.diplom.app.session.LoginAccessNotice
import com.supikashi.diplom.app.session.SessionViewModel
import com.supikashi.diplom.development.MockRecoveryInboxRoute
import com.supikashi.diplom.feature.auth.domain.SessionState
import com.supikashi.diplom.feature.auth.presentation.LoginRoute
import com.supikashi.diplom.feature.auth.presentation.RecoveryRoute
import com.supikashi.diplom.feature.auth.presentation.ResetPasswordRoute
import com.supikashi.diplom.feature.auth.presentation.RegisterRoute
import com.supikashi.diplom.feature.diagnostics.presentation.DiagnosticsRoute
import com.supikashi.diplom.feature.home.presentation.HomeScreen
import com.supikashi.diplom.feature.showcase.presentation.ShowcaseScreen
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.logout_failed
import com.supikashi.diplom.resources.saved_login_unavailable
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun AppNavigation(
    passwordResetLinks: PasswordResetLinks,
    viewModel: SessionViewModel = koinViewModel(),
    serverSettings: AuthServerSettings = koinInject(),
) {
    val isMock = !serverSettings.active.useReal
    val session by viewModel.state.collectAsStateWithLifecycle()
    val backStack = remember(session) {
        val root = when (session) {
            SessionState.Checking -> AppRoute.Checking
            SessionState.Guest -> AppRoute.Login
            SessionState.Unavailable -> AppRoute.SessionUnavailable
            SessionState.LogoutFailed -> AppRoute.LogoutFailed
            is SessionState.Active -> AppRoute.Home
        }
        mutableStateListOf<NavKey>(root)
    }

    val resetLink = passwordResetLinks.active.collectAsStateWithLifecycle().value
        .takeIf { isMock && (session == SessionState.Guest || session is SessionState.Active) }

    fun open(route: AppRoute) {
        if (backStack.lastOrNull() != route) backStack.add(route)
    }

    val goBack: () -> Unit = {
        if (resetLink != null) {
            passwordResetLinks.close(resetLink)
        } else if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }
    fun returnToRoot() {
        while (backStack.size > 1) backStack.removeLastOrNull()
    }

    NavDisplay(
        backStack = if (resetLink != null) backStack + resetLink else backStack,
        onBack = goBack,
        transitionSpec = {
            if (initialState.entries.lastOrNull()?.contentKey == AppRoute.Checking.toString()) {
                fadeIn(tween(220)) togetherWith ExitTransition.None
            } else {
                defaultTransitionSpec<NavKey>().invoke(this)
            }
        },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<AppRoute.Checking> { SessionCheckingScreen() }
            entry<AppRoute.Home> {
                HomeScreen(
                    displayName = (session as? SessionState.Active)?.user?.displayName.orEmpty(),
                    onLogout = viewModel::logout,
                    onOpenDiagnostics = { open(AppRoute.Diagnostics) },
                )
            }
            entry<AppRoute.SessionUnavailable> {
                LoginAccessNotice(
                    message = Res.string.saved_login_unavailable,
                    onRetry = viewModel::checkSession,
                    onSignInAgain = viewModel::logout,
                )
            }
            entry<AppRoute.LogoutFailed> {
                LoginAccessNotice(
                    message = Res.string.logout_failed,
                    onRetry = viewModel::logout,
                )
            }
            entry<AppRoute.Login> {
                LoginRoute(
                    onRegister = { open(AppRoute.Register) },
                    onRecover = if (isMock) ({ open(AppRoute.Recovery) }) else null,
                    onOpenDiagnostics = { open(AppRoute.Diagnostics) },
                )
            }
            entry<AppRoute.Register> { RegisterRoute(onBack = goBack) }
            entry<AppRoute.Recovery> { RecoveryRoute(onBack = goBack, onDone = goBack) }
            entry<PasswordResetLink> { link ->
                ResetPasswordRoute(
                    token = link.token,
                    onBack = { passwordResetLinks.close(link) },
                    onRequestNew = {
                        if (passwordResetLinks.close(link)) {
                            returnToRoot()
                            open(AppRoute.Recovery)
                        }
                    },
                    onComplete = {
                        if (passwordResetLinks.close(link)) returnToRoot()
                    },
                )
            }
            entry<AppRoute.Diagnostics> {
                DiagnosticsRoute(
                    onBack = goBack,
                    onShowcase = { open(AppRoute.Showcase) },
                    onOpenMockInbox = if (isMock) ({ open(AppRoute.MockInbox) }) else null,
                )
            }
            entry<AppRoute.MockInbox> {
                MockRecoveryInboxRoute(onBack = goBack, onOpenLink = passwordResetLinks::open)
            }
            entry<AppRoute.Showcase> { ShowcaseScreen(onBack = goBack) }
        },
    )
}
