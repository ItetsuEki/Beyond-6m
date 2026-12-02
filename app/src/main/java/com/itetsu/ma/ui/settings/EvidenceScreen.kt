package com.itetsu.ma.ui.settings

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.itetsu.ma.R
import com.itetsu.ma.data.ExerciseRepository
import com.itetsu.ma.ui.components.MaCard
import com.itetsu.ma.ui.components.MaPage

@Composable
fun EvidenceScreen(exercises: ExerciseRepository, back: () -> Unit) {
    MaPage(stringResource(R.string.about_evidence)) {
        SettingsBack(back)
        Text(stringResource(R.string.about_evidence_intro))
        for (source in exercises.evidence) MaCard {
            Text(source.title, style = MaterialTheme.typography.titleMedium)
            Text(source.publisher)
            Text(stringResource(when (source.strength) {
                "strong" -> R.string.about_strength_strong
                "moderate" -> R.string.about_strength_moderate
                else -> R.string.about_strength_expert
            }))
            SelectionContainer { Text(source.url) }
        }
        Text(stringResource(R.string.about_disclaimer))
    }
}
