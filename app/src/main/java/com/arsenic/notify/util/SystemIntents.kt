package com.arsenic.notify.util

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.arsenic.notify.notify.ArsenicListenerService

/** Raccourcis vers les écrans officiels des Paramètres Android (aucune action cachée). */
object SystemIntents {

    fun listenerComponent(context: Context) = ComponentName(context, ArsenicListenerService::class.java)

    fun hasListenerAccess(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** Ouvre directement l'interrupteur d'accès aux notifications d'Arsenic (Android 11+). */
    fun openListenerSettings(context: Context) {
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listenerComponent(context).flattenToString())
        if (!start(context, detail)) start(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    /** Fiche de l'app : sur Android 13+, menu ⋮ > « Autoriser les paramètres restreints » si l'APK a été installé hors store. */
    fun openAppDetails(context: Context, pkg: String = context.packageName) {
        start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))
    }

    /** Réglages de notifications d'une application (fonctionne aussi pour Messenger, Discord…). */
    fun openAppNotificationSettings(context: Context, pkg: String) {
        val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
        if (!start(context, i)) openAppDetails(context, pkg)
    }

    fun openChannelSettings(context: Context, channelId: String) {
        val i = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
        if (!start(context, i)) openAppNotificationSettings(context, context.packageName)
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
