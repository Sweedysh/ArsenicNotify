package com.arsenic.notify

import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.ArsenicPalette
import com.arsenic.notify.core.AvatarMode
import com.arsenic.notify.core.CopyLevel
import com.arsenic.notify.core.Glyph
import com.arsenic.notify.core.IconSource
import com.arsenic.notify.core.ImportMode
import com.arsenic.notify.core.LargeIconMode
import com.arsenic.notify.core.ProfileCodec
import com.arsenic.notify.core.RenderStyle
import com.arsenic.notify.core.TargetApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileCodecTest {

    @Test
    fun roundTripKeepsEveryField() {
        val p = AppProfile(
            packageName = "com.discord",
            enabled = true,
            autoMirror = true,
            iconSource = IconSource.IMPORTED,
            glyph = Glyph.HASH,
            importMode = ImportMode.DARK,
            invert = true,
            style = RenderStyle.DOT_MATRIX,
            color = ArsenicPalette.WHITE,
            scale = 0.66f,
            preferSmallIcon = false,
            conversationStyle = true,
            largeIcon = LargeIconMode.GLYPH,
            avatarMode = AvatarMode.GLYPH,
            respectSourceLockscreen = false,
            copyAlerts = true,
            hideOriginal = true,
        )
        assertEquals(p, ProfileCodec.decode("com.discord", ProfileCodec.encode(p)))
    }

    @Test
    fun negativeColorSurvives() {
        val p = AppProfile.defaultFor("x").copy(color = ArsenicPalette.RED)
        assertEquals(ArsenicPalette.RED, ProfileCodec.decode("x", ProfileCodec.encode(p)).color)
    }

    @Test
    fun corruptedValuesFallBackToDefaults() {
        val decoded = ProfileCodec.decode(TargetApps.MESSENGER, "v=1;en=peut-etre;src=INCONNU;sc=9;col=zz;garbage")
        val d = AppProfile.defaultFor(TargetApps.MESSENGER)
        assertEquals(d.enabled, decoded.enabled)
        assertEquals(d.iconSource, decoded.iconSource)
        assertEquals(AppProfile.MAX_SCALE, decoded.scale)
        assertEquals(d.color, decoded.color)
        assertEquals(Glyph.BOLT, decoded.glyph)
    }

    @Test
    fun baseSettingsChosenByUser() {
        // Messageries : photo de l'expéditeur en grand, logo monochrome en petit badge, gris clair,
        // original masqué et la copie prend le relais des alertes.
        val insta = AppProfile.defaultFor("com.instagram.android")
        assertTrue(insta.enabled && insta.autoMirror && insta.conversationStyle && insta.preferSmallIcon)
        assertTrue(insta.hideOriginal && insta.copyAlerts)
        assertEquals(AvatarMode.CONTACT, insta.avatarMode)
        assertEquals(IconSource.APP_MONOCHROME, insta.iconSource)
        assertEquals(RenderStyle.SOLID, insta.style)
        assertEquals(ArsenicPalette.LIGHT_GREY, insta.color)
        // Toutes les apps sont prises en charge (sans style conversation hors messageries).
        val gmail = AppProfile.defaultFor(TargetApps.GMAIL)
        assertTrue(gmail.enabled && gmail.autoMirror && gmail.hideOriginal)
        assertFalse(gmail.conversationStyle)
        // Les apps système ne le sont jamais d'office.
        for (pkg in listOf("android", "com.android.systemui", "com.google.android.dialer", "com.google.android.deskclock", "com.google.android.gms")) {
            val p = AppProfile.defaultFor(pkg)
            assertFalse(pkg, p.enabled || p.autoMirror || p.hideOriginal)
        }
    }

    @Test
    fun copyLevelFollowsOriginal() {
        // Original silencieux → copie silencieuse, quel que soit le réglage.
        assertEquals(CopyLevel.QUIET, CopyLevel.decide(2, copyAlerts = true))
        assertEquals(CopyLevel.QUIET, CopyLevel.decide(1, copyAlerts = false))
        // Copie discrète quand l'original garde ses alertes.
        assertEquals(CopyLevel.VISIBLE, CopyLevel.decide(4, copyAlerts = false))
        // La copie prend le relais : même niveau que l'original.
        assertEquals(CopyLevel.SOUND, CopyLevel.decide(3, copyAlerts = true))
        assertEquals(CopyLevel.ALERT, CopyLevel.decide(4, copyAlerts = true))
        assertEquals(CopyLevel.ALERT, CopyLevel.decide(CopyLevel.IMPORTANCE_UNKNOWN, copyAlerts = true))
    }

    @Test
    fun iconKeyChangesWithAppearanceOnly() {
        val a = AppProfile.defaultFor("p")
        assertEquals(a.iconKey(0), a.copy(enabled = true, autoMirror = true).iconKey(0))
        assertTrue(a.iconKey(0) != a.copy(style = RenderStyle.DOT_MATRIX).iconKey(0))
        assertTrue(a.iconKey(0) != a.iconKey(42))
    }
}
