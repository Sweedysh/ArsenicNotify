package com.arsenic.notify.core

/**
 * Son des copies. Représentation textuelle (stockée dans les profils) :
 *  - `null`    : hériter (profil d'app → son par défaut d'Arsenic → son système par défaut) ;
 *  - [SILENT]  : aucun son, vibration seule ;
 *  - une URI   : son choisi dans le sélecteur système (sons Nothing, sons du téléphone, fichiers).
 */
object SoundChoice {
    const val SILENT = "silent"

    /** Séparateur absent des noms de paquets Android ([A-Za-z0-9_.]) : aucune collision possible. */
    const val SEPARATOR = "~"

    /** Son effectif d'une app : celui du profil, sinon le son par défaut d'Arsenic. */
    fun effective(appSound: String?, globalSound: String?): String? = appSound ?: globalSound

    /** Suffixe d'identifiant de canal : vide pour le son système par défaut. */
    fun channelSuffix(sound: String?): String =
        if (sound == null) "" else SEPARATOR + Integer.toHexString(sound.hashCode())

    /** Le canal [id] appartient-il à la famille [base] (même app, même niveau, autre son) ? */
    fun sameFamily(id: String, base: String): Boolean = id == base || id.startsWith(base + SEPARATOR)
}
