package com.arsenic.notify.icons

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import com.arsenic.notify.core.AppProfile
import com.arsenic.notify.core.Glyph
import com.arsenic.notify.core.IconSource
import com.arsenic.notify.core.ImportMode
import com.arsenic.notify.core.RenderStyle
import com.arsenic.notify.data.IconStore

/**
 * Fabrique les icônes monochromes. Les calculs sont faits une fois puis mis en cache
 * en mémoire : publier une notification ne coûte qu'une recherche dans le cache.
 */
class IconFactory(private val context: Context, private val store: IconStore) {

    companion object {
        /** Résolution de travail du masque (le système le redimensionne à ~24 dp). */
        const val SIZE = 128
        private const val WORK = 256
    }

    private val masks = LruCache<String, Bitmap>(48)
    private val appIcons = LruCache<String, Bitmap>(64)

    /** Masque blanc (alpha seul) prêt pour setSmallIcon(). */
    fun mask(profile: AppProfile): Bitmap {
        val key = profile.iconKey(store.stamp(profile.packageName))
        masks.get(key)?.let { return it }
        val raw: Mask = when (profile.iconSource) {
            IconSource.APP_MONOCHROME -> appMonochrome(profile.packageName) ?: glyphMask(profile.glyph)
            IconSource.GLYPH -> glyphMask(profile.glyph)
            IconSource.IMPORTED -> store.load(profile.packageName)?.let { convert(it, profile.importMode) }
                ?: glyphMask(profile.glyph)
        }
        var m = if (profile.invert) MonoMask.invert(raw) else raw
        m = MonoMask.fit(m, SIZE, profile.scale)
        if (profile.style == RenderStyle.DOT_MATRIX) m = MonoMask.dotMatrix(m)
        val bmp = toBitmap(m)
        masks.put(key, bmp)
        return bmp
    }

    /** Aperçu de conversion d'une image importée (écran de profil). */
    fun convert(bitmap: Bitmap, mode: ImportMode): Mask {
        val (px, w, h) = pixels(bitmap)
        return when (mode) {
            ImportMode.AUTO -> MonoMask.auto(px, w, h)
            ImportMode.SILHOUETTE -> MonoMask.silhouette(px, w, h)
            ImportMode.LIGHT -> MonoMask.byLuminance(px, w, h, lightForeground = true)
            ImportMode.DARK -> MonoMask.byLuminance(px, w, h, lightForeground = false)
        }
    }

    fun glyphMask(glyph: Glyph): Mask {
        val (px, w, h) = pixels(Glyphs.render(glyph, WORK))
        return MonoMask.silhouette(px, w, h)
    }

    /**
     * Icône monochrome de l'application :
     * 1. couche « monochrome » officielle (icônes à thème, Android 13+) si l'app la fournit ;
     * 2. sinon, couche de premier plan de l'icône adaptative, convertie ;
     * 3. sinon, l'icône complète convertie automatiquement.
     */
    fun appMonochrome(pkg: String): Mask? {
        val d = loadAppIcon(pkg) ?: return null
        if (d is AdaptiveIconDrawable) {
            val mono = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) d.monochrome else null
            if (mono != null) {
                val (px, w, h) = pixels(render(mono, WORK))
                return MonoMask.silhouette(px, w, h)
            }
            d.foreground?.let { fg ->
                val (px, w, h) = pixels(render(fg, WORK))
                return MonoMask.auto(px, w, h)
            }
        }
        val (px, w, h) = pixels(render(d, WORK))
        return MonoMask.auto(px, w, h)
    }

    /** Indique si l'application fournit une couche monochrome officielle. */
    fun hasOfficialMonochrome(pkg: String): Boolean {
        val d = loadAppIcon(pkg) as? AdaptiveIconDrawable ?: return false
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && d.monochrome != null
    }

    /** Glyphe teinté sur fond transparent (aperçus). */
    fun tinted(mask: Bitmap, color: Int): Bitmap {
        val out = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        }
        Canvas(out).drawBitmap(mask, 0f, 0f, p)
        return out
    }

    /** Pastille ronde noire portant le glyphe coloré (grande icône, avatars). */
    fun badge(mask: Bitmap, color: Int, size: Int = SIZE): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawCircle(size / 2f, size / 2f, size / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.BLACK })
        val inset = size * 0.22f
        val dst = android.graphics.RectF(inset, inset, size - inset, size - inset)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        }
        c.drawBitmap(mask, null, dst, p)
        return out
    }

    /**
     * Bitmap pour icône adaptative (raccourci de conversation) : 108 unités, zone sûre centrale.
     * Fond noir plein, glyphe au centre.
     */
    fun adaptiveBadge(mask: Bitmap, color: Int, size: Int = 216): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.BLACK)
        val inset = size * 0.34f
        val dst = android.graphics.RectF(inset, inset, size - inset, size - inset)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        }
        c.drawBitmap(mask, null, dst, p)
        return out
    }

    /**
     * Photo de contact pour icône adaptative (raccourci de conversation) : la zone visible par le
     * masque circulaire correspond aux 2/3 centraux ; la photo y est recadrée au carré.
     */
    fun adaptivePhoto(photo: Bitmap, size: Int = 216): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.BLACK)
        val side = minOf(photo.width, photo.height)
        val src = android.graphics.Rect((photo.width - side) / 2, (photo.height - side) / 2, (photo.width + side) / 2, (photo.height + side) / 2)
        val inset = size / 6f
        c.drawBitmap(photo, src, android.graphics.RectF(inset, inset, size - inset, size - inset), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Icône du lanceur d'une app, en bitmap (listes, comparaisons). */
    fun appIconBitmap(pkg: String, sizePx: Int): Bitmap? {
        val key = "$pkg@$sizePx"
        appIcons.get(key)?.let { return it }
        val d = loadAppIcon(pkg) ?: return null
        val bmp = runCatching { d.toBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return null
        appIcons.put(key, bmp)
        return bmp
    }

    fun drawableToBitmap(d: Drawable, sizePx: Int): Bitmap = render(d, sizePx)

    fun invalidate() {
        masks.evictAll()
    }

    private fun loadAppIcon(pkg: String): Drawable? = try {
        context.packageManager.getApplicationIcon(pkg)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun render(d: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val old = d.copyBounds()
        d.setBounds(0, 0, size, size)
        d.draw(c)
        d.bounds = old
        return bmp
    }

    private data class Pixels(val px: IntArray, val w: Int, val h: Int)

    private fun pixels(b: Bitmap): Pixels {
        val src = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
        val px = IntArray(src.width * src.height)
        src.getPixels(px, 0, src.width, 0, 0, src.width, src.height)
        return Pixels(px, src.width, src.height)
    }

    private fun toBitmap(m: Mask): Bitmap =
        Bitmap.createBitmap(MonoMask.toWhiteArgb(m), m.w, m.h, Bitmap.Config.ARGB_8888)
}
