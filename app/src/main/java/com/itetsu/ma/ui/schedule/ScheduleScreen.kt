package com.itetsu.ma.ui.schedule

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.itetsu.ma.ui.theme.LocalMaColors
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.itetsu.ma.R
import androidx.lifecycle.viewmodel.compose.viewModel
import com.itetsu.ma.core.model.*
import com.itetsu.ma.data.AppContainer
import com.itetsu.ma.ui.components.*

@Composable
fun MaSwitch(label: String, checked: Boolean, enabled: Boolean = true, modifier: Modifier = Modifier, change: (Boolean) -> Unit) {
    val status = stringResource(if (checked) R.string.common_on else R.string.common_off)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, change, modifier.semantics { stateDescription = "$label · $status" }, enabled = enabled)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleScreen(app: AppContainer, settings: MaSettings, state: EngineState) {
    var mi by rememberSaveable(settings.micro.intervalSec) { mutableIntStateOf(settings.micro.intervalSec) }
    var md by rememberSaveable(settings.micro.durationSec) { mutableIntStateOf(settings.micro.durationSec) }
    var li by rememberSaveable(settings.long.intervalSec) { mutableIntStateOf(settings.long.intervalSec) }
    var ld by rememberSaveable(settings.long.durationSec) { mutableIntStateOf(settings.long.durationSec) }
    var strictKind by remember { mutableStateOf<BreakKind?>(null) }
    var reset by remember { mutableStateOf(false) }
    val micro = settings.micro.copy(intervalSec = mi, durationSec = md)
    val long = settings.long.copy(intervalSec = li, durationSec = ld)
    val valid = SettingsValidator.isValid(micro) && SettingsValidator.isValid(long)
    val model = viewModel { ScheduleViewModel(app) }

    MaPage(stringResource(R.string.schedule_title)) {
        Text(stringResource(R.string.schedule_preset))
        val presets = listOf(
            R.string.schedule_preset_balanced to listOf(600, 20, 1800, 300),
            R.string.schedule_preset_eyes to listOf(300, 20, 1800, 300),
            R.string.schedule_preset_deep to listOf(1200, 30, 3600, 300),
        )
        val times = listOf(mi, md, li, ld)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (label, values) ->
                FilterChip(times == values, {
                    mi = values[0]; md = values[1]; li = values[2]; ld = values[3]
                }, { Text(stringResource(label)) })
            }
            if (presets.none { it.second == times }) {
                val colors = LocalMaColors.current
                Surface(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    shape = FilterChipDefaults.shape,
                    color = colors.microSoft,
                    contentColor = colors.text,
                ) {
                    Box(Modifier.heightIn(min = 32.dp).padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.schedule_preset_custom), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        for (kind in BreakKind.entries) {
            val plan = if (kind == BreakKind.MICRO) micro else long
            MaCard {
                Text(stringResource(if (kind == BreakKind.MICRO) R.string.schedule_micro else R.string.schedule_long),
                    style = MaterialTheme.typography.titleLarge)
                MaSwitch(stringResource(R.string.schedule_enabled), plan.enabled) { enabled -> model.changePlan(kind) { it.copy(enabled = enabled) } }
                MaStepper(R.string.schedule_interval, plan.intervalSec, true, SettingsValidator.minimumInterval(plan.durationSec), "interval-$kind") {
                    if (kind == BreakKind.MICRO) mi = it else li = it
                }
                MaStepper(R.string.schedule_duration, plan.durationSec, false, 10, "duration-$kind") {
                    if (kind == BreakKind.MICRO) md = it else ld = it
                }
                MaSwitch(stringResource(R.string.schedule_strict), plan.strict, state.currentBreak == null, Modifier.testTag("strict-$kind")) { strictKind = kind }
            }
        }
        Button(
            onClick = { model.save(micro, long) },
            enabled = valid && (micro != settings.micro || long != settings.long),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("schedule-save"),
        ) { Text(stringResource(R.string.common_save)) }
        MaSwitch(stringResource(R.string.schedule_notice), settings.preNotice) { enabled -> app.edit { it.copy(preNotice = enabled) } }
        Text(stringResource(R.string.schedule_notice_body))
        OutlinedButton(enabled = state.currentBreak == null, onClick = { reset = true }) {
            Text(stringResource(R.string.schedule_reset_cycle))
        }
        Text(stringResource(R.string.schedule_collision))
        Text(stringResource(R.string.schedule_strict_honesty))
    }

    strictKind?.let { kind ->
        val enable = !settings.schedule(kind).strict
        AlertDialog(
            onDismissRequest = { strictKind = null },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(stringResource(if (enable) R.string.schedule_strict_warning_title else R.string.schedule_strict_off)) },
            text = { Text(stringResource(if (enable) R.string.schedule_strict_warning_body else R.string.schedule_strict_disable_body)) },
            confirmButton = {
                TextButton(enabled = state.currentBreak == null, onClick = {
                    model.setStrict(kind, enable)
                    strictKind = null
                }) { Text(stringResource(if (enable) R.string.schedule_strict_on else R.string.common_confirm)) }
            },
            dismissButton = { TextButton(onClick = { strictKind = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    if (reset) AlertDialog(
        onDismissRequest = { reset = false },
        title = { Text(stringResource(R.string.schedule_reset_cycle)) },
        confirmButton = { TextButton(onClick = { app.engine.resetCycles(); reset = false }) { Text(stringResource(R.string.common_confirm)) } },
        dismissButton = { TextButton(onClick = { reset = false }) { Text(stringResource(R.string.common_cancel)) } },
    )
}
