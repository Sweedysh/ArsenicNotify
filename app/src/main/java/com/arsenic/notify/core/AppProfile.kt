package com.arsenic.notify.core

/** Origine de l'icône personnalisée. */
enum class IconSource {
    /** Couche monochrome officielle de l'icône de l'app (icônes à thème), sinon conversion automatique. */
    APP_MONOCHROME,

    /** Glyphe vectoriel intégré à Arsenic. */
    GLYPH,

    /** Fichier PNG ou SVG importé par l'utilisateur. */
    IMPORTED,
}

/** Rendu du glyphe : plein, ou en matrice de points façon Nothing. */
enum class RenderStyle { SOLID, DOT_MATRIX }

/** Grande icône (largeIcon) de la notification recréée. */
enum class LargeIconMode { NONE, GLYPH, ORIGINAL }

/** Photo du contact sur les copies de conversations. */
enum class AvatarMode {
    /** Photo et nom du contact, comme l'original : seul le petit badge d'app devient monochrome. */
    CONTACT,

    /** Glyphe monochrome à la place des photos (rendu minimaliste). */
    GLYPH,
}

/** Conversion d'une image importée en masque monochrome. */
enum class ImportMode { AUTO, SILHOUETTE, LIGHT, DARK }

/** Glyphes intégrés, dessinés en code (aucun logo de marque). */
enum class Glyph { DOT, RING, BUBBLE, MAIL, BOLT, HASH, BELL, PERSON, SQUARE, TRIANGLE }

object ArsenicPalette {
    const val RED: Int = 0xFFD71921.toInt()
    const val WHITE: Int = 0xFFFFFFFF.toInt()
    const val LIGHT_GREY: Int = 0xFFBDBDBD.toInt()
    const val GREY: Int = 0xFF7A7A7A.toInt()
    const val DARK_RED: Int = 0xFF8E0F15.toInt()

    val choices: List<Int> = listOf(LIGHT_GREY, WHITE, GREY, RED, DARK_RED)
}

/**
 * Profil de personnalisation individuel d'une application.
 * Ne contient AUCUN contenu de message : uniquement des choix d'apparence.
 */
data class AppProfile(
    val packageName: String,
    /** Personnalisation activée (l'app est observée). */
    val enabled: Boolean = false,
    /** Publier automatiquement une copie personnalisée. L'original n'est jamais supprimé en v0.1.0. */
    val autoMirror: Boolean = false,
    val iconSource: IconSource = IconSource.APP_MONOCHROME,
    val glyph: Glyph = Glyph.DOT,
    val importMode: ImportMode = ImportMode.AUTO,
    val invert: Boolean = false,
    val style: RenderStyle = RenderStyle.SOLID,
    val color: Int = ArsenicPalette.LIGHT_GREY,
    /** Remplissage du glyphe dans son cadre (0.5 à 1.0). La taille d'affichage est imposée par le système. */
    val scale: Float = DEFAULT_SCALE,
    /** Android 17 : demande l'affichage de la petite icône au lieu de l'icône du lanceur. */
    val preferSmallIcon: Boolean = true,
    /** Publie la copie comme « conversation » avec un raccourci portant l'icône personnalisée. */
    val conversationStyle: Boolean = false,
    val largeIcon: LargeIconMode = LargeIconMode.NONE,
    /** Photo du contact (comme l'original) ou glyphe monochrome. */
    val avatarMode: AvatarMode = AvatarMode.CONTACT,
    /** Reprendre la visibilité écran de verrouillage choisie pour l'app d'origine. */
    val respectSourceLockscreen: Boolean = true,
    /**
     * La copie prend le relais des alertes : son, vibration et bannière. À combiner avec
     * l'original réglé sur « Silencieux » dans les paramètres Android de l'app d'origine.
     */
    val copyAlerts: Boolean = false,
    /**
     * Masque la notification d'origine dès que la copie est affichée : seule la copie Arsenic
     * reste visible. Irréversible pour une notification déjà masquée.
     */
    val hideOriginal: Boolean = false,
    /** Son de la copie : null = son par défaut d'Arsenic, [SoundChoice.SILENT] ou URI choisie. */
    val sound: String? = null,
) {
    /** Clé de cache de l'icône : change dès qu'un paramètre visuel change. */
    fun iconKey(importStamp: Long): String =
        "$packageName|$iconSource|$glyph|$importMode|$invert|$style|${"%.2f".format(java.util.Locale.ROOT, scale)}|$importStamp"

    companion object {
        const val DEFAULT_SCALE = 0.82f
        const val MIN_SCALE = 0.5f
        const val MAX_SCALE = 1.0f

        /**
         * Réglages de base (choisis par l'utilisateur) :
         *  - toutes les apps sont prises en charge, sauf les apps système ;
         *  - l'original est masqué et la copie prend le relais des alertes (au même niveau) ;
         *  - messageries : style conversation, photo de l'expéditeur en grand, logo monochrome
         *    de l'app en petit badge ; sans photo, le logo de l'app ;
         *  - couleur gris clair, style plein.
         */
        fun defaultFor(pkg: String): AppProfile {
            val supported = TargetApps.isSupportedByDefault(pkg)
            return AppProfile(
                packageName = pkg,
                enabled = supported,
                autoMirror = supported,
                hideOriginal = supported,
                copyAlerts = supported,
                glyph = TargetApps.defaultGlyph(pkg),
                conversationStyle = TargetApps.isMessaging(pkg),
            )
        }
    }
}

