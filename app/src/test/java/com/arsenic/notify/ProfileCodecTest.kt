package com.arsenic.notify

import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.ArsenicPalette
import com.arsenic.notify.core.AvatarMode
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
    fun baseSettingsForMessagingApps() {
        // Photo de l'expéditeur en grand, logo monochrome de l'app en petit badge, en blanc.
        val insta = AppProfile.defaultFor("com.instagram.android")
        assertTrue(insta.enabled && insta.autoMirror && insta.conversationStyle && insta.preferSmallIcon)
        assertEquals(AvatarMode.CONTACT, insta.avatarMode)
        assertEquals(IconSource.APP_MONOCHROME, insta.iconSource)
        assertEquals(ArsenicPalette.WHITE, insta.color)
        // Le masquage de l'original n'est jamais activé sans action de l'utilisateur.
        assertFalse(insta.hideOriginal)
        assertTrue(AppProfile.defaultFor(TargetApps.MESSENGER).autoMirror)
        // Les apps non messageries restent inactives par défaut.
        val gmail = AppProfile.defaultFor(TargetApps.GMAIL)
        assertFalse(gmail.enabled || gmail.autoMirror || gmail.conversationStyle)
    }

    @Test
    fun iconKeyChangesWithAppearanceOnly() {
        val a = AppProfile.defaultFor("p")
        assertEquals(a.iconKey(0), a.copy(enabled = true, autoMirror = true).iconKey(0))
        assertTrue(a.iconKey(0) != a.copy(style = RenderStyle.DOT_MATRIX).iconKey(0))
        assertTrue(a.iconKey(0) != a.iconKey(42))
    }
}
