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

/**
 * Raccourcis « conversation » d'Arsenic (un par application source).
 *
 * Depuis Android 11, une notification MessagingStyle liée à un raccourci longue durée est
 * affichée comme une CONVERSATION : l'icône principale (grande, à gauche, y compris sur
 * l'écran de verrouillage) est alors celle du raccourci, que nous contrôlons entièrement.
 * C'est la piste la plus prometteuse pour imposer un logo monochrome sur l'écran verrouillé.
 *
 * Confidentialité : le libellé est le nom de l'APPLICATION (jamais celui d'un contact), car le
 * système conserve les raccourcis sur le disque.
 */
class ConversationShortcuts(private val context: Context, private val icons: IconFactory) {

    private val pushed = HashMap<String, String>()

    fun shortcutId(pkg: String): String = "arsenic_conv_" + pkg.replace('.', '_')

    /** @return l'identifiant du raccourci, ou null s'il n'a pas pu être publié (la copie reste valide, sans style conversation). */
    @Synchronized
    fun ensure(pkg: String, label: String, profile: AppProfile): String? = runCatching { push(pkg, label, profile) }.getOrNull()

    private fun push(pkg: String, label: String, profile: AppProfile): String {
        val id = shortcutId(pkg)
        // Le masque est mis en cache : même objet tant que l'apparence ne change pas.
        val mask = icons.mask(profile)
        val signature = "${System.identityHashCode(mask)}|${profile.color}|$label"
        if (pushed[id] == signature) return id
        val person = Person.Builder()
            .setName(label)
            .setKey("arsenic:$pkg")
            .setIcon(IconCompat.createWithAdaptiveBitmap(icons.adaptiveBadge(mask, profile.color)))
            .build()
        val info = ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label)
            .setLongLived(true)
            .setPerson(person)
            .setIcon(IconCompat.createWithAdaptiveBitmap(icons.adaptiveBadge(mask, profile.color)))
            .setIntent(
                Intent(context, MainActivity::class.java)
                    .setAction(Intent.ACTION_VIEW)
                    .putExtra(MainActivity.EXTRA_OPEN_PACKAGE, pkg),
            )
            .build()
        ShortcutManagerCompat.pushDynamicShortcut(context, info)
        pushed[id] = signature
        return id
    }

    @Synchronized
    fun removeAll() {
        ShortcutManagerCompat.removeAllDynamicShortcuts(context)
        pushed.clear()
    }
}
