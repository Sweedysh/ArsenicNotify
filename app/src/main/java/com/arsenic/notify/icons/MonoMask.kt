package com.arsenic.notify.icons

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Masque alpha (0..1) de largeur [w] et hauteur [h]. Pur Kotlin : testable sans Android. */
class Mask(val w: Int, val h: Int, val a: FloatArray) {
    init {
        require(a.size == w * h) { "taille incohérente" }
    }

    operator fun get(x: Int, y: Int): Float = a[y * w + x]

    fun coverage(): Float = if (a.isEmpty()) 0f else a.sum() / a.size
}

/**
 * Conversion d'images ARGB en icônes monochromes.
 *
 * Les petites icônes de notification Android sont des masques alpha : le système ignore la
 * couleur et les teinte lui-même. On produit donc un glyphe blanc dont seule l'opacité compte.
 */
object MonoMask {

    fun alpha(argb: Int): Float = (argb ushr 24) / 255f

    fun luminance(argb: Int): Float {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
    }

    /** Silhouette : seule l'opacité de l'image compte. Idéal pour les PNG détourés et les couches monochromes. */
    fun silhouette(px: IntArray, w: Int, h: Int): Mask = Mask(w, h, FloatArray(w * h) { alpha(px[it]) })

    /**
     * Garde les zones claires ([lightForeground] = vrai) ou sombres de l'image, avec un seuil
     * automatique d'Otsu si [threshold] est nul. Les bords restent adoucis (anticrénelage).
     */
    fun byLuminance(px: IntArray, w: Int, h: Int, lightForeground: Boolean, threshold: Float? = null): Mask {
        val n = w * h
        val lum = FloatArray(n) { luminance(px[it]) }
        val weights = FloatArray(n) { alpha(px[it]) }
        val t = threshold ?: otsu(lum, weights)
        val soft = 0.08f
        val out = FloatArray(n) { i ->
            val d = if (lightForeground) lum[i] - t else t - lum[i]
            weights[i] * ((d / soft) + 0.5f).coerceIn(0f, 1f)
        }
        return Mask(w, h, out)
    }

    /**
     * Choix automatique :
     *  - image avec transparence notable → silhouette ;
     *  - image opaque → la couleur dominante sur les bords est le fond, l'autre classe le glyphe.
     */
    fun auto(px: IntArray, w: Int, h: Int): Mask {
        val n = w * h
        if (n == 0) return Mask(0, 0, FloatArray(0))
        var transparent = 0
        for (p in px) if (alpha(p) < 0.12f) transparent++
        if (transparent.toFloat() / n > 0.08f) return silhouette(px, w, h)

        val lum = FloatArray(n) { luminance(px[it]) }
        val t = otsu(lum, null)
        var borderLight = 0
        var borderCount = 0
        for (x in 0 until w) {
            if (lum[x] > t) borderLight++
            if (lum[(h - 1) * w + x] > t) borderLight++
            borderCount += 2
        }
        for (y in 0 until h) {
            if (lum[y * w] > t) borderLight++
            if (lum[y * w + w - 1] > t) borderLight++
            borderCount += 2
        }
        val backgroundIsLight = borderLight * 2 > borderCount
        return byLuminance(px, w, h, lightForeground = !backgroundIsLight, threshold = t)
    }

    /** Seuil d'Otsu sur 64 classes, pondéré optionnellement (par l'opacité). */
    fun otsu(values: FloatArray, weights: FloatArray?): Float {
        val bins = 64
        val hist = DoubleArray(bins)
        var total = 0.0
        for (i in values.indices) {
            val wgt = (weights?.get(i) ?: 1f).toDouble()
            if (wgt <= 0.0) continue
            val b = (values[i].coerceIn(0f, 1f) * (bins - 1)).roundToInt()
            hist[b] += wgt
            total += wgt
        }
        if (total <= 0.0) return 0.5f
        var sumAll = 0.0
        for (b in 0 until bins) sumAll += b * hist[b]
        var sumB = 0.0
        var wB = 0.0
        var best = -1.0
        var bestStart = bins / 2
        var bestEnd = bins / 2
        for (b in 0 until bins) {
            wB += hist[b]
            if (wB == 0.0) continue
            val wF = total - wB
            if (wF == 0.0) break
            sumB += b * hist[b]
            val mB = sumB / wB
            val mF = (sumAll - sumB) / wF
            val between = wB * wF * (mB - mF) * (mB - mF)
            val eps = 1e-9 * max(1.0, best)
            if (between > best + eps) {
                best = between
                bestStart = b
                bestEnd = b
            } else if (between >= best - eps) {
                // Plateau (classes séparées par un « creux ») : on prendra son milieu.
                bestEnd = b
            }
        }
        // Le seuil se situe au milieu du plateau optimal, entre deux classes.
        return ((bestStart + bestEnd) / 2f + 0.5f) / (bins - 1)
    }

