package com.arsenic.notify.core

/**
 * Niveau d'alerte d'une copie, calqué sur celui de l'original : une notification silencieuse
 * reste silencieuse, une notification normale sonne, une bannière reste une bannière.
 */
enum class CopyLevel {
    /** Silencieuse (section « Silencieuses »), comme un original d'importance faible. */
    QUIET,

    /** Visible sans son : la copie double un original qui sonne déjà lui-même. */
    VISIBLE,

    /** Son et vibration, sans bannière. */
    SOUND,

    /** Son, vibration et bannière. */
    ALERT;

    companion object {
        /** NotificationManager.IMPORTANCE_UNSPECIFIED : importance inconnue (ex. test du Labo). */
        const val IMPORTANCE_UNKNOWN = -1000

        /**
         * @param originalImportance importance du canal d'origine (NotificationManager.IMPORTANCE_*).
         * @param copyAlerts la copie prend le relais des alertes.
         */
        fun decide(originalImportance: Int, copyAlerts: Boolean): CopyLevel = when {
            originalImportance in 0..2 -> QUIET // NONE, MIN, LOW
            !copyAlerts -> VISIBLE
            originalImportance == 3 -> SOUND // DEFAULT
            else -> ALERT // HIGH, MAX ou inconnue
        }
    }
}
