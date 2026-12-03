package com.arsenic.notify

import android.app.NotificationManager
import android.net.Uri
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.CopyLevel
import com.arsenic.notify.core.ProfileCodec
import com.arsenic.notify.core.SoundChoice
import com.arsenic.notify.notify.ChannelManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Sons des copies : un canal par son, ancien canal supprimé, son par défaut d'Arsenic. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SoundTest {

    private val app: ArsenicApp = ApplicationProvider.getApplicationContext()
    private val nm get() = app.getSystemService(NotificationManager::class.java)
    private val pkg = "com.instagram.android"
    private val nothingSound = "content://media/internal/audio/media/42?title=Bulb%20One&canonical=1;x=y"

    @Test
    fun soundSurvivesProfileEncodingEvenWithSpecialCharacters() {
        val p = AppProfile.defaultFor(pkg).copy(sound = nothingSound)
        assertEquals(nothingSound, ProfileCodec.decode(pkg, ProfileCodec.encode(p)).sound)
        assertNull(ProfileCodec.decode(pkg, ProfileCodec.encode(p.copy(sound = null))).sound)
    }

    @Test
    fun chosenSoundIsAppliedAndOldChannelRemoved() {
        val ch = ChannelManager(app)
        val first = ch.ensureFor(pkg, "Instagram", CopyLevel.ALERT, nothingSound)
        assertEquals(Uri.parse(nothingSound), nm.getNotificationChannel(first).sound)

        val other = "content://media/internal/audio/media/7"
        val second = ch.ensureFor(pkg, "Instagram", CopyLevel.ALERT, other)
        assertNotEquals(first, second)
        assertEquals(Uri.parse(other), nm.getNotificationChannel(second).sound)
        assertNull("l'ancien canal doit être supprimé", nm.getNotificationChannel(first))
    }

    @Test
    fun silentMeansVibrationOnly() {
        val id = ChannelManager(app).ensureFor(pkg, "Instagram", CopyLevel.SOUND, SoundChoice.SILENT)
        val c = nm.getNotificationChannel(id)
        assertNull(c.sound)
        assertTrue(c.shouldVibrate())
    }

    @Test
    fun noChoiceUsesPhoneDefaultSound() {
        val id = ChannelManager(app).ensureFor(pkg, "Instagram", CopyLevel.ALERT, null)
        assertEquals(ChannelManager.alertChannelId(pkg), id)
        assertEquals(Settings.System.DEFAULT_NOTIFICATION_URI, nm.getNotificationChannel(id).sound)
    }

    @Test
    fun similarPackageNamesNeverShareChannels() {
        val ch = ChannelManager(app)
        val a = ch.ensureFor("com.foo", "Foo", CopyLevel.ALERT, nothingSound)
        ch.ensureFor("com.foo_bar", "FooBar", CopyLevel.ALERT, nothingSound)
        ch.ensureFor("com.foo_bar", "FooBar", CopyLevel.ALERT, "content://media/internal/audio/media/9")
        // Changer le son de com.foo_bar ne doit pas supprimer le canal de com.foo.
        assertTrue(nm.getNotificationChannel(a) != null)
        assertFalse(SoundChoice.sameFamily("mirror_alert_com.foo_bar", "mirror_alert_com.foo"))
    }

    @Test
    fun appSoundOverridesArsenicDefault() = runBlocking {
        val g = app.graph
        g.profiles.setGlobalSound(nothingSound)
        while (g.profiles.globalSound.value != nothingSound) Thread.sleep(10)
        assertEquals(nothingSound, g.profiles.soundFor(pkg))
        g.profiles.update(pkg) { it.copy(sound = SoundChoice.SILENT) }
        while (g.profiles.profileFor(pkg).sound == null) Thread.sleep(10)
        assertEquals(SoundChoice.SILENT, g.profiles.soundFor(pkg))
    }
}
