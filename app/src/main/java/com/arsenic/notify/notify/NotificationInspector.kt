package com.arsenic.notify.notify

import android.app.Notification
import android.graphics.drawable.Icon
import android.os.Parcelable
import android.service.notification.StatusBarNotification
import androidx.core.os.BundleCompat
import com.arsenic.notify.diagnostics.NotificationMeta

/** Extrait la STRUCTURE d'une notification, sans jamais lire son texte. */
object NotificationInspector {

    fun inspect(sbn: StatusBarNotification, ranking: RankingInfo): NotificationMeta {
        val n = sbn.notification
        val extras = n.extras
        val actions = n.actions.orEmpty()
        val messages = BundleCompat.getParcelableArray(extras, Notification.EXTRA_MESSAGES, Parcelable::class.java)
        return NotificationMeta(
            keyHash = keyHash(sbn.key),
            packageName = sbn.packageName,
            postTime = sbn.postTime,
            category = n.category,
            channelId = n.channelId,
            style = extras.getString(Notification.EXTRA_TEMPLATE)?.substringAfterLast('$'),
            actionCount = actions.size,
            replyActionCount = actions.count { !it.remoteInputs.isNullOrEmpty() },
            hasContentIntent = n.contentIntent != null,
            hasLargeIcon = n.getLargeIcon() != null,
            smallIconType = iconType(n.smallIcon),
            flags = flags(n),
            visibility = n.visibility,
            lockscreenOverride = ranking.lockscreenVisibilityOverride,
            importance = ranking.importance,
            isConversation = ranking.isConversation,
            hasShortcutId = !n.shortcutId.isNullOrEmpty(),
            messageCount = messages?.size ?: 0,
            hasPublicVersion = n.publicVersion != null,
            avatarHint = runCatching { ConversationResolver.avatarHint(n) }.getOrDefault("?"),
            hasConversationLabel = !ranking.conversationLabel.isNullOrBlank(),
        )
    }

    /** Empreinte courte de la clé (la clé brute peut contenir un identifiant de conversation). */
    fun keyHash(key: String): String = "#" + Integer.toHexString(key.hashCode()).padStart(8, '0')

    fun iconType(icon: Icon?): String = when (icon?.type) {
        null -> "AUCUNE"
        Icon.TYPE_RESOURCE -> "RESSOURCE"
        Icon.TYPE_BITMAP -> "BITMAP"
        Icon.TYPE_ADAPTIVE_BITMAP -> "BITMAP ADAPTATIF"
        Icon.TYPE_DATA -> "DONNÉES"
        Icon.TYPE_URI -> "URI"
        Icon.TYPE_URI_ADAPTIVE_BITMAP -> "URI ADAPTATIF"
        else -> "TYPE ${icon.type}"
    }

    private fun flags(n: Notification): List<String> = buildList {
        val f = n.flags
        if (f and Notification.FLAG_GROUP_SUMMARY != 0) add("RÉSUMÉ DE GROUPE")
        if (f and Notification.FLAG_ONGOING_EVENT != 0) add("EN COURS")
        if (f and Notification.FLAG_FOREGROUND_SERVICE != 0) add("SERVICE 1ER PLAN")
        if (f and Notification.FLAG_AUTO_CANCEL != 0) add("AUTO-ANNULATION")
        if (f and Notification.FLAG_LOCAL_ONLY != 0) add("LOCAL")
        if (f and Notification.FLAG_ONLY_ALERT_ONCE != 0) add("ALERTE UNIQUE")
        if (n.group != null) add("GROUPÉE")
    }
}
