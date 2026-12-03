package com.arsenic.notify.notify

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.graphics.drawable.IconCompat
import androidx.core.os.BundleCompat
import com.arsenic.notify.R
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.AvatarMode
import com.arsenic.notify.core.CopyLevel
import com.arsenic.notify.core.LargeIconMode
import com.arsenic.notify.core.LockscreenPolicy
import com.arsenic.notify.core.MirrorRegistry
import com.arsenic.notify.data.InstalledApps
import com.arsenic.notify.diagnostics.DiagType
import com.arsenic.notify.diagnostics.DiagnosticsLog
import com.arsenic.notify.icons.IconFactory
import com.arsenic.notify.icons.IconLoading
import com.arsenic.notify.util.Perms
import java.util.concurrent.ConcurrentHashMap

/**
 * Recrée une notification d'une autre application avec une apparence personnalisée.
 *
 * Ce que l'on peut faire sans root (API publiques) :
 *  - lire la notification d'origine (NotificationListenerService) ;
 *  - publier NOTRE propre notification, avec notre petite icône (masque alpha), notre
 *    couleur, une grande icône, un style conversation et les actions d'origine
 *    (les PendingIntent appartiennent à l'app d'origine : ouvrir la conversation,
 *    répondre, marquer comme lu… continuent de fonctionner) ;
 *  - retirer la copie quand l'original disparaît.
 *
 * Ce que l'on ne peut PAS faire : modifier la notification d'origine, ni publier
 * « au nom » d'une autre application. La copie est toujours attribuée à Arsenic Notify
 * (nom d'application dans l'en-tête, et icône du lanceur d'Arsenic si le système l'impose).
 *
 * v0.1.0 : l'original n'est JAMAIS supprimé.
 */
