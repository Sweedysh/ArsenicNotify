package com.arsenic.notify.core

/**
 * Calcule la visibilité écran de verrouillage d'une copie personnalisée.
 *
 * Principe de sécurité : la copie ne peut jamais être PLUS visible que ce que l'application
 * d'origine a déclaré. Les réglages système globaux (masquer le contenu sensible, ne pas
 * afficher les notifications) restent appliqués par Android à la copie dans tous les cas.
 *
 * Valeurs identiques à android.app.Notification : SECRET = -1, PRIVATE = 0, PUBLIC = 1.
 */
object LockscreenPolicy {
    const val SECRET = -1
    const val PRIVATE = 0
    const val PUBLIC = 1

    /** NotificationListenerService.Ranking.VISIBILITY_NO_OVERRIDE */
    const val NO_OVERRIDE = -1000

    /**
     * @param sourceVisibility visibilité déclarée par l'app d'origine (Notification.visibility).
     * @param userOverride réglage utilisateur sur l'app/le canal d'origine (Ranking), ou NO_OVERRIDE.
     * @param respectOverride si faux, l'utilisateur a choisi de masquer l'original sur l'écran
     *   verrouillé pour n'y voir que la copie : on ignore alors CE réglage-là uniquement.
     */
    fun effective(sourceVisibility: Int, userOverride: Int, respectOverride: Boolean): Int {
        val declared = sourceVisibility.coerceIn(SECRET, PUBLIC)
        if (!respectOverride || userOverride == NO_OVERRIDE) return declared
        return minOf(declared, userOverride.coerceIn(SECRET, PUBLIC))
    }

    fun label(v: Int): String = when (v) {
        SECRET -> "SECRET"
        PRIVATE -> "PRIVATE"
        PUBLIC -> "PUBLIC"
        NO_OVERRIDE -> "—"
        else -> v.toString()
    }
}
