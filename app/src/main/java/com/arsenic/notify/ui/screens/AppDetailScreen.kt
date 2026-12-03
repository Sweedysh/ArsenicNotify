package com.arsenic.notify.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.ArsenicPalette
import com.arsenic.notify.core.AvatarMode
import com.arsenic.notify.core.Glyph
import com.arsenic.notify.core.IconSource
import com.arsenic.notify.core.ImportMode
import com.arsenic.notify.core.LargeIconMode
import com.arsenic.notify.core.RenderStyle
import com.arsenic.notify.notify.LabVariant
import com.arsenic.notify.ui.MainViewModel
import com.arsenic.notify.ui.components.ArsenicCard
import com.arsenic.notify.ui.components.BitmapImage
import com.arsenic.notify.ui.components.ChoiceChips
import com.arsenic.notify.ui.components.IconDisc
import com.arsenic.notify.ui.components.NotificationCardPreview
import com.arsenic.notify.ui.components.PillButton
import com.arsenic.notify.ui.components.PreviewMode
import com.arsenic.notify.ui.components.SectionLabel
import com.arsenic.notify.ui.components.SoundSetting
import com.arsenic.notify.ui.components.StatusBarPreview
import com.arsenic.notify.ui.components.ToggleRow
import com.arsenic.notify.ui.theme.ArsenicColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(vm: MainViewModel, pkg: String, onBack: () -> Unit) {
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val iconVersion by vm.iconVersion.collectAsStateWithLifecycle()
    val globalSound by vm.globalSound.collectAsStateWithLifecycle()
    val profile = profiles[pkg] ?: AppProfile.defaultFor(pkg)
    val label = remember(pkg) { vm.label(pkg) }
    val density = LocalDensity.current
    val iconPx = with(density) { 56.dp.roundToPx() }

    val appIcon by produceState<Bitmap?>(null, pkg) { value = vm.appIcon(pkg, iconPx) }
    val arsenicIcon by produceState<Bitmap?>(null) { value = vm.ownLauncherIcon(iconPx) }
    val mask by produceState<Bitmap?>(null, profile, iconVersion) { value = vm.mask(profile) }
    val officialMono by produceState(false, pkg) { value = vm.hasOfficialMonochrome(pkg) }
    val installed = remember(pkg) { vm.isInstalled(pkg) }
    val color = Color(profile.color)

    fun edit(transform: (AppProfile) -> AppProfile) = vm.update(pkg, transform)

    val pickPng = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.importIcon(pkg, it) } }
    val pickSvg = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { vm.importIcon(pkg, it) } }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Text(
            "←  RETOUR",
            style = MaterialTheme.typography.labelLarge,
            color = ArsenicColors.Grey,
            modifier = Modifier
                .padding(top = 16.dp, bottom = 12.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onBack)
                .padding(horizontal = 6.dp, vertical = 8.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            BitmapImage(appIcon, 56.dp, null)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pkg, style = MaterialTheme.typography.labelSmall, color = ArsenicColors.DimGrey)
            }
        }
        Spacer(Modifier.height(12.dp))
        ArsenicCard(highlight = profile.enabled) {
            ToggleRow("Personnalisation", "Observer les notifications de $label et appliquer ce profil.", profile.enabled, { v -> edit { it.copy(enabled = v) } })
            ToggleRow(
                "Copie automatique",
                "Publie une copie personnalisée à chaque notification. L’original n’est jamais supprimé (v0.1.0).",
                profile.autoMirror,
                { v -> edit { it.copy(autoMirror = v) } },
                enabled = profile.enabled,
            )
        }

        SectionLabel("Aperçu")
        ArsenicCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconDisc(mask?.let { tintedRemember(it, profile.color) }, 64.dp, Color.Black, "Icône personnalisée", padding = 14.dp)
                IconDisc(mask, 40.dp, ArsenicColors.CardHigh, "Masque monochrome", padding = 9.dp)
                Column(Modifier.weight(1f)) {
                    Text("Icône générée", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (profile.iconSource) {
                            IconSource.APP_MONOCHROME -> when {
                                !installed -> "App non installée : glyphe par défaut"
                                officialMono -> "Couche monochrome officielle de l’app"
                                else -> "Conversion automatique de l’icône"
                            }
                            IconSource.GLYPH -> "Glyphe intégré"
                            IconSource.IMPORTED -> if (vm.hasImport(pkg)) "Image importée" else "Aucune image importée (glyphe par défaut)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ArsenicColors.Grey,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            StatusBarPreview(listOfNotNull(mask, mask))
            Spacer(Modifier.height(14.dp))
            NotificationCardPreview(PreviewMode.LAUNCHER, mask, color, arsenicIcon, label)
            NotificationCardPreview(PreviewMode.SMALL_ICON, mask, color, arsenicIcon, label)
            if (profile.conversationStyle) {
                NotificationCardPreview(
                    PreviewMode.CONVERSATION, mask, color, arsenicIcon, label,
                    contactPhoto = profile.avatarMode == AvatarMode.CONTACT,
                    badgeIsGlyph = profile.preferSmallIcon,
                )
            }
            Text(
                "Aperçu approximatif. Le rendu réel est décidé par l’interface système (Nothing OS) : vérifiez avec le Labo.",
                style = MaterialTheme.typography.bodySmall,
                color = ArsenicColors.DimGrey,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        SectionLabel("Source de l’icône")
        ChoiceChips(
            IconSource.entries.toList(),
            profile.iconSource,
            { when (it) { IconSource.APP_MONOCHROME -> "Monochrome de l’app"; IconSource.GLYPH -> "Glyphe"; IconSource.IMPORTED -> "Importée" } },
            { v -> edit { it.copy(iconSource = v) } },
        )
        AnimatedVisibility(profile.iconSource == IconSource.GLYPH || profile.iconSource == IconSource.IMPORTED && !vm.hasImport(pkg)) {
            Column {
                SectionLabel("Glyphe")
                GlyphPicker(vm, profile) { g -> edit { it.copy(glyph = g) } }
            }
        }
        AnimatedVisibility(profile.iconSource == IconSource.IMPORTED) {
            Column {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton("Importer PNG", { pickPng.launch(arrayOf("image/png", "image/webp", "image/jpeg")) }, Modifier.weight(1f), primary = false)
                    PillButton(
                        "Importer SVG",
                        { pickSvg.launch(arrayOf("image/svg+xml", "text/xml", "application/xml", "application/octet-stream")) },
                        Modifier.weight(1f),
                        primary = false,
                    )
                }
                SectionLabel("Conversion")
                ChoiceChips(
                    ImportMode.entries.toList(),
                    profile.importMode,
                    { when (it) { ImportMode.AUTO -> "Auto"; ImportMode.SILHOUETTE -> "Silhouette"; ImportMode.LIGHT -> "Zones claires"; ImportMode.DARK -> "Zones sombres" } },
                    { v -> edit { it.copy(importMode = v) } },
                )
            }
        }

        SectionLabel("Style")
        ChoiceChips(
            RenderStyle.entries.toList(),
            profile.style,
            { if (it == RenderStyle.SOLID) "Plein" else "Matrice de points" },
            { v -> edit { it.copy(style = v) } },
        )
        ToggleRow("Inverser", "Échange le glyphe et le fond (utile pour certaines images).", profile.invert, { v -> edit { it.copy(invert = v) } })

        SectionLabel("Couleur d’accent")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ArsenicPalette.choices.forEach { c ->
                val selected = c == profile.color
                val ring by animateColorAsState(if (selected) ArsenicColors.White else ArsenicColors.Outline, label = "anneau")
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .border(2.dp, ring, CircleShape)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .clickable { edit { it.copy(color = c) } },
                )
            }
        }
        Text(
            "La couleur teinte l’icône dans la carte (setColor). La barre d’état et l’AOD restent blancs : c’est le système qui les teinte.",
            style = MaterialTheme.typography.bodySmall,
            color = ArsenicColors.Grey,
            modifier = Modifier.padding(top = 8.dp),
        )

        SectionLabel("Taille du glyphe · ${(profile.scale * 100).toInt()} %")
        var sliderValue by remember(pkg) { mutableFloatStateOf(profile.scale) }
        LaunchedEffect(profile.scale) { sliderValue = profile.scale }
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = it },
            onValueChangeFinished = { edit { it.copy(scale = sliderValue) } },
            valueRange = AppProfile.MIN_SCALE..AppProfile.MAX_SCALE,
            colors = SliderDefaults.colors(thumbColor = ArsenicColors.White, activeTrackColor = ArsenicColors.Red, inactiveTrackColor = ArsenicColors.Outline),
        )
        Text(
            "La taille d’affichage des icônes est fixée par le système (aucune API publique ne la change). Ce réglage ajuste le remplissage du glyphe dans son cadre.",
            style = MaterialTheme.typography.bodySmall,
            color = ArsenicColors.Grey,
        )

        SectionLabel("Remplacement par Arsenic")
        ArsenicCard(highlight = profile.copyAlerts || profile.hideOriginal) {
            ToggleRow(
                "Masquer l’original",
                "La notification de $label est retirée dès que la copie Arsenic est affichée : seule la copie reste.",
                profile.hideOriginal,
                { v -> edit { it.copy(hideOriginal = v, enabled = v || it.enabled, autoMirror = v || it.autoMirror) } },
            )
            AnimatedVisibility(profile.hideOriginal) {
                Text(
                    "• Une notification masquée ne peut pas être restaurée ; ouvrez la copie pour accéder à la conversation.\n" +
                        "• Si vous lisez le message ailleurs (ordinateur), la copie reste jusqu’à ce que vous la balayiez.\n" +
                        "• L’original peut encore sonner et apparaître une fraction de seconde : pour l’éviter, activez " +
                        "« La copie prend le relais des alertes » et réglez $label sur Silencieux.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArsenicColors.Grey,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
            }
            SoundSetting(
                vm,
                title = "Son de la copie",
                subtitle = if (profile.sound == null) "Son par défaut d’Arsenic (réglable sur l’écran État)." else "Son propre à $label.",
                current = profile.sound,
                effective = profile.sound ?: globalSound,
                onPick = { vm.setAppSound(pkg, it) },
                onReset = { vm.setAppSound(pkg, null) },
                resetLabel = "Son par défaut",
            )
            ToggleRow(
                "La copie prend le relais des alertes",
                "La copie sonne, vibre et s’affiche en bannière (glyphe au lieu du logo coloré).",
                profile.copyAlerts,
                { v -> edit { it.copy(copyAlerts = v, autoMirror = v || it.autoMirror, enabled = v || it.enabled) } },
            )
            AnimatedVisibility(profile.copyAlerts) {
                Column {
                    Text(
                        "Pour ne plus voir le logo coloré :\n" +
                            "1. « Réglages notifications de $label » › chaque catégorie de messages › Silencieux.\n" +
                            "   L’original ne sonne plus, ne surgit plus en bannière et descend dans « Silencieuses ».\n" +
                            "2. Paramètres › Notifications : masquez les notifications silencieuses dans la barre d’état et sur l’écran verrouillé, si Nothing OS le propose.\n" +
                            "Rien n’est supprimé : l’original reste accessible en bas du volet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArsenicColors.Grey,
                        modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                    )
                    PillButton("Rendre $label silencieux", { vm.openSourceNotificationSettings(pkg) }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    PillButton("Son et vibration de la copie", { vm.openMirrorChannelSettings(pkg) }, Modifier.fillMaxWidth(), primary = false)
                }
            }
        }

        SectionLabel("Écran de verrouillage")
        ArsenicCard {
            ToggleRow(
                "Préférer la petite icône",
                "Android 17 : demande au système d’afficher le glyphe plutôt que l’icône du lanceur (EXTRA_PREFER_SMALL_ICON).",
                profile.preferSmallIcon,
                { v -> edit { it.copy(preferSmallIcon = v) } },
            )
            ToggleRow(
                "Style conversation",
                "Publie la copie comme une conversation : nom du contact en titre, sa photo (ou le glyphe) en grand, et le glyphe monochrome en petit badge.",
                profile.conversationStyle,
                { v -> edit { it.copy(conversationStyle = v) } },
            )
            SectionLabel("Photo du contact")
            ChoiceChips(
                AvatarMode.entries.toList(),
                profile.avatarMode,
                { if (it == AvatarMode.CONTACT) "Photo d’origine" else "Glyphe monochrome" },
                { v -> edit { it.copy(avatarMode = v) } },
            )
            Text(
                if (profile.avatarMode == AvatarMode.CONTACT) {
                    "La copie ressemble à l’original : photo et nom du contact. Seul le badge d’app devient monochrome. " +
                        "La photo n’est disponible que si l’app d’origine la place dans sa notification (voir Labo › « Photo du contact »)."
                } else {
                    "Toutes les photos sont remplacées par le glyphe : rendu entièrement monochrome."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ArsenicColors.Grey,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
            ToggleRow(
                "Respecter la visibilité d’origine",
                "Recommandé. Désactivez seulement si vous avez masqué l’original sur l’écran verrouillé pour n’y voir que la copie. Les réglages système globaux restent toujours appliqués.",
                profile.respectSourceLockscreen,
                { v -> edit { it.copy(respectSourceLockscreen = v) } },
            )
            SectionLabel("Grande icône")
            ChoiceChips(
                LargeIconMode.entries.toList(),
                profile.largeIcon,
                { when (it) { LargeIconMode.NONE -> "Aucune"; LargeIconMode.GLYPH -> "Glyphe"; LargeIconMode.ORIGINAL -> "Originale" } },
                { v -> edit { it.copy(largeIcon = v) } },
            )
        }

        SectionLabel("Tester")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Test B", { vm.postLab(LabVariant.PREFER_SMALL, pkg, 0) }, Modifier.weight(1f))
            PillButton("Test C", { vm.postLab(LabVariant.CONVERSATION, pkg, 0) }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        PillButton("Réglages notifications de $label", { vm.openSourceNotificationSettings(pkg) }, Modifier.fillMaxWidth(), primary = false)
        Spacer(Modifier.height(10.dp))
        PillButton("Réglages du canal « Miroir »", { vm.openMirrorChannelSettings(pkg) }, Modifier.fillMaxWidth(), primary = false)
        Spacer(Modifier.height(10.dp))
        PillButton("Réinitialiser ce profil", { vm.reset(pkg) }, Modifier.fillMaxWidth(), primary = false)
        Spacer(Modifier.height(32.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlyphPicker(vm: MainViewModel, profile: AppProfile, onPick: (Glyph) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Glyph.entries.forEach { g ->
            val preview by produceState<Bitmap?>(null, g, profile.style) {
                value = vm.mask(profile.copy(iconSource = IconSource.GLYPH, glyph = g, invert = false))
            }
            val selected = g == profile.glyph
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) ArsenicColors.RedSoft else ArsenicColors.Card)
                    .border(1.dp, if (selected) ArsenicColors.Red else ArsenicColors.Outline, RoundedCornerShape(16.dp))
                    .clickable { onPick(g) },
                contentAlignment = Alignment.Center,
            ) {
                BitmapImage(preview, 30.dp, g.name)
            }
        }
    }
}

@Composable
private fun tintedRemember(mask: Bitmap, color: Int): Bitmap = remember(mask, color) {
    val out = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = android.graphics.PorterDuffColorFilter(color, android.graphics.PorterDuff.Mode.SRC_IN)
    }
    android.graphics.Canvas(out).drawBitmap(mask, 0f, 0f, p)
    out
}
