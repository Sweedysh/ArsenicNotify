package com.arsenic.notify.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.arsenic.notify.core.Glyph

/**
 * Glyphes génériques dessinés en code sur une grille 24×24.
 * Volontairement neutres : ils ne reproduisent aucun logo de marque.
 */
object Glyphs {

    fun render(glyph: Glyph, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.scale(size / 24f, size / 24f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        when (glyph) {
            Glyph.DOT -> c.drawCircle(12f, 12f, 7f, fill)

            Glyph.RING -> c.drawCircle(12f, 12f, 7.2f, stroke.apply { strokeWidth = 3f })

            Glyph.BUBBLE -> {
                c.drawRoundRect(RectF(3f, 4f, 21f, 17f), 4.5f, 4.5f, fill)
                c.drawPath(Path().apply {
                    moveTo(6.5f, 15f); lineTo(6.5f, 21f); lineTo(12f, 16f); close()
                }, fill)
            }

            Glyph.MAIL -> {
                c.drawRoundRect(RectF(3f, 5.5f, 21f, 18.5f), 2f, 2f, stroke)
                c.drawPath(Path().apply {
                    moveTo(3.8f, 6.8f); lineTo(12f, 13f); lineTo(20.2f, 6.8f)
                }, stroke)
            }

            Glyph.BOLT -> c.drawPath(Path().apply {
                moveTo(13.5f, 2f); lineTo(4.5f, 13.5f); lineTo(11f, 13.5f)
                lineTo(10f, 22f); lineTo(19.5f, 10f); lineTo(13f, 10f); close()
            }, fill)

            Glyph.HASH -> {
                c.drawLine(9.5f, 4f, 8f, 20f, stroke)
                c.drawLine(16f, 4f, 14.5f, 20f, stroke)
                c.drawLine(4.5f, 9f, 19.5f, 9f, stroke)
                c.drawLine(4f, 15f, 19f, 15f, stroke)
            }

            Glyph.BELL -> {
                c.drawPath(Path().apply {
                    moveTo(5.5f, 17f)
                    lineTo(5.5f, 11f)
                    arcTo(RectF(5.5f, 4f, 18.5f, 17f), 180f, 180f, false)
                    lineTo(18.5f, 17f)
                    lineTo(20.5f, 19f)
                    lineTo(3.5f, 19f)
                    close()
                }, fill)
                c.drawCircle(12f, 21.2f, 1.8f, fill)
            }

            Glyph.PERSON -> {
                c.drawCircle(12f, 8f, 4.2f, fill)
                c.drawArc(RectF(4f, 13.5f, 20f, 29f), 180f, 180f, true, fill)
            }

            Glyph.SQUARE -> c.drawRoundRect(RectF(5f, 5f, 19f, 19f), 3f, 3f, fill)

            Glyph.TRIANGLE -> c.drawPath(Path().apply {
                moveTo(12f, 4f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close()
            }, stroke)
        }
        return bmp
    }
}
