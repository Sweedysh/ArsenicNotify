package com.arsenic.notify.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.LockscreenPolicy
import com.arsenic.notify.core.TargetApps
import com.arsenic.notify.diagnostics.DeviceInfo
import com.arsenic.notify.diagnostics.NotificationMeta
import com.arsenic.notify.notify.LabVariant
import com.arsenic.notify.ui.MainViewModel
import com.arsenic.notify.ui.components.ArsenicCard
import com.arsenic.notify.ui.components.ChoiceChips
import com.arsenic.notify.ui.components.DotMatrixText
import com.arsenic.notify.ui.components.IconDisc
import com.arsenic.notify.ui.components.PillButton
import com.arsenic.notify.ui.components.SectionLabel
import com.arsenic.notify.ui.components.StatusLine
import com.arsenic.notify.ui.theme.ArsenicColors

@Composable
fun LabScreen(vm: MainViewModel) {
    val metas by vm.liveMetas.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val connected by vm.connected.collectAsStateWithLifecycle()
    var source by rememberSaveable { mutableStateOf(TargetApps.MESSENGER) }
    var delay by rememberSaveable { mutableLongStateOf(0L) }
    val profile = profiles[source] ?: AppProfile.defaultFor(source)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        DotMatrixText("LABO", dot = 4.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            "Mesurez sur l’appareil ce que Nothing OS affiche vraiment. Comparez chaque test avec la notification d’origine, dans le volet puis sur l’écran verrouillé.",
            style = MaterialTheme.typography.bodySmall,
            color = ArsenicColors.Grey,
        )

        SectionLabel("Profil d’icône utilisé")
        ChoiceChips(TargetApps.priority, source, { vm.label(it) }, { source = it })

        SectionLabel("Délai avant publication")
        ChoiceChips(listOf(0L, 10_000L, 30_000L), delay, { if (it == 0L) "Immédiat" else "${it / 1000} s" }, { delay = it })
        if (delay > 0) {
            Text(
                "Lancez le test puis verrouillez aussitôt le téléphone pour observer l’arrivée sur l’écran de verrouillage et l’AOD.",
                style = MaterialTheme.typography.bodySmall,
                color = ArsenicColors.Red,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        SectionLabel("Variantes de test")
        LabVariant.entries.forEach { v ->
            ArsenicCard(Modifier.padding(bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DotMatrixText(v.code, dot = 4.dp, color = ArsenicColors.Red, animate = false)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.title, style = MaterialTheme.typography.titleMedium)
                        Text(v.expectation, style = MaterialTheme.typography.bodySmall, color = ArsenicColors.Grey)
                    }
                }
                Spacer(Modifier.height(10.dp))
                PillButton("Publier ${v.code}", { vm.postLab(v, source, delay) }, Modifier.fillMaxWidth(), primary = v != LabVariant.STANDARD)
            }
        }

        SectionLabel("Notifications réelles détectées (mémoire vive)")
        if (!connected) {
            Text("Service d’écoute déconnecté : accordez l’accès aux notifications depuis l’écran État.", style = MaterialTheme.typography.bodySmall, color = ArsenicColors.Red)
        }
        AnimatedContent(metas.isEmpty(), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "détections") { empty ->
            if (empty) {
                Text(
                    "Aucune notification Messenger, Discord, Gmail ou Messages pour l’instant. Envoyez-vous un message depuis un autre appareil.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArsenicColors.Grey,
                )
            } else {
                Column {
                    metas.take(5).forEach { meta -> DetectedCard(vm, meta, profiles[meta.packageName] ?: AppProfile.defaultFor(meta.packageName), delay) }
                }
            }
        }

        SectionLabel("Nettoyage")
        PillButton("Retirer tests et copies", vm::cancelLab, Modifier.fillMaxWidth(), primary = false)
        Text(
            "Ne retire que les notifications publiées par Arsenic. Les notifications d’origine ne sont jamais touchées.",
            style = MaterialTheme.typography.bodySmall,
            color = ArsenicColors.Grey,
            modifier = Modifier.padding(top = 8.dp),
        )

        SectionLabel("À observer")
        Text(
            "1. Volet : quelle icône occupe la pastille de gauche (lanceur Arsenic ou glyphe) ?\n" +
                "2. Écran verrouillé : même question, et taille de l’icône.\n" +
                "3. AOD / barre d’état : la petite icône apparaît-elle en blanc ?\n" +
                "4. Test C : l’icône de conversation remplace-t-elle l’icône de l’app ?\n" +
                "5. Copie réelle : « Répondre » et l’ouverture de la conversation fonctionnent-ils ?\n" +
                "Reportez vos observations dans docs/PROCEDURE_TEST_NOTHING_OS.md.",
            style = MaterialTheme.typography.bodySmall,
            color = ArsenicColors.Grey,
        )
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun DetectedCard(vm: MainViewModel, meta: NotificationMeta, profile: AppProfile, delay: Long) {
    val px = with(LocalDensity.current) { 40.dp.roundToPx() }
    val original by produceState<Bitmap?>(null, meta.keyHash) { value = vm.originalSmallIcon(meta.keyHash, px) }
    val launcher by produceState<Bitmap?>(null, meta.packageName) { value = vm.appIcon(meta.packageName, px) }
    val custom by produceState<Bitmap?>(null, profile) { value = vm.mask(profile) }

    ArsenicCard(Modifier.padding(bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(vm.label(meta.packageName), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(DeviceInfo.time(meta.postTime), style = MaterialTheme.typography.labelSmall, color = ArsenicColors.Grey)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Top) {
            Compare("PETITE\nICÔNE", original, ArsenicColors.CardHigh)
            Compare("ICÔNE\nLANCEUR", launcher, Color.Transparent, padding = 0.dp)
            Text("→", style = MaterialTheme.typography.titleLarge, color = ArsenicColors.Red, modifier = Modifier.padding(top = 10.dp))
            Compare("ARSENIC", custom, Color.Black)
        }
        Spacer(Modifier.height(12.dp))
        StatusLine("Style", meta.style ?: "standard")
        StatusLine("Actions / réponses rapides", "${meta.actionCount} / ${meta.replyActionCount}")
        StatusLine("Conversation système", if (meta.isConversation) "oui" else "non")
        StatusLine("Petite icône", meta.smallIconType)
        StatusLine("Grande icône", if (meta.hasLargeIcon) "présente" else "absente")
        StatusLine("Nom de conversation (système)", if (meta.hasConversationLabel) "fourni" else "absent", meta.hasConversationLabel)
        StatusLine("Photo du contact", if (meta.avatarHint == "aucune") "introuvable dans la notification" else meta.avatarHint, meta.avatarHint != "aucune")
        StatusLine("Visibilité verrouillage", "${LockscreenPolicy.label(meta.visibility)} · réglage ${LockscreenPolicy.label(meta.lockscreenOverride)}")
        if (meta.flags.isNotEmpty()) StatusLine("Indicateurs", meta.flags.joinToString(", "))
        Spacer(Modifier.height(10.dp))
        PillButton("Publier une copie", { vm.mirrorKeyHash(meta.keyHash, delay) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun Compare(label: String, bitmap: Bitmap?, bg: Color, padding: androidx.compose.ui.unit.Dp = 9.dp) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconDisc(bitmap, 44.dp, bg, label, padding = padding)
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = ArsenicColors.Grey)
    }
}
