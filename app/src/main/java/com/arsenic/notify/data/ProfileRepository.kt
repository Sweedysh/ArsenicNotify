package com.arsenic.notify.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.ProfileCodec
import com.arsenic.notify.core.SoundChoice
import com.arsenic.notify.core.TargetApps
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

private val Context.arsenicStore: DataStore<Preferences> by preferencesDataStore(name = "arsenic_prefs")

/**
 * Préférences locales (DataStore). On n'y enregistre que des choix d'apparence par application,
 * jamais le contenu d'une notification.
 */
class ProfileRepository(context: Context, scope: CoroutineScope) {

    private val store = context.applicationContext.arsenicStore
    private val loaded = CompletableDeferred<Unit>()

    val profiles: StateFlow<Map<String, AppProfile>> = store.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            prefs.asMap().mapNotNull { (k, v) ->
                if (k.name.startsWith(PREFIX) && v is String) {
                    val pkg = k.name.removePrefix(PREFIX)
                    pkg to ProfileCodec.decode(pkg, v)
                } else {
                    null
                }
            }.toMap()
        }
        .onEach { loaded.complete(Unit) }
        .stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** Pause globale d'Arsenic (tuile des réglages rapides) : plus aucune copie ni masquage. */
    val paused: StateFlow<Boolean> = store.data
        .catch { emit(emptyPreferences()) }
        .map { it[PAUSED] ?: false }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** Son par défaut des copies (null = son de notification du téléphone). */
    val globalSound: StateFlow<String?> = store.data
        .catch { emit(emptyPreferences()) }
        .map { it[GLOBAL_SOUND] }
        .stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun setGlobalSound(value: String?) {
        store.edit { if (value == null) it.remove(GLOBAL_SOUND) else it[GLOBAL_SOUND] = value }
    }

    /** Son effectif des copies d'une app. */
    fun soundFor(pkg: String): String? = SoundChoice.effective(profileFor(pkg).sound, globalSound.value)

    suspend fun setPaused(value: Boolean) {
        store.edit { it[PAUSED] = value }
    }

    /** Remet toutes les apps aux réglages de base (supprime les profils personnalisés). */
    suspend fun resetAll() {
        store.edit { prefs ->
            prefs.asMap().keys.filter { it.name.startsWith(PREFIX) }.forEach {
                @Suppress("UNCHECKED_CAST")
                prefs.remove(it as Preferences.Key<Any>)
            }
        }
    }

    /** Attend la première lecture du disque (utile au démarrage à froid du service). */
    suspend fun awaitLoaded() = loaded.await()

    fun profileFor(pkg: String): AppProfile = profiles.value[pkg] ?: AppProfile.defaultFor(pkg)

    /** Une app est observée si elle est prioritaire ou si sa personnalisation est activée. */
    fun isObserved(pkg: String): Boolean = TargetApps.isPriority(pkg) || profileFor(pkg).enabled

    suspend fun update(pkg: String, transform: (AppProfile) -> AppProfile) {
        store.edit { prefs ->
            val key = stringPreferencesKey(PREFIX + pkg)
            val current = prefs[key]?.let { ProfileCodec.decode(pkg, it) } ?: AppProfile.defaultFor(pkg)
            prefs[key] = ProfileCodec.encode(transform(current))
        }
    }

    suspend fun reset(pkg: String) {
        store.edit { it.remove(stringPreferencesKey(PREFIX + pkg)) }
    }

    private companion object {
        const val PREFIX = "profile:"
        val PAUSED = booleanPreferencesKey("global:paused")
        val GLOBAL_SOUND = stringPreferencesKey("global:sound")
    }
}
