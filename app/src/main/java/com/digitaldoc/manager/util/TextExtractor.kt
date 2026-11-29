package com.digitaldoc.manager.util

import com.digitaldoc.manager.data.DocKind
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.zip.ZipFile

object TextExtractor {
    private const val MAX_CHARACTERS = 250_000

    fun extract(file: File, kind: String, extension: String): String {
        val text = runCatching {
            when {
                extension == "pdf" || kind == DocKind.PDF -> pdfText(file)
                extension == "docx" -> docxText(file)
                extension == "xlsx" -> xlsxText(file)
                kind == DocKind.TEXT -> file.readText().take(MAX_CHARACTERS)
                else -> ""
            }
        }.getOrDefault("")
        return clean(text)
    }

    private fun pdfText(file: File): String {
        var document: PDDocument? = null
        return try {
            document = PDDocument.load(file)
            PDFTextStripper().getText(document)
        } finally {
            runCatching { document?.close() }
        }
    }

    private fun docxText(file: File): String {
        ZipFile(file).use { zip ->
            val entry = zip.getEntry("word/document.xml") ?: return ""
            val xml = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            return decodeEntities(
                xml
                    .replace("</w:p>", "\n")
                    .replace(Regex("<w:tab[^>]*/>"), "\t")
                    .replace(Regex("<w:br[^>]*/>"), "\n")
                    .replace(Regex("<[^>]+>"), "")
            )
        }
    }

    private fun xlsxText(file: File): String {
        ZipFile(file).use { zip ->
            val builder = StringBuilder()
            val shared = zip.getEntry("xl/sharedStrings.xml")
            if (shared != null) {
                val xml = zip.getInputStream(shared).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val regex = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
                regex.findAll(xml).forEach { match ->
                    builder.append(decodeEntities(match.groupValues[1])).append('\n')
                }
            }
            val sheet = zip.entries().asSequence()
                .filter { it.name.startsWith("xl/worksheets/") && it.name.endsWith(".xml") }
                .sortedBy { it.name }
                .take(3)
                .toList()
            sheet.forEach { entry ->
                val xml = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                val inline = Regex("<is>.*?<t[^>]*>(.*?)</t>.*?</is>", RegexOption.DOT_MATCHES_ALL)
                inline.findAll(xml).forEach { builder.append(decodeEntities(it.groupValues[1])).append('\n') }
            }
            return builder.toString()
        }
    }

    private fun decodeEntities(value: String): String = value
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")

    private fun clean(value: String): String {
        if (value.isBlank()) return ""
        return value
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("[\\t ]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
            .take(MAX_CHARACTERS)
    }
}
