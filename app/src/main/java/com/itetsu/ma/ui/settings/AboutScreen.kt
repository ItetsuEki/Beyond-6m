package com.itetsu.ma.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itetsu.ma.R
import com.itetsu.ma.core.util.installedVersion
import com.itetsu.ma.ui.components.MaCard
import com.itetsu.ma.ui.components.MaPage

@Composable
fun AboutScreen(back: () -> Unit, evidence: () -> Unit) {
    MaPage(stringResource(R.string.settings_about)) {
        SettingsBack(back)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.beyond6m_about_icon), null, Modifier.size(64.dp))
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.settings_version_value, installedVersion()))
            }
        }
        MaCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.itetsu_seal), null, Modifier.size(44.dp))
                Text(stringResource(R.string.about_itetsu), fontFamily = FontFamily.Serif,
                    fontSize = 28.sp, fontStyle = FontStyle.Italic)
            }
            Text(stringResource(R.string.about_made_by))
            Text(stringResource(R.string.about_copyright))
        }
        Text(stringResource(R.string.app_tagline))
        Text(stringResource(R.string.about_description))
        Text(stringResource(R.string.about_inspired))
        OutlinedButton(onClick = evidence) { Text(stringResource(R.string.about_evidence)) }
        MaCard {
            Text(stringResource(R.string.about_privacy), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.about_privacy_body))
        }
        MaCard {
            Text(stringResource(R.string.about_licenses), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.about_license_body))
        }
        Text(stringResource(R.string.about_disclaimer))
    }
}
