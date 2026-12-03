package com.arsenic.notify

import android.app.Application
import com.arsenic.notify.data.IconStore
import com.arsenic.notify.data.ProfileRepository
import com.arsenic.notify.diagnostics.DiagnosticsLog
import com.arsenic.notify.icons.IconFactory
import com.arsenic.notify.notify.ChannelManager
import com.arsenic.notify.notify.ConversationResolver
import com.arsenic.notify.notify.ConversationShortcuts
import com.arsenic.notify.notify.LabNotifications
import com.arsenic.notify.notify.LiveNotificationStore
import com.arsenic.notify.notify.MirrorEngine
import com.arsenic.notify.notify.NotificationProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Assemblage des composants (injection de dépendances manuelle, sans framework).
 *
 *   ui ──► AppGraph ──► data (profils DataStore, icônes importées)
 *                   ├─► icons (conversion monochrome, glyphes)
 *                   ├─► notify (service d'écoute, recréation, labo)
 *                   └─► diagnostics (journal en mémoire)
 */
class AppGraph(app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val profiles = ProfileRepository(app, appScope)
    val iconStore = IconStore(app)
    val icons = IconFactory(app, iconStore)
    val diagnostics = DiagnosticsLog()
    val live = LiveNotificationStore()
    val channels = ChannelManager(app)
    val shortcuts = ConversationShortcuts(app, icons)
    val resolver = ConversationResolver(app)
    val mirror = MirrorEngine(app, icons, channels, shortcuts, resolver, diagnostics, soundFor = { pkg -> profiles.soundFor(pkg) })
    val processor = NotificationProcessor(profiles, live, diagnostics, mirror)
    val lab = LabNotifications(app, icons, shortcuts, mirror, live, profiles, diagnostics)
}
