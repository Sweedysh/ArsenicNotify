package com.arsenic.notify

import com.arsenic.notify.icons.Mask
import com.arsenic.notify.icons.MonoMask
import com.arsenic.notify.ui.components.DotFont
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MonoMaskTest {

    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val clear = 0x00000000

    /** Carré [inner] centré de taille [n] : intérieur = [fg], extérieur = [bg]. */
    private fun square(n: Int, inner: Int, fg: Int, bg: Int): IntArray {
        val o = (n - inner) / 2
        return IntArray(n * n) { i ->
            val x = i % n
            val y = i / n
            if (x in o until o + inner && y in o until o + inner) fg else bg
        }
    }

    @Test
    fun otsuSplitsBimodalValues() {
        val values = FloatArray(100) { if (it < 50) 0.1f else 0.9f }
        val t = MonoMask.otsu(values, null)
        assertTrue("seuil $t", t > 0.1f && t < 0.9f)
    }

    @Test
    fun autoDetectsLightGlyphOnDarkBackground() {
        val m = MonoMask.auto(square(20, 8, white, black), 20, 20)
        assertTrue(m[10, 10] > 0.9f)
        assertTrue(m[0, 0] < 0.1f)
    }

    @Test
    fun autoDetectsDarkGlyphOnLightBackground() {
        val m = MonoMask.auto(square(20, 8, black, white), 20, 20)
        assertTrue(m[10, 10] > 0.9f)
        assertTrue(m[1, 1] < 0.1f)
    }

    @Test
    fun transparentImageUsesSilhouette() {
        val m = MonoMask.auto(square(20, 8, 0xFF3366FF.toInt(), clear), 20, 20)
        assertEquals(1f, m[10, 10], 0.001f)
        assertEquals(0f, m[0, 0], 0.001f)
    }

    @Test
    fun boundsOfEmptyMaskIsNull() {
        assertNull(MonoMask.bounds(Mask(4, 4, FloatArray(16))))
        assertNotNull(MonoMask.bounds(Mask(4, 4, FloatArray(16) { if (it == 5) 1f else 0f })))
    }

    @Test
    fun fitCentersAndScalesGlyph() {
        // Petit point dans un coin : après ajustement il doit être centré et remplir ~80 %.
        val src = Mask(40, 40, FloatArray(1600) { i -> if (i % 40 < 6 && i / 40 < 6) 1f else 0f })
        val out = MonoMask.fit(src, 100, 0.8f)
        val b = MonoMask.bounds(out, 0.5f)!!
        val cx = (b[0] + b[2]) / 2f
        val cy = (b[1] + b[3]) / 2f
        assertTrue("centre x $cx", abs(cx - 49.5f) < 2f)
        assertTrue("centre y $cy", abs(cy - 49.5f) < 2f)
        val width = b[2] - b[0] + 1
        assertTrue("largeur $width", width in 76..84)
    }

    @Test
    fun dotMatrixProducesSeparatedDots() {
        val full = Mask(130, 130, FloatArray(130 * 130) { 1f })
        val dots = MonoMask.dotMatrix(full, grid = 13)
        // Centre d'une cellule allumé, interstice entre deux cellules plus faible.
        assertTrue(dots[5, 5] > 0.9f)
        assertTrue(dots[0, 0] < 0.5f)
        assertTrue(dots.coverage() < 0.7f)
    }

    @Test
    fun whiteArgbKeepsOnlyAlpha() {
        val px = MonoMask.toWhiteArgb(Mask(2, 1, floatArrayOf(0f, 1f)))
        assertArrayEquals(intArrayOf(0x00FFFFFF, 0xFFFFFFFF.toInt()), px)
    }

    @Test
    fun dotFontGlyphsAreWellFormed() {
        for (c in DotFont.supportedChars) {
            val g = DotFont.glyph(c)
            assertEquals("lignes de '$c'", DotFont.ROWS, g.size)
            g.forEach { row -> assertEquals("colonnes de '$c'", DotFont.COLS, row.length) }
        }
        assertEquals('E', DotFont.normalize('é'))
    }
}
