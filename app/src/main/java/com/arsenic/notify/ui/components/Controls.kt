package com.arsenic.notify.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arsenic.notify.ui.theme.ArsenicColors

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = ArsenicColors.Grey) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(top = 8.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelMedium,
        color = color,
    )
}

@Composable
fun ArsenicCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val border by animateColorAsState(if (highlight) ArsenicColors.Red else ArsenicColors.Outline, tween(300), label = "bord")
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = ArsenicColors.Card,
        border = BorderStroke(1.dp, border),
        onClick = onClick ?: {},
        enabled = onClick != null,
    ) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

/** Ligne d'état : point blanc (OK), rouge (problème) ou gris (information). */
@Composable
fun StatusLine(label: String, value: String, ok: Boolean? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        val dot = when (ok) {
            true -> ArsenicColors.White
            false -> ArsenicColors.Red
            null -> ArsenicColors.DimGrey
        }
        Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = ArsenicColors.Grey, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, color = if (ok == false) ArsenicColors.Red else ArsenicColors.White)
    }
}

@Composable
fun ArsenicSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = ArsenicColors.White,
            checkedTrackColor = ArsenicColors.Red,
            checkedBorderColor = ArsenicColors.Red,
            uncheckedThumbColor = ArsenicColors.Grey,
            uncheckedTrackColor = ArsenicColors.Black,
            uncheckedBorderColor = ArsenicColors.Outline,
        ),
    )
}

@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (enabled) ArsenicColors.White else ArsenicColors.DimGrey)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ArsenicColors.Grey)
            }
        }
        Spacer(Modifier.width(12.dp))
        ArsenicSwitch(checked, onCheckedChange, enabled)
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    val padding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    if (primary) {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            contentPadding = padding,
            colors = ButtonDefaults.buttonColors(
                containerColor = ArsenicColors.Red,
                contentColor = ArsenicColors.White,
                disabledContainerColor = ArsenicColors.CardHigh,
                disabledContentColor = ArsenicColors.DimGrey,
            ),
        ) { Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            contentPadding = padding,
            border = BorderStroke(1.dp, if (enabled) ArsenicColors.White.copy(alpha = 0.6f) else ArsenicColors.Outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ArsenicColors.White, disabledContentColor = ArsenicColors.DimGrey),
        ) { Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** Puces de choix exclusif. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceChips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isSel = option == selected
            val bg by animateColorAsState(if (isSel) ArsenicColors.White else ArsenicColors.Black, tween(200), label = "puce")
            val fg by animateColorAsState(if (isSel) ArsenicColors.Black else ArsenicColors.White, tween(200), label = "puceTexte")
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .border(1.dp, if (isSel) ArsenicColors.White else ArsenicColors.Outline, RoundedCornerShape(50))
                    .clickable { onSelect(option) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(label(option).uppercase(), style = MaterialTheme.typography.labelMedium, color = fg)
            }
        }
    }
}

@Composable
fun BitmapImage(bitmap: Bitmap?, size: Dp, contentDescription: String?, modifier: Modifier = Modifier) {
    if (bitmap == null) {
        Box(modifier.size(size).clip(CircleShape).background(ArsenicColors.CardHigh))
    } else {
        Image(bitmap.asImageBitmap(), contentDescription, modifier.size(size))
    }
}

/** Pastille ronde contenant une image (rendu « icône de notification »). */
@Composable
fun IconDisc(bitmap: Bitmap?, size: Dp, background: Color = ArsenicColors.CardHigh, contentDescription: String? = null, padding: Dp = size / 5) {
    Box(
        Modifier.size(size).clip(CircleShape).background(background),
        contentAlignment = Alignment.Center,
    ) {
        BitmapImage(bitmap, size - padding * 2, contentDescription)
    }
}
