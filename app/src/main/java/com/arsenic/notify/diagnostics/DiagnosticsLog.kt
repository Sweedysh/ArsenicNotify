package com.arsenic.notify.diagnostics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class DiagType(val label: String) {
    LISTENER_CONNECTED("SERVICE CONNECTÉ"),
    LISTENER_DISCONNECTED("SERVICE DÉCONNECTÉ"),
    POSTED("REÇUE"),
    UPDATED("MISE À JOUR"),
    REMOVED("RETIRÉE"),
    MIRROR_POSTED("COPIE PUBLIÉE"),
    MIRROR_UPDATED("COPIE MAJ"),
    MIRROR_CANCELLED("COPIE RETIRÉE"),
    MIRROR_SKIPPED("COPIE IGNORÉE"),
    LAB_POSTED("TEST PUBLIÉ"),
    ORIGINAL_HIDDEN("ORIGINAL MASQUÉ"),
    ERROR("ERREUR"),
}

/**
 * Métadonnées techniques d'une notification. AUCUN titre, texte, nom d'expéditeur
 * ni contenu de message n'est conservé : uniquement la structure.
 */
data class NotificationMeta(
    val keyHash: String,
    val packageName: String,
    val postTime: Long,
    val category: String?,
    val channelId: String?,
    val style: String?,
    val actionCount: Int,
    val replyActionCount: Int,
    val hasContentIntent: Boolean,
    val hasLargeIcon: Boolean,
    val smallIconType: String,
    val flags: List<String>,
    val visibility: Int,
    val lockscreenOverride: Int,
    val importance: Int,
    val isConversation: Boolean,
    val hasShortcutId: Boolean,
    val messageCount: Int,
    val hasPublicVersion: Boolean,
    /** Où se trouve une photo de contact dans la notification (ou « aucune »). */
    val avatarHint: String,
    /** Le système fournit-il le nom de la conversation (raccourci de l'app d'origine) ? */
    val hasConversationLabel: Boolean = false,
)

data class DiagEvent(
    /** Identifiant unique (séquence en mémoire). */
    val id: Long,
    val time: Long,
    val type: DiagType,
    val packageName: String? = null,
    val meta: NotificationMeta? = null,
    /** Détail technique uniquement (raison, code d'erreur). Jamais de contenu utilisateur. */
    val detail: String? = null,
)

/**
 * Journal circulaire en mémoire vive uniquement. Il disparaît à la fermeture du processus
 * et n'est jamais écrit sur le disque.
 */
class DiagnosticsLog(private val capacity: Int = 300) {

    private val _events = MutableStateFlow<List<DiagEvent>>(emptyList())
    val events: StateFlow<List<DiagEvent>> = _events.asStateFlow()

    private val _counters = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val sequence = java.util.concurrent.atomic.AtomicLong()

    /** Nombre de notifications reçues par paquet depuis le démarrage du processus. */
    val counters: StateFlow<Map<String, Int>> = _counters.asStateFlow()

    fun log(type: DiagType, packageName: String? = null, meta: NotificationMeta? = null, detail: String? = null) {
        val e = DiagEvent(sequence.incrementAndGet(), System.currentTimeMillis(), type, packageName, meta, detail)
        _events.update { (listOf(e) + it).take(capacity) }
        if (type == DiagType.POSTED && packageName != null) {
            _counters.update { it + (packageName to ((it[packageName] ?: 0) + 1)) }
        }
    }

    fun clear() {
        _events.value = emptyList()
        _counters.value = emptyMap()
    }
}
