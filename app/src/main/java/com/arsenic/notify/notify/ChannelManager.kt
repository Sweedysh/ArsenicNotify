package com.arsenic.notify.notify

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import com.arsenic.notify.R
import com.arsenic.notify.core.CopyLevel

/**
 * Canaux de notification d'Arsenic.
 *  - « Labo » : tests, importance haute pour réveiller l'écran verrouillé.
 *  - Un canal « Miroir · <app> » par application source : l'utilisateur peut régler
 *    indépendamment, dans les paramètres système, l'affichage de chaque copie sur
 *    l'écran de verrouillage. Ces canaux sont SILENCIEUX (pas de son ni de vibration)
 *    pour ne pas doubler l'alerte de l'original, mais restent « alertants » afin
 *    d'apparaître sur l'écran verrouillé.
 */
class ChannelManager(private val context: Context) {

    companion object {
        const val CH_LAB = "arsenic_lab"
        const val GROUP_MIRRORS = "arsenic_mirrors"
        fun mirrorChannelId(pkg: String) = "mirror_$pkg"

        /** Canal « alerte » : son, vibration et bannière (la copie remplace l'alerte de l'original). */
        fun alertChannelId(pkg: String) = "mirror_alert_$pkg"

        fun channelFor(pkg: String, alerting: Boolean) = if (alerting) alertChannelId(pkg) else mirrorChannelId(pkg)
        fun quietChannelId(pkg: String) = "mirror_quiet_$pkg"
        fun soundChannelId(pkg: String) = "mirror_sound_$pkg"
    }

    private val nm: NotificationManager = context.getSystemService(NotificationManager::class.java)

    fun ensureBaseChannels() {
        nm.createNotificationChannelGroup(
            NotificationChannelGroup(GROUP_MIRRORS, context.getString(R.string.channel_group_mirrors)),
        )
        if (nm.getNotificationChannel(CH_LAB) == null) {
            val lab = NotificationChannel(CH_LAB, context.getString(R.string.channel_lab_name), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_lab_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(lab)
        }
    }

    /** Canal principal de la copie selon le mode choisi (réglages du profil). */
    fun ensureFor(pkg: String, label: String, alerting: Boolean): String =
        if (alerting) ensureAlertChannel(pkg, label) else ensureMirrorChannel(pkg, label)

    /** Canal correspondant au niveau d'alerte de la copie (calqué sur l'original). */
    fun ensureFor(pkg: String, label: String, level: CopyLevel): String = when (level) {
        CopyLevel.QUIET -> ensure(quietChannelId(pkg), R.string.channel_quiet_name, R.string.channel_quiet_desc, label, NotificationManager.IMPORTANCE_LOW, sound = false)
        CopyLevel.VISIBLE -> ensureMirrorChannel(pkg, label)
        CopyLevel.SOUND -> ensure(soundChannelId(pkg), R.string.channel_sound_name, R.string.channel_sound_desc, label, NotificationManager.IMPORTANCE_DEFAULT, sound = true)
        CopyLevel.ALERT -> ensureAlertChannel(pkg, label)
    }

    private fun ensure(id: String, nameRes: Int, descRes: Int, label: String, importance: Int, sound: Boolean): String {
        if (nm.getNotificationChannel(id) == null) {
            val ch = NotificationChannel(id, context.getString(nameRes, label), importance).apply {
                description = context.getString(descRes, label)
                group = GROUP_MIRRORS
                if (!sound) setSound(null, null)
                enableVibration(sound)
                setShowBadge(true)
            }
            nm.createNotificationChannel(ch)
        }
        return id
    }

    /**
     * Canal sonore à importance haute : la copie sonne, vibre et s'affiche en bannière.
     * Le son et la vibration restent réglables par l'utilisateur dans les paramètres système.
     */
    fun ensureAlertChannel(pkg: String, label: String): String {
        val id = alertChannelId(pkg)
        if (nm.getNotificationChannel(id) == null) {
            val ch = NotificationChannel(id, context.getString(R.string.channel_alert_name, label), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_alert_desc, label)
                group = GROUP_MIRRORS
                enableVibration(true)
                setShowBadge(true)
            }
            nm.createNotificationChannel(ch)
        }
        return id
    }

    fun ensureMirrorChannel(pkg: String, label: String): String {
        val id = mirrorChannelId(pkg)
        if (nm.getNotificationChannel(id) == null) {
            val ch = NotificationChannel(id, context.getString(R.string.channel_mirror_name, label), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = context.getString(R.string.channel_mirror_desc, label)
                group = GROUP_MIRRORS
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(true)
            }
            nm.createNotificationChannel(ch)
        }
        return id
    }

    data class ChannelInfo(val id: String, val name: String, val importance: Int, val lockscreenVisibility: Int, val hasSound: Boolean)

    fun channels(): List<ChannelInfo> = nm.notificationChannels.map {
        ChannelInfo(it.id, it.name.toString(), it.importance, it.lockscreenVisibility, it.sound != null)
    }
}
