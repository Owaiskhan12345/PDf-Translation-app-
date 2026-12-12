package com.example.data.repository

import android.net.Uri
import com.example.data.books.BuiltInBooksProvider
import com.example.data.books.DocumentImporter
import com.example.data.local.LocalBookDao
import com.example.data.local.LocalBookEntity
import com.example.data.model.BookSourceType
import com.example.data.model.ReaderBook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

class BookLibraryRepository(
    private val localBookDao: LocalBookDao,
    private val documentImporter: DocumentImporter
) {
    fun observeAllBooks(): Flow<List<ReaderBook>> =
        localBookDao.observeAllLocalBooks().map { localEntities ->
            val userBooks = localEntities.map { it.toDomain() }
            userBooks + BuiltInBooksProvider.books
        }

    suspend fun getBookById(bookId: String): ReaderBook? {
        BuiltInBooksProvider.books.firstOrNull { it.id == bookId }?.let { return it }
        return localBookDao.getById(bookId)?.toDomain()
    }

    suspend fun importDocument(uri: Uri): Result<ReaderBook> {
        val result = documentImporter.importDocumentFromUri(uri)
        result.onSuccess { book ->
            localBookDao.insertBook(book.toEntity())
        }
        return result
    }

    suspend fun importPastedText(title: String, rawText: String): Result<ReaderBook> {
        val result = documentImporter.createFromPastedText(title, rawText)
        result.onSuccess { book ->
            localBookDao.insertBook(book.toEntity())
        }
        return result
    }

    suspend fun importOnlineArticle(url: String): Result<ReaderBook> {
        val result = documentImporter.importOnlineArticle(url)
        result.onSuccess { book ->
            localBookDao.insertBook(book.toEntity())
        }
        return result
    }

    suspend fun deleteLocalBook(bookId: String) {
        localBookDao.deleteBook(bookId)
    }

    private fun ReaderBook.toEntity(): LocalBookEntity {
        val arr = JSONArray()
        pages.forEach { arr.put(it) }
        return LocalBookEntity(
            id = id,
            title = title,
            author = author,
            category = category,
            sourceType = sourceType.name,
            pagesJson = arr.toString(),
            sourceLocation = sourceLocation
        )
    }

    private fun LocalBookEntity.toDomain(): ReaderBook {
        val pages = mutableListOf<String>()
        try {
            val arr = JSONArray(pagesJson)
            for (i in 0 until arr.length()) {
                val p = arr.optString(i)
                if (p.isNotBlank()) pages.add(p)
            }
        } catch (_: Exception) {
        }
        val color = when (BookSourceType.fromRaw(sourceType)) {
            BookSourceType.PDF -> 0xFF0F294E
            BookSourceType.EPUB -> 0xFF0284C7
            BookSourceType.TXT -> 0xFF0D9488
            BookSourceType.ARTICLE -> 0xFF0369A1
            else -> 0xFF1E3A8A
        }
        return ReaderBook(
            id = id,
            title = title,
            author = author,
            category = category,
            level = "${pages.size} pages",
            description = "Personal ${BookSourceType.fromRaw(sourceType).label} material",
            sourceType = BookSourceType.fromRaw(sourceType),
            pages = if (pages.isEmpty()) listOf("Empty document.") else pages,
            coverColorHex = color,
            sourceLocation = sourceLocation
        )
    }
}