    fun invert(m: Mask): Mask = Mask(m.w, m.h, FloatArray(m.a.size) { 1f - m.a[it] })

    /** Boîte englobante [gauche, haut, droite, bas] (incluse) des pixels > [cutoff], ou null si vide. */
    fun bounds(m: Mask, cutoff: Float = 0.06f): IntArray? {
        var l = m.w
        var t = m.h
        var r = -1
        var b = -1
        for (y in 0 until m.h) for (x in 0 until m.w) {
            if (m[x, y] > cutoff) {
                if (x < l) l = x
                if (x > r) r = x
                if (y < t) t = y
                if (y > b) b = y
            }
        }
        return if (r < 0) null else intArrayOf(l, t, r, b)
    }

    /**
     * Recadre le glyphe sur son contenu puis le centre dans un carré [size]×[size],
     * en occupant la fraction [fill] (0.5..1) de la plus grande dimension.
     */
    fun fit(m: Mask, size: Int, fill: Float): Mask {
        val out = FloatArray(size * size)
        val bb = bounds(m) ?: return Mask(size, size, out)
        val bw = bb[2] - bb[0] + 1
        val bh = bb[3] - bb[1] + 1
        val target = size * fill.coerceIn(0.1f, 1f)
        val s = target / max(bw, bh)
        val ow = bw * s
        val oh = bh * s
        val ox = (size - ow) / 2f
        val oy = (size - oh) / 2f
        for (y in 0 until size) for (x in 0 until size) {
            // Coordonnée source (échantillonnage bilinéaire au centre du pixel).
            val sx = (x + 0.5f - ox) / s - 0.5f + bb[0]
            val sy = (y + 0.5f - oy) / s - 0.5f + bb[1]
            out[y * size + x] = sample(m, sx, sy)
        }
        return Mask(size, size, out)
    }

    private fun sample(m: Mask, x: Float, y: Float): Float {
        if (x < -0.5f || y < -0.5f || x > m.w - 0.5f || y > m.h - 0.5f) return 0f
        val x0 = x.toInt().coerceIn(0, m.w - 1)
        val y0 = y.toInt().coerceIn(0, m.h - 1)
        val x1 = min(x0 + 1, m.w - 1)
        val y1 = min(y0 + 1, m.h - 1)
        val fx = (x - x0).coerceIn(0f, 1f)
        val fy = (y - y0).coerceIn(0f, 1f)
        val top = m[x0, y0] * (1 - fx) + m[x1, y0] * fx
        val bottom = m[x0, y1] * (1 - fx) + m[x1, y1] * fx
        return top * (1 - fy) + bottom * fy
    }

    /**
     * Transforme le glyphe en matrice de points : la grille [grid]×[grid] est échantillonnée,
     * et chaque cellule suffisamment couverte devient un disque anticrénelé.
     */
    fun dotMatrix(m: Mask, grid: Int = 13, threshold: Float = 0.38f, dotRatio: Float = 0.8f): Mask {
        val size = min(m.w, m.h)
        val out = FloatArray(m.w * m.h)
        val cell = size.toFloat() / grid
        val radius = cell * dotRatio / 2f
        for (gy in 0 until grid) for (gx in 0 until grid) {
            val x0 = (gx * cell).toInt()
            val y0 = (gy * cell).toInt()
            val x1 = min(((gx + 1) * cell).toInt(), m.w)
            val y1 = min(((gy + 1) * cell).toInt(), m.h)
            var sum = 0f
            var count = 0
            for (y in y0 until y1) for (x in x0 until x1) {
                sum += m[x, y]
                count++
            }
            if (count == 0 || sum / count < threshold) continue
            val cx = (gx + 0.5f) * cell
            val cy = (gy + 0.5f) * cell
            for (y in y0 until y1) for (x in x0 until x1) {
                val dx = x + 0.5f - cx
                val dy = y + 0.5f - cy
                val d = sqrt(dx * dx + dy * dy)
                val cov = (radius - d + 0.5f).coerceIn(0f, 1f)
                if (cov > out[y * m.w + x]) out[y * m.w + x] = cov
            }
        }
        return Mask(m.w, m.h, out)
    }

    /** Pixels ARGB blancs dont seule l'opacité porte le dessin (format attendu par setSmallIcon). */
    fun toWhiteArgb(m: Mask): IntArray = IntArray(m.a.size) { i ->
        val alpha = (m.a[i].coerceIn(0f, 1f) * 255f).roundToInt()
        (alpha shl 24) or 0x00FFFFFF
    }
}
