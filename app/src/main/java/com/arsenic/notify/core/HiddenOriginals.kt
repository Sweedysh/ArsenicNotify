package com.arsenic.notify.core

/**
 * Notifications d'origine qu'Arsenic a lui-même masquées (mode « Masquer l'original »).
 * En mémoire vive uniquement. Sert à distinguer, lors du retrait, un masquage volontaire
 * (la copie doit rester) d'une vraie disparition de l'original (la copie doit partir).
 */
class HiddenOriginals(private val capacity: Int = 512) {
    private val keys = LinkedHashSet<String>()

    @Synchronized
    fun mark(key: String) {
        keys.remove(key)
        keys.add(key)
        while (keys.size > capacity) keys.remove(keys.first())
    }

    /** @return vrai si [key] avait été masquée par Arsenic (et l'oublie). */
    @Synchronized
    fun consume(key: String): Boolean = keys.remove(key)

    @Synchronized
    fun contains(key: String): Boolean = key in keys

    @Synchronized
    fun size(): Int = keys.size
}
