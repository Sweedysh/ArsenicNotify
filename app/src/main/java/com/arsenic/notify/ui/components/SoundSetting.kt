package com.arsenic.notify.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import com.arsenic.notify.core.SoundChoice
import com.arsenic.notify.ui.MainViewModel
import com.arsenic.notify.ui.theme.ArsenicColors

/**
 * Choix d'un son via le sélecteur SYSTÈME (sons Nothing, sons du téléphone, sons ajoutés).
 * Aucune permission n'est nécessaire : c'est Android qui liste et lit les sons.
 *
 * @param current valeur propre à ce niveau (null = hérité).
 * @param effective son réellement utilisé (pour l'affichage et la présélection).
 */
@Composable
fun SoundSetting(
    vm: MainViewModel,
    title: String,
    subtitle: String,
    current: String?,
    effective: String?,
    onPick: (String) -> Unit,
    onReset: (() -> Unit)?,
    resetLabel: String = "Par défaut",
) {
    val name by produceState("…", effective) { value = vm.soundTitle(effective) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri = res.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            // URI nulle = « Silencieux » choisi dans le sélecteur.
            onPick(uri?.toString() ?: SoundChoice.SILENT)
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ArsenicColors.Grey)
        Text(
            "♪  $name",
            style = MaterialTheme.typography.labelLarge,
            color = ArsenicColors.White,
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(
                "Choisir un son",
                {
                    try {
                        launcher.launch(vm.soundPickerIntent(effective, title))
                    } catch (_: ActivityNotFoundException) {
                        vm.notify("Sélecteur de sons indisponible : utilisez « Son et vibration de la copie ».")
                    }
                },
                Modifier.weight(1f),
            )
            if (onReset != null && current != null) PillButton(resetLabel, onReset, Modifier.weight(1f), primary = false)
        }
    }
}
