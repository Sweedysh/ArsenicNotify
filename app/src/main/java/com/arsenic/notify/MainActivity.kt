package com.arsenic.notify

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.arsenic.notify.data.InstalledApps
import com.arsenic.notify.ui.ArsenicRoot
import com.arsenic.notify.ui.LaunchRequest
import com.arsenic.notify.ui.Tab
import com.arsenic.notify.ui.theme.ArsenicTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_TAB = "com.arsenic.notify.OPEN_TAB"
        const val EXTRA_OPEN_PACKAGE = "com.arsenic.notify.OPEN_PACKAGE"
        const val TAB_LAB = "lab"
        private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")
    }

    private val launchRequest = mutableStateOf<LaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent {
            ArsenicTheme {
                ArsenicRoot(launchRequest)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        val tab = when (intent.getStringExtra(EXTRA_OPEN_TAB)) {
            TAB_LAB -> Tab.LAB
            else -> null
        }
        // Activité exportée : un Intent externe ne peut ouvrir que la fiche d'une app réellement installée.
        val pkg = intent.getStringExtra(EXTRA_OPEN_PACKAGE)
            ?.takeIf { it.length <= 255 && PACKAGE_NAME.matches(it) && InstalledApps.isInstalled(this, it) }
        if (tab != null || pkg != null) launchRequest.value = LaunchRequest(tab, pkg)
    }
}
