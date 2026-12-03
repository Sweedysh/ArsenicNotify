package com.arsenic.notify.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arsenic.notify.BuildConfig
import com.arsenic.notify.core.TargetApps
import com.arsenic.notify.diagnostics.DeviceInfo
import com.arsenic.notify.ui.MainViewModel
import com.arsenic.notify.ui.components.ArsenicCard
import com.arsenic.notify.ui.components.DotGridBackground
import com.arsenic.notify.ui.components.DotMatrixText
import com.arsenic.notify.ui.components.PillButton
import com.arsenic.notify.ui.components.PulseDot
import com.arsenic.notify.ui.components.SectionLabel
import com.arsenic.notify.ui.components.SoundSetting
import com.arsenic.notify.ui.components.StatusLine
import com.arsenic.notify.ui.components.ToggleRow
import com.arsenic.notify.ui.theme.ArsenicColors
import com.arsenic.notify.util.Perms

@Composable
fun DashboardScreen(vm: MainViewModel, onOpenLab: () -> Unit, onOpenApps: () -> Unit) {
    val perms by vm.permissions.collectAsStateWithLifecycle()
    val connected by vm.connected.collectAsStateWithLifecycle()
    val counters by vm.counters.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val metas by vm.liveMetas.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val paused by vm.paused.collectAsStateWithLifecycle()
    val globalSound by vm.globalSound.collectAsStateWithLifecycle()

    val postLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshPermissions() }
    val ready = perms.listenerAccess && connected && perms.postGranted && !paused

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        // En-tête matriciel
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            DotGridBackground(Modifier.fillMaxSize())
            Column(Modifier.align(Alignment.BottomStart).padding(bottom = 18.dp, start = 4.dp)) {
                DotMatrixText("ARSENIC", dot = 5.dp)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DotMatrixText("NOTIFY", dot = 2.5.dp, color = ArsenicColors.Red)
                    Spacer(Modifier.width(10.dp))
                    Text("v${BuildConfig.VERSION_NAME} · prototype", style = MaterialTheme.typography.labelSmall, color = ArsenicColors.Grey)
                }
            }
            Row(Modifier.align(Alignment.TopEnd).padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (paused) "EN PAUSE" else if (ready) "ACTIF" else "INACTIF", style = MaterialTheme.typography.labelMedium, color = if (ready) ArsenicColors.White else ArsenicColors.Red)
                PulseDot(active = ready)
            }
        }

        SectionLabel("État du service")
        ArsenicCard(highlight = !ready) {
            StatusLine("Accès aux notifications", if (perms.listenerAccess) "ACCORDÉ" else "REQUIS", perms.listenerAccess)
            StatusLine("Service d’écoute", if (connected) "CONNECTÉ" else "DÉCONNECTÉ", connected)
            StatusLine("Publier des notifications", if (perms.postGranted) "AUTORISÉ" else "REQUIS", perms.postGranted)
            AnimatedVisibility(!perms.listenerAccess, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(top = 12.dp)) {
                    Text(
                        "Arsenic lit les notifications entrantes pour pouvoir les recréer. Rien ne quitte le téléphone : l’app n’a pas la permission Internet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArsenicColors.Grey,
                    )
                    Spacer(Modifier.height(12.dp))
                    PillButton("Accorder l’accès", vm::openListenerSettings, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Interrupteur grisé ? APK installé hors store : ouvrez la fiche de l’app › menu ⋮ › « Autoriser les paramètres restreints », puis revenez.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArsenicColors.Grey,
                    )
                    Spacer(Modifier.height(8.dp))
                    PillButton("Fiche de l’app", vm::openAppDetails, Modifier.fillMaxWidth(), primary = false)
                }
            }
            AnimatedVisibility(perms.listenerAccess && !connected) {
                Text(
                    "Accès accordé mais service pas encore lié. Patientez quelques secondes ; sinon désactivez puis réactivez l’accès.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArsenicColors.Grey,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            AnimatedVisibility(!perms.postGranted) {
                PillButton(
                    "Autoriser les notifications",
                    {
                        if (Perms.postPermissionExists) postLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.openAppDetails()
                    },
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
        }

        SectionLabel("Remplacement des notifications")
        ArsenicCard(highlight = paused) {
            ToggleRow(
                "Arsenic actif",
                if (paused) "En pause : aucune notification n’est recopiée ni masquée."
                else "Les notifications des apps prises en charge sont remplacées par les copies Arsenic.",
                !paused,
                { on -> vm.setPaused(!on) },
            )
            PillButton("Ajouter la tuile aux réglages rapides", vm::requestAddTile, Modifier.fillMaxWidth().padding(top = 8.dp), primary = false)
            SoundSetting(
                vm,
                title = "Son par défaut des copies",
                subtitle = "Pour toutes les apps sans son personnalisé. Les sons Nothing sont dans la liste du téléphone.",
                current = globalSound,
                effective = globalSound,
                onPick = vm::setGlobalSound,
                onReset = { vm.setGlobalSound(null) },
                resetLabel = "Son du téléphone",
            )
        }

        SectionLabel("Écran de verrouillage")
        ArsenicCard(onClick = onOpenLab) {
            val a17 = DeviceInfo.launcherIconBehaviourExpected()
            Text(
                if (a17) "Android 17 détecté : les cartes affichent par défaut l’icône du lanceur de l’app qui publie."
                else "Android < 17 : les cartes affichent la petite icône (monochrome) fournie par l’app.",
                style = MaterialTheme.typography.bodyMedium,
                color = ArsenicColors.White,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Le Labo publie 4 variantes (A–D) pour mesurer ce que Nothing OS accepte réellement, dans le volet et sur l’écran verrouillé.",
                style = MaterialTheme.typography.bodySmall,
                color = ArsenicColors.Grey,
            )
            Spacer(Modifier.height(12.dp))
            Text("OUVRIR LE LABO  →", style = MaterialTheme.typography.labelLarge, color = ArsenicColors.Red)
        }

        SectionLabel("Activité de la session")
        ArsenicCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("REÇUES", counters.values.sum().toString())
                Metric("EN MÉMOIRE", metas.size.toString())
                Metric("COPIES", vm.activeMirrorCount().toString())
                Metric("PROFILS", profiles.values.count { it.enabled }.toString())
            }
            Spacer(Modifier.height(14.dp))
            TargetApps.priority.forEach { pkg ->
                StatusLine(vm.label(pkg), (counters[pkg] ?: 0).toString(), null)
            }
            events.firstOrNull()?.let { e ->
                Spacer(Modifier.height(10.dp))
                Text(
                    "Dernier événement : ${DeviceInfo.time(e.time)} · ${e.type.label}" + (e.packageName?.let { " · ${vm.label(it)}" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = ArsenicColors.Grey,
                )
            }
        }

        SectionLabel("Personnalisation")
        ArsenicCard(onClick = onOpenApps) {
            Text("Icônes monochromes, couleur, style matriciel et copie automatique, application par application.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Text("CHOISIR LES APPS  →", style = MaterialTheme.typography.labelLarge, color = ArsenicColors.Red)
        }

        SectionLabel("Confidentialité")
        Text(
            "• Aucune permission Internet, aucun serveur, aucune télémétrie, aucune publicité.\n" +
                "• Le contenu des messages reste en mémoire vive le temps de l’affichage et n’est jamais écrit sur le disque.\n" +
                "• v0.1.0 ne supprime jamais une notification d’origine.",
            style = MaterialTheme.typography.bodySmall,
            color = ArsenicColors.Grey,
        )
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        DotMatrixText(value, dot = 3.dp, animate = false)
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = ArsenicColors.Grey)
    }
}
