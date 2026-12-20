package com.tracebackvisualizer.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tracebackvisualizer.presentation.components.TopDestination
import com.tracebackvisualizer.presentation.history.HistoryScreen
import com.tracebackvisualizer.presentation.home.HomeScreen
import com.tracebackvisualizer.presentation.input.InputScreen
import com.tracebackvisualizer.presentation.onboarding.OnboardingScreen
import com.tracebackvisualizer.presentation.settings.SettingsScreen
import com.tracebackvisualizer.presentation.story.StoryScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val INPUT = "input?example={example}"
    const val STORY = "story/{recordId}"
    const val HISTORY = "history"
    const val SETTINGS = "settings"

    fun input(exampleId: String? = null): String =
        if (exampleId.isNullOrBlank()) "input" else "input?example=$exampleId"

    fun story(recordId: Long? = null): String = "story/${recordId ?: -1L}"
}

@Composable
fun TraceBackNavHost(
    startOnboarding: Boolean,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = if (startOnboarding) Routes.ONBOARDING else Routes.HOME,
        modifier = modifier,
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                onNewAnalysis = { navController.navigate(Routes.input()) },
                onOpenExample = { exampleId -> navController.navigate(Routes.input(exampleId)) },
                onOpenAnalysis = { id -> navController.navigate(Routes.story(id)) },
                onOpenHistory = { navigateTopLevel(navController, TopDestination.HISTORY) },
                onOpenSettings = { navigateTopLevel(navController, TopDestination.SETTINGS) },
                onNavigate = { navigateTopLevel(navController, it) },
            )
        }

        composable(
            route = Routes.INPUT,
            arguments = listOf(
                navArgument("example") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            InputScreen(
                onBack = { navController.popBackStack() },
                onAnalyzed = { navController.navigate(Routes.story()) },
            )
        }

        composable(
            route = Routes.STORY,
            arguments = listOf(
                navArgument("recordId") { type = NavType.StringType; defaultValue = "-1" },
            ),
        ) {
            StoryScreen(
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Routes.HOME) { launchSingleTop = true }
                    }
                },
                onDone = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.HISTORY) {
            HistoryScreen(
                onOpenAnalysis = { id -> navController.navigate(Routes.story(id)) },
                onNavigate = { navigateTopLevel(navController, it) },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onNavigate = { navigateTopLevel(navController, it) },
            )
        }
    }
}

/**
 * Bottom-bar navigation keeps a single copy of each top-level destination and
 * returns to Home rather than stacking tabs indefinitely.
 */
private fun navigateTopLevel(navController: NavHostController, destination: TopDestination) {
    navController.navigate(destination.route) {
        popUpTo(Routes.HOME) {
            saveState = true
            inclusive = false
        }
        launchSingleTop = true
        restoreState = true
    }
}
