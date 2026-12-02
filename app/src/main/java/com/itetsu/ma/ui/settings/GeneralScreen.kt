package com.itetsu.ma.ui.settings

import android.os.Build
import android.app.ActivityManager
import android.provider.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itetsu.ma.R
import com.itetsu.ma.core.model.MaSettings
import com.itetsu.ma.core.util.notificationAllowed
import com.itetsu.ma.core.util.openSystemSetting
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.engine.AlarmScheduler
import com.itetsu.ma.ui.components.MaPage
import com.itetsu.ma.ui.schedule.MaSwitch

@Composable
fun GeneralScreen(app: AppContainer, settings: MaSettings, back: () -> Unit, display: () -> Unit, idle: () -> Unit) {
    val context = LocalContext.current
    var notifications by remember { mutableStateOf(context.notificationAllowed()) }
    var exact by remember { mutableStateOf(AlarmScheduler(context).exactAllowed) }
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val restrictions = context.getSystemService(ActivityManager::class.java)
    var restricted by remember { mutableStateOf(Build.VERSION.SDK_INT >= 28 && restrictions.isBackgroundRestricted) }
    val background by app.backgroundStatus.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notifications = context.notificationAllowed()
        exact = AlarmScheduler(context).exactAllowed
        overlay = Settings.canDrawOverlays(context)
        restricted = Build.VERSION.SDK_INT >= 28 && restrictions.isBackgroundRestricted
    }
    MaPage(stringResource(R.string.settings_general)) {
        SettingsBack(back)
        OutlinedButton(onClick = display) { Text(stringResource(R.string.settings_display)) }
        MaSwitch(stringResource(R.string.settings_start_on_open), settings.startSessionOnOpen) { v -> app.edit { it.copy(startSessionOnOpen = v) } }
        MaSwitch(stringResource(R.string.settings_keep_screen_on), settings.keepScreenOn) { v -> app.edit { it.copy(keepScreenOn = v) } }
        OutlinedButton(onClick = idle) { Text(stringResource(R.string.settings_idle)) }
        Text(stringResource(R.string.settings_notifications), style = MaterialTheme.typography.titleMedium)
        MaSwitch(stringResource(R.string.settings_notif_enabled), settings.notifications) { v -> app.edit { it.copy(notifications = v) } }
        Text(stringResource(if (notifications) R.string.permissions_granted else R.string.permissions_ungranted))
        TextButton(onClick = { context.openSystemSetting(Settings.ACTION_APP_NOTIFICATION_SETTINGS) }) {
            Text(stringResource(R.string.settings_grant))
        }
        Text(stringResource(R.string.settings_background_check), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.settings_background_gap, background.longestTickGapMs.toString(), background.alarmDeliveries.toString()))
        background.lastAlarmDelayMs?.let {
            Text(stringResource(R.string.settings_background_alarm_delay, it.toString()))
        }
        if (background.overlayAttached != null) Text(stringResource(
            R.string.settings_background_delivery,
            stringResource(if (background.overlayAttached == true) R.string.common_on else R.string.common_off),
            stringResource(if (background.reminderPosted == true) R.string.common_on else R.string.common_off),
        ))
        Text(stringResource(R.string.onboarding_permission_overlay) + " · " +
            stringResource(if (overlay) R.string.permissions_granted else R.string.permissions_ungranted))
        if (!overlay) TextButton(onClick = { context.openSystemSetting(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true) }) {
            Text(stringResource(R.string.settings_grant))
        }
        if (restricted) {
            Text(stringResource(R.string.settings_background_restricted))
            TextButton(onClick = { context.openSystemSetting(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, true) }) {
                Text(stringResource(R.string.settings_title))
            }
        }
        if (Build.VERSION.SDK_INT >= 31) {
            Text(stringResource(R.string.settings_exact_alarm) + " · " +
                stringResource(if (exact) R.string.permissions_granted else R.string.permissions_ungranted))
            if (!exact) TextButton(onClick = { context.openSystemSetting(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, true) }) {
                Text(stringResource(R.string.settings_grant))
            }
        }
    }
}
