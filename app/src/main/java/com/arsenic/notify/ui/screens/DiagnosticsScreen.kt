package com.arsenic.notify.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arsenic.notify.core.LockscreenPolicy
import com.arsenic.notify.diagnostics.DeviceInfo
import com.arsenic.notify.diagnostics.DiagEvent
import com.arsenic.notify.diagnostics.DiagType
import com.arsenic.notify.ui.MainViewModel
import com.arsenic.notify.ui.components.ArsenicCard
import com.arsenic.notify.ui.components.DotMatrixText
import com.arsenic.notify.ui.components.PillButton
import com.arsenic.notify.ui.components.SectionLabel
import com.arsenic.notify.ui.components.StatusLine
import com.arsenic.notify.ui.theme.ArsenicColors

@Composable
fun DiagnosticsScreen(vm: MainViewModel) {
    val events by vm.events.collectAsStateWithLifecycle()
    val connected by vm.connected.collectAsStateWithLifecycle()
    val perms by vm.permissions.collectAsStateWithLifecycle()
    // Recalculé quand l'état change (connexion, permissions, nouveaux événements).
    val status = remember(connected, perms, events.size) { vm.statusRows() }
    val channels = remember(events.size) { vm.channelRows() }
    val device = remember { vm.deviceRows() }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            DotMatrixText("DIAG", dot = 4.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Données techniques locales, en mémoire vive. Aucun titre, texte ou nom d’expéditeur n’est enregistré.",
                style = MaterialTheme.typography.bodySmall,
                color = ArsenicColors.Grey,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Copier le rapport", vm::copyReport, Modifier.weight(1f))
                PillButton("Effacer", vm::clearLog, Modifier.weight(1f), primary = false)
            }
            SectionLabel("Appareil")
            ArsenicCard { device.forEach { StatusLine(it.label, it.value, it.ok) } }
            SectionLabel("Service")
            ArsenicCard { status.forEach { StatusLine(it.label, it.value, it.ok) } }
            SectionLabel("Canaux d’Arsenic")
            ArsenicCard {
                if (channels.isEmpty()) Text("Aucun canal.", color = ArsenicColors.Grey)
                channels.forEach { StatusLine(it.label, it.value) }
            }
            SectionLabel("Journal (${events.size})")
        }
        items(events, key = { it.id }) { e -> EventRow(vm, e) }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
private fun EventRow(vm: MainViewModel, e: DiagEvent) {
    val color = when (e.type) {
        DiagType.ERROR, DiagType.LISTENER_DISCONNECTED -> ArsenicColors.Red
        DiagType.MIRROR_POSTED, DiagType.MIRROR_UPDATED, DiagType.LAB_POSTED -> ArsenicColors.White
        else -> ArsenicColors.Grey
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row {
            Text(DeviceInfo.time(e.time), style = MaterialTheme.typography.labelSmall, color = ArsenicColors.DimGrey)
            Spacer(Modifier.width(10.dp))
            Text(e.type.label, style = MaterialTheme.typography.labelMedium, color = color)
            e.packageName?.let {
                Spacer(Modifier.width(10.dp))
                Text(vm.label(it), style = MaterialTheme.typography.labelMedium, color = ArsenicColors.White)
            }
        }
        e.meta?.let { m ->
            Text(
                "${m.keyHash} · ${m.style ?: "standard"} · actions ${m.actionCount} (réponses ${m.replyActionCount}) · " +
                    "petite icône ${m.smallIconType} · grande icône ${if (m.hasLargeIcon) "oui" else "non"} · " +
                    "conv ${if (m.isConversation) "oui" else "non"} · photo ${m.avatarHint} · vis ${LockscreenPolicy.label(m.visibility)}/${LockscreenPolicy.label(m.lockscreenOverride)}" +
                    (if (m.messageCount > 0) " · ${m.messageCount} msg" else "") +
                    (if (m.flags.isNotEmpty()) " · " + m.flags.joinToString(", ") else ""),
                style = MaterialTheme.typography.labelSmall,
                color = ArsenicColors.Grey,
            )
        }
        e.detail?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = ArsenicColors.Grey) }
        HorizontalDivider(Modifier.padding(top = 8.dp), color = ArsenicColors.Outline)
    }
}
