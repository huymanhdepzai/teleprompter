package com.teleppapp.teleprompter.data.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import com.teleppapp.teleprompter.util.TextUtils
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.inject.Inject
import javax.inject.Singleton
import com.teleppapp.teleprompter.R
import com.teleppapp.teleprompter.util.LocalizedException

/** Kết quả nhập tệp: .csv cho ra thẻ (mỗi dòng một thẻ), các loại khác cho ra văn bản. */
data class ImportedFile(val title: String, val body: String, val cards: List<String>)

class ImportException(@androidx.annotation.StringRes id: Int, vararg args: Any) : LocalizedException(id, *args)

/**
 * Nhập .txt .md .csv .docx .pdf qua Storage Access Framework (không cần quyền bộ nhớ).
 * .docx: ZipInputStream + XmlPullParser đọc word/document.xml. .pdf: PdfBox-Android.
 */
@Singleton
class FileImporter @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun import(uri: Uri): ImportedFile = withContext(Dispatchers.IO) {
        val name = displayName(uri) ?: context.getString(R.string.import_default_title)
        val ext = name.substringAfterLast('.', "").lowercase()
        val mime = context.contentResolver.getType(uri).orEmpty()
        val title = name.substringBeforeLast('.').ifBlank { name }.take(120)

        val stream = context.contentResolver.openInputStream(uri) ?: throw ImportException(R.string.import_error_open)
        stream.use { input ->
            when {
                ext == "docx" || mime.contains("wordprocessingml") -> text(title, readDocx(input))
                ext == "pdf" || mime == "application/pdf" -> text(title, readPdf(input))
                ext == "csv" || mime.contains("csv") -> {
                    val cards = parseCsv(input.readBytes().decodeToString())
                    if (cards.isEmpty()) throw ImportException(R.string.import_error_csv_empty)
                    ImportedFile(title, TextUtils.joinCards(cards), cards)
                }
                ext == "doc" -> throw ImportException(R.string.import_error_doc)
                else -> text(title, input.readBytes().decodeToString())
            }
        }
    }

    private fun text(title: String, raw: String): ImportedFile {
        val body = TextUtils.cleanPasted(raw)
        if (body.isBlank()) throw ImportException(R.string.import_error_no_text)
        return ImportedFile(title, body, emptyList())
    }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    /** Đọc word/document.xml: mỗi <w:p> là một đoạn; <w:t> là chữ; <w:tab>, <w:br> giữ khoảng cách. */
    private fun readDocx(input: InputStream): String {
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "word/document.xml") {
                    val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
                    parser.setInput(zip, "UTF-8")
                    val out = StringBuilder()
                    val para = StringBuilder()
                    var inText = false
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        when (event) {
                            XmlPullParser.START_TAG -> when (parser.name) {
                                "w:t" -> inText = true
                                "w:tab" -> para.append(' ')
                                "w:br", "w:cr" -> para.append('\n')
                            }
                            XmlPullParser.TEXT -> if (inText) para.append(parser.text)
                            XmlPullParser.END_TAG -> when (parser.name) {
                                "w:t" -> inText = false
                                "w:p" -> {
                                    out.append(para.toString().trim()).append("\n\n")
                                    para.clear()
                                }
                                "w:tc" -> para.append(" – ") // ô bảng: nối bằng gạch ngang
                            }
                        }
                        event = parser.next()
                    }
                    return out.toString()
                }
            }
        }
        throw ImportException(R.string.import_error_docx)
    }

    private fun readPdf(input: InputStream): String {
        PDFBoxResourceLoader.init(context)
        val text = try {
            PDDocument.load(input).use { doc ->
                if (doc.isEncrypted) throw ImportException(R.string.import_error_pdf_password)
                PDFTextStripper().apply { sortByPosition = true }.getText(doc)
            }
        } catch (e: ImportException) {
            throw e
        } catch (e: Exception) {
            throw ImportException(R.string.import_error_pdf)
        }
        if (text.isBlank()) throw ImportException(R.string.import_error_pdf_scan)
        // PDF ngắt dòng cứng theo khổ giấy: nối các dòng trong cùng đoạn.
        return text.replace("\r", "")
            .split(Regex("\n\\s*\n"))
            .joinToString("\n\n") { it.replace(Regex("\\s*\n\\s*"), " ").trim() }
    }

    /** CSV: mỗi dòng một thẻ; các cột nối bằng " – "; hỗ trợ ô có dấu phẩy trong ngoặc kép. */
    internal fun parseCsv(content: String): List<String> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        val s = content.removePrefix("\uFEFF")
        val delimiter = if (s.lineSequence().firstOrNull()?.count { it == ';' } ?: 0 >
            (s.lineSequence().firstOrNull()?.count { it == ',' } ?: 0)) ';' else ','
        while (i < s.length) {
            val ch = s[i]
            when {
                quoted && ch == '"' && i + 1 < s.length && s[i + 1] == '"' -> { cell.append('"'); i++ }
                ch == '"' -> quoted = !quoted
                !quoted && ch == delimiter -> { row.add(cell.toString()); cell.clear() }
                !quoted && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && i + 1 < s.length && s[i + 1] == '\n') i++
                    row.add(cell.toString()); cell.clear()
                    rows.add(row); row = mutableListOf()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows.map { r -> r.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" – ") }
            .filter { it.isNotBlank() }
    }
}
