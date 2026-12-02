package com.arsenic.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arsenic.notify.notify.MirrorEngine
import com.arsenic.notify.notify.NotificationProcessor
import com.arsenic.notify.notify.RankingInfo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Mode « Masquer l'original » : l'original disparaît, la copie reste. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class HideOriginalTest {

    private val app: ArsenicApp = ApplicationProvider.getApplicationContext()
    private val pkg = "com.instagram.android"
    private val nm get() = app.getSystemService(NotificationManager::class.java)

    /** Faux service : enregistre les masquages au lieu d'appeler le système. */
    private class FakeHider(var active: MutableList<StatusBarNotification>) : NotificationProcessor.Hider {
        val hiddenKeys = mutableListOf<String>()
        override fun hide(key: String) {
            hiddenKeys += key
            active.removeAll { it.key == key }
        }
        override fun active(pkg: String) = active.filter { it.packageName == pkg }
    }

    @Before
    fun grant() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun sbn(id: Int, text: String, summary: Boolean = false): StatusBarNotification {
        val me = Person.Builder().setName("Moi").build()
        val b = NotificationCompat.Builder(app, "x")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Alex")
            .setContentText(text)
            .setWhen(1_000L + id)
            .setGroup("direct")
        if (summary) b.setGroupSummary(true) else b.setStyle(
            NotificationCompat.MessagingStyle(me).addMessage(text, 1_000L, Person.Builder().setName("Alex").setKey("a").build()),
        )
        @Suppress("DEPRECATION")
        return StatusBarNotification(pkg, pkg, id, null, 10_123, 0, 0, b.build(), Process.myUserHandle(), 1_000L)
    }

    @Test
    fun pauseStopsEverything() = runBlocking {
        val g = app.graph
        g.profiles.setPaused(true)
        while (!g.profiles.paused.value) Thread.sleep(10)
        val child = sbn(5, "En pause")
        val hider = FakeHider(mutableListOf(child))
        g.processor.hider = hider
        g.processor.onPosted(child, RankingInfo.EMPTY)
        assertTrue(hider.hiddenKeys.isEmpty())
        assertTrue(copies().isEmpty())
        g.profiles.setPaused(false)
        g.processor.hider = null
    }

    private fun copies(): List<Notification> =
        shadowOf(nm).allNotifications.filter { it.extras.getBoolean(MirrorEngine.EXTRA_IS_MIRROR) }

    @Test
    fun originalAndSummaryHiddenCopyStays() = runBlocking {
        val g = app.graph
        g.profiles.update(pkg) { it.copy(hideOriginal = true) }
        g.profiles.awaitLoaded()
        while (!g.profiles.profileFor(pkg).hideOriginal) Thread.sleep(10)

        val child = sbn(1, "Salut")
        val summary = sbn(2, "", summary = true)
        val hider = FakeHider(mutableListOf(child, summary))
        g.processor.hider = hider

        g.processor.onPosted(child, RankingInfo.EMPTY)

        // Original ET résumé de groupe masqués, copie affichée.
        assertEquals(listOf(child.key, summary.key), hider.hiddenKeys)
        assertEquals(1, copies().size)

        // Le système confirme les retraits demandés par Arsenic : la copie doit rester.
        g.processor.onRemoved(child, NotificationListenerService.REASON_LISTENER_CANCEL)
        g.processor.onRemoved(summary, NotificationListenerService.REASON_LISTENER_CANCEL)
        assertEquals(1, copies().size)
        g.processor.hider = null
    }

    @Test
    fun withoutHideModeNothingIsHiddenAndRemovalFollowsOriginal() = runBlocking {
        val g = app.graph
        g.profiles.update(pkg) { it.copy(hideOriginal = false) }
        while (g.profiles.profileFor(pkg).hideOriginal) Thread.sleep(10)
        val child = sbn(3, "Coucou")
        val hider = FakeHider(mutableListOf(child))
        g.processor.hider = hider

        g.processor.onPosted(child, RankingInfo.EMPTY)
        assertTrue(hider.hiddenKeys.isEmpty())
        assertEquals(1, copies().size)

        // L'app d'origine retire sa notification : la copie suit.
        g.processor.onRemoved(child, NotificationListenerService.REASON_APP_CANCEL)
        assertTrue(copies().isEmpty())
        g.processor.hider = null
    }
}
