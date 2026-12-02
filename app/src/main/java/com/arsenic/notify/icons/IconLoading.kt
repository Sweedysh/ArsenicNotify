package com.arsenic.notify.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import androidx.core.graphics.drawable.IconCompat
import androidx.core.graphics.drawable.toBitmap

/**
 * Chargement d'icônes appartenant à une autre application.
 *
 * Android refuse qu'une app publie des URI qu'elle ne peut pas lire (contrôle des permissions
 * d'URI à la publication). Les icônes non « bitmap » sont donc rechargées localement en bitmap,
 * ou écartées si elles sont illisibles. Tout reste en mémoire vive.
 */
object IconLoading {
    const val SIZE = 192

    fun bitmap(context: Context, icon: Icon?, size: Int = SIZE): Bitmap? = icon?.let {
        runCatching { it.loadDrawable(context)?.toBitmap(size, size, Bitmap.Config.ARGB_8888) }.getOrNull()
    }

    fun bitmap(context: Context, icon: IconCompat?, size: Int = SIZE): Bitmap? = icon?.let {
        runCatching { it.loadDrawable(context)?.toBitmap(size, size, Bitmap.Config.ARGB_8888) }.getOrNull()
    }

    fun portable(context: Context, icon: IconCompat?): IconCompat? {
        icon ?: return null
        val type = runCatching { icon.type }.getOrDefault(-1)
        if (type == IconCompat.TYPE_BITMAP || type == IconCompat.TYPE_ADAPTIVE_BITMAP || type == IconCompat.TYPE_DATA) return icon
        return bitmap(context, icon)?.let { IconCompat.createWithBitmap(it) }
    }

    fun portable(context: Context, icon: Icon?): Icon? {
        icon ?: return null
        if (icon.type == Icon.TYPE_BITMAP || icon.type == Icon.TYPE_ADAPTIVE_BITMAP || icon.type == Icon.TYPE_DATA) return icon
        return bitmap(context, icon)?.let { Icon.createWithBitmap(it) }
    }

    /** Empreinte légère d'une image (16 pixels échantillonnés) pour éviter les republications inutiles. */
    fun fingerprint(b: Bitmap?): Int {
        b ?: return 0
        var h = 31 * b.width + b.height
        for (y in 0 until 4) for (x in 0 until 4) {
            h = 31 * h + b.getPixel((b.width - 1) * x / 3, (b.height - 1) * y / 3)
        }
        return h
    }
}
