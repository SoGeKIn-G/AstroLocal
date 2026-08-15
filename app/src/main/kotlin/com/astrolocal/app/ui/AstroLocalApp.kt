package com.astrolocal.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.astrolocal.app.ui.auth.AuthScreen
import com.astrolocal.app.ui.chat.ChatScreen
import com.astrolocal.app.ui.dasha.DashaScreen
import com.astrolocal.app.ui.home.HomeScreen
import com.astrolocal.app.ui.kundli.KundliScreen
import com.astrolocal.app.ui.matching.MatchingScreen
import com.astrolocal.app.ui.profile.ProfileEditScreen
import com.astrolocal.app.ui.settings.ModelScreen
import com.astrolocal.app.ui.settings.SettingsScreen
import com.astrolocal.app.ui.theme.AstroColors

private const val ROUTE_AUTH = "auth"
private const val ROUTE_PROFILE_EDIT = "profile/edit"
private const val ROUTE_MODEL = "model"

/** Bottom-bar destinations. Glyphs rather than icons keeps the celestial identity. */
private enum class Destination(val route: String, val label: String, val glyph: String) {
    HOME("home", "Today", "✦"),
    KUNDLI("kundli", "Kundli", "◈"),
    CHAT("chat", "Ask AI", "✧"),
    DASHA("dasha", "Dasha", "◐"),
    MATCH("match", "Match", "♡"),
    SETTINGS("settings", "Settings", "⚙"),
}

@Composable
fun AstroLocalApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = currentDestination?.route

    // Auth and the profile editor are full-screen tasks, so the bar steps out of the way.
    val showBottomBar = currentRoute != ROUTE_AUTH && currentRoute != ROUTE_PROFILE_EDIT

    Scaffold(
        containerColor = AstroColors.Base,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = AstroColors.Surface) {
                    Destination.entries.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == destination.route
                        } == true

                        // A small pop on the selected glyph makes tab changes feel physical
                        // rather than instantaneous.
                        val scale by animateFloatAsState(
                            targetValue = if (selected) 1.18f else 1f,
                            label = "tabScale",
                        )

                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    // Anchored to Home rather than the graph's start
                                    // destination: the start destination is the auth screen,
                                    // and it is popped inclusively once signed in — so
                                    // findStartDestination() would point at a route no longer
                                    // on the back stack and tab state would never restore.
                                    popUpTo(Destination.HOME.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Text(
                                    destination.glyph,
                                    fontSize = 19.sp,
                                    modifier = Modifier.scale(scale),
                                )
                            },
                            label = { Text(destination.label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AstroColors.GoldSoft,
                                selectedTextColor = AstroColors.GoldSoft,
                                indicatorColor = AstroColors.SurfaceGlass,
                                unselectedIconColor = AstroColors.Muted,
                                unselectedTextColor = AstroColors.Muted,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
        ) {
            NavHost(
                navController = navController,
                startDestination = ROUTE_AUTH,
                enterTransition = { fadeIn(animationSpec = androidx.compose.animation.core.tween(220)) },
                exitTransition = { fadeOut(animationSpec = androidx.compose.animation.core.tween(160)) },
            ) {
                composable(ROUTE_AUTH) {
                    AuthScreen(
                        onAuthenticated = {
                            navController.navigate(Destination.HOME.route) {
                                popUpTo(ROUTE_AUTH) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Destination.HOME.route) {
                    HomeScreen(
                        onCreateProfile = { navController.navigate(ROUTE_PROFILE_EDIT) },
                        onOpenKundli = { navController.navigate(Destination.KUNDLI.route) },
                        onOpenChat = { navController.navigate(Destination.CHAT.route) },
                        onEditProfile = { id ->
                            navController.navigate("$ROUTE_PROFILE_EDIT?profileId=$id")
                        },
                    )
                }
                composable(Destination.KUNDLI.route) { KundliScreen() }
                composable(Destination.CHAT.route) { ChatScreen() }
                composable(Destination.DASHA.route) { DashaScreen() }
                composable(Destination.MATCH.route) { MatchingScreen() }
                composable(Destination.SETTINGS.route) {
                    SettingsScreen(
                        onEditProfile = { id ->
                            navController.navigate("$ROUTE_PROFILE_EDIT?profileId=$id")
                        },
                        onAddProfile = { navController.navigate(ROUTE_PROFILE_EDIT) },
                        onSignedOut = {
                            navController.navigate(ROUTE_AUTH) {
                                popUpTo(navController.graph.id) { inclusive = true }
                            }
                        },
                        onOpenModel = { navController.navigate(ROUTE_MODEL) },
                    )
                }
                composable("$ROUTE_PROFILE_EDIT?profileId={profileId}") {
                    ProfileEditScreen(onSaved = { navController.popBackStack() })
                }
                composable(ROUTE_MODEL) { ModelScreen() }
            }
        }
    }
}
