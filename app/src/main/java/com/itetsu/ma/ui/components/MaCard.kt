package com.itetsu.ma.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.itetsu.ma.ui.theme.LocalMaColors

@Composable
fun MaCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalMaColors.current
    Surface(modifier.fillMaxWidth(), RoundedCornerShape(24.dp), colors.surface, colors.text,
        border = BorderStroke(1.dp, colors.border)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
