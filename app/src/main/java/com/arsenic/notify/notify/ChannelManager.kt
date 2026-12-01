package com.arsenic.notify.notify

import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import com.arsenic.notify.R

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
