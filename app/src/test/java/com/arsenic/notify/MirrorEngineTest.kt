package com.arsenic.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.AvatarMode
import com.arsenic.notify.icons.IconLoading
import com.arsenic.notify.notify.ConversationShortcuts
import com.arsenic.notify.notify.MirrorEngine
import com.arsenic.notify.notify.RankingInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Test d'intégration du moteur de copie (sans appareil) : une notification de type Instagram
 * (MessagingStyle, expéditeur avec photo) est recopiée, puis l'original disparaît.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MirrorEngineTest {

    private val app: ArsenicApp = ApplicationProvider.getApplicationContext()
    private val pkg = "com.instagram.android"
    private val nm get() = app.getSystemService(NotificationManager::class.java)

    @Before
    fun grant() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun instagramLike(text: String = "Coucou", photo: Boolean = true): StatusBarNotification {
        val avatar = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
        val me = Person.Builder().setName("Moi").build()
        val contact = Person.Builder()
            .setName("Alex")
            .setKey("user-42")
            .apply { if (photo) setIcon(IconCompat.createWithBitmap(avatar)) }
            .build()
        val n = NotificationCompat.Builder(app, "x")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Alex")
            .setContentText(text)
            .setWhen(1_000L)
            .setStyle(NotificationCompat.MessagingStyle(me).addMessage(text, 1_000L, contact))
            .build()
        @Suppress("DEPRECATION")
        return StatusBarNotification(pkg, pkg, 7, null, 10_123, 0, 0, n, Process.myUserHandle(), 1_000L)
    }

    private fun profile(mode: AvatarMode = AvatarMode.CONTACT) =
        AppProfile.defaultFor(pkg).copy(enabled = true, autoMirror = true, conversationStyle = true, avatarMode = mode)

    private fun copies(): List<Notification> =
        shadowOf(nm).allNotifications.filter { it.extras.getBoolean(MirrorEngine.EXTRA_IS_MIRROR) }

    @Test
    fun copyKeepsContactPhotoNameAndMonochromeBadge() {
        val sbn = instagramLike()
        assertTrue(app.graph.mirror.mirror(sbn, RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO))

        val copy = copies().single()
        // Badge d'app : petite icône monochrome demandée à la place de l'icône du lanceur.
        assertTrue(copy.extras.getBoolean(MirrorEngine.EXTRA_PREFER_SMALL_ICON))
        assertEquals(android.graphics.drawable.Icon.TYPE_BITMAP, copy.smallIcon.type)

        // Conversation liée à un raccourci PAR CONTACT, nommé comme le contact.
        val sid = copy.shortcutId
        assertTrue(sid.startsWith(ConversationShortcuts.CONTACT_PREFIX))
        val shortcut = ShortcutManagerCompat.getDynamicShortcuts(app).single { it.id == sid }
        assertEquals("Alex", shortcut.shortLabel.toString())

        // La photo de l'expéditeur est conservée (en bitmap, jamais en URI d'une autre app).
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(copy)!!
        val sender = style.messages.last().person!!
        assertEquals("Alex", sender.name.toString())
        assertNotNull(IconLoading.bitmap(app, sender.icon))
        assertEquals("Coucou", style.messages.last().text.toString())
    }

    @Test
    fun originalRemovedDeletesCopyAndContactShortcut() {
        val sbn = instagramLike()
        app.graph.mirror.mirror(sbn, RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO)
        val sid = copies().single().shortcutId

        app.graph.mirror.onSourceRemoved(sbn.key, pkg)

        assertTrue(copies().isEmpty())
        assertFalse(ShortcutManagerCompat.getDynamicShortcuts(app).any { it.id == sid })
    }

    @Test
    fun glyphModeReplacesPhoto() {
        val sbn = instagramLike()
        app.graph.mirror.mirror(sbn, RankingInfo.EMPTY, profile(AvatarMode.GLYPH), MirrorEngine.Origin.AUTO)
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(copies().single())!!
        val icon = IconLoading.bitmap(app, style.messages.last().person!!.icon)!!
        // Le glyphe est dessiné sur une pastille noire : le centre n'est pas magenta.
        assertTrue(icon.getPixel(icon.width / 2, icon.height / 2) != Color.MAGENTA)
    }

    @Test
    fun identicalUpdateIsNotRepostedButNewMessageIs() {
        val g = app.graph
        assertTrue(g.mirror.mirror(instagramLike("Salut"), RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO))
        assertFalse(g.mirror.mirror(instagramLike("Salut"), RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO))
        assertTrue(g.mirror.mirror(instagramLike("Ça va ?"), RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO))
        assertEquals(1, copies().size)
    }

    @Test
    fun ownNotificationsAreNeverCopied() {
        g().mirror.mirror(instagramLike(), RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO)
        val copy = copies().single()
        @Suppress("DEPRECATION")
        val ownSbn = StatusBarNotification(app.packageName, app.packageName, 1, MirrorEngine.TAG_MIRROR, Process.myUid(), 0, 0, copy, Process.myUserHandle(), 2_000L)
        assertFalse(g().mirror.mirror(ownSbn, RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO))
        assertEquals(1, copies().size)
    }

    @Test
    fun missingPhotoFallsBackWithoutCrash() {
        assertTrue(app.graph.mirror.mirror(instagramLike(photo = false), RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO))
        assertEquals(1, copies().size)
    }

    @Test
    fun copyCanTakeOverAlertsOnItsOwnLoudChannel() {
        val p = profile().copy(copyAlerts = true)
        assertTrue(app.graph.mirror.mirror(instagramLike(), RankingInfo.EMPTY, p, MirrorEngine.Origin.AUTO))
        val copy = copies().single()
        assertEquals(com.arsenic.notify.notify.ChannelManager.alertChannelId(pkg), copy.channelId)
        val channel = nm.getNotificationChannel(copy.channelId)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        assertNotNull(channel.sound)
        // Nouveau message dans la même conversation : la copie doit réalerter.
        assertTrue(app.graph.mirror.mirror(instagramLike("Nouveau message"), RankingInfo.EMPTY, p, MirrorEngine.Origin.AUTO))
        assertEquals(0, copies().single().flags and Notification.FLAG_ONLY_ALERT_ONCE)
    }

    @Test
    fun discreetCopyUsesSilentChannelAndNeverRealerts() {
        val p = profile()
        app.graph.mirror.mirror(instagramLike(), RankingInfo.EMPTY, p, MirrorEngine.Origin.AUTO)
        app.graph.mirror.mirror(instagramLike("Nouveau message"), RankingInfo.EMPTY, p, MirrorEngine.Origin.AUTO)
        val copy = copies().single()
        assertEquals(com.arsenic.notify.notify.ChannelManager.mirrorChannelId(pkg), copy.channelId)
        assertTrue(copy.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
    }

    @Test
    fun otherProfileNotificationsAreNeverCopied() {
        val n = instagramLike().notification
        @Suppress("DEPRECATION")
        val work = StatusBarNotification(pkg, pkg, 9, null, 1_010_123, 0, 0, n, android.os.UserHandle.getUserHandleForUid(1_010_123), 3_000L)
        assertFalse(app.graph.mirror.mirror(work, RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO))
        assertTrue(copies().isEmpty())
    }

    @Test
    fun contactShortcutIsHiddenFromLauncher() {
        app.graph.mirror.mirror(instagramLike(), RankingInfo.EMPTY, profile(), MirrorEngine.Origin.AUTO)
        val sid = copies().single().shortcutId
        val platform = app.getSystemService(android.content.pm.ShortcutManager::class.java)
        val sc = platform.dynamicShortcuts.single { it.id == sid }
        assertTrue(sc.isExcludedFromSurfaces(android.content.pm.ShortcutInfo.SURFACE_LAUNCHER))
    }

    private fun g() = app.graph
}
