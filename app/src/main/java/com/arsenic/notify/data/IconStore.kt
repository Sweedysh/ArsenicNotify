package com.arsenic.notify.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.RectF
import android.net.Uri
import com.caverock.androidsvg.SVG
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Stockage local des icônes importées (dossier privé de l'app, jamais partagé).
 * L'image source est normalisée en PNG 256×256 max ; la conversion monochrome est
 * refaite à la volée selon les réglages du profil, ce qui permet de changer de mode
 * sans réimporter.
 */
class IconStore(private val context: Context) {

    companion object {
        const val MAX_SOURCE_BYTES = 4L * 1024 * 1024
        private const val TARGET = 256
    }

    private val dir: File = File(context.filesDir, "imports").apply { mkdirs() }

    private fun file(pkg: String): File = File(dir, pkg.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".png")

    fun has(pkg: String): Boolean = file(pkg).exists()

    /** Horodatage servant de clé de cache (0 si aucune image importée). */
    fun stamp(pkg: String): Long = file(pkg).takeIf { it.exists() }?.lastModified() ?: 0L

    fun load(pkg: String): Bitmap? = file(pkg).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }

    fun delete(pkg: String) {
        file(pkg).delete()
    }

    /**
     * Importe une image choisie via le sélecteur système (aucune permission de stockage).
     * Formats : PNG/JPEG/WebP (ImageDecoder) et SVG (AndroidSVG, rendu local).
     */
    fun import(pkg: String, uri: Uri): Result<Bitmap> = runCatching {
        val resolver = context.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { input ->
            BufferedInputStream(input).readBytesLimited(MAX_SOURCE_BYTES)
        } ?: error("Fichier illisible")
        val mime = resolver.getType(uri).orEmpty()
        val bitmap = if (mime.contains("svg") || looksLikeSvg(bytes)) {
            renderSvg(bytes)
        } else {
            decodeRaster(bytes)
        }
        val out = file(pkg)
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        out.setLastModified(System.currentTimeMillis())
        bitmap
    }

    private fun decodeRaster(bytes: ByteArray): Bitmap {
        val src = ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes))
        return ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width
            val h = info.size.height
            val largest = max(w, h)
            if (largest > TARGET) {
                val s = TARGET.toFloat() / largest
                decoder.setTargetSize((w * s).roundToInt().coerceAtLeast(1), (h * s).roundToInt().coerceAtLeast(1))
            }
        }.let { if (it.config != Bitmap.Config.ARGB_8888) it.copy(Bitmap.Config.ARGB_8888, false) else it }
    }

    private fun renderSvg(bytes: ByteArray): Bitmap {
        // Sécurité : entités XML désactivées (anti « billion laughs »). Aucun résolveur de
        // fichiers externes n'est enregistré : les <image href> externes ne sont jamais chargés.
        SVG.setInternalEntitiesEnabled(false)
        val svg = SVG.getFromInputStream(ByteArrayInputStream(bytes))
        if (svg.documentViewBox == null) {
            val w = svg.documentWidth
            val h = svg.documentHeight
            if (w > 0f && h > 0f) svg.setDocumentViewBox(0f, 0f, w, h)
        }
        svg.setDocumentWidth("100%")
        svg.setDocumentHeight("100%")
        val bmp = Bitmap.createBitmap(TARGET, TARGET, Bitmap.Config.ARGB_8888)
        svg.renderToCanvas(Canvas(bmp), RectF(0f, 0f, TARGET.toFloat(), TARGET.toFloat()))
        return bmp
    }

    private fun looksLikeSvg(bytes: ByteArray): Boolean {
        val head = String(bytes, 0, minOf(bytes.size, 512), Charsets.UTF_8).lowercase()
        return head.contains("<svg") || (head.contains("<?xml") && head.contains("svg"))
    }

    private fun BufferedInputStream.readBytesLimited(limit: Long): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val n = read(chunk)
            if (n < 0) break
            total += n
            require(total <= limit) { "Fichier trop volumineux (4 Mo max)" }
            buffer.write(chunk, 0, n)
        }
        return buffer.toByteArray()
    }
}
