package com.arsenic.notify.notify

import android.content.Context
import android.content.Intent
import androidx.core.app.Person
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.arsenic.notify.MainActivity
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.icons.IconFactory
import com.arsenic.notify.icons.IconLoading

/**
 * Raccourcis « conversation » d'Arsenic.
 *
 * Depuis Android 11, une notification MessagingStyle liée à un raccourci longue durée est
 * affichée comme une CONVERSATION : l'icône principale (en grand, y compris sur l'écran
 * verrouillé) et le titre sont ceux du raccourci. Le badge d'app (petit, en bas à droite)
 * reste la petite icône monochrome d'Arsenic.
 *
 * Deux familles :
 *  - un raccourci par APPLICATION (Labo, variante C) : libellé = nom de l'app, icône = glyphe ;
 *  - un raccourci par CONVERSATION (copies réelles) : libellé = nom du contact, icône = sa photo
 *    (ou le glyphe). Confidentialité : le système conserve les raccourcis sur le disque, donc
 *    ces raccourcis sont SUPPRIMÉS dès que la copie correspondante disparaît.
 */
class ConversationShortcuts(private val context: Context, private val icons: IconFactory) {

    companion object {
        const val APP_PREFIX = "arsenic_conv_"
        const val CONTACT_PREFIX = "arsenic_c_"
    }

    private val pushed = HashMap<String, String>()

    fun appShortcutId(pkg: String): String = APP_PREFIX + pkg.replace('.', '_')

    /** Raccourci par application (glyphe). @return l'identifiant, ou null en cas d'échec. */
    @Synchronized
    fun ensure(pkg: String, label: String, profile: AppProfile): String? = runCatching {
        val id = appShortcutId(pkg)
        // Le masque est mis en cache : même objet tant que l'apparence ne change pas.
        val mask = icons.mask(profile)
        val signature = "${System.identityHashCode(mask)}|${profile.color}|$label"
        if (pushed[id] != signature) {
            val icon = IconCompat.createWithAdaptiveBitmap(icons.adaptiveBadge(mask, profile.color))
            push(id, label, "arsenic:$pkg", icon, pkg)
            pushed[id] = signature
        }
        id
    }.getOrNull()

    /**
     * Raccourci par conversation : nom du contact et, si [usePhoto], sa photo.
     * @return l'identifiant, ou null en cas d'échec (la copie reste valide, sans style conversation).
     */
    @Synchronized
    fun ensureConversation(pkg: String, identity: ConversationIdentity, profile: AppProfile, usePhoto: Boolean): String? = runCatching {
        val id = CONTACT_PREFIX + Integer.toHexString((pkg + "|" + identity.key).hashCode())
        val photo = identity.avatar.takeIf { usePhoto }
        val mask = icons.mask(profile)
        val signature = "${identity.name}|${IconLoading.fingerprint(photo)}|${System.identityHashCode(mask)}|${profile.color}"
        if (pushed[id] != signature) {
            val bitmap = if (photo != null) icons.adaptivePhoto(photo) else icons.adaptiveBadge(mask, profile.color)
            val name = identity.name.toString().ifBlank { "?" }
            push(id, name, "arsenic:$pkg:${identity.key.hashCode()}", IconCompat.createWithAdaptiveBitmap(bitmap), pkg)
            pushed[id] = signature
        }
        id
    }.getOrNull()

    /** Supprime des raccourcis de conversation (dynamiques et mis en cache par le système). */
    @Synchronized
    fun release(ids: Collection<String>) {
        val contact = ids.filter { it.startsWith(CONTACT_PREFIX) }.distinct()
        if (contact.isEmpty()) return
        runCatching { ShortcutManagerCompat.removeLongLivedShortcuts(context, contact) }
        runCatching { ShortcutManagerCompat.removeDynamicShortcuts(context, contact) }
        contact.forEach { pushed.remove(it) }
    }

    /** Supprime tous les raccourcis de conversation sauf [keep] (redémarrage du service, nettoyage). */
    @Synchronized
    fun purgeConversations(keep: Set<String>) {
        val existing = runCatching {
            ShortcutManagerCompat.getShortcuts(
                context,
                ShortcutManagerCompat.FLAG_MATCH_DYNAMIC or ShortcutManagerCompat.FLAG_MATCH_CACHED,
            ).map { it.id }
        }.getOrDefault(emptyList())
        release(existing.filter { it.startsWith(CONTACT_PREFIX) && it !in keep })
    }

    @Synchronized
    fun removeAll() {
        ShortcutManagerCompat.removeAllDynamicShortcuts(context)
        pushed.clear()
    }

    private fun push(id: String, label: String, personKey: String, icon: IconCompat, pkg: String) {
        val person = Person.Builder().setName(label).setKey(personKey).setIcon(icon).build()
        val info = ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label)
            .setLongLived(true)
            // NE PAS utiliser setExcludedFromSurfaces(SURFACE_LAUNCHER) : d'après la documentation du SDK,
            // un raccourci exclu du lanceur n'est tout simplement pas publié (pushDynamicShortcut sans effet),
            // et la copie perd alors son statut de conversation (ni photo, ni nom du contact).
            .setPerson(person)
            .setIcon(icon)
            .setIntent(
                Intent(context, MainActivity::class.java)
                    .setAction(Intent.ACTION_VIEW)
                    .putExtra(MainActivity.EXTRA_OPEN_PACKAGE, pkg),
            )
            .build()
        ShortcutManagerCompat.pushDynamicShortcut(context, info)
    }
}
