package com.arsenic.notify.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsenic.notify.ui.theme.ArsenicColors

/** Les trois rendus possibles de la carte, selon ce que le système accepte. */
enum class PreviewMode(val caption: String) {
    LAUNCHER("Si le système impose l’icône du lanceur (comportement par défaut d’Android 17)"),
    SMALL_ICON("Si la petite icône est respectée (EXTRA_PREFER_SMALL_ICON)"),
    CONVERSATION("Style conversation : icône du raccourci en grand, petit badge d’app"),
}

/**
 * Aperçu APPROXIMATIF d'une carte de notification sur l'écran de verrouillage.
 * Le rendu réel dépend de SystemUI (Nothing OS) : seule l'observation sur l'appareil fait foi.
 * Les textes affichés sont fictifs.
 */
@Composable
fun NotificationCardPreview(
    mode: PreviewMode,
    glyph: Bitmap?,
    glyphColor: Color,
    arsenicLauncherIcon: Bitmap?,
    sourceLabel: String,
    modifier: Modifier = Modifier,
    /** Style conversation : photo du contact (sinon glyphe) en grand. */
    contactPhoto: Boolean = false,
    /** Le badge d'app montre le glyphe (petite icône respectée) plutôt que l'icône du lanceur. */
    badgeIsGlyph: Boolean = true,
) {
    val tinted = remember(glyph, glyphColor) { glyph?.tint(glyphColor) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF1C1C1C))
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.size(44.dp)) {
                when (mode) {
                    PreviewMode.LAUNCHER -> IconDisc(arsenicLauncherIcon, 44.dp, Color.Black, "Icône du lanceur d'Arsenic", padding = 0.dp)
                    PreviewMode.SMALL_ICON -> IconDisc(tinted, 44.dp, Color(0xFF2A2A2A), "Petite icône personnalisée")
                    PreviewMode.CONVERSATION -> {
                        if (contactPhoto) ContactPlaceholder(44.dp) else IconDisc(tinted, 44.dp, Color.Black, "Icône de conversation", padding = 11.dp)
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 3.dp, y = 3.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1C1C1C))
                                .padding(2.dp),
                        ) {
                            if (badgeIsGlyph) IconDisc(tinted, 14.dp, Color.Black, null, padding = 2.dp)
                            else IconDisc(arsenicLauncherIcon, 14.dp, Color.Black, null, padding = 0.dp)
                        }
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Arsenic Notify", style = MaterialTheme.typography.bodySmall, color = ArsenicColors.Grey)
                    Text("•", style = MaterialTheme.typography.bodySmall, color = ArsenicColors.DimGrey)
                    Text(sourceLabel, style = MaterialTheme.typography.bodySmall, color = ArsenicColors.Grey)
                    Text("•", style = MaterialTheme.typography.bodySmall, color = ArsenicColors.DimGrey)
                    Text("maint.", style = MaterialTheme.typography.bodySmall, color = ArsenicColors.Grey)
                }
                Text("Expéditeur fictif", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = ArsenicColors.White)
                Text("Texte d’exemple — aucun contenu réel", style = MaterialTheme.typography.bodyMedium, color = ArsenicColors.Grey)
            }
        }
        Text(
            mode.caption,
            style = MaterialTheme.typography.bodySmall,
            color = ArsenicColors.Grey,
            modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 4.dp),
        )
    }
}

/** Silhouette neutre représentant la photo d'un contact (aperçu, aucune donnée réelle). */
@Composable
private fun ContactPlaceholder(size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(size).clip(CircleShape).background(Color(0xFF3A3A3A))) {
        val w = this.size.width
        drawCircle(Color(0xFF8E8E8E), w * 0.18f, androidx.compose.ui.geometry.Offset(w / 2f, w * 0.38f))
        drawCircle(Color(0xFF8E8E8E), w * 0.34f, androidx.compose.ui.geometry.Offset(w / 2f, w * 1.0f))
    }
}

/** Rangée façon barre d'état / AOD : le système affiche les petites icônes en blanc. */
@Composable
fun StatusBarPreview(masks: List<Bitmap>, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("12:00", style = MaterialTheme.typography.labelMedium, color = ArsenicColors.White)
        Spacer(Modifier.width(4.dp))
        masks.forEach { BitmapImage(it, 16.dp, null) }
    }
}

private fun Bitmap.tint(color: Color): Bitmap {
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(out)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = android.graphics.PorterDuffColorFilter(
            android.graphics.Color.argb(
                (color.alpha * 255).toInt(),
                (color.red * 255).toInt(),
                (color.green * 255).toInt(),
                (color.blue * 255).toInt(),
            ),
            android.graphics.PorterDuff.Mode.SRC_IN,
        )
    }
    c.drawBitmap(this, 0f, 0f, p)
    return out
}