/**
 * Sérialisation compacte « clé=valeur;… » sans dépendance (testable en JVM pure).
 * Les valeurs sont des énumérations, booléens et nombres : aucun échappement nécessaire.
 */
object ProfileCodec {
    private const val VERSION = 1

    fun encode(p: AppProfile): String = buildList {
        add("v=$VERSION")
        add("en=${p.enabled}")
        add("am=${p.autoMirror}")
        add("src=${p.iconSource.name}")
        add("gl=${p.glyph.name}")
        add("im=${p.importMode.name}")
        add("inv=${p.invert}")
        add("st=${p.style.name}")
        add("col=${Integer.toHexString(p.color)}")
        add("sc=${p.scale}")
        add("psi=${p.preferSmallIcon}")
        add("cs=${p.conversationStyle}")
        add("li=${p.largeIcon.name}")
        add("av=${p.avatarMode.name}")
        add("rsl=${p.respectSourceLockscreen}")
        add("ca=${p.copyAlerts}")
        add("ho=${p.hideOriginal}")
        p.sound?.let { add("snd=" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(it.toByteArray(Charsets.UTF_8))) }
    }.joinToString(";")

    fun decode(pkg: String, raw: String): AppProfile {
        val d = AppProfile.defaultFor(pkg)
        val m = raw.split(';').mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else part.substring(0, i) to part.substring(i + 1)
        }.toMap()
        return AppProfile(
            packageName = pkg,
            enabled = m["en"].bool(d.enabled),
            autoMirror = m["am"].bool(d.autoMirror),
            iconSource = m["src"].enumOr(d.iconSource),
            glyph = m["gl"].enumOr(d.glyph),
            importMode = m["im"].enumOr(d.importMode),
            invert = m["inv"].bool(d.invert),
            style = m["st"].enumOr(d.style),
            color = m["col"]?.let { runCatching { java.lang.Long.parseLong(it, 16).toInt() }.getOrNull() } ?: d.color,
            scale = (m["sc"]?.toFloatOrNull() ?: d.scale).coerceIn(AppProfile.MIN_SCALE, AppProfile.MAX_SCALE),
            preferSmallIcon = m["psi"].bool(d.preferSmallIcon),
            conversationStyle = m["cs"].bool(d.conversationStyle),
            largeIcon = m["li"].enumOr(d.largeIcon),
            avatarMode = m["av"].enumOr(d.avatarMode),
            respectSourceLockscreen = m["rsl"].bool(d.respectSourceLockscreen),
            copyAlerts = m["ca"].bool(d.copyAlerts),
            hideOriginal = m["ho"].bool(d.hideOriginal),
            sound = m["snd"]?.let { runCatching { String(java.util.Base64.getUrlDecoder().decode(it), Charsets.UTF_8) }.getOrNull() },
        )
    }

    private fun String?.bool(default: Boolean): Boolean = when (this) {
        "true" -> true
        "false" -> false
        else -> default
    }

    private inline fun <reified E : Enum<E>> String?.enumOr(default: E): E =
        this?.let { v -> enumValues<E>().firstOrNull { it.name == v } } ?: default
}
