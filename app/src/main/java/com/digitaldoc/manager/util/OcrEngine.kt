package com.digitaldoc.manager.util

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class OcrEngine(private val context: Context) {
    private val dataDirectory: File = context.filesDir

    private fun ensureTrainedData() {
        val target = File(dataDirectory, "tessdata")
        if (!target.exists()) target.mkdirs()
        listOf("fas", "eng").forEach { language ->
            val file = File(target, "$language.traineddata")
            if (!file.exists() || file.length() == 0L) {
                context.assets.open("tessdata/$language.traineddata").use { input ->
                    FileOutputStream(file).use { output -> input.copyTo(output, 64 * 1024) }
                }
            }
        }
    }

    fun languages(preference: String): String = if (preference == "eng") "eng" else "fas+eng"

    fun openSession(preference: String): Session {
        ensureTrainedData()
        val api = TessBaseAPI()
        if (!api.init(dataDirectory.absolutePath, languages(preference))) {
            runCatching { api.end() }
            throw IOException("Could not initialise OCR engine")
        }
        api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
        return Session(api)
    }

    class Session internal constructor(private val api: TessBaseAPI) : AutoCloseable {
        fun recognize(bitmap: Bitmap): String {
            return try {
                api.setImage(bitmap)
                api.getUTF8Text()?.trim().orEmpty()
            } catch (_: Exception) {
                ""
            } finally {
                api.clear()
            }
        }

        override fun close() {
            runCatching { api.end() }
        }
    }
}
