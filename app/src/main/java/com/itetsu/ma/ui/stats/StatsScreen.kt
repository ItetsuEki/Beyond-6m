package com.itetsu.ma.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itetsu.ma.R
import com.itetsu.ma.core.format.DurationFormat
import com.itetsu.ma.core.util.currentLocale
import com.itetsu.ma.data.*
import com.itetsu.ma.ui.components.*
import com.itetsu.ma.ui.theme.LocalMaColors
import java.text.NumberFormat
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun rememberStats(app: AppContainer): StatsSummary {
    val model = viewModel { StatsViewModel(app.stats) }
    val stats by model.summary.collectAsStateWithLifecycle()
    return stats
}

@Composable
fun StatsScreen(summary: StatsSummary) {
    val locale = currentLocale()
    val numbers = NumberFormat.getIntegerInstance(locale)
    val colors = LocalMaColors.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val chart = if (rtl) summary.week.reversed() else summary.week
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val chartSummary = chart.joinToString(" · ") { (day, count) -> day.format(date) + " " + numbers.format(count) }
    MaPage(stringResource(R.string.stats_title)) {
        Text(stringResource(R.string.stats_today), style = MaterialTheme.typography.titleLarge)
        DailyStats(summary.today)
        MaCard {
            Text(stringResource(R.string.stats_week), style = MaterialTheme.typography.titleLarge)
            Canvas(Modifier.fillMaxWidth().height(112.dp).semantics { contentDescription = chartSummary }) {
                val maximum = chart.maxOf { it.second }.coerceAtLeast(1)
                val slot = size.width / chart.size
                val baseline = size.height - 2.dp.toPx()
                drawLine(colors.border, Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())
                chart.forEachIndexed { index, (_, count) ->
                    if (count == 0) return@forEachIndexed
                    val height = (baseline - 4.dp.toPx()) * count / maximum
                    drawRoundRect(colors.micro, Offset(slot * (index + .2f), baseline - height),
                        Size(slot * .6f, height), CornerRadius(4.dp.toPx()))
                }
            }
        }
        MaCard { Text(stringResource(R.string.stats_streak) + " · " + numbers.format(summary.streak) + " " + stringResource(R.string.stats_days)) }
        if (summary.week.none { it.second > 0 }) Text(stringResource(R.string.stats_empty))
    }
}

@Composable
fun DailyStats(day: DayStats, compact: Boolean = false) {
    val locale = currentLocale()
    val numbers = NumberFormat.getIntegerInstance(locale)
    val completed = stringResource(if (compact) R.string.home_today_breaks else R.string.stats_taken)
    val skipped = stringResource(if (compact) R.string.home_today_skipped else R.string.stats_skipped)
    MaCard {
        Text("$completed · " + numbers.format(day.completed))
        Text("$skipped · " + numbers.format(day.skipped))
        if (!compact) Text(stringResource(R.string.stats_missed) + " · " + numbers.format(day.missed))
        Text(stringResource(if (compact) R.string.home_today_focus else R.string.stats_focus) + " · " +
            DurationFormat.localized(day.active.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), locale))
    }
}