class MirrorEngine(
    private val context: Context,
    private val icons: IconFactory,
    private val channels: ChannelManager,
    private val shortcuts: ConversationShortcuts,
    private val resolver: ConversationResolver,
    private val diag: DiagnosticsLog,
    /** Son effectif des copies d'une app (profil, sinon son par défaut d'Arsenic). */
    private val soundFor: (String) -> String? = { null },
) {
    companion object {
        const val TAG_MIRROR = "arsenic.mirror"
        const val EXTRA_IS_MIRROR = "com.arsenic.notify.IS_MIRROR"
        const val EXTRA_SOURCE_KEY = "com.arsenic.notify.SOURCE_KEY"
        const val EXTRA_SOURCE_PKG = "com.arsenic.notify.SOURCE_PKG"

        /**
         * Valeur de Notification.EXTRA_PREFER_SMALL_ICON (API publique ajoutée dans Android 17 / API 37) :
         * « demande que la carte de notification affiche la petite icône au lieu de l'icône du lanceur ».
         * Écrit en littéral pour compiler avec le SDK 36 ; ignoré par les versions antérieures.
         */
        const val EXTRA_PREFER_SMALL_ICON = "android.app.preferSmallIcon"

        private const val ATTACHMENT_PLACEHOLDER = "📎"

        /** Jamais recopiées ni masquées : appels, alarmes, minuteurs, navigation, médias, système. */
        val EXCLUDED_CATEGORIES = setOf(
            Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM, Notification.CATEGORY_STOPWATCH,
            Notification.CATEGORY_NAVIGATION, Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_PROGRESS,
            Notification.CATEGORY_SERVICE, Notification.CATEGORY_SYSTEM, Notification.CATEGORY_LOCATION_SHARING,
            Notification.CATEGORY_WORKOUT,
        )
    }

    enum class Origin { AUTO, LAB }

    val registry = MirrorRegistry()
    val ownPackage: String get() = context.packageName
    private val nm = NotificationManagerCompat.from(context)
    private val labels = ConcurrentHashMap<String, String>()

    /** Raccourci de conversation utilisé par chaque copie (identifiant de copie → raccourci). */
    private val shortcutByMirror = ConcurrentHashMap<Int, String>()

    fun label(pkg: String): String = labels.getOrPut(pkg) { InstalledApps.label(context, pkg) }

    fun canPost(): Boolean = Perms.canPost(context)

    /** Masque personnalisé, ou null si sa génération échoue (on retombe alors sur l'icône vectorielle). */
    fun safeMask(profile: AppProfile): android.graphics.Bitmap? =
        runCatching { icons.mask(profile) }.getOrElse {
            diag.log(DiagType.ERROR, profile.packageName, detail = "icône : ${it.javaClass.simpleName}")
            null
        }

    fun smallIcon(mask: android.graphics.Bitmap?): IconCompat =
        mask?.let { IconCompat.createWithBitmap(it) } ?: IconCompat.createWithResource(context, R.drawable.ic_stat_arsenic)

    /** Raison technique de ne pas recopier une notification, ou null si elle est éligible. */
    fun skipReason(sbn: StatusBarNotification): String? {
        val n = sbn.notification
        val e = n.extras
        return when {
            sbn.packageName == context.packageName -> "notification d'Arsenic (anti-boucle)"
            sbn.user != android.os.Process.myUserHandle() -> "autre profil (cloisonnement)"
            e.getBoolean(EXTRA_IS_MIRROR) -> "déjà une copie (anti-boucle)"
            n.flags and Notification.FLAG_GROUP_SUMMARY != 0 -> "résumé de groupe (évite les doublons)"
            n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0 -> "service de premier plan"
            n.flags and Notification.FLAG_ONGOING_EVENT != 0 -> "notification persistante"
            e.getString(Notification.EXTRA_TEMPLATE)?.endsWith("MediaStyle") == true -> "lecteur multimédia"
            e.getString(Notification.EXTRA_TEMPLATE)?.endsWith("CallStyle") == true -> "appel"
            n.category in EXCLUDED_CATEGORIES -> "catégorie protégée (${n.category})"
            n.fullScreenIntent != null -> "notification plein écran (appel, alarme)"
            n.flags and Notification.FLAG_INSISTENT != 0 -> "alerte insistante"
            n.flags and Notification.FLAG_NO_CLEAR != 0 -> "notification non effaçable"
            e.getCharSequence(Notification.EXTRA_TITLE).isNullOrEmpty() &&
                e.getCharSequence(Notification.EXTRA_TEXT).isNullOrEmpty() &&
                messageCount(n) == 0 -> "notification sans texte"
            else -> null
        }
    }

    /** Empreinte en mémoire du contenu + de l'apparence : sert à ignorer les mises à jour identiques. */
    fun signature(sbn: StatusBarNotification, profile: AppProfile): Int {
        val n = sbn.notification
        val e = n.extras
        var h = n.`when`.hashCode()
        h = 31 * h + (e.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.hashCode() ?: 0)
        h = 31 * h + (e.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.hashCode() ?: 0)
        h = 31 * h + (e.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.hashCode() ?: 0)
        h = 31 * h + messageCount(n)
        h = 31 * h + (n.actions?.size ?: 0)
        h = 31 * h + n.number
        h = 31 * h + profile.hashCode()
        return h
    }

    /**
     * Publie ou met à jour la copie personnalisée de [sbn].
     * @return vrai si une notification a été publiée.
     */
    @SuppressLint("MissingPermission") // vérifié par canPost()
    fun mirror(sbn: StatusBarNotification, ranking: RankingInfo, profile: AppProfile, origin: Origin): Boolean {
        val pkg = sbn.packageName
        skipReason(sbn)?.let {
            diag.log(DiagType.MIRROR_SKIPPED, pkg, detail = it)
            return false
        }
        if (!canPost()) {
            diag.log(DiagType.ERROR, pkg, detail = "permission de publier des notifications absente")
            return false
        }
        val r = registry.decide(sbn.key, signature(sbn, profile))
        // Depuis le Labo, l'utilisateur demande explicitement une nouvelle alerte.
        val decision = if (origin == Origin.LAB) MirrorRegistry.Decision.NEW else r.decision
        if (decision == MirrorRegistry.Decision.DUPLICATE) {
            diag.log(DiagType.MIRROR_SKIPPED, pkg, detail = "mise à jour identique (doublon évité)")
            return false
        }
        val notification = try {
            build(sbn, ranking, profile, alertOnce = alertOnlyOnce(sbn, profile, decision), mirrorId = r.id)
        } catch (t: Throwable) {
            registry.forget(sbn.key)
            diag.log(DiagType.ERROR, pkg, detail = "construction : ${t.javaClass.simpleName}")
            return false
        }
        return try {
            nm.notify(TAG_MIRROR, r.id, notification)
            diag.log(
                if (decision == MirrorRegistry.Decision.UPDATE) DiagType.MIRROR_UPDATED else DiagType.MIRROR_POSTED,
                pkg,
                detail = "id=${r.id} · ${origin.name.lowercase()}",
            )
            true
        } catch (t: Throwable) {
            registry.forget(sbn.key)
            diag.log(DiagType.ERROR, pkg, detail = "publication : ${t.javaClass.simpleName}")
            false
        }
    }

    /**
     * Faut-il éviter de sonner à nouveau ?
     *  - copie discrète : une mise à jour ne réalerte jamais ;
     *  - copie qui prend le relais des alertes : un NOUVEAU message reçu réalerte (les messageries
     *    mettent souvent à jour la même notification), sauf si l'app d'origine a demandé une alerte
     *    unique, ou si le dernier message vient de l'utilisateur (réponse envoyée).
     */
    private fun alertOnlyOnce(sbn: StatusBarNotification, profile: AppProfile, decision: MirrorRegistry.Decision): Boolean {
        if (decision != MirrorRegistry.Decision.UPDATE) return false
        if (!profile.copyAlerts) return true
        val n = sbn.notification
        if (n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0) return true
        val messaging = runCatching { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) }.getOrNull()
        val last = messaging?.messages?.lastOrNull() ?: return false
        val fromUser = last.person == null || (last.person?.key != null && last.person?.key == messaging.user.key)
        return fromUser
    }

    /** L'original a disparu : on retire la copie (cohérence, aucun message fantôme). */
    fun onSourceRemoved(sourceKey: String, pkg: String) {
        val id = registry.forget(sourceKey) ?: return
        nm.cancel(TAG_MIRROR, id)
        releaseShortcut(id)
        diag.log(DiagType.MIRROR_CANCELLED, pkg, detail = "original retiré · id=$id")
    }

    /** Supprime le raccourci (nom et photo du contact) d'une copie qui n'est plus affichée. */
    private fun releaseShortcut(mirrorId: Int) {
        val sid = shortcutByMirror.remove(mirrorId) ?: return
        if (sid !in shortcutByMirror.values) shortcuts.release(listOf(sid))
    }

    /** Une de NOS notifications a été retirée (balayée, touchée…). L'original reste intact. */
    fun onOwnRemoved(sbn: StatusBarNotification, reason: Int) {
        if (sbn.tag != TAG_MIRROR) return
        when (reason) {
            NotificationListenerService.REASON_CANCEL,
            NotificationListenerService.REASON_CANCEL_ALL,
            NotificationListenerService.REASON_CLICK,
            -> {
                registry.markDismissed(sbn.id)
                releaseShortcut(sbn.id)
            }
        }
    }

    /**
     * Après (re)connexion du service : supprime les copies orphelines et réassocie les autres.
     * Rien n'étant persisté, c'est la liste des notifications actives qui fait foi.
     */
    fun resync(active: Array<StatusBarNotification>) {
        val sourceKeys = active.filter { it.packageName != context.packageName }.mapTo(HashSet()) { it.key }
        active.filter { it.packageName == context.packageName && it.tag == TAG_MIRROR }.forEach { own ->
            val src = own.notification.extras.getString(EXTRA_SOURCE_KEY)
            if (src == null || src !in sourceKeys) {
                nm.cancel(TAG_MIRROR, own.id)
                diag.log(DiagType.MIRROR_CANCELLED, own.notification.extras.getString(EXTRA_SOURCE_PKG), detail = "copie orpheline")
            } else if (!registry.contains(src)) {
                registry.adopt(src, own.id, signature = 0)
                own.notification.shortcutId?.let { shortcutByMirror[own.id] = it }
            }
        }
        // Raccourcis de conversation sans copie affichée : supprimés (aucune donnée de contact conservée).
        shortcuts.purgeConversations(shortcutByMirror.values.toSet())
    }

    fun cancelAll() {
        val system = context.getSystemService(NotificationManager::class.java)
        system.activeNotifications.filter { it.tag == TAG_MIRROR }.forEach { nm.cancel(TAG_MIRROR, it.id) }
        registry.clear()
        shortcutByMirror.clear()
        shortcuts.purgeConversations(emptySet())
    }

    // ------------------------------------------------------------------ construction

    private fun build(sbn: StatusBarNotification, ranking: RankingInfo, profile: AppProfile, alertOnce: Boolean, mirrorId: Int): Notification {
        val pkg = sbn.packageName
        val orig = sbn.notification
        val ex = orig.extras
        val label = label(pkg)
        val channelId = channels.ensureFor(pkg, label, CopyLevel.decide(ranking.importance, profile.copyAlerts), profile.sound ?: soundFor(pkg))
        val mask = safeMask(profile)
        val small = smallIcon(mask)
        val visibility = LockscreenPolicy.effective(
            sourceVisibility = orig.visibility,
            userOverride = ranking.lockscreenVisibilityOverride,
            respectOverride = profile.respectSourceLockscreen,
        )

        val title = ex.getCharSequence(Notification.EXTRA_TITLE)
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)
        val bigText = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)

        val b = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(small)
            .setColor(profile.color)
            .setSubText(label) // l'en-tête affichera « Arsenic Notify • <app> »
            .setContentTitle(title)
            .setContentText(text)
            .setWhen(if (orig.`when` != 0L) orig.`when` else sbn.postTime)
            .setShowWhen(true)
            .setCategory(orig.category)
            .setContentIntent(orig.contentIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(alertOnce)
            .setVisibility(visibility)
            .setPublicVersion(buildPublicVersion(label, channelId, small, profile))
            .setNumber(orig.number)
            .addExtras(markerExtras(sbn, profile))

        val usePhoto = profile.avatarMode == AvatarMode.CONTACT
        // Mode « glyphe » : toutes les photos sont remplacées par le glyphe monochrome.
        val glyphAvatar = if (!usePhoto && mask != null) IconCompat.createWithBitmap(icons.badge(mask, profile.color)) else null
        val messaging = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(orig)
            ?.takeIf { it.messages.isNotEmpty() }
        val identity = if (messaging != null || profile.conversationStyle) resolver.resolve(sbn, ranking, messaging, label) else null
        val contactPhoto = identity?.avatar?.takeIf { usePhoto && !identity.isGroup }?.let { IconCompat.createWithBitmap(it) }
        when {
            messaging != null -> {
                b.setStyle(copyMessaging(messaging, glyphAvatar, contactPhoto, groupTitle = identity?.name?.takeIf { identity.isGroup }))
                if (profile.conversationStyle && identity != null) attachConversation(b, mirrorId, pkg, identity, profile, usePhoto)
            }

            profile.conversationStyle && identity != null -> {
                b.setStyle(synthesizeMessaging(identity.name, bigText ?: text, orig.`when`, glyphAvatar ?: contactPhoto))
                attachConversation(b, mirrorId, pkg, identity, profile, usePhoto)
            }

            bigText != null -> b.setStyle(NotificationCompat.BigTextStyle().bigText(bigText))

            else -> ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.let { lines ->
                b.setStyle(NotificationCompat.InboxStyle().also { s -> lines.forEach { s.addLine(it) } })
            }
        }

        // Actions d'origine : leurs PendingIntent (y compris les réponses rapides RemoteInput)
        // sont réutilisés tels quels et arrivent directement dans l'application d'origine.
        for (i in 0 until NotificationCompat.getActionCount(orig)) {
            NotificationCompat.getAction(orig, i)?.let { b.addAction(it) }
        }

        when (profile.largeIcon) {
            LargeIconMode.NONE -> Unit
            LargeIconMode.GLYPH -> mask?.let { b.setLargeIcon(icons.badge(it, profile.color)) }
            LargeIconMode.ORIGINAL -> IconLoading.portable(context, orig.getLargeIcon())?.let { b.setLargeIcon(it) }
        }
        return b.build()
    }

    /** Version affichée quand le système masque le contenu sensible sur l'écran verrouillé. */
    private fun buildPublicVersion(label: String, channelId: String, small: IconCompat, profile: AppProfile): Notification =
        NotificationCompat.Builder(context, channelId)
            .setSmallIcon(small)
            .setColor(profile.color)
            .setContentTitle(label)
            .setContentText(context.getString(R.string.public_text))
            .addExtras(Bundle().apply { if (profile.preferSmallIcon) putBoolean(EXTRA_PREFER_SMALL_ICON, true) })
            .build()

    private fun markerExtras(sbn: StatusBarNotification, profile: AppProfile) = Bundle().apply {
        putBoolean(EXTRA_IS_MIRROR, true)
        putString(EXTRA_SOURCE_KEY, sbn.key)
        putString(EXTRA_SOURCE_PKG, sbn.packageName)
        if (profile.preferSmallIcon) putBoolean(EXTRA_PREFER_SMALL_ICON, true)
    }

    /** Lie la copie à un raccourci de conversation : titre = nom du contact, icône = sa photo (ou le glyphe). */
    private fun attachConversation(
        b: NotificationCompat.Builder,
        mirrorId: Int,
        pkg: String,
        identity: ConversationIdentity,
        profile: AppProfile,
        usePhoto: Boolean,
    ) {
        val sid = shortcuts.ensureConversation(pkg, identity, profile, usePhoto) ?: return
        b.setShortcutId(sid)
        val previous = shortcutByMirror.put(mirrorId, sid)
        if (previous != null && previous != sid && previous !in shortcutByMirror.values) shortcuts.release(listOf(previous))
    }

    /**
     * @param glyphAvatar si non nul (mode glyphe), remplace toutes les photos.
     * @param senderPhoto photo retrouvée du contact, utilisée pour un expéditeur qui n'en a pas.
     */
    private fun copyMessaging(
        src: NotificationCompat.MessagingStyle,
        glyphAvatar: IconCompat?,
        senderPhoto: IconCompat?,
        groupTitle: CharSequence? = null,
    ): NotificationCompat.MessagingStyle {
        // Photo d'origine rendue « portable » (jamais d'URI d'une autre app), ou glyphe imposé.
        fun Person.clean(fallback: IconCompat?): Person =
            toBuilder().setIcon(glyphAvatar ?: IconLoading.portable(context, icon) ?: fallback).build()
        // MessagingStyle exige un utilisateur nommé ; certaines apps n'en fournissent pas.
        val user = src.user.let { if (it.name.isNullOrEmpty()) it.toBuilder().setName("Moi").build() else it }
        val style = NotificationCompat.MessagingStyle(user.clean(null))
            .setConversationTitle(src.conversationTitle ?: groupTitle)
            .setGroupConversation(src.isGroupConversation)
        for (m in src.messages) {
            // Les pièces jointes (URI de l'app d'origine) ne sont pas recopiées : seul le texte l'est.
            style.addMessage(NotificationCompat.MessagingStyle.Message(m.text ?: ATTACHMENT_PLACEHOLDER, m.timestamp, m.person?.clean(senderPhoto)))
        }
        return style
    }

    private fun synthesizeMessaging(sender: CharSequence, text: CharSequence?, `when`: Long, avatar: IconCompat?): NotificationCompat.MessagingStyle {
        val me = Person.Builder().setName("Moi").setKey("arsenic:self").build()
        val from = Person.Builder().setName(sender).setKey("arsenic:sender").setIcon(avatar).build()
        val time = if (`when` != 0L) `when` else System.currentTimeMillis()
        return NotificationCompat.MessagingStyle(me).addMessage(text ?: "", time, from)
    }

    private fun messageCount(n: Notification): Int =
        BundleCompat.getParcelableArray(n.extras, Notification.EXTRA_MESSAGES, Parcelable::class.java)?.size ?: 0
}
