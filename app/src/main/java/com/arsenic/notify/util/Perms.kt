package com.arsenic.notify.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat

object Perms {
    /** La permission d'exécution POST_NOTIFICATIONS n'existe qu'à partir d'Android 13. */
    val postPermissionExists: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun postGranted(context: Context): Boolean =
        !postPermissionExists ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun canPost(context: Context): Boolean =
        postGranted(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()
}
