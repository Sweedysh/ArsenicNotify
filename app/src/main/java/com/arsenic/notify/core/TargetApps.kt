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

    fun defaultConversationStyle(pkg: String): Boolean = isMessaging(pkg)
}
