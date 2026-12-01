package com.arsenic.notify.notify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.arsenic.notify.diagnostics.DiagType
import com.arsenic.notify.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Service d'écoute des notifications.
 *
 * Batterie : aucun minuteur, aucun sondage, aucun wakelock, aucun service de premier plan.
 * Le système appelle ce service uniquement quand une notification change. Les apps non
 * observées sont écartées dès la première ligne (recherche dans un ensemble en mémoire).
 */
class ArsenicListenerService : NotificationListenerService() {

    private val graph by lazy { applicationContext.graph }

    // Un seul fil logique : l'ordre publication → mise à jour → retrait est respecté.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))

    override fun onListenerConnected() {
        ServiceState.setConnected(true)
        graph.diagnostics.log(DiagType.LISTENER_CONNECTED)
        val active = runCatching { activeNotifications }.getOrNull() ?: emptyArray()
        val ranking = runCatching { currentRanking }.getOrNull()
        scope.launch {
            graph.profiles.awaitLoaded()
            graph.processor.onConnected(active, ranking)
        }
    }

    override fun onListenerDisconnected() {
        ServiceState.setConnected(false)
        graph.diagnostics.log(DiagType.LISTENER_DISCONNECTED)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap?) {
        // Anti-boucle n°1 : on ne traite jamais nos propres notifications.
        if (sbn.packageName == packageName) return
        // Filtre rapide (pas d'allocation) pour les apps non concernées.
        if (!graph.profiles.isObserved(sbn.packageName) && !graph.mirror.registry.contains(sbn.key)) return
        val ranking = RankingInfo.from(rankingMap, sbn.key)
        scope.launch { graph.processor.onPosted(sbn, ranking) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap?, reason: Int) {
        if (sbn.packageName == packageName) {
            scope.launch { graph.processor.onOwnRemoved(sbn, reason) }
            return
        }
        if (!graph.profiles.isObserved(sbn.packageName) && !graph.mirror.registry.contains(sbn.key)) return
        scope.launch { graph.processor.onRemoved(sbn, reason) }
    }

    override fun onDestroy() {
        ServiceState.setConnected(false)
        scope.cancel()
        super.onDestroy()
    }
}
