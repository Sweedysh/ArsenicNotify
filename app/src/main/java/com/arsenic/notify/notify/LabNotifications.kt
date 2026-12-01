package com.arsenic.notify.notify

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.graphics.drawable.IconCompat
import com.arsenic.notify.MainActivity
import com.arsenic.notify.R
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.data.ProfileRepository
import com.arsenic.notify.diagnostics.DiagType
import com.arsenic.notify.diagnostics.DiagnosticsLog
import com.arsenic.notify.icons.IconFactory

/**
 * Variantes de test : chacune isole UN levier technique pour mesurer, sur l'appareil réel,
 * ce que Nothing OS affiche vraiment (volet, écran de verrouillage, AOD).
 */
enum class LabVariant(val code: String, val title: String, val expectation: String) {
    STANDARD(
        "A",
        "Standard",
        "Petite icône personnalisée seule. Sous Android 17, la carte affiche en principe l'icône du LANCEUR d'Arsenic (point de référence).",
    ),
    PREFER_SMALL(
        "B",
        "Petite icône préférée",
        "Ajoute EXTRA_PREFER_SMALL_ICON (API 37). Si le système respecte l'option, la carte affiche le glyphe monochrome au lieu de l'icône du lanceur.",
    ),
    CONVERSATION(
        "C",
        "Conversation",
        "MessagingStyle + raccourci longue durée : l'icône principale devient celle du raccourci (glyphe sur fond noir), avec un petit badge d'app.",
    ),
    LARGE_ICON(
        "D",
        "Grande icône",
        "Variante B + grande icône monochrome à droite. Permet de mesurer la taille réellement accordée par le système.",
    ),
}

class LabNotifications(
    private val context: Context,
    private val icons: IconFactory,
    private val shortcuts: ConversationShortcuts,
    private val mirror: MirrorEngine,
    private val live: LiveNotificationStore,
    private val profiles: ProfileRepository,
    private val diag: DiagnosticsLog,
) {
    companion object {
        const val TAG_LAB = "arsenic.lab"
        private const val LAB_BASE_ID = 100
    }

    private val handler = Handler(Looper.getMainLooper())
    private val nm = NotificationManagerCompat.from(context)

    /** Publie une variante, éventuellement après un délai (pour verrouiller l'écran entre-temps). */
    fun post(variant: LabVariant, profile: AppProfile, delayMs: Long) {
        handler.postDelayed({ doPost(variant, profile) }, delayMs)
    }

    /**
     * Recrée la dernière notification reçue de [pkg] (ou de n'importe quelle app observée).
     * @return faux si aucune notification n'est disponible en mémoire.
     */
    fun mirrorLatest(pkg: String?, delayMs: Long): Boolean {
        val entry = live.latest(pkg) ?: return false
        handler.postDelayed({
            val profile = profiles.profileFor(entry.sbn.packageName)
            mirror.mirror(entry.sbn, entry.ranking, profile, MirrorEngine.Origin.LAB)
        }, delayMs)
        return true
    }

    /** Recrée une notification précise, désignée par l'empreinte de sa clé (écran Labo). */
    fun mirrorKeyHash(keyHash: String, delayMs: Long): Boolean {
        val entry = live.findByKeyHash(keyHash) ?: return false
        handler.postDelayed({
            val profile = profiles.profileFor(entry.sbn.packageName)
            mirror.mirror(entry.sbn, entry.ranking, profile, MirrorEngine.Origin.LAB)
        }, delayMs)
        return true
    }

    fun cancelAll() {
        handler.removeCallbacksAndMessages(null)
        LabVariant.entries.forEach { nm.cancel(TAG_LAB, LAB_BASE_ID + it.ordinal) }
        mirror.cancelAll()
    }

    @SuppressLint("MissingPermission") // vérifié par canPost()
    private fun doPost(variant: LabVariant, profile: AppProfile) {
        val pkg = profile.packageName
        if (!mirror.canPost()) {
            diag.log(DiagType.ERROR, pkg, detail = "test ${variant.code} : permission de notification absente")
            return
        }
        val label = mirror.label(pkg)
        val mask = mirror.safeMask(profile) ?: return
        val small = mirror.smallIcon(mask)
        val open = PendingIntent.getActivity(
            context,
            variant.ordinal,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_LAB)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val preferSmall = variant != LabVariant.STANDARD
        val extras = Bundle().apply {
            putBoolean(MirrorEngine.EXTRA_IS_MIRROR, false)
            if (preferSmall) putBoolean(MirrorEngine.EXTRA_PREFER_SMALL_ICON, true)
        }
        val publicVersion = NotificationCompat.Builder(context, ChannelManager.CH_LAB)
            .setSmallIcon(small)
            .setColor(profile.color)
            .setContentTitle("Test ${variant.code}")
            .setContentText(context.getString(R.string.public_text))
            .addExtras(Bundle(extras))
            .build()

        val b = NotificationCompat.Builder(context, ChannelManager.CH_LAB)
            .setSmallIcon(small)
            .setColor(profile.color)
            .setSubText(label)
            .setContentTitle("Test ${variant.code} · ${variant.title}")
            .setContentText("Icône « $label » — comparez avec la notification d’origine.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .addExtras(extras)

        when (variant) {
            LabVariant.CONVERSATION -> {
                val me = Person.Builder().setName("Moi").setKey("arsenic:self").build()
                val sender = Person.Builder()
                    .setName(label)
                    .setKey("arsenic:lab:$pkg")
                    .setIcon(IconCompat.createWithBitmap(icons.badge(mask, profile.color)))
                    .build()
                b.setStyle(
                    NotificationCompat.MessagingStyle(me)
                        .addMessage("Message de test (aucun contenu réel).", System.currentTimeMillis(), sender),
                )
                shortcuts.ensure(pkg, label, profile)?.let { b.setShortcutId(it) }
            }

            LabVariant.LARGE_ICON -> b.setLargeIcon(icons.badge(mask, profile.color))
            else -> Unit
        }

        try {
            nm.notify(TAG_LAB, LAB_BASE_ID + variant.ordinal, b.build())
            diag.log(DiagType.LAB_POSTED, pkg, detail = "variante ${variant.code} (${variant.title})")
        } catch (t: Throwable) {
            diag.log(DiagType.ERROR, pkg, detail = "test ${variant.code} : ${t.javaClass.simpleName}")
        }
    }
}
