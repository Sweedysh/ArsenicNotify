package com.arsenic.notify.core

/**
 * Registre en mémoire (jamais persisté) qui associe la clé d'une notification d'origine
 * à l'identifiant de sa copie. Il sert à :
 *  - réutiliser le même identifiant lors des mises à jour (pas de doublon) ;
 *  - ignorer les mises à jour identiques (pas de spam ni de boucle) ;
 *  - retrouver la copie à supprimer quand l'original disparaît.
 *
 * La « signature » est un simple entier de hachage calculé en mémoire.
 */
class MirrorRegistry(private val firstId: Int = 10_000, private val maxEntries: Int = 256) {

    enum class Decision { NEW, UPDATE, DUPLICATE }

    data class Result(val decision: Decision, val id: Int)

    private class Entry(val id: Int, var signature: Int, var dismissedByUser: Boolean = false)

    private val byKey = LinkedHashMap<String, Entry>()
    private var nextId = firstId

    @Synchronized
    fun decide(sourceKey: String, signature: Int): Result {
        val e = byKey[sourceKey]
        if (e == null) {
            if (byKey.size >= maxEntries) {
                // Protection mémoire : on oublie la plus ancienne association.
                byKey.remove(byKey.keys.first())
            }
            val id = allocateId()
            byKey[sourceKey] = Entry(id, signature)
            return Result(Decision.NEW, id)
        }
        if (e.signature == signature) return Result(Decision.DUPLICATE, e.id)
        e.signature = signature
        return if (e.dismissedByUser) {
            // Nouveau contenu après un balayage de la copie : on la republie normalement.
            e.dismissedByUser = false
            Result(Decision.NEW, e.id)
        } else {
            Result(Decision.UPDATE, e.id)
        }
    }

    /** Réassocie une copie déjà affichée (après redémarrage du service). */
    @Synchronized
    fun adopt(sourceKey: String, id: Int, signature: Int) {
        byKey[sourceKey] = Entry(id, signature)
        if (id >= nextId) nextId = id + 1
    }

    @Synchronized
    fun contains(sourceKey: String): Boolean = byKey.containsKey(sourceKey)

    @Synchronized
    fun idFor(sourceKey: String): Int? = byKey[sourceKey]?.id

    /** Une copie est-elle actuellement affichée pour cet original (publiée et non balayée) ? */
    @Synchronized
    fun isActive(sourceKey: String): Boolean = byKey[sourceKey]?.dismissedByUser == false

    /** Oublie l'association et renvoie l'identifiant de la copie à annuler. */
    @Synchronized
    fun forget(sourceKey: String): Int? = byKey.remove(sourceKey)?.id

    @Synchronized
    fun markDismissed(id: Int) {
        byKey.values.firstOrNull { it.id == id }?.dismissedByUser = true
    }

    @Synchronized
    fun ids(): List<Int> = byKey.values.map { it.id }

    @Synchronized
    fun clear() = byKey.clear()

    @Synchronized
    fun size(): Int = byKey.size

    private fun allocateId(): Int {
        val used = byKey.values.mapTo(HashSet()) { it.id }
        while (nextId in used) nextId++
        val id = nextId
        nextId = if (nextId >= Int.MAX_VALUE - 1) firstId else nextId + 1
        return id
    }
}
