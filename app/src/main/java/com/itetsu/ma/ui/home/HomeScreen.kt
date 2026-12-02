package com.itetsu.ma.ui.home

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.itetsu.ma.R
import com.itetsu.ma.core.format.DurationFormat
import com.itetsu.ma.core.model.*
import com.itetsu.ma.core.util.currentLocale
import com.itetsu.ma.core.util.notificationAllowed
import com.itetsu.ma.data.AppContainer
import androidx.lifecycle.viewmodel.compose.viewModel
import com.itetsu.ma.ui.components.*
import com.itetsu.ma.ui.theme.LocalMaColors
import com.itetsu.ma.ui.stats.DailyStats
import com.itetsu.ma.ui.stats.rememberStats

@Composable
fun HomeScreen(app: AppContainer, settings: MaSettings, state: EngineState) {
    val model = viewModel { HomeViewModel(app) }
    val context = LocalContext.current
    val locale = currentLocale()
    val colors = LocalMaColors.current
    val kind = BreakKind.entries.filter { settings.schedule(it).enabled }.minByOrNull(state::remaining)
    val idle = state.session == SessionState.PAUSED_IDLE
    val strict = BreakKind.entries.any { settings.schedule(it).let { plan -> plan.enabled && plan.strict } }
    val stats = rememberStats(app)
    var explain by remember { mutableStateOf(false) }
    var showStop by remember { mutableStateOf(false) }
    var notificationAllowed by remember { mutableStateOf(context.notificationAllowed()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { notificationAllowed = context.notificationAllowed() }
    LaunchedEffect(app) {
        app.engine.welcomeBack.collect { Toast.makeText(context, R.string.home_welcome_back, Toast.LENGTH_SHORT).show() }
    }
    MaPage(stringResource(R.string.app_name)) {
        if (!notificationAllowed && !settings.dismissedNotificationBanner) {
            MaCard {
                Text(stringResource(R.string.home_notif_banner))
                TextButton(onClick = { app.edit { it.copy(dismissedNotificationBanner = true) } }) {
                    Text(stringResource(R.string.common_close))
                }
            }
        }
        val status = when {
            strict -> R.string.home_status_strict
            idle -> R.string.home_status_idle
            state.session == SessionState.RUNNING -> R.string.home_status_running
            else -> R.string.home_status_paused
        }
        AssistChip(onClick = { explain = !explain }, label = { Text(stringResource(status)) },
            leadingIcon = if (strict) {{ Icon(Icons.Outlined.Lock, null, Modifier.testTag("home-strict-lock")) }} else null)
        if (explain) Text(stringResource(if (strict) R.string.schedule_strict_note else R.string.home_idle_body))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (kind != null) {
                val remaining = state.remaining(kind)
                val color = if (kind == BreakKind.MICRO) colors.micro else colors.accent
                MaRing(remaining.toFloat() / settings.schedule(kind).intervalSec, color, 232.dp, settings.reduceMotion, idle) {
                    Text(if (idle) "Ⅱ" else DurationFormat.countdown(remaining, locale),
                        style = MaterialTheme.typography.displayLarge)
                }
                Text(stringResource(when {
                    idle -> R.string.home_idle_title
                    kind == BreakKind.MICRO -> R.string.home_until_micro
                    else -> R.string.home_until_long
                }))
            } else Text(stringResource(R.string.home_no_schedule))
            if (idle) Text(stringResource(R.string.home_idle_body))
        }
        MaCard {
            BreakKind.entries.forEach { item ->
                val plan = settings.schedule(item)
                val label = stringResource(if (item == BreakKind.MICRO) R.string.schedule_micro else R.string.schedule_long)
                val summary = if (plan.enabled) {
                    DurationFormat.localized(plan.intervalSec, locale) + " · " + DurationFormat.localized(plan.durationSec, locale)
                } else stringResource(R.string.common_off)
                Text("$label · $summary")
            }
        }
        Button(enabled = state.currentBreak?.strict != true,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("session-control"), onClick = {
                model.sessionControl(context)
            }) {
            Text(stringResource(when (state.session) {
                SessionState.STOPPED -> R.string.home_start
                SessionState.RUNNING -> R.string.home_pause
                else -> R.string.home_resume
            }))
        }
        OutlinedButton(enabled = state.currentBreak == null,
            onClick = {
                model.takeBreak(context, kind ?: BreakKind.MICRO)
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.home_break_now))
        }
        Text(stringResource(R.string.stats_today), style = MaterialTheme.typography.titleLarge)
        DailyStats(stats.today, compact = true)
        if (state.session != SessionState.STOPPED && state.currentBreak == null) {
            TextButton(onClick = { showStop = true }) { Text(stringResource(R.string.break_end_session)) }
        }
    }
    if (showStop) AlertDialog(
        onDismissRequest = { showStop = false },
        title = { Text(stringResource(R.string.break_end_session)) },
        text = { Text(stringResource(R.string.break_end_session_body)) },
        confirmButton = { TextButton(onClick = { model.stopSession(); showStop = false }) { Text(stringResource(R.string.common_confirm)) } },
        dismissButton = { TextButton(onClick = { showStop = false }) { Text(stringResource(R.string.common_cancel)) } },
    )
}
