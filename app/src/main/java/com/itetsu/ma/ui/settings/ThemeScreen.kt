package com.itetsu.ma.ui.settings

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.itetsu.ma.R
import com.itetsu.ma.core.model.*
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.ui.components.MaCard
import com.itetsu.ma.ui.components.MaPage
import com.itetsu.ma.ui.schedule.MaSwitch
import com.itetsu.ma.ui.theme.MaTheme

@Composable
fun ThemeScreen(app: AppContainer, settings: MaSettings, back: () -> Unit) {
    MaPage(stringResource(R.string.settings_theme)) {
        SettingsBack(back)
        for ((mode, title) in listOf(
            ThemeMode.PAPER to R.string.settings_theme_paper,
            ThemeMode.SUMI to R.string.settings_theme_sumi,
            ThemeMode.SYSTEM to R.string.settings_theme_system,
        )) {
            MaTheme(mode) {
                MaCard {
                    FilterChip(settings.theme == mode, { app.edit { it.copy(theme = mode) } },
                        { Text(stringResource(title)) })
                }
            }
        }
        MaSwitch(stringResource(R.string.settings_reduce_motion), settings.reduceMotion) { value ->
            app.edit { it.copy(reduceMotion = value) }
        }
    }
}
