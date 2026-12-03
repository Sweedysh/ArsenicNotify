package com.arsenic.notify.ui

import android.app.Application
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.IconSource
import com.arsenic.notify.data.InstalledApp
import com.arsenic.notify.data.InstalledApps
import com.arsenic.notify.diagnostics.DeviceInfo
import com.arsenic.notify.graph
import com.arsenic.notify.notify.ChannelManager
import com.arsenic.notify.notify.LabVariant
import com.arsenic.notify.notify.ServiceState
import com.arsenic.notify.util.Perms
import com.arsenic.notify.util.SystemIntents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Point d'entrée unique de l'interface vers les composants d'Arsenic. */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx = app
    private val g = app.graph

    data class Permissions(
        val listenerAccess: Boolean = false,
        val postGranted: Boolean = false,
        val notificationsEnabled: Boolean = false,
    )

    val profiles = g.profiles.profiles
    val connected = ServiceState.connected
    val events = g.diagnostics.events
    val counters = g.diagnostics.counters
    val liveMetas = g.live.metas
    val paused = g.profiles.paused
    val globalSound = g.profiles.globalSound

    private val _permissions = MutableStateFlow(Permissions())
    val permissions: StateFlow<Permissions> = _permissions.asStateFlow()

    private val _apps = MutableStateFlow<List<InstalledApp>?>(null)
    val apps: StateFlow<List<InstalledApp>?> = _apps.asStateFlow()

    /** Incrémenté à chaque import/réinitialisation pour rafraîchir les aperçus. */
    private val _iconVersion = MutableStateFlow(0)
    val iconVersion: StateFlow<Int> = _iconVersion.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refreshPermissions()
        loadApps()
    }

    fun refreshPermissions() {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        _permissions.value = Permissions(
            listenerAccess = SystemIntents.hasListenerAccess(ctx),
            postGranted = Perms.postGranted(ctx),
            notificationsEnabled = nm.areNotificationsEnabled(),
        )
    }

    fun loadApps() {
        viewModelScope.launch(Dispatchers.IO) { _apps.value = InstalledApps.load(ctx) }
    }

    fun label(pkg: String): String = g.mirror.label(pkg)

    fun isInstalled(pkg: String): Boolean = InstalledApps.isInstalled(ctx, pkg)

    fun profileFor(pkg: String): AppProfile = g.profiles.profileFor(pkg)

    fun update(pkg: String, transform: (AppProfile) -> AppProfile) {
        viewModelScope.launch { g.profiles.update(pkg, transform) }
    }

    fun reset(pkg: String) {
        viewModelScope.launch {
            g.profiles.reset(pkg)
            g.iconStore.delete(pkg)
            g.icons.invalidate()
            _iconVersion.value++
        }
    }

    // ---------------------------------------------------------------- sons

    fun setGlobalSound(value: String?) {
        viewModelScope.launch {
            g.profiles.setGlobalSound(value)
            _message.value = "Son par défaut des copies modifié."
        }
    }

    fun setAppSound(pkg: String, value: String?) = update(pkg) { it.copy(sound = value) }

    /** Nom lisible d'un son (titre fourni par Android, ex. un son Nothing). */
    suspend fun soundTitle(sound: String?): String = withContext(Dispatchers.IO) {
        when (sound) {
            null -> "Son de notification du téléphone"
            com.arsenic.notify.core.SoundChoice.SILENT -> "Silencieux (vibration seule)"
            else -> runCatching { android.media.RingtoneManager.getRingtone(ctx, Uri.parse(sound))?.getTitle(ctx) }.getOrNull()
                ?: "Son personnalisé"
        }
    }

    /** Sélecteur de sons du système, présélectionné sur le son actuel. */
    fun soundPickerIntent(current: String?, title: String): android.content.Intent {
        return android.content.Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_NOTIFICATION)
            putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, android.provider.Settings.System.DEFAULT_NOTIFICATION_URI)
            putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TITLE, title)
            val existing: Uri? = when (current) {
                null -> android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
                com.arsenic.notify.core.SoundChoice.SILENT -> null
                else -> Uri.parse(current)
            }
            putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
        }
    }

    fun notify(text: String) {
        _message.value = text
    }

    fun setPaused(value: Boolean) {
        viewModelScope.launch { g.profiles.setPaused(value) }
    }

    /** Toutes les apps reviennent aux réglages de base (les icônes importées sont conservées). */
    fun resetAllProfiles() {
        viewModelScope.launch {
            g.profiles.resetAll()
            g.icons.invalidate()
            _iconVersion.value++
            _message.value = "Toutes les apps utilisent les réglages de base."
        }
    }

    /** Android 13+ : propose d'ajouter la tuile Arsenic aux réglages rapides. */
    fun requestAddTile() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
            _message.value = "Ajoutez la tuile « Arsenic » via le crayon des réglages rapides."
            return
        }
        val sbm = ctx.getSystemService(android.app.StatusBarManager::class.java)
        sbm.requestAddTileService(
            android.content.ComponentName(ctx, com.arsenic.notify.notify.ArsenicTileService::class.java),
            "Arsenic",
            android.graphics.drawable.Icon.createWithResource(ctx, com.arsenic.notify.R.drawable.ic_stat_arsenic),
            ctx.mainExecutor,
        ) { result ->
            _message.value = when (result) {
                android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Tuile Arsenic ajoutée aux réglages rapides."
                android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "La tuile Arsenic est déjà présente."
                else -> "Tuile non ajoutée. Vous pouvez l’ajouter via le crayon des réglages rapides."
            }
        }
    }

    fun hasImport(pkg: String): Boolean = g.iconStore.has(pkg)

    fun importIcon(pkg: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            g.iconStore.import(pkg, uri)
                .onSuccess {
                    g.icons.invalidate()
                    g.profiles.update(pkg) { it.copy(iconSource = IconSource.IMPORTED) }
                    _iconVersion.value++
                    _message.value = "Icône importée et convertie en monochrome."
                }
                .onFailure { _message.value = "Import impossible : ${it.message ?: it.javaClass.simpleName}" }
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    // ---------------------------------------------------------------- icônes (calculs hors fil UI)

    suspend fun mask(profile: AppProfile): Bitmap = withContext(Dispatchers.Default) { g.icons.mask(profile) }

    suspend fun appIcon(pkg: String, sizePx: Int): Bitmap? = withContext(Dispatchers.Default) { g.icons.appIconBitmap(pkg, sizePx) }

    suspend fun ownLauncherIcon(sizePx: Int): Bitmap? = appIcon(ctx.packageName, sizePx)

    suspend fun hasOfficialMonochrome(pkg: String): Boolean = withContext(Dispatchers.Default) { g.icons.hasOfficialMonochrome(pkg) }

    /** Petite icône d'origine d'une notification encore en mémoire (comparaison Labo). */
    suspend fun originalSmallIcon(keyHash: String, sizePx: Int): Bitmap? = withContext(Dispatchers.Default) {
        val entry = g.live.findByKeyHash(keyHash) ?: return@withContext null
        runCatching {
            entry.sbn.notification.smallIcon?.loadDrawable(ctx)?.let { g.icons.drawableToBitmap(it, sizePx) }
        }.getOrNull()
    }

    // ---------------------------------------------------------------- labo

    fun postLab(variant: LabVariant, pkg: String, delayMs: Long) {
        g.lab.post(variant, g.profiles.profileFor(pkg), delayMs)
        _message.value = if (delayMs > 0) "Test ${variant.code} dans ${delayMs / 1000} s — verrouillez l’écran." else "Test ${variant.code} publié."
    }

    fun mirrorKeyHash(keyHash: String, delayMs: Long) {
        val ok = g.lab.mirrorKeyHash(keyHash, delayMs)
        _message.value = when {
            !ok -> "Cette notification n’est plus disponible."
            delayMs > 0 -> "Copie dans ${delayMs / 1000} s — verrouillez l’écran."
            else -> "Copie publiée. L’original est conservé."
        }
    }

    fun cancelLab() {
        g.lab.cancelAll()
        _message.value = "Notifications de test et copies retirées. Les originaux sont intacts."
    }

    fun activeMirrorCount(): Int = g.mirror.registry.size()

    // ---------------------------------------------------------------- paramètres système

    fun openListenerSettings() = SystemIntents.openListenerSettings(ctx)
    fun openAppDetails() = SystemIntents.openAppDetails(ctx)
    fun openSourceNotificationSettings(pkg: String) = SystemIntents.openAppNotificationSettings(ctx, pkg)
    fun openMirrorChannelSettings(pkg: String) {
        val alerting = g.profiles.profileFor(pkg).copyAlerts
        SystemIntents.openChannelSettings(ctx, g.channels.ensureFor(pkg, label(pkg), alerting, g.profiles.soundFor(pkg)))
    }

    // ---------------------------------------------------------------- diagnostic

    fun deviceRows() = DeviceInfo.device()
    fun statusRows() = DeviceInfo.status(ctx)
    fun channelRows() = DeviceInfo.channels(ctx)

    fun copyReport() {
        val text = DeviceInfo.report(ctx, events.value)
        val clip = ClipData.newPlainText("Diagnostic Arsenic Notify", text).apply {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                description.extras = android.os.PersistableBundle().apply {
                    putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
        _message.value = "Rapport copié (aucun contenu de message)."
    }

    fun clearLog() = g.diagnostics.clear()
}
