package com.digitaldoc.manager.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.digitaldoc.manager.R
import com.digitaldoc.manager.data.DocumentEntity
import java.io.File

object DocumentActions {
    fun share(context: Context, file: File, document: DocumentEntity): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = document.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(document.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, context.getString(R.string.share))
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openWith(context: Context, file: File, document: DocumentEntity): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, document.mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri(document.name, uri)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
