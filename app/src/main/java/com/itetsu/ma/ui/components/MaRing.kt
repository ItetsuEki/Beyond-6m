package com.itetsu.ma.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.itetsu.ma.ui.theme.LocalMaColors

@Composable
fun MaRing(
    progress: Float, color: Color, diameter: Dp, reduced: Boolean, dashed: Boolean = false,
    content: @Composable () -> Unit,
) {
    val track = LocalMaColors.current.border
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val value by animateFloatAsState(
        progress.coerceIn(0f, 1f), tween(if (reduced) 0 else 260), label = "ring",
    )
    Box(contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(diameter)) {
            val stroke = 6.dp.toPx()
            val style = Stroke(stroke, cap = StrokeCap.Round, pathEffect =
                if (dashed || reduced) PathEffect.dashPathEffect(floatArrayOf(stroke, stroke * 1.6f)) else null)
            val inset = androidx.compose.ui.geometry.Offset(stroke, stroke)
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke * 2, size.height - stroke * 2)
            drawArc(track, -90f, 360f, false, topLeft = inset, size = arcSize, style = style)
            drawArc(color, -90f, direction * 360f * value, false, topLeft = inset, size = arcSize, style = style)
        }
        content()
    }
}
