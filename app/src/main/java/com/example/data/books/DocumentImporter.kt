package com.example.data.books

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Html
import com.example.data.model.BookSourceType
import com.example.data.model.ReaderBook
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.io.StringReader
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

class DocumentImporter(context: Context) {
    private val appContext = context.applicationContext
    private var pdfBoxInitialized = false

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun importDocumentFromUri(uri: Uri): Result<ReaderBook> = withContext(Dispatchers.IO) {
        try {
            val fileName = resolveFileName(uri)
            val mimeType = appContext.contentResolver.getType(uri).orEmpty().lowercase()
            val lowerName = fileName.lowercase()

            when {
                lowerName.endsWith(".pdf") || mimeType.contains("pdf") -> importPdf(uri, fileName)
                lowerName.endsWith(".epub") || mimeType.contains("epub") -> importEpub(uri, fileName)
                else -> importTxt(uri, fileName)
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to import document."))
        }
    }

    private fun importPdf(uri: Uri, fileName: String): Result<ReaderBook> {
        if (!pdfBoxInitialized) {
            PDFBoxResourceLoader.init(appContext)
            pdfBoxInitialized = true
        }
        val inputStream = appContext.contentResolver.openInputStream(uri)
            ?: return Result.failure(IllegalStateException("Unable to open selected PDF file."))

        return inputStream.use { stream ->
            PDDocument.load(stream).use { document ->
                val pageCount = document.numberOfPages
                if (pageCount <= 0) {
                    return Result.failure(IllegalStateException("The selected PDF has no pages."))
                }
                val stripper = PDFTextStripper()
                val extractedPages = mutableListOf<String>()
                for (p in 1..pageCount) {
                    stripper.startPage = p
                    stripper.endPage = p
                    val raw = cleanWhitespace(stripper.getText(document))
                    if (raw.isNotBlank()) {
                        extractedPages.addAll(paginateText(raw, wordsPerPage = 220))
                    }
                }
                if (extractedPages.isEmpty()) {
                    return Result.failure(
                        IllegalStateException("No selectable text found in this PDF. Scanned image-only PDFs cannot be word-tapped.")
                    )
                }
                val title = fileName.substringBeforeLast(".").ifBlank { "Uploaded PDF" }
                Result.success(
                    ReaderBook(
                        id = "pdf_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        title = title.take(150),
                        author = "Uploaded PDF",
                        category = "PDF Document",
                        level = "${extractedPages.size} pages",
                        description = "Imported PDF document with interactive word-level translation.",
                        sourceType = BookSourceType.PDF,
                        pages = extractedPages,
                        coverColorHex = 0xFF0F294E,
                        sourceLocation = uri.toString()
                    )
                )
            }
        }
    }

    private fun importEpub(uri: Uri, fileName: String): Result<ReaderBook> {
        val inputStream = appContext.contentResolver.openInputStream(uri)
            ?: return Result.failure(IllegalStateException("Unable to open selected EPUB file."))

        val entries = mutableMapOf<String, ByteArray>()
        inputStream.use { raw ->
            ZipInputStream(raw).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name
                        if (name.endsWith(".xml", true) ||
                            name.endsWith(".opf", true) ||
                            name.endsWith(".xhtml", true) ||
                            name.endsWith(".html", true) ||
                            name.endsWith(".htm", true)
                        ) {
                            entries[name] = zip.readBytes()
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }

        val orderedHtmlPaths = resolveEpubSpinePaths(entries)
        val rawChapters = orderedHtmlPaths.mapNotNull { path ->
            val bytes = entries[path] ?: entries.entries.firstOrNull {
                it.key.endsWith(path, ignoreCase = true)
            }?.value
            bytes?.let { stripHtmlToText(String(it, Charsets.UTF_8)) }?.takeIf { it.isNotBlank() }
        }

        val fallbackChapters = if (rawChapters.isEmpty()) {
            entries.filterKeys {
                it.endsWith(".xhtml", true) || it.endsWith(".html", true) || it.endsWith(".htm", true)
            }.toSortedMap().values.mapNotNull {
                stripHtmlToText(String(it, Charsets.UTF_8)).takeIf { text -> text.isNotBlank() }
            }
        } else {
            rawChapters
        }

        val pages = fallbackChapters.flatMap { paginateText(it, wordsPerPage = 220) }
        if (pages.isEmpty()) {
            return Result.failure(IllegalStateException("Could not extract readable English text from this EPUB."))
        }

        val title = fileName.substringBeforeLast(".").ifBlank { "Uploaded EPUB" }
        return Result.success(
            ReaderBook(
                id = "epub_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                title = title.take(150),
                author = "EPUB eBook",
                category = "EPUB Book",
                level = "${pages.size} pages",
                description = "Imported EPUB book with chapter text and tap-to-translate.",
                sourceType = BookSourceType.EPUB,
                pages = pages,
                coverColorHex = 0xFF0284C7,
                sourceLocation = uri.toString()
            )
        )
    }

    private fun importTxt(uri: Uri, fileName: String): Result<ReaderBook> {
        val inputStream: InputStream = appContext.contentResolver.openInputStream(uri)
            ?: return Result.failure(IllegalStateException("Unable to open selected text file."))
        val fullText = inputStream.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
        }
        val cleaned = cleanWhitespace(fullText)
        if (cleaned.isBlank()) {
            return Result.failure(IllegalStateException("The selected text file is empty."))
        }
        val pages = paginateText(cleaned, wordsPerPage = 220)
        val title = fileName.substringBeforeLast(".").ifBlank { "Text Document" }
        return Result.success(
            ReaderBook(
                id = "txt_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                title = title.take(150),
                author = "Text File",
                category = "TXT Document",
                level = "${pages.size} pages",
                description = "Imported plain text reading material.",
                sourceType = BookSourceType.TXT,
                pages = pages,
                coverColorHex = 0xFF0D9488,
                sourceLocation = uri.toString()
            )
        )
    }

    fun createFromPastedText(title: String, rawText: String): Result<ReaderBook> {
        val cleaned = cleanWhitespace(rawText)
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Please paste some English text to read."))
        }
        val pages = paginateText(cleaned, wordsPerPage = 220)
        val resolvedTitle = title.trim().ifBlank { "Pasted Passage" }.take(150)
        return Result.success(
            ReaderBook(
                id = "paste_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                title = resolvedTitle,
                author = "Personal Note",
                category = "Pasted Text",
                level = "${pages.size} pages",
                description = "Custom pasted English reading passage.",
                sourceType = BookSourceType.PASTE,
                pages = pages,
                coverColorHex = 0xFF1E3A8A,
                sourceLocation = "clipboard"
            )
        )
    }

