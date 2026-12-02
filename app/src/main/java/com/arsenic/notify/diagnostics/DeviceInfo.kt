package com.arsenic.notify.diagnostics

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.arsenic.notify.BuildConfig
import com.arsenic.notify.core.LockscreenPolicy
import com.arsenic.notify.notify.ServiceState
import com.arsenic.notify.util.Perms
import com.arsenic.notify.util.SystemIntents
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Informations techniques locales sur l'appareil et l'état d'Arsenic (aucune donnée personnelle). */
object DeviceInfo {

    data class Row(val label: String, val value: String, val ok: Boolean? = null)

    const val API_ANDROID_17 = 37

    fun isNothing(): Boolean = Build.MANUFACTURER.equals("Nothing", ignoreCase = true) ||
        Build.BRAND.equals("Nothing", ignoreCase = true)

    /** Vrai si l'appareil tourne sous Android 17+ (icône du lanceur dans les cartes par défaut). */
    fun launcherIconBehaviourExpected(): Boolean = Build.VERSION.SDK_INT >= API_ANDROID_17

    fun device(): List<Row> = listOf(
        Row("Fabricant", "${Build.MANUFACTURER} (${Build.BRAND})"),
        Row("Modèle", "${Build.MODEL} · ${Build.DEVICE}"),
        Row("Android", "${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}"),
        Row("Build", Build.DISPLAY),
        Row("Correctif sécurité", Build.VERSION.SECURITY_PATCH),
        Row("Nothing OS détecté", if (isNothing()) "oui" else "non", isNothing()),
        Row(
            "Icône du lanceur imposée (Android 17)",
            if (launcherIconBehaviourExpected()) "attendue — tester les variantes A/B" else "non (Android < 17)",
        ),
        Row("Arsenic", "${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE})"),
    )

    fun status(context: Context): List<Row> {
        val nm = context.getSystemService(NotificationManager::class.java)
        val km = context.getSystemService(KeyguardManager::class.java)
        val pm = context.getSystemService(PowerManager::class.java)
        val access = SystemIntents.hasListenerAccess(context)
        val post = Perms.postGranted(context)
        val since = ServiceState.connectedSince.value
        return listOf(
            Row("Accès aux notifications", if (access) "accordé" else "refusé", access),
            Row(
                "Service d'écoute",
                if (ServiceState.connected.value) "connecté" + (since?.let { " depuis ${time(it)}" } ?: "") else "déconnecté",
                ServiceState.connected.value,
            ),
            Row("Permission de publier", if (post) "accordée" else "refusée", post),
            Row("Notifications d'Arsenic", if (nm.areNotificationsEnabled()) "activées" else "désactivées", nm.areNotificationsEnabled()),
            Row("Écran verrouillé sécurisé", if (km.isDeviceSecure) "oui (code/empreinte)" else "non"),
            Row("Mode Ne pas déranger", interruption(nm.currentInterruptionFilter)),
            Row("Optimisation batterie ignorée", if (pm.isIgnoringBatteryOptimizations(context.packageName)) "oui" else "non (normal)"),
        )
    }

    fun channels(context: Context): List<Row> {
        val nm = context.getSystemService(NotificationManager::class.java)
        return nm.notificationChannels.map {
            Row(
                it.name.toString(),
                "importance ${it.importance} · verrouillage ${LockscreenPolicy.label(it.lockscreenVisibility)}" +
                    if (it.sound == null) " · silencieux" else "",
            )
        }
    }

    fun interruption(f: Int): String = when (f) {
        NotificationManager.INTERRUPTION_FILTER_ALL -> "désactivé"
        NotificationManager.INTERRUPTION_FILTER_PRIORITY -> "prioritaires seulement"
        NotificationManager.INTERRUPTION_FILTER_ALARMS -> "alarmes seulement"
        NotificationManager.INTERRUPTION_FILTER_NONE -> "silence total"
        else -> "inconnu"
    }

    fun time(t: Long): String = SimpleDateFormat("HH:mm:ss", Locale.FRANCE).format(Date(t))

    /** Rapport texte à copier (technique uniquement : aucun titre ni contenu de message). */
    fun report(context: Context, events: List<DiagEvent>): String = buildString {
        appendLine("ARSENIC NOTIFY — RAPPORT DE DIAGNOSTIC (aucun contenu de message)")
        appendLine("Généré : ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.FRANCE).format(Date())}")
        appendLine()
        appendLine("[Appareil]")
        device().forEach { appendLine("${it.label} : ${it.value}") }
        appendLine()
        appendLine("[État]")
        status(context).forEach { appendLine("${it.label} : ${it.value}") }
        appendLine()
        appendLine("[Canaux d'Arsenic]")
        channels(context).forEach { appendLine("${it.label} : ${it.value}") }
        appendLine()
        appendLine("[Événements récents]")
        events.take(80).forEach { e ->
            append(time(e.time)).append("  ").append(e.type.label)
            e.packageName?.let { append("  ").append(it) }
            e.meta?.let { m ->
                append("  [").append(m.keyHash).append(" style=").append(m.style ?: "—")
                append(" actions=").append(m.actionCount).append(" réponses=").append(m.replyActionCount)
                append(" petiteIcône=").append(m.smallIconType).append(" grandeIcône=").append(m.hasLargeIcon)
                append(" conv=").append(m.isConversation).append(" photo=").append(m.avatarHint).append(" vis=").append(LockscreenPolicy.label(m.visibility))
                append(" override=").append(LockscreenPolicy.label(m.lockscreenOverride)).append("]")
            }
            e.detail?.let { append("  ").append(it) }
            appendLine()
        }
    }
}
