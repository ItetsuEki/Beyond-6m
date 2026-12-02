package com.itetsu.ma.ui.`break`

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itetsu.ma.R
import com.itetsu.ma.core.format.DurationFormat
import com.itetsu.ma.core.model.*
import com.itetsu.ma.core.util.currentLocale
import com.itetsu.ma.data.ExerciseRepository
import com.itetsu.ma.ui.components.MaCard
import com.itetsu.ma.ui.components.MaRing
import com.itetsu.ma.ui.theme.LocalMaColors

@Composable
fun BreakScreen(
    value: ActiveBreak,
    settings: MaSettings,
    exercises: ExerciseRepository,
    fullscreen: Boolean,
    start: (() -> Unit)? = null,
    skip: () -> Unit,
) {
    val colors = LocalMaColors.current
    val micro = value.kind == BreakKind.MICRO
    val locale = currentLocale()
    val available = remember(value.durationSec) { exercises.forDuration(value.durationSec) }
    val order = rememberSaveable(value.kind.name, value.durationSec) { ArrayList(available.indices.shuffled()) }
    var position by rememberSaveable { mutableIntStateOf(0) }
    val idea = available[order[position]]
    val title = exercises.localized(idea.title, locale)
    val type = stringResource(if (micro) R.string.break_micro else R.string.break_long)
    val time = DurationFormat.countdown(value.remainingSec, locale)
    val announceAt = if (value.remainingSec <= 10) 10.coerceAtMost(value.durationSec) else value.durationSec
    val summary = stringResource(R.string.break_accessible, type, DurationFormat.localized(announceAt, locale), title)
    val fill = if (fullscreen) Modifier.fillMaxSize().background(
        Brush.radialGradient(listOf(colors.accent.copy(alpha = 0.06f), colors.background))
    ).safeDrawingPadding() else Modifier.fillMaxWidth()
    Box(fill, contentAlignment = Alignment.Center) {
        Surface(Modifier.widthIn(max = if (fullscreen) 560.dp else 480.dp), color = colors.surface,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(type, Modifier.semantics { liveRegion = LiveRegionMode.Polite; contentDescription = summary },
                    style = MaterialTheme.typography.titleMedium)
                val diameter = if (fullscreen) 176.dp else 96.dp
                MaRing(value.remainingSec.toFloat() / value.durationSec, if (micro) colors.micro else colors.accent,
                    diameter, settings.reduceMotion) {
                    FittedCountdown(time, diameter, fullscreen)
                }
                MaCard {
                    Text(exercises.category(idea, locale), style = MaterialTheme.typography.labelMedium)
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    Text(exercises.localized(idea.instruction, locale))
                    if (position + 1 < order.size) TextButton(onClick = { position++ }) {
                        Text(stringResource(R.string.break_next_idea))
                    }
                    if (order.size > 1) Text(List(order.size) { if (it == position) "●" else "·" }.joinToString(" "),
                        Modifier.clearAndSetSemantics {})
                }
                if (start != null) Button(onClick = start) {
                    Text(stringResource(R.string.notif_action_start))
                }
                if (value.strict) Text("🔒 " + stringResource(R.string.schedule_strict_note))
                else TextButton(onClick = skip) { Text(stringResource(R.string.break_skip)) }
            }
        }
    }
}

@Composable
private fun FittedCountdown(time: String, diameter: Dp, fullscreen: Boolean) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.displayLarge
    val size = remember(time, diameter, fullscreen, density, style, textMeasurer) {
        val inner = with(density) {
            Constraints(maxWidth = (diameter * .70f).roundToPx(), maxHeight = (diameter * .42f).roundToPx())
        }
        var candidate = if (fullscreen) 54 else 24
        while (candidate > 10 && textMeasurer.measure(
                time, style.copy(fontSize = candidate.sp, lineHeight = candidate.sp),
                softWrap = false, maxLines = 1, constraints = inner,
            ).hasVisualOverflow
        ) {
            candidate--
        }
        candidate.sp
    }
    Text(time, Modifier.clearAndSetSemantics {}, maxLines = 1, softWrap = false,
        style = style.copy(fontSize = size, lineHeight = size))
}

@Composable
fun BreakComplete(reduced: Boolean, close: () -> Unit) {
    val tint = LocalMaColors.current.micro
    var visible by remember { mutableStateOf(reduced) }
    LaunchedEffect(Unit) { visible = true }
    Surface(color = LocalMaColors.current.surface) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AnimatedVisibility(visible) {
                Canvas(Modifier.size(56.dp)) {
                    val middle = Offset(size.width * .45f, size.height * .7f)
                    drawLine(tint, Offset(size.width * .2f, size.height * .47f), middle, 4.dp.toPx())
                    drawLine(tint, middle, Offset(size.width * .84f, size.height * .28f), 4.dp.toPx())
                }
            }
            Text(stringResource(R.string.break_complete), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.headlineSmall)
            Button(onClick = close) { Text(stringResource(R.string.break_back_to_work)) }
        }
    }
}