    suspend fun importOnlineArticle(rawUrl: String): Result<ReaderBook> = withContext(Dispatchers.IO) {
        try {
            val normalizedUrl = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                rawUrl.trim()
            } else {
                "https://${rawUrl.trim()}"
            }
            val request = Request.Builder()
                .url(normalizedUrl)
                .header("User-Agent", "SmartEnglishReader/1.0 (Android)")
                .build()
            val response = httpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(
                    IllegalStateException("Could not load article (HTTP ${response.code}).")
                )
            }
            val html = response.body?.string().orEmpty()
            if (html.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Article returned empty content."))
            }

            val titleMatch = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)
            val pageTitle = titleMatch?.groupValues?.getOrNull(1)
                ?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_LEGACY).toString().trim() }
                ?.take(150)
                ?.ifBlank { "Online Article" } ?: "Online Article"

            val articleSection = Regex("<article[^>]*>(.*?)</article>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)?.groupValues?.getOrNull(1) ?: html

            val paragraphs = Regex("<p[^>]*>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .findAll(articleSection)
                .map { stripHtmlToText(it.groupValues[1]) }
                .filter { it.split(" ").size >= 5 }
                .toList()

            val articleText = if (paragraphs.isNotEmpty()) {
                paragraphs.joinToString("\n\n")
            } else {
                stripHtmlToText(articleSection)
            }

            val cleaned = cleanWhitespace(articleText)
            if (cleaned.length < 40) {
                return@withContext Result.failure(
                    IllegalStateException("Could not extract readable article paragraphs from this webpage.")
                )
            }
            val pages = paginateText(cleaned, wordsPerPage = 220)
            Result.success(
                ReaderBook(
                    id = "article_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                    title = pageTitle,
                    author = Uri.parse(normalizedUrl).host ?: "Web Article",
                    category = "Online Article",
                    level = "${pages.size} pages",
                    description = "Saved online article for offline reading and word lookup.",
                    sourceType = BookSourceType.ARTICLE,
                    pages = pages,
                    coverColorHex = 0xFF0369A1,
                    sourceLocation = normalizedUrl
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception("Unable to fetch article: ${e.localizedMessage ?: "Network error"}"))
        }
    }

    private fun resolveEpubSpinePaths(entries: Map<String, ByteArray>): List<String> {
        return try {
            val containerBytes = entries["META-INF/container.xml"] ?: return emptyList()
            val containerXml = String(containerBytes, Charsets.UTF_8)
            val opfPath = Regex("full-path=[\"']([^\"']+)[\"']").find(containerXml)
                ?.groupValues?.getOrNull(1) ?: return emptyList()
            val opfBytes = entries[opfPath] ?: return emptyList()
            val opfDir = if (opfPath.contains("/")) opfPath.substringBeforeLast("/") + "/" else ""

            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(String(opfBytes, Charsets.UTF_8)))

            val manifest = mutableMapOf<String, String>()
            val spineIds = mutableListOf<String>()
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id")
                            val href = parser.getAttributeValue(null, "href")
                            if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                                manifest[id] = opfDir + href.removePrefix("./")
                            }
                        }
                        "itemref" -> {
                            val idref = parser.getAttributeValue(null, "idref")
                            if (!idref.isNullOrBlank()) spineIds.add(idref)
                        }
                    }
                }
                eventType = parser.next()
            }
            spineIds.mapNotNull { manifest[it] }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun stripHtmlToText(html: String): String {
        val withoutScripts = html
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("</(p|div|h1|h2|h3|h4|li|br)>", RegexOption.IGNORE_CASE), "\n")
        val spanned = Html.fromHtml(withoutScripts, Html.FROM_HTML_MODE_LEGACY).toString()
        return cleanWhitespace(spanned)
    }

    private fun cleanWhitespace(text: String): String {
        return text
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("[ \\t\\x0B\\f]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun paginateText(text: String, wordsPerPage: Int): List<String> {
        val paragraphs = text.split("\n\n").map { it.trim() }.filter { it.isNotBlank() }
        if (paragraphs.isEmpty()) return emptyList()
        val pages = mutableListOf<String>()
        val current = StringBuilder()
        var currentWords = 0

        for (para in paragraphs) {
            val words = para.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.size > wordsPerPage) {
                if (current.isNotEmpty()) {
                    pages.add(current.toString().trim())
                    current.clear()
                    currentWords = 0
                }
                var idx = 0
                while (idx < words.size) {
                    val end = (idx + wordsPerPage).coerceAtMost(words.size)
                    pages.add(words.subList(idx, end).joinToString(" "))
                    idx = end
                }
                continue
            }
            if (currentWords + words.size > wordsPerPage && current.isNotEmpty()) {
                pages.add(current.toString().trim())
                current.clear()
                currentWords = 0
            }
            if (current.isNotEmpty()) current.append("\n\n")
            current.append(para)
            currentWords += words.size
        }
        if (current.isNotEmpty()) {
            pages.add(current.toString().trim())
        }
        return pages
    }

    private fun resolveFileName(uri: Uri): String {
        appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx != -1 && cursor.moveToFirst()) {
                val name = cursor.getString(nameIdx)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment?.substringAfterLast("/") ?: "Imported Document"
    }
}
