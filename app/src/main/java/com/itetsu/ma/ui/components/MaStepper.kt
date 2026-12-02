package com.itetsu.ma.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.itetsu.ma.R
import com.itetsu.ma.core.format.DurationFormat
import com.itetsu.ma.core.model.SettingsValidator
import com.itetsu.ma.core.util.currentLocale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaStepper(label: Int, value: Int, interval: Boolean, minimum: Int, tag: String, update: (Int) -> Unit) {
    val locale = currentLocale()
    var picker by remember { mutableStateOf(false) }
    val clamp: (Int) -> Int = if (interval) SettingsValidator::interval else SettingsValidator::duration
    val step = when {
        interval && value < 3600 -> 60
        interval -> 900
        value < 60 -> 5
        value <= 300 -> 15
        else -> 60
    }
    val control = stringResource(label)
    val decrease = stringResource(R.string.schedule_decrease, control)
    val increase = stringResource(R.string.schedule_increase, control)
    Text(control)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        OutlinedButton(onClick = { update(clamp(value - step)) }, modifier = Modifier.semantics { contentDescription = decrease }) { Text("−") }
        TextButton(onClick = { picker = true }, modifier = Modifier.testTag(tag)) { Text(DurationFormat.localized(value, locale)) }
        OutlinedButton(onClick = { update(clamp(value + step)) }, modifier = Modifier.semantics { contentDescription = increase }) { Text("+") }
    }
    if (value < minimum) Text(stringResource(R.string.schedule_error_too_short), color = MaterialTheme.colorScheme.error)
    if (picker) {
        var digits by remember { mutableStateOf(value.toString()) }
        val adjusted = digits.map { it.digitToInt().digitToChar() }.joinToString("").toIntOrNull()?.let(clamp)
        val invalid = adjusted == null || adjusted < minimum
        ModalBottomSheet(onDismissRequest = {
            if (adjusted != null) update(adjusted.coerceAtLeast(minimum))
            picker = false
        }) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(label), style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(digits, { if (it.all(Char::isDigit) && it.length <= 9) digits = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.common_seconds_short)) },
                    isError = invalid,
                    supportingText = { if (invalid) Text(stringResource(
                        if (interval) R.string.schedule_error_too_short else R.string.schedule_error_range)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                )
                Button(enabled = !invalid, modifier = Modifier.testTag("picker-save"), onClick = { update(requireNotNull(adjusted)); picker = false }) {
                    Text(stringResource(R.string.common_save))
                }
            }
        }
    }
}
