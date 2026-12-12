package com.example.data.repository

import com.example.core.NetworkMonitor
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.local.PendingVocabDao
import com.example.data.local.PendingVocabEntity
import com.example.data.model.BookmarkItem
import com.example.data.model.HighlightItem
import com.example.data.model.PreferredLanguage
import com.example.data.model.ReadingProgress
import com.example.data.model.RecentLookup
import com.example.data.model.SavedWord
import com.example.data.model.UserProfile
import com.example.data.model.VocabList
import com.example.data.model.WordLookupResult
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val pendingVocabDao: PendingVocabDao,
    private val networkMonitor: NetworkMonitor
) {
    private val auth = Firebase.auth

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user write." }
        }
        return uid
    }

    private fun safeDocId(raw: String): String {
        val sanitized = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return sanitized.ifBlank { "doc_${System.currentTimeMillis()}" }
    }

    private fun todayDateString(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // --- Real-Time Observation Streams ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logAndRethrowStreamError(error, OperationType.GET, path, uid) }
        )
    }

    fun observeVocabulary(userId: String): Flow<List<SavedWord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/vocabulary"
        emitAll(
            db.collection("users").document(uid).collection("vocabulary")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedWord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrowStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeVocabLists(userId: String): Flow<List<VocabList>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/vocabLists"
        emitAll(
            db.collection("users").document(uid).collection("vocabLists")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VocabList::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase(Locale.US) }
                }
                .catch { error -> logAndRethrowStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeReadingProgress(userId: String): Flow<List<ReadingProgress>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/readingProgress"
        emitAll(
            db.collection("users").document(uid).collection("readingProgress")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ReadingProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrowStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeBookmarks(userId: String): Flow<List<BookmarkItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BookmarkItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrowStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeHighlights(userId: String): Flow<List<HighlightItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/highlights"
        emitAll(
            db.collection("users").document(uid).collection("highlights")
                .snapshots()
                .map { snap ->
                    snap.toObjects(HighlightItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrowStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeRecentLookups(userId: String): Flow<List<RecentLookup>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/recentLookups"
        emitAll(
            db.collection("users").document(uid).collection("recentLookups")
                .snapshots()
                .map { snap ->
                    snap.toObjects(RecentLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                        .take(25)
                }
                .catch { error -> logAndRethrowStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observePendingSyncCount(userId: String): Flow<Int> =
        pendingVocabDao.observePendingForUser(userId).map { it.size }

    private fun logAndRethrowStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- Profile & Settings Mutations ---

    suspend fun ensureUserProfileExists(
        userId: String,
        displayName: String,
        email: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val today = todayDateString()
            if (!existing.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "Reader" },
                    email = email,
                    preferredLanguage = PreferredLanguage.BOTH.name,
                    dailyWordGoal = 10L,
                    wordsLearnedToday = 0L,
                    totalWordsRead = 0L,
                    totalTranslationsCount = 0L,
                    streakDays = 1L,
                    lastActiveDate = today
                )
                docRef.set(profile.toCreateMap()).await()
                // Create default vocab list
                ensureDefaultVocabList(uid)
            } else {
                val lastActive = existing.getString("lastActiveDate").orEmpty()
                if (lastActive != today) {
                    val currentStreak = existing.getLong("streakDays") ?: 1L
                    docRef.update(
                        mapOf(
                            "wordsLearnedToday" to 0L,
                            "streakDays" to (currentStreak + 1L),
                            "lastActiveDate" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun ensureDefaultVocabList(uid: String) {
        val listRef = db.collection("users").document(uid).collection("vocabLists").document("general")
        if (!listRef.get().await().exists()) {
            val list = VocabList(
                userId = uid,
                name = "General",
                description = "Words saved while reading books and articles",
                colorKey = "navy"
            )
            listRef.set(list.toCreateMap()).await()
        }
    }

    suspend fun updateLanguagePreference(userId: String, language: PreferredLanguage): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "preferredLanguage" to language.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDailyGoal(userId: String, goal: Long): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "dailyWordGoal" to goal.coerceIn(1L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementLearningStats(
        userId: String,
        wordsLearnedDelta: Long = 0L,
        wordsReadDelta: Long = 0L,
        translationsDelta: Long = 0L
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val updates = mutableMapOf<String, Any>(
                "lastActiveDate" to todayDateString(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (wordsLearnedDelta > 0) updates["wordsLearnedToday"] = FieldValue.increment(wordsLearnedDelta)
            if (wordsReadDelta > 0) updates["totalWordsRead"] = FieldValue.increment(wordsReadDelta)
            if (translationsDelta > 0) updates["totalTranslationsCount"] = FieldValue.increment(translationsDelta)
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Vocabulary & Offline Sync Queue ---

    suspend fun saveWordToVocabulary(
        userId: String,
        result: WordLookupResult,
        listName: String
    ): Result<Unit> {
        val docId = safeDocId(result.normalizedWord)
        val path = "users/$userId/vocabulary/$docId"
        if (!networkMonitor.isOnline()) {
            pendingVocabDao.enqueue(
                PendingVocabEntity(
                    docId = docId,
                    userId = userId,
                    word = result.word,
                    normalizedWord = result.normalizedWord,
                    partOfSpeech = result.partOfSpeech,
                    phonetic = result.phonetic,
                    englishDefinition = result.englishDefinition.ifBlank { "English vocabulary word" },
                    urduMeaning = result.urduMeaning,
                    pashtoMeaning = result.pashtoMeaning,
                    contextSentence = result.contextSentence,
                    contextualExplanation = result.contextualExplanation,
                    exampleSentence = result.exampleSentence,
                    exampleUrdu = result.exampleUrdu,
                    examplePashto = result.examplePashto,
                    synonymsCsv = result.synonyms.joinToString("|"),
                    antonymsCsv = result.antonyms.joinToString("|"),
                    listName = listName.ifBlank { "General" }
                )
            )
            return Result.success(Unit)
        }

        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("vocabulary").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "listName" to listName.take(60).ifBlank { "General" },
                        "urduMeaning" to result.urduMeaning.take(800),
                        "pashtoMeaning" to result.pashtoMeaning.take(800),
                        "contextualExplanation" to result.contextualExplanation.take(800),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val model = SavedWord(
                    userId = uid,
                    word = result.word,
                    normalizedWord = result.normalizedWord,
                    partOfSpeech = result.partOfSpeech,
                    phonetic = result.phonetic,
                    englishDefinition = result.englishDefinition.ifBlank { "English vocabulary word" },
                    urduMeaning = result.urduMeaning,
                    pashtoMeaning = result.pashtoMeaning,
                    contextSentence = result.contextSentence,
                    contextualExplanation = result.contextualExplanation,
                    exampleSentence = result.exampleSentence,
                    exampleUrdu = result.exampleUrdu,
                    examplePashto = result.examplePashto,
                    synonyms = result.synonyms,
                    antonyms = result.antonyms,
                    listName = listName.ifBlank { "General" },
                    masteryLevel = 1L,
                    reviewCount = 0L
                )
                docRef.set(model.toCreateMap()).await()
                incrementLearningStats(uid, wordsLearnedDelta = 1L)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun flushPendingVocab(userId: String): Int {
        if (!networkMonitor.isOnline()) return 0
        val uid = auth.currentUser?.uid ?: return 0
        if (uid != userId) return 0
        val pending = pendingVocabDao.getPendingForUser(uid)
        var syncedCount = 0
        for (item in pending) {
            val model = SavedWord(
                userId = uid,
                word = item.word,
                normalizedWord = item.normalizedWord,
                partOfSpeech = item.partOfSpeech,
                phonetic = item.phonetic,
                englishDefinition = item.englishDefinition,
                urduMeaning = item.urduMeaning,
                pashtoMeaning = item.pashtoMeaning,
                contextSentence = item.contextSentence,
                contextualExplanation = item.contextualExplanation,
                exampleSentence = item.exampleSentence,
                exampleUrdu = item.exampleUrdu,
                examplePashto = item.examplePashto,
                synonyms = item.synonymsCsv.split("|").filter { it.isNotBlank() },
                antonyms = item.antonymsCsv.split("|").filter { it.isNotBlank() },
                listName = item.listName,
                masteryLevel = 1L,
                reviewCount = 0L
            )
            try {
                db.collection("users").document(uid).collection("vocabulary")
                    .document(item.docId)
                    .set(model.toCreateMap())
                    .await()
                pendingVocabDao.remove(item.docId)
                syncedCount++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "users/$uid/vocabulary/${item.docId}")
            }
        }
        return syncedCount
    }

    suspend fun updateWordMastery(
        userId: String,
        wordId: String,
        newMastery: Long,
        newReviewCount: Long
    ): Result<Unit> {
        val path = "users/$userId/vocabulary/$wordId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("vocabulary").document(wordId)
                .update(
                    mapOf(
                        "masteryLevel" to newMastery.coerceIn(0L, 5L),
                        "reviewCount" to newReviewCount.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun moveWordToList(userId: String, wordId: String, listName: String): Result<Unit> {
        val path = "users/$userId/vocabulary/$wordId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("vocabulary").document(wordId)
                .update(
                    mapOf(
                        "listName" to listName.take(60).ifBlank { "General" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedWord(userId: String, wordId: String): Result<Unit> {
        val path = "users/$userId/vocabulary/$wordId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("vocabulary").document(wordId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun createVocabList(
        userId: String,
        name: String,
        description: String,
        colorKey: String = "sky"
    ): Result<Unit> {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("List name cannot be empty."))
        val listId = safeDocId(trimmed.lowercase(Locale.US))
        val path = "users/$userId/vocabLists/$listId"
        return try {
            val uid = requireUserId(userId)
            val model = VocabList(
                userId = uid,
                name = trimmed.take(60),
                description = description.take(200),
                colorKey = colorKey
            )
            db.collection("users").document(uid).collection("vocabLists").document(listId)
                .set(model.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVocabList(userId: String, listId: String): Result<Unit> {
        val path = "users/$userId/vocabLists/$listId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("vocabLists").document(listId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Reading Progress, Bookmarks, Highlights & Recent Lookups ---

    suspend fun saveReadingProgress(
        userId: String,
        bookId: String,
        bookTitle: String,
        bookAuthor: String,
        sourceType: String,
        currentPage: Int,
        totalPages: Int
    ): Result<Unit> {
        val docId = safeDocId(bookId)
        val path = "users/$userId/readingProgress/$docId"
        return try {
            val uid = requireUserId(userId)
            val safeTotal = totalPages.coerceAtLeast(1)
            val safePage = currentPage.coerceIn(0, safeTotal - 1)
            val percent = (((safePage + 1).toDouble() / safeTotal.toDouble()) * 100.0).coerceIn(0.0, 100.0)
            val docRef = db.collection("users").document(uid).collection("readingProgress").document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "bookTitle" to bookTitle.take(160).ifBlank { "Untitled" },
                        "bookAuthor" to bookAuthor.take(100),
                        "currentPage" to safePage.toLong(),
                        "totalPages" to safeTotal.toLong(),
                        "progressPercent" to percent,
                        "lastReadDate" to todayDateString(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val model = ReadingProgress(
                    userId = uid,
                    bookId = docId,
                    bookTitle = bookTitle,
                    bookAuthor = bookAuthor,
                    sourceType = sourceType,
                    currentPage = safePage.toLong(),
                    totalPages = safeTotal.toLong(),
                    progressPercent = percent,
                    lastReadDate = todayDateString()
                )
                docRef.set(model.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addBookmark(
        userId: String,
        bookId: String,
        bookTitle: String,
        pageIndex: Int,
        note: String,
        excerpt: String
    ): Result<Unit> {
        val bmId = safeDocId("${bookId}_p$pageIndex")
        val path = "users/$userId/bookmarks/$bmId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("bookmarks").document(bmId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "note" to note.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val model = BookmarkItem(
                    userId = uid,
                    bookId = safeDocId(bookId),
                    bookTitle = bookTitle,
                    pageIndex = pageIndex.toLong(),
                    note = note,
                    excerpt = excerpt
                )
                docRef.set(model.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBookmark(userId: String, bookmarkId: String): Result<Unit> {
        val path = "users/$userId/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("bookmarks").document(bookmarkId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addHighlight(
        userId: String,
        bookId: String,
        pageIndex: Int,
        selectedText: String,
        colorHex: String,
        note: String = ""
    ): Result<Unit> {
        val hlId = safeDocId("${bookId}_p${pageIndex}_${selectedText.hashCode()}")
        val path = "users/$userId/highlights/$hlId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("highlights").document(hlId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "colorHex" to colorHex.take(20),
                        "note" to note.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val model = HighlightItem(
                    userId = uid,
                    bookId = safeDocId(bookId),
                    pageIndex = pageIndex.toLong(),
                    selectedText = selectedText.take(500),
                    colorHex = colorHex,
                    note = note
                )
                docRef.set(model.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHighlight(userId: String, highlightId: String): Result<Unit> {
        val path = "users/$userId/highlights/$highlightId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("highlights").document(highlightId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordRecentLookup(
        userId: String,
        result: WordLookupResult,
        bookTitle: String
    ): Result<Unit> {
        val lookupId = safeDocId(result.normalizedWord)
        val path = "users/$userId/recentLookups/$lookupId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("recentLookups").document(lookupId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "urduMeaning" to result.urduMeaning.take(300),
                        "pashtoMeaning" to result.pashtoMeaning.take(300),
                        "partOfSpeech" to result.partOfSpeech.take(40),
                        "bookTitle" to bookTitle.take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val model = RecentLookup(
                    userId = uid,
                    word = result.word,
                    urduMeaning = result.urduMeaning,
                    pashtoMeaning = result.pashtoMeaning,
                    partOfSpeech = result.partOfSpeech,
                    bookTitle = bookTitle
                )
                docRef.set(model.toCreateMap()).await()
            }
            incrementLearningStats(uid, translationsDelta = 1L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
