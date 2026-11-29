package com.digitaldoc.manager.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

object PdfUtils {
    private const val MAX_PREVIEW_PAGES = 25

    fun pageCount(file: File): Int? = withRenderer(file) { it.pageCount }

    fun renderPage(file: File, pageIndex: Int, targetWidth: Int): Bitmap? = withRenderer(file) { renderer ->
        if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withRenderer null
        val page = renderer.openPage(pageIndex)
        try {
            val width = max(200, targetWidth)
            val height = max(1, (page.height.toFloat() / page.width * width).toInt())
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        } finally {
            page.close()
        }
    }

    fun createPdfFromImages(images: List<File>, destination: File) {
        if (images.isEmpty()) throw IllegalArgumentException("no pages")
        val pdf = PdfDocument()
        try {
            images.forEachIndexed { index, file ->
                val bitmap = decodeSampledBitmap(file, 2200) ?: throw IllegalArgumentException("bad page")
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, index + 1).create()
                val page = pdf.startPage(pageInfo)
                try {
                    page.canvas.drawColor(Color.WHITE)
                    val scale = min(595f / bitmap.width, 842f / bitmap.height) * 0.94f
                    val width = bitmap.width * scale
                    val height = bitmap.height * scale
                    val left = (595f - width) / 2f
                    val top = (842f - height) / 2f
                    page.canvas.drawBitmap(
                        bitmap,
                        null,
                        RectF(left, top, left + width, top + height),
                        Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                    )
                } finally {
                    pdf.finishPage(page)
                    bitmap.recycle()
                }
            }
            FileOutputStream(destination).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
    }

    fun createThumbnailFromImage(source: File, destination: File): Boolean = try {
        val bitmap = decodeSampledBitmap(source, 720) ?: return false
        try {
            FileOutputStream(destination).use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)
            }
            true
        } finally {
            bitmap.recycle()
        }
    } catch (_: Exception) {
        false
    }

    fun createThumbnailFromPdf(source: File, destination: File): Boolean = try {
        val bitmap = renderPage(source, 0, 560) ?: return false
        try {
            FileOutputStream(destination).use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, output)
            }
            true
        } finally {
            bitmap.recycle()
        }
    } catch (_: Exception) {
        false
    }

    fun renderPagesForPreview(source: File, documentId: String, cacheRoot: File): List<File> {
        val directory = File(cacheRoot, documentId)
        val existing = directory.listFiles()?.filter { it.isFile && it.length() > 0 }?.sortedBy { it.name }
        if (existing != null && existing.isNotEmpty()) return existing

        directory.mkdirs()
        directory.listFiles()?.forEach { it.delete() }
        val output = mutableListOf<File>()
        try {
            val count = pageCount(source) ?: return emptyList()
            val pages = min(count, MAX_PREVIEW_PAGES)
            for (index in 0 until pages) {
                val bitmap = renderPage(source, index, 1100) ?: continue
                val file = File(directory, "page-%03d.jpg".format(index + 1))
                try {
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 84, out)
                    }
                    output.add(file)
                } finally {
                    bitmap.recycle()
                }
            }
            return output
        } catch (_: Exception) {
            directory.deleteRecursively()
            return emptyList()
        }
    }

    fun decodeImageForOcr(source: File): Bitmap? = decodeSampledBitmap(source, 2400, rotate = true)

    fun decodeSampledBitmap(file: File, maxDimension: Int, rotate: Boolean = true): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxDimension * 2 || bounds.outHeight / sample > maxDimension * 2) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
            if (!rotate) return decoded
            val degrees = try {
                when (
                    ExifInterface(file).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                ) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } catch (_: Exception) {
                0f
            }
            if (degrees == 0f) {
                decoded
            } else {
                val rotated = Bitmap.createBitmap(
                    decoded, 0, 0, decoded.width, decoded.height,
                    Matrix().apply { postRotate(degrees) }, true
                )
                if (rotated != decoded) decoded.recycle()
                rotated
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun <T> withRenderer(file: File, block: (PdfRenderer) -> T): T? {
        var descriptor: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        return try {
            descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(descriptor)
            block(renderer)
        } catch (_: Exception) {
            null
        } finally {
            try {
                renderer?.close()
            } catch (_: Exception) {
            }
            try {
                descriptor?.close()
            } catch (_: Exception) {
            }
        }
    }
}
