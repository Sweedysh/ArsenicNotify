package com.arsenic.notify.notify

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import com.arsenic.notify.R
import com.arsenic.notify.core.CopyLevel
import com.arsenic.notify.core.SoundChoice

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

        private val NOTIFICATION_AUDIO: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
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
    fun ensureFor(pkg: String, label: String, alerting: Boolean, sound: String? = null): String =
        ensureFor(pkg, label, if (alerting) CopyLevel.ALERT else CopyLevel.VISIBLE, sound)

    /**
     * Canal correspondant au niveau d'alerte de la copie (calqué sur l'original) et au son choisi.
     * Android interdit de changer le son d'un canal existant : chaque son a donc son propre canal,
     * et l'ancien canal de la même famille est supprimé quand le son change.
     */
    fun ensureFor(pkg: String, label: String, level: CopyLevel, sound: String? = null): String = when (level) {
        CopyLevel.QUIET -> create(quietChannelId(pkg), R.string.channel_quiet_name, R.string.channel_quiet_desc, label, NotificationManager.IMPORTANCE_LOW, SoundChoice.SILENT, vibrate = false)
        CopyLevel.VISIBLE -> ensureMirrorChannel(pkg, label)
        CopyLevel.SOUND -> withSound(soundChannelId(pkg), R.string.channel_sound_name, R.string.channel_sound_desc, label, NotificationManager.IMPORTANCE_DEFAULT, sound)
        CopyLevel.ALERT -> withSound(alertChannelId(pkg), R.string.channel_alert_name, R.string.channel_alert_desc, label, NotificationManager.IMPORTANCE_HIGH, sound)
    }

    private fun withSound(base: String, nameRes: Int, descRes: Int, label: String, importance: Int, sound: String?): String {
        val id = base + SoundChoice.channelSuffix(sound)
        if (nm.getNotificationChannel(id) == null) {
            create(id, nameRes, descRes, label, importance, sound, vibrate = true)
            // Ancien son de la même famille (même app, même niveau) : canal supprimé.
            nm.notificationChannels
                .filter { it.id != id && SoundChoice.sameFamily(it.id, base) }
                .forEach { nm.deleteNotificationChannel(it.id) }
        }
        return id
    }

    private fun create(id: String, nameRes: Int, descRes: Int, label: String, importance: Int, sound: String?, vibrate: Boolean): String {
        if (nm.getNotificationChannel(id) == null) {
            val ch = NotificationChannel(id, context.getString(nameRes, label), importance).apply {
                description = context.getString(descRes, label)
                group = GROUP_MIRRORS
                when (sound) {
                    null -> Unit // son de notification par défaut du téléphone
                    SoundChoice.SILENT -> setSound(null, null)
                    else -> setSound(Uri.parse(sound), NOTIFICATION_AUDIO)
                }
                enableVibration(vibrate)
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
