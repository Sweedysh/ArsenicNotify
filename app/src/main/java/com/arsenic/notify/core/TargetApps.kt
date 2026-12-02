package com.arsenic.notify.core

/**
 * Applications testées en priorité. Elles sont toujours observées (diagnostic, Labo),
 * même si leur personnalisation n'est pas activée. Les autres applications ne sont
 * observées que lorsque l'utilisateur active leur profil.
 */
object TargetApps {
    const val MESSENGER = "com.facebook.orca"
    const val DISCORD = "com.discord"
    const val GMAIL = "com.google.android.gm"
    const val MESSAGES = "com.google.android.apps.messaging"

    val priority: List<String> = listOf(MESSENGER, DISCORD, GMAIL, MESSAGES)
    private val prioritySet = priority.toHashSet()

    private val fallbackLabels = mapOf(
        MESSENGER to "Messenger",
        DISCORD to "Discord",
        GMAIL to "Gmail",
        MESSAGES to "Messages",
    )

    fun isPriority(pkg: String): Boolean = pkg in prioritySet

    fun fallbackLabel(pkg: String): String = fallbackLabels[pkg] ?: pkg.substringAfterLast('.')

    /** Glyphe intégré proposé par défaut (évite toute reproduction de logo de marque). */
    fun defaultGlyph(pkg: String): Glyph = when (pkg) {
        MESSENGER -> Glyph.BOLT
        DISCORD -> Glyph.HASH
        GMAIL -> Glyph.MAIL
        MESSAGES -> Glyph.BUBBLE
        else -> Glyph.DOT
    }

    /** Messageries courantes : style « conversation » activé par défaut (photo et nom du contact). */
    private val messagingApps = setOf(
        MESSENGER, DISCORD, MESSAGES,
        "com.instagram.android", "com.whatsapp", "org.telegram.messenger",
        "org.thoughtcrime.securesms", "com.snapchat.android", "com.facebook.katana",
    )

    fun isMessaging(pkg: String): Boolean = pkg in messagingApps

    /** Apps système jamais prises en charge d'office (appels, alarmes, services Google, interface). */
    private val systemExact = setOf(
        "android", "com.google.android.gms", "com.google.android.gsf", "com.google.android.dialer",
        "com.google.android.deskclock", "com.google.android.apps.wellbeing", "com.google.android.as",
        "com.google.android.permissioncontroller", "com.google.android.setupwizard",
        "com.google.android.apps.safetyhub", "com.google.android.apps.turbo",
    )
    private val systemPrefixes = listOf("com.android.", "com.nothing.systemui", "com.qualcomm.", "com.mediatek.")

    fun isSupportedByDefault(pkg: String): Boolean =
        pkg !in systemExact && systemPrefixes.none { pkg.startsWith(it) }

    fun defaultConversationStyle(pkg: String): Boolean = isMessaging(pkg)
}
