package com.itetsu.ma.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.itetsu.ma.core.util.installedVersion
import androidx.compose.ui.unit.dp
import com.itetsu.ma.ui.theme.LocalMaColors
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import com.itetsu.ma.R
import com.itetsu.ma.core.model.MaSettings
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.ui.components.MaPage

private enum class Page(val label: Int) {
    GENERAL(R.string.settings_general), DISPLAY(R.string.settings_display), IDLE(R.string.settings_idle),
    SOUND(R.string.settings_sound), THEME(R.string.settings_theme), LANGUAGE(R.string.settings_language),
    ABOUT(R.string.settings_about), EVIDENCE(R.string.about_evidence),
}

@Composable
fun SettingsScreen(app: AppContainer, settings: MaSettings, showStats: () -> Unit) {
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    var resetStage by rememberSaveable { mutableIntStateOf(0) }
    fun back() {
        page = when (page) {
            Page.DISPLAY, Page.IDLE -> Page.GENERAL
            Page.EVIDENCE -> Page.ABOUT
            else -> null
        }
    }
    BackHandler(enabled = page != null) { back() }
    when (page) {
        null -> MaPage(stringResource(R.string.settings_title)) {
            val colors = LocalMaColors.current
            val entries = listOf(
                Page.GENERAL to Icons.Outlined.Tune,
                Page.SOUND to Icons.AutoMirrored.Outlined.VolumeUp,
                Page.THEME to Icons.Outlined.Palette,
                Page.LANGUAGE to Icons.Outlined.Language,
                Page.ABOUT to Icons.Outlined.Info,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column {
                    for ((item, icon) in entries) {
                        SettingsRow(item.label, icon) { page = item }
                        HorizontalDivider(Modifier.padding(start = 60.dp, end = 16.dp), color = colors.border)
                    }
                    SettingsRow(R.string.settings_stats, Icons.Outlined.BarChart, showStats)
                }
            }
            TextButton(onClick = { resetStage = 1 }) { Text(stringResource(R.string.settings_reset_data)) }
            Text(stringResource(R.string.settings_version_value, installedVersion()),
                style = MaterialTheme.typography.labelMedium, color = colors.secondary)
        }
        Page.GENERAL -> GeneralScreen(app, settings, ::back, { page = Page.DISPLAY }, { page = Page.IDLE })
        Page.DISPLAY -> DisplayScreen(app, settings, ::back)
        Page.IDLE -> IdleScreen(app, settings, ::back)
        Page.SOUND -> SoundScreen(app, settings, ::back)
        Page.THEME -> ThemeScreen(app, settings, ::back)
        Page.LANGUAGE -> LanguageScreen(app, settings, ::back)
        Page.ABOUT -> AboutScreen(::back, { page = Page.EVIDENCE })
        Page.EVIDENCE -> EvidenceScreen(app.exercises, ::back)
    }
    if (resetStage != 0) {
        AlertDialog(
            onDismissRequest = { resetStage = 0 },
            title = { Text(stringResource(R.string.settings_reset_data)) },
            text = { Text(stringResource(if (resetStage == 1) R.string.settings_reset_data_body else R.string.settings_reset_data_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    if (resetStage == 1) resetStage = 2
                    else {
                        resetStage = 0
                        app.resetAll()
                    }
                }) { Text(stringResource(R.string.common_confirm)) }
            },
            dismissButton = { TextButton(onClick = { resetStage = 0 }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun SettingsRow(label: Int, icon: ImageVector, open: () -> Unit) {
    val colors = LocalMaColors.current
    Surface(onClick = open, color = colors.surface) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(shape = RoundedCornerShape(10.dp), color = colors.alt) {
                Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.accent)
                }
            }
            Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = colors.text)
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                modifier = Modifier.size(20.dp), tint = colors.secondary)
        }
    }
}

@Composable
internal fun SettingsBack(back: () -> Unit) {
    TextButton(onClick = back) { Text(stringResource(R.string.common_back)) }
}
