package com.arsenic.notify.notify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.arsenic.notify.core.HiddenOriginals
import com.arsenic.notify.data.ProfileRepository
import com.arsenic.notify.diagnostics.DiagType
import com.arsenic.notify.diagnostics.DiagnosticsLog

/**
 * Orchestration des événements du service d'écoute :
 * filtrage → inspection (sans contenu) → mémoire vive → copie éventuelle.
 */
class NotificationProcessor(
    private val profiles: ProfileRepository,
    private val live: LiveNotificationStore,
    private val diag: DiagnosticsLog,
    private val mirror: MirrorEngine,
) {
    /** Accès au service d'écoute pour masquer un original (null tant que le service n'est pas connecté). */
    interface Hider {
        fun hide(key: String)
        fun active(pkg: String): List<StatusBarNotification>
    }

    @Volatile
    var hider: Hider? = null

    val hidden = HiddenOriginals()

    suspend fun onPosted(sbn: StatusBarNotification, ranking: RankingInfo) {
        profiles.awaitLoaded()
        if (profiles.paused.value) return
        val pkg = sbn.packageName
        val followed = mirror.registry.contains(sbn.key)
        if (!profiles.isObserved(pkg) && !followed) return

        val isUpdate = live.contains(sbn.key)
        val meta = NotificationInspector.inspect(sbn, ranking)
        live.put(LiveNotificationStore.Entry(sbn, ranking, meta))
        diag.log(if (isUpdate) DiagType.UPDATED else DiagType.POSTED, pkg, meta)

        val profile = profiles.profileFor(pkg)
        if ((profile.enabled && profile.autoMirror) || followed) {
            // Une copie créée depuis le Labo suit aussi les mises à jour de son original.
            mirror.mirror(sbn, ranking, profile, MirrorEngine.Origin.AUTO)
        }
        if (profile.enabled && profile.hideOriginal) maybeHide(sbn)
    }

    /**
     * Masque l'original UNIQUEMENT si sa copie est réellement affichée. Les résumés de groupe
     * (jamais recopiés) sont masqués quand leur groupe n'a plus d'enfant visible, sinon le logo
     * coloré resterait dans le volet.
     */
    private fun maybeHide(sbn: StatusBarNotification) {
        val h = hider ?: return
        val isSummary = sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
        if (isSummary) {
            val visibleChildren = h.active(sbn.packageName).filter {
                it.groupKey == sbn.groupKey && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 && !hidden.contains(it.key)
            }
            if (visibleChildren.isEmpty()) hide(h, sbn)
            return
        }
        if (!mirror.registry.isActive(sbn.key) || !mirror.canPost()) return
        hide(h, sbn)
        // Le résumé du groupe n'a-t-il plus d'autre enfant visible ?
        val sameGroup = h.active(sbn.packageName).filter { it.groupKey == sbn.groupKey && it.key != sbn.key }
        val others = sameGroup.filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 && !hidden.contains(it.key) }
        if (others.isEmpty()) {
            sameGroup.filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 }.forEach { hide(h, it) }
        }
    }

    private fun hide(h: Hider, sbn: StatusBarNotification) {
        hidden.mark(sbn.key)
        h.hide(sbn.key)
        diag.log(DiagType.ORIGINAL_HIDDEN, sbn.packageName, detail = NotificationInspector.keyHash(sbn.key))
    }

    fun onRemoved(sbn: StatusBarNotification, reason: Int) {
        // Masquage volontaire par Arsenic (directement ou via le résumé de groupe) : la copie reste affichée.
        if (reason in HIDE_REASONS && hidden.consume(sbn.key)) {
            live.remove(sbn.key)
            return
        }
        if (live.contains(sbn.key)) {
            live.remove(sbn.key)
            diag.log(DiagType.REMOVED, sbn.packageName, detail = reasonLabel(reason))
        }
        mirror.onSourceRemoved(sbn.key, sbn.packageName)
    }

    fun onOwnRemoved(sbn: StatusBarNotification, reason: Int) = mirror.onOwnRemoved(sbn, reason)

    fun onConnected(active: Array<StatusBarNotification>, rankingMap: NotificationListenerService.RankingMap?) {
        for (sbn in active) {
            if (sbn.packageName == mirror.ownPackage || !profiles.isObserved(sbn.packageName)) continue
            val ranking = RankingInfo.from(rankingMap, sbn.key)
            live.put(LiveNotificationStore.Entry(sbn, ranking, NotificationInspector.inspect(sbn, ranking)))
        }
        mirror.resync(active)
    }

    companion object {
        private val HIDE_REASONS = setOf(
            NotificationListenerService.REASON_LISTENER_CANCEL,
            NotificationListenerService.REASON_LISTENER_CANCEL_ALL,
            NotificationListenerService.REASON_GROUP_SUMMARY_CANCELED,
        )

        fun reasonLabel(reason: Int): String = when (reason) {
            NotificationListenerService.REASON_CLICK -> "touchée"
            NotificationListenerService.REASON_CANCEL -> "balayée"
            NotificationListenerService.REASON_CANCEL_ALL -> "tout effacer"
            NotificationListenerService.REASON_APP_CANCEL -> "retirée par l'app"
            NotificationListenerService.REASON_APP_CANCEL_ALL -> "retirées par l'app"
            NotificationListenerService.REASON_LISTENER_CANCEL -> "retirée par un écouteur"
            NotificationListenerService.REASON_GROUP_SUMMARY_CANCELED -> "résumé de groupe retiré"
            NotificationListenerService.REASON_SNOOZED -> "mise en attente"
            NotificationListenerService.REASON_TIMEOUT -> "expirée"
            NotificationListenerService.REASON_PACKAGE_BANNED -> "notifications de l'app bloquées"
            NotificationListenerService.REASON_CHANNEL_BANNED -> "canal bloqué"
            else -> "raison $reason"
        }
    }
}
