package com.itetsu.ma.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import com.itetsu.ma.R
import com.itetsu.ma.engine.SessionService
import com.itetsu.ma.ma
import com.itetsu.ma.ui.home.HomeScreen
import com.itetsu.ma.ui.components.maNavigationIcons
import com.itetsu.ma.ui.onboarding.OnboardingScreen
import com.itetsu.ma.ui.schedule.ScheduleScreen
import com.itetsu.ma.ui.settings.SettingsScreen
import com.itetsu.ma.ui.stats.StatsScreen
import com.itetsu.ma.ui.stats.rememberStats

@Composable
fun AppNav() {
    val context = LocalContext.current
    val app = context.ma
    val state by app.engine.state.collectAsStateWithLifecycle()
    val settings by app.settings.collectAsStateWithLifecycle()
    var startAfterSetup by rememberSaveable { mutableStateOf(false) }
    if (!settings.onboardingComplete) {
        OnboardingScreen(settings.locale, { locale -> app.edit { it.copy(locale = locale) } }) {
            startAfterSetup = true
            app.edit { it.copy(onboardingComplete = true) }
        }
        return
    }
    LaunchedEffect(startAfterSetup) {
        if (startAfterSetup) {
            SessionService.ensure(context, true)
            startAfterSetup = false
        }
    }
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    val tabs = listOf("home" to R.string.home_title, "schedule" to R.string.schedule_title,
        "stats" to R.string.stats_title, "settings" to R.string.settings_title)
    Scaffold(bottomBar = {
        NavigationBar {
            tabs.forEachIndexed { index, (route, label) ->
                NavigationBarItem(
                    selected = current?.destination?.route == route,
                    onClick = {
                        nav.navigate(route) {
                            popUpTo("home") { saveState = true }
                            restoreState = true
                            launchSingleTop = true
                        }
                    },
                    icon = { Icon(maNavigationIcons[index], contentDescription = null) },
                    label = { Text(stringResource(label)) },
                )
            }
        }
    }) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(app, settings, state) }
            composable("schedule") { ScheduleScreen(app, settings, state) }
            composable("stats") { StatsScreen(rememberStats(app)) }
            composable("settings") { SettingsScreen(app, settings) {
                nav.navigate("stats") { launchSingleTop = true }
            } }
        }
    }
}
