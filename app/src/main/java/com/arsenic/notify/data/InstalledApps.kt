package com.arsenic.notify.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.arsenic.notify.core.TargetApps

data class InstalledApp(val packageName: String, val label: String, val isPriority: Boolean)

/** Liste des applications visibles dans le lanceur (sans QUERY_ALL_PACKAGES). */
@Suppress("DEPRECATION") // variantes « int flags » conservées pour minSdk 31.
object InstalledApps {

    fun load(context: Context): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != context.packageName }
            .map { pkg -> InstalledApp(pkg, label(context, pkg), TargetApps.isPriority(pkg)) }
        return apps.sortedWith(
            compareByDescending<InstalledApp> { it.isPriority }
                .thenBy { if (it.isPriority) TargetApps.priority.indexOf(it.packageName) else 0 }
                .thenBy { it.label.lowercase() },
        )
    }

    fun label(context: Context, pkg: String): String = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        TargetApps.fallbackLabel(pkg)
    }

    fun isInstalled(context: Context, pkg: String): Boolean = try {
        context.packageManager.getApplicationInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }
}
