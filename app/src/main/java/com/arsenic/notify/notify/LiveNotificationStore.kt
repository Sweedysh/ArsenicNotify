package com.arsenic.notify.notify

import android.service.notification.StatusBarNotification
import com.arsenic.notify.diagnostics.NotificationMeta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Notifications actives des apps observées, en MÉMOIRE VIVE uniquement.
 * Nécessaire pour recréer une copie (Labo). Les entrées disparaissent quand l'original
 * est retiré ou quand le processus s'arrête ; rien n'est écrit sur le disque.
 */
class LiveNotificationStore(private val capacity: Int = 64) {

    data class Entry(val sbn: StatusBarNotification, val ranking: RankingInfo, val meta: NotificationMeta)

    /** Vue exposée à l'interface : uniquement des métadonnées. */
    private val _metas = MutableStateFlow<List<NotificationMeta>>(emptyList())
    val metas: StateFlow<List<NotificationMeta>> = _metas.asStateFlow()

    private val entries = LinkedHashMap<String, Entry>()

    @Synchronized
    fun contains(key: String): Boolean = entries.containsKey(key)

    @Synchronized
    fun put(entry: Entry) {
        entries.remove(entry.sbn.key)
        entries[entry.sbn.key] = entry
        while (entries.size > capacity) entries.remove(entries.keys.first())
        publish()
    }

    @Synchronized
    fun remove(key: String) {
        if (entries.remove(key) != null) publish()
    }

    @Synchronized
    fun get(key: String): Entry? = entries[key]

    /** Dernière notification reçue, éventuellement filtrée par paquet. */
    @Synchronized
    fun latest(pkg: String? = null): Entry? =
        entries.values.lastOrNull { pkg == null || it.sbn.packageName == pkg }

    @Synchronized
    fun findByKeyHash(hash: String): Entry? = entries.values.firstOrNull { it.meta.keyHash == hash }

    @Synchronized
    fun clear() {
        entries.clear()
        publish()
    }

    private fun publish() {
        _metas.value = entries.values.map { it.meta }.reversed()
    }
}
