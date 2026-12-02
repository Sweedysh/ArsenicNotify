package com.arsenic.notify.notify

import android.service.notification.NotificationListenerService
import com.arsenic.notify.core.LockscreenPolicy

/**
 * Instantané des informations de classement fournies par le système pour une notification.
 * `lockscreenVisibilityOverride` reflète le réglage « écran de verrouillage » choisi par
 * l'utilisateur pour l'app ou le canal d'origine : on s'en sert pour ne pas l'outrepasser.
 */
data class RankingInfo(
    val lockscreenVisibilityOverride: Int,
    val importance: Int,
    val isConversation: Boolean,
    val channelId: String?,
    /** Nom de la conversation selon le raccourci de l'app d'origine (mémoire vive uniquement). */
    val conversationLabel: CharSequence? = null,
    val conversationShortcutId: String? = null,
) {
    companion object {
        val EMPTY = RankingInfo(LockscreenPolicy.NO_OVERRIDE, -1000, false, null)

        fun from(map: NotificationListenerService.RankingMap?, key: String): RankingInfo {
            if (map == null) return EMPTY
            val r = NotificationListenerService.Ranking()
            if (!map.getRanking(key, r)) return EMPTY
            return RankingInfo(
                lockscreenVisibilityOverride = r.lockscreenVisibilityOverride,
                importance = r.importance,
                isConversation = r.isConversation,
                channelId = r.channel?.id,
                conversationLabel = r.conversationShortcutInfo?.shortLabel,
                conversationShortcutId = r.conversationShortcutInfo?.id,
            )
        }
    }
}
