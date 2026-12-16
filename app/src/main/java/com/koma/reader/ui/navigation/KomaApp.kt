package com.koma.reader.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.koma.reader.data.local.AuthStore
import com.koma.reader.ui.reader.ReaderScreen
import com.koma.reader.ui.screens.detail.SeriesDetailScreen
import com.koma.reader.ui.screens.downloads.DownloadsScreen
import com.koma.reader.ui.screens.home.HomeScreen
import com.koma.reader.ui.screens.library.LibraryScreen
import com.koma.reader.ui.screens.login.LoginScreen
import com.koma.reader.ui.screens.search.SearchScreen
import com.koma.reader.ui.screens.settings.SettingsScreen

private enum class TopDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    LIBRARY("library", "Libraries", Icons.AutoMirrored.Rounded.LibraryBooks),
    DOWNLOADS("downloads", "Downloads", Icons.Rounded.Download),
    SEARCH("search", "Search", Icons.Rounded.Search)
}

@Composable
fun KomaApp(
    authStore: AuthStore,
    registerVolumeHandler: (((Boolean) -> Boolean)?) -> Unit
) {
    val session by authStore.session.collectAsState()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val startDestination = if (session.isAuthenticated) TopDestination.HOME.route else "login"
    val showTopLevelNav = currentRoute in TopDestination.entries.map { it.route }

    val openSeries: (Int) -> Unit = { seriesId ->
        navController.navigate("series/$seriesId")
    }
    val openReader: (Int, Int) -> Unit = { seriesId, chapterId ->
        navController.navigate("reader/$seriesId/$chapterId")
    }

    val navContent: @Composable () -> Unit = {
        NavHost(
            navController = navController,
            startDestination = startDestination
        ) {
            composable("login") {
                LoginScreen(
                    onLoggedIn = {
                        navController.navigate(TopDestination.HOME.route) {
                            popUpTo("login") { inclusive = true }
                        }
                    }
                )
            }

            composable(TopDestination.HOME.route) {
                HomeScreen(
                    onSeriesClick = openSeries,
                    onSettingsClick = { navController.navigate("settings") }
                )
            }

            composable(TopDestination.LIBRARY.route) {
                LibraryScreen(
                    onSeriesClick = openSeries,
                    onOpenReader = openReader
                )
            }

            composable(TopDestination.DOWNLOADS.route) {
                DownloadsScreen(onSeriesClick = openSeries)
            }

            composable(TopDestination.SEARCH.route) {
                SearchScreen(onSeriesClick = openSeries)
            }

            composable(
                route = "series/{seriesId}",
                arguments = listOf(navArgument("seriesId") { type = NavType.IntType })
            ) { entry ->
                val seriesId = entry.arguments?.getInt("seriesId") ?: 0
                SeriesDetailScreen(
                    seriesId = seriesId,
                    onBack = { navController.popBackStack() },
                    onOpenReader = openReader
                )
            }

            composable(
                route = "reader/{seriesId}/{chapterId}",
                arguments = listOf(
                    navArgument("seriesId") { type = NavType.IntType },
                    navArgument("chapterId") { type = NavType.IntType }
                )
            ) {
                ReaderScreen(
                    onBack = { navController.popBackStack() },
                    registerVolumeHandler = registerVolumeHandler
                )
            }

            composable("settings") {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onLoggedOut = {
                        navController.navigate("login") {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
        }
    }

    if (showTopLevelNav) {
        NavigationSuiteScaffold(
            navigationSuiteItems = {
                TopDestination.entries.forEach { dest ->
                    item(
                        selected = currentRoute == dest.route,
                        onClick = {
                            if (currentRoute != dest.route) {
                                navController.navigate(dest.route) {
                                    popUpTo(TopDestination.HOME.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) }
                    )
                }
            }
        ) {
            navContent()
        }
    } else {
        navContent()
    }
}
