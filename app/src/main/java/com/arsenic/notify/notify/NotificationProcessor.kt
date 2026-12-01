package com.arsenic.notify.notify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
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

    suspend fun onPosted(sbn: StatusBarNotification, ranking: RankingInfo) {
        profiles.awaitLoaded()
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
    }

    fun onRemoved(sbn: StatusBarNotification, reason: Int) {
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
