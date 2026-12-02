package com.itetsu.ma.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.itetsu.ma.R
import com.itetsu.ma.core.format.DurationFormat
import com.itetsu.ma.core.model.*
import com.itetsu.ma.core.util.currentLocale
import com.itetsu.ma.core.util.openSystemSetting
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.engine.hasUsageAccess
import com.itetsu.ma.ui.components.MaPage
import com.itetsu.ma.ui.schedule.MaSwitch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val recommended = setOf(
    "com.amazon.kindle", "com.google.android.apps.books", "com.flyersoft.moonreader",
    "com.google.android.youtube", "com.netflix.mediaclient", "tv.danmaku.bili",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdleScreen(app: AppContainer, settings: MaSettings, back: () -> Unit) {
    val context = LocalContext.current
    val locale = currentLocale()
    var allowed by remember { mutableStateOf(hasUsageAccess(context)) }
    var showApps by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = hasUsageAccess(context) }
    val packages by produceState(emptyList(), showApps) {
        if (showApps) value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .distinctBy { it.activityInfo.packageName }.filterNot { it.activityInfo.packageName == context.packageName }
                .sortedWith(compareBy({ it.activityInfo.packageName !in recommended }, { it.loadLabel(pm).toString() }))
        }
    }
    MaPage(stringResource(R.string.settings_idle)) {
        SettingsBack(back)
        MaSwitch(stringResource(R.string.settings_idle), settings.idlePauseEnabled) { v -> app.edit { it.copy(idlePauseEnabled = v) } }
        Text(stringResource(R.string.settings_idle_body))
        MaSwitch(stringResource(R.string.settings_idle_other_apps), settings.idlePauseInOtherApps,
            enabled = settings.idlePauseEnabled) { v -> app.edit { it.copy(idlePauseInOtherApps = v) } }
        if (!allowed && settings.idlePauseInOtherApps) {
            Text(stringResource(R.string.settings_idle_restricted))
            TextButton(onClick = { context.openSystemSetting(Settings.ACTION_USAGE_ACCESS_SETTINGS) }) { Text(stringResource(R.string.settings_grant)) }
        }
        Text(stringResource(R.string.settings_idle_threshold))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (threshold in SettingsValidator.idleThresholds) {
                FilterChip(settings.idleThresholdSec == threshold, { app.edit { it.copy(idleThresholdSec = threshold) } },
                    { Text(DurationFormat.localized(threshold, locale)) })
            }
        }
        OutlinedButton(onClick = { showApps = !showApps }) { Text(stringResource(R.string.settings_content_apps)) }
        if (showApps) {
            Text(stringResource(R.string.settings_content_apps_body))
            for (candidate in packages) {
                val pkg = candidate.activityInfo.packageName
                val label = remember(candidate) { candidate.loadLabel(context.packageManager).toString() }
                val icon = remember(candidate) { candidate.loadIcon(context.packageManager).toBitmap(48, 48).asImageBitmap() }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(icon, null, Modifier.size(24.dp))
                    MaSwitch(label + if (pkg in recommended) " · " + stringResource(R.string.settings_recommended) else "",
                        pkg in settings.contentApps) { checked ->
                        app.edit { it.copy(contentApps = if (checked) it.contentApps + pkg else it.contentApps - pkg) }
                    }
                }
            }
        }
    }
}
