package com.arsenic.notify.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arsenic.notify.ui.theme.ArsenicColors
import kotlin.math.abs

/**
 * Texte en matrice de points. Apparition animée colonne par colonne au premier affichage.
 */
@Composable
fun DotMatrixText(
    text: String,
    modifier: Modifier = Modifier,
    dot: Dp = 3.dp,
    color: Color = ArsenicColors.White,
    offColor: Color = Color.Transparent,
    animate: Boolean = true,
) {
    val pitch = dot * 1.55f
    val cols = (text.length * (DotFont.COLS + 1) - 1).coerceAtLeast(1)
    val progress = remember(text) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(text, animate) {
        if (animate) progress.animateTo(1f, tween(durationMillis = 420 + text.length * 45, easing = FastOutSlowInEasing))
    }
    Canvas(
        modifier
            .size(pitch * cols, pitch * DotFont.ROWS)
            .semantics { contentDescription = text },
    ) {
        val p = pitch.toPx()
        val r = dot.toPx() / 2f
        val visibleCols = progress.value * cols
        text.forEachIndexed { i, ch ->
            for (row in 0 until DotFont.ROWS) for (col in 0 until DotFont.COLS) {
                val gx = i * (DotFont.COLS + 1) + col
                val center = Offset(gx * p + p / 2f, row * p + p / 2f)
                if (DotFont.isOn(ch, col, row) && gx <= visibleCols) {
                    drawCircle(color, r, center)
                } else if (offColor.alpha > 0f) {
                    drawCircle(offColor, r, center)
                }
            }
        }
    }
}

/** Grille de points en fond, parcourue lentement par un balayage lumineux. */
@Composable
fun DotGridBackground(
    modifier: Modifier = Modifier,
    spacing: Dp = 14.dp,
    base: Color = ArsenicColors.White.copy(alpha = 0.06f),
    glow: Color = ArsenicColors.Red,
) {
    val transition = rememberInfiniteTransition(label = "grille")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing)),
        label = "balayage",
    )
    Canvas(modifier) {
        val s = spacing.toPx()
        val r = 1.1.dp.toPx()
        val scanX = -s * 4 + phase * (size.width + s * 8)
        var y = s / 2f
        while (y < size.height) {
            var x = s / 2f
            while (x < size.width) {
                val boost = (1f - abs(x - scanX) / (s * 4f)).coerceIn(0f, 1f)
                if (boost > 0f) {
                    drawCircle(glow.copy(alpha = 0.10f + 0.45f * boost * boost), r * (1f + 0.6f * boost), Offset(x, y))
                } else {
                    drawCircle(base, r, Offset(x, y))
                }
                x += s
            }
            y += s
        }
    }
}

/** Point d'état pulsant (rouge = problème, blanc = actif). */
@Composable
fun PulseDot(active: Boolean, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    val transition = rememberInfiniteTransition(label = "pouls")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pouls",
    )
    val color = if (active) ArsenicColors.White else ArsenicColors.Red
    Canvas(modifier.size(size * 2.2f)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = size.toPx() / 2f
        drawCircle(color.copy(alpha = (1f - pulse) * 0.45f), r + r * 1.2f * pulse, c)
        drawCircle(color, r, c)
    }
}
