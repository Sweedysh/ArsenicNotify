package com.arsenic.notify

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arsenic.notify.core.TargetApps
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

/**
 * Test de fumée de l'interface : lance la vraie MainActivity sur JVM (Robolectric),
 * parcourt chaque écran et enregistre une capture dans app/build/outputs/roborazzi/.
 * Aucun appareil ni émulateur n'est nécessaire.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-night-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    /** Simule les apps prioritaires (+ deux autres) installées, avec une activité de lanceur. */
    @Before
    fun installFakeApps() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = shadowOf(ctx.packageManager)
        val apps = TargetApps.priority.map { it to TargetApps.fallbackLabel(it) } +
            listOf("org.example.notes" to "Notes", "org.example.meteo" to "Météo")
        apps.forEach { (pkg, label) ->
            val info = PackageInfo().apply {
                packageName = pkg
                applicationInfo = ApplicationInfo().apply {
                    packageName = pkg
                    nonLocalizedLabel = label
                }
            }
            pm.installPackage(info)
            val component = ComponentName(pkg, "$pkg.Main")
            pm.addActivityIfNotPresent(component)
            pm.addIntentFilterForActivity(
                component,
                IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
            )
        }
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun everyTabRenders() {
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.mainClock.advanceTimeBy(2_000)
            shot("1_etat")
            compose.onNodeWithContentDescription("APPS").performClick()
            shot("2_apps")
            compose.onNodeWithContentDescription("LABO").performClick()
            shot("3_labo")
            compose.onNodeWithContentDescription("DIAG").performClick()
            shot("4_diag")
        }
    }

    @Test
    fun appDetailRenders() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_PACKAGE, TargetApps.MESSENGER)
        ActivityScenario.launch<MainActivity>(intent).use {
            compose.mainClock.advanceTimeBy(1_000)
            shot("5_profil_messenger")
        }
    }
}
