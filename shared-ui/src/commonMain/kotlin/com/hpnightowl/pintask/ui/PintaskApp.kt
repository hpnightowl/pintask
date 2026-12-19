package com.hpnightowl.pintask.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.hpnightowl.pintask.ui.screen.EditorScreen
import com.hpnightowl.pintask.ui.screen.HabitStyleHomeRoute
import com.hpnightowl.pintask.ui.screen.HomeRoute
import com.hpnightowl.pintask.ui.screen.SettingsScreen
import com.hpnightowl.pintask.ui.screen.WaterPlatformSections
import com.hpnightowl.pintask.ui.screen.WaterScreen
import com.hpnightowl.pintask.ui.theme.PintaskTheme
import com.hpnightowl.pintask.viewmodel.ThemeViewModel
import kotlinx.serialization.Serializable

@Serializable
internal data object HomeDestination

/** [listId] is null for a new list. */
@Serializable
internal data class EditorDestination(val listId: String? = null)

@Serializable
internal data object SettingsDestination

@Serializable
internal data object WaterDestination

/** Resolves the stored theme preference ("system", "light" or "dark") against the system. */
@Composable
fun rememberIsDarkTheme(themeMode: String): Boolean = when (themeMode) {
    "dark" -> true
    "light" -> false
    else -> isSystemInDarkTheme()
}

/**
 * The whole app: theme plus Home → Editor / Settings navigation. Expects [LocalAppServices] to
 * be provided by the caller.
 *
 * @param settingsSections platform-only Settings sections, placed between Appearance and Support.
 * @param waterSections platform-only Water settings (reminders, notifications), placed last.
 * @param onDarkThemeChanged lets a platform restyle its own chrome (Android's system bars).
 */
@Composable
fun PintaskApp(
    versionName: String,
    settingsSections: @Composable ColumnScope.() -> Unit = {},
    waterSections: WaterPlatformSections = { _, _ -> },
    onDarkThemeChanged: (Boolean) -> Unit = {},
) {
    val services = LocalAppServices.current
    val themeViewModel: ThemeViewModel = viewModel { ThemeViewModel(services.taskRepository) }
    val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by themeViewModel.dynamicColor.collectAsStateWithLifecycle()
    val homeLayoutV2 by themeViewModel.homeLayoutV2.collectAsStateWithLifecycle()
    val isDark = rememberIsDarkTheme(themeMode)

    val currentOnDarkThemeChanged by rememberUpdatedState(onDarkThemeChanged)
    LaunchedEffect(isDark) { currentOnDarkThemeChanged(isDark) }

    PintaskTheme(darkTheme = isDark, dynamicColor = dynamicColor) {
        val navController = rememberNavController()

        NavHost(navController = navController, startDestination = HomeDestination) {
            composable<HomeDestination> {
                if (homeLayoutV2) {
                    HabitStyleHomeRoute(
                        onNavigateToEditor = { listId -> navController.navigate(EditorDestination(listId)) },
                        onNavigateToSettings = { navController.navigate(SettingsDestination) },
                        onNavigateToWater = { navController.navigate(WaterDestination) }
                    )
                } else {
                    HomeRoute(
                        onNavigateToEditor = { listId -> navController.navigate(EditorDestination(listId)) },
                        onNavigateToSettings = { navController.navigate(SettingsDestination) },
                        onNavigateToWater = { navController.navigate(WaterDestination) }
                    )
                }
            }
            composable<EditorDestination> { entry ->
                EditorScreen(
                    listId = entry.toRoute<EditorDestination>().listId,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable<SettingsDestination> {
                SettingsScreen(
                    versionName = versionName,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenWater = { navController.navigate(WaterDestination) },
                    platformSections = settingsSections
                )
            }
            composable<WaterDestination> {
                WaterScreen(
                    onNavigateBack = { navController.popBackStack() },
                    platformSections = waterSections
                )
            }
        }
    }
}
