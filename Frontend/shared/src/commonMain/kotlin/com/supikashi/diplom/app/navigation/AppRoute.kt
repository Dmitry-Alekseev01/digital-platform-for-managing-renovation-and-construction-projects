package com.supikashi.diplom.app.navigation

import androidx.navigation3.runtime.NavKey

internal sealed interface AppRoute : NavKey {
    data object Checking : AppRoute

    data object SessionUnavailable : AppRoute

    data object LogoutFailed : AppRoute

    data object Home : AppRoute

    data object Diagnostics : AppRoute

    data object MockInbox : AppRoute

    data object Showcase : AppRoute

    data object Login : AppRoute

    data object Register : AppRoute

    data object Recovery : AppRoute
}
