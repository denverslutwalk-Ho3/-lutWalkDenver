package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable data object Home : AppRoute
    @Serializable data object About : AppRoute
    @Serializable data object Care : AppRoute
    @Serializable data object Community : AppRoute
    @Serializable data object Bulletin : AppRoute
    @Serializable data class BulletinThread(val postId: String) : AppRoute
    @Serializable data object Agreement : AppRoute
    @Serializable data object Calendar : AppRoute
    @Serializable data object Chat : AppRoute
    @Serializable data object AiChat : AppRoute
    @Serializable data object Archive : AppRoute
    @Serializable data object Shop : AppRoute
    @Serializable data object Donate : AppRoute
    @Serializable data object Login : AppRoute
    @Serializable data object AdminLogin : AppRoute
    @Serializable data object Admin : AppRoute
    @Serializable data object Privacy : AppRoute
    @Serializable data object Terms : AppRoute
    @Serializable data object Accessibility : AppRoute
}
