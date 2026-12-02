package com.arsenic.notify.notify

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.os.BundleCompat
import com.arsenic.notify.icons.IconLoading

/**
 * Identité d'une conversation, reconstituée EN MÉMOIRE à partir de la notification d'origine.
 * @property key clé stable de la conversation (sert à nommer le raccourci, jamais affichée).
 * @property name nom du contact ou du groupe, tel que l'app d'origine l'affiche.
 * @property avatar photo du contact (ou du groupe) si la notification la contient.
 * @property avatarSource provenance de la photo, pour le diagnostic.
 */
data class ConversationIdentity(
    val key: String,
    val name: CharSequence,
    val avatar: Bitmap?,
    val avatarSource: String,
    val isGroup: Boolean,
)

/**
 * Retrouve le nom et la photo du contact.
 *
 * Limite Android : la photo affichée par le système sur l'original provient souvent du
 * RACCOURCI de l'app d'origine, dont l'icône n'est pas lisible par une app tierce
 * (ShortcutInfo.getIcon est réservé au système et au lanceur). On cherche donc la photo
 * dans la notification elle-même, par ordre de fiabilité.
 */
class ConversationResolver(private val context: Context) {

    companion object {
        /** Valeur de Notification.EXTRA_CONVERSATION_ICON (constante masquée du SDK). */
        const val EXTRA_CONVERSATION_ICON = "android.conversationIcon"

        const val SOURCE_NONE = "aucune"

        /** Indique où se trouve une photo de contact, sans rien charger (diagnostic). */
        fun avatarHint(n: Notification): String {
            val ex = n.extras
            val messaging = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
            return when {
                messaging?.messages?.any { it.person?.icon != null } == true -> "avatar de l'expéditeur"
                n.getLargeIcon() != null -> "grande icône"
                ex.containsKey(EXTRA_CONVERSATION_ICON) -> "icône de conversation"
                peopleIcons(ex).isNotEmpty() -> "liste de personnes"
                else -> SOURCE_NONE
            }
        }

        private fun peopleIcons(ex: android.os.Bundle): List<Icon> =
            BundleCompat.getParcelableArrayList(ex, Notification.EXTRA_PEOPLE_LIST, android.app.Person::class.java)
                ?.mapNotNull { it.icon }
                .orEmpty()
    }

    fun resolve(
        sbn: StatusBarNotification,
        ranking: RankingInfo,
        messaging: NotificationCompat.MessagingStyle?,
        appLabel: String,
    ): ConversationIdentity {
        val n = sbn.notification
        val ex = n.extras
        val isGroup = messaging?.isGroupConversation == true
        // Dernier message reçu (person == null signifie « envoyé par l'utilisateur »).
        val lastIncoming = messaging?.messages?.lastOrNull { !it.person?.name.isNullOrBlank() }
        val sender = lastIncoming?.person

        val name: CharSequence = ranking.conversationLabel?.takeIf { it.isNotBlank() }
            ?: messaging?.conversationTitle?.takeIf { it.isNotBlank() }
            ?: sender?.name?.takeIf { it.isNotBlank() }
            ?: ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.takeIf { it.isNotBlank() }
            ?: ex.getCharSequence(Notification.EXTRA_TITLE)?.takeIf { it.isNotBlank() }
            ?: appLabel

        val key = ranking.conversationShortcutId
            ?: n.shortcutId
            ?: (if (isGroup) messaging?.conversationTitle?.toString() else sender?.key ?: sender?.name?.toString())
            ?: name.toString()

        val candidates: List<Pair<String, () -> Bitmap?>> = buildList {
            if (!isGroup) add("avatar de l'expéditeur" to { IconLoading.bitmap(context, sender?.icon) })
            add("grande icône" to { IconLoading.bitmap(context, n.getLargeIcon()) })
            add("icône de conversation" to {
                IconLoading.bitmap(context, BundleCompat.getParcelable(ex, EXTRA_CONVERSATION_ICON, Icon::class.java))
            })
            add("liste de personnes" to { peopleIcons(ex).firstNotNullOfOrNull { IconLoading.bitmap(context, it) } })
        }
        for ((source, load) in candidates) {
            load()?.let { return ConversationIdentity(key, name, it, source, isGroup) }
        }
        return ConversationIdentity(key, name, null, SOURCE_NONE, isGroup)
    }
}
