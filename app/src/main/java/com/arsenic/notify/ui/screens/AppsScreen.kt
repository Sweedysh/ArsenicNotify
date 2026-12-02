package com.arsenic.notify.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.data.InstalledApp
import com.arsenic.notify.ui.MainViewModel
import com.arsenic.notify.ui.components.ArsenicSwitch
import com.arsenic.notify.ui.components.BitmapImage
import com.arsenic.notify.ui.components.DotMatrixText
import com.arsenic.notify.ui.components.SectionLabel
import com.arsenic.notify.ui.theme.ArsenicColors

@Composable
fun AppsScreen(vm: MainViewModel, onOpenApp: (String) -> Unit) {
    val apps by vm.apps.collectAsStateWithLifecycle()
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.padding(top = 20.dp))
        DotMatrixText("APPS", dot = 4.dp)
        Spacer(Modifier.padding(top = 6.dp))
        Text(
            "Toutes les apps sont prises en charge par défaut (sauf le système). Touchez une app pour régler son icône, sa couleur et le remplacement.",
            style = MaterialTheme.typography.bodySmall,
            color = ArsenicColors.Grey,
        )
        var confirmReset by remember { mutableStateOf(false) }
        Text(
            "RÉGLAGES DE BASE POUR TOUTES LES APPS",
            style = MaterialTheme.typography.labelMedium,
            color = ArsenicColors.Red,
            modifier = Modifier
                .padding(top = 10.dp)
                .clickable { confirmReset = true }
                .padding(vertical = 6.dp),
        )
        if (confirmReset) {
            AlertDialog(
                onDismissRequest = { confirmReset = false },
                containerColor = ArsenicColors.CardHigh,
                title = { Text("Réglages de base") },
                text = {
                    Text(
                        "Toutes les apps reviennent aux réglages de base : original masqué, la copie prend le relais des alertes, " +
                            "photo du contact pour les messageries, gris clair. Vos réglages personnalisés seront perdus.",
                    )
                },
                confirmButton = {
                    TextButton(onClick = { confirmReset = false; vm.resetAllProfiles() }) { Text("APPLIQUER", color = ArsenicColors.Red) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmReset = false }) { Text("ANNULER", color = ArsenicColors.Grey) }
                },
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Rechercher", color = ArsenicColors.DimGrey) },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ArsenicColors.Red,
                unfocusedBorderColor = ArsenicColors.Outline,
                cursorColor = ArsenicColors.Red,
            ),
        )

        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = ArsenicColors.Red) }
            return@Column
        }
        val filtered = remember(list, query) {
            if (query.isBlank()) list else list.filter { it.label.contains(query, true) || it.packageName.contains(query, true) }
        }
        val priority = filtered.filter { it.isPriority }
        val others = filtered.filterNot { it.isPriority }

        LazyColumn(Modifier.fillMaxSize()) {
            if (priority.isNotEmpty()) {
                item(key = "h1") { SectionLabel("Prioritaires") }
                items(priority, key = { it.packageName }) { app ->
                    AppRow(vm, app, profiles[app.packageName] ?: AppProfile.defaultFor(app.packageName), onOpenApp)
                }
            }
            if (filtered.isEmpty()) {
                item(key = "vide") {
                    Text("Aucune application trouvée.", style = MaterialTheme.typography.bodyMedium, color = ArsenicColors.Grey)
                }
            }
            item(key = "h2") { SectionLabel("Toutes les applications (${others.size})") }
            items(others, key = { it.packageName }) { app ->
                AppRow(vm, app, profiles[app.packageName] ?: AppProfile.defaultFor(app.packageName), onOpenApp)
            }
            item(key = "end") { Spacer(Modifier.padding(bottom = 24.dp)) }
        }
    }
}

@Composable
private fun AppRow(vm: MainViewModel, app: InstalledApp, profile: AppProfile, onOpenApp: (String) -> Unit) {
    val px = with(LocalDensity.current) { 40.dp.roundToPx() }
    val icon by produceState<android.graphics.Bitmap?>(null, app.packageName) { value = vm.appIcon(app.packageName, px) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onOpenApp(app.packageName) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BitmapImage(icon, 40.dp, null)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (profile.enabled) (if (profile.autoMirror) "personnalisée · copie auto" else "personnalisée") else app.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = if (profile.enabled) ArsenicColors.Red else ArsenicColors.DimGrey,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ArsenicSwitch(profile.enabled, { checked -> vm.update(app.packageName) { it.copy(enabled = checked) } })
    }
}
