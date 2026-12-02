package com.itetsu.ma.ui.settings

import android.provider.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.itetsu.ma.R
import com.itetsu.ma.core.model.MaSettings
import com.itetsu.ma.core.model.DisplayMode
import com.itetsu.ma.core.util.openSystemSetting
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.ui.components.MaCard
import com.itetsu.ma.ui.components.MaPage

@Composable
fun DisplayScreen(app: AppContainer, settings: MaSettings, back: () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = Settings.canDrawOverlays(context) }
    MaPage(stringResource(R.string.settings_display)) {
        SettingsBack(back)
        for ((mode, name, description) in listOf(
            Triple(DisplayMode.WINDOW, R.string.settings_display_window, R.string.settings_display_window_body),
            Triple(DisplayMode.FULLSCREEN, R.string.settings_display_fullscreen, R.string.settings_display_fullscreen_body),
        )) MaCard {
            FilterChip(settings.displayMode == mode, { app.edit { it.copy(displayMode = mode) } }, { Text(stringResource(name)) })
            Text(stringResource(description))
        }
        Text(stringResource(R.string.settings_display_note_android))
        Text(stringResource(if (allowed) R.string.permissions_granted else R.string.permissions_ungranted))
        TextButton(onClick = { context.openSystemSetting(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true) }) {
            Text(stringResource(R.string.settings_grant))
        }
    }
}
