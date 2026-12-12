package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Reader",
    val email: String = "",
    val preferredLanguage: String = PreferredLanguage.BOTH.name,
    val dailyWordGoal: Long = 10L,
    val wordsLearnedToday: Long = 0L,
    val totalWordsRead: Long = 0L,
    val totalTranslationsCount: Long = 0L,
    val streakDays: Long = 1L,
    val lastActiveDate: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun languageSetting(): PreferredLanguage = PreferredLanguage.fromRaw(preferredLanguage)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.take(100).ifBlank { "Reader" },
        "email" to email.take(160),
        "preferredLanguage" to PreferredLanguage.fromRaw(preferredLanguage).name,
        "dailyWordGoal" to dailyWordGoal.coerceIn(1L, 100L),
        "wordsLearnedToday" to wordsLearnedToday.coerceAtLeast(0L),
        "totalWordsRead" to totalWordsRead.coerceAtLeast(0L),
        "totalTranslationsCount" to totalTranslationsCount.coerceAtLeast(0L),
        "streakDays" to streakDays.coerceAtLeast(0L),
        "lastActiveDate" to lastActiveDate.take(20),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class SavedWord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val word: String = "",
    val normalizedWord: String = "",
    val partOfSpeech: String = "",
    val phonetic: String = "",
    val englishDefinition: String = "",
    val urduMeaning: String = "",
    val pashtoMeaning: String = "",
    val contextSentence: String = "",
    val contextualExplanation: String = "",
    val exampleSentence: String = "",
    val exampleUrdu: String = "",
    val examplePashto: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val listName: String = "General",
    val masteryLevel: Long = 0L,
    val reviewCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "word" to word.take(80),
        "normalizedWord" to normalizedWord.take(80),
        "partOfSpeech" to partOfSpeech.take(40),
        "phonetic" to phonetic.take(120),
        "englishDefinition" to englishDefinition.take(800).ifBlank { "English vocabulary term" },
        "urduMeaning" to urduMeaning.take(800),
        "pashtoMeaning" to pashtoMeaning.take(800),
        "contextSentence" to contextSentence.take(600),
        "contextualExplanation" to contextualExplanation.take(800),
        "exampleSentence" to exampleSentence.take(500),
        "exampleUrdu" to exampleUrdu.take(500),
        "examplePashto" to examplePashto.take(500),
        "synonyms" to synonyms.take(10),
        "antonyms" to antonyms.take(10),
        "listName" to listName.take(60).ifBlank { "General" },
        "masteryLevel" to masteryLevel.coerceIn(0L, 5L),
        "reviewCount" to reviewCount.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class VocabList(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val colorKey: String = "navy",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "name" to name.take(60),
        "description" to description.take(200),
        "colorKey" to colorKey.take(30).ifBlank { "navy" },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ReadingProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val bookAuthor: String = "",
    val sourceType: String = BookSourceType.BUILTIN.name,
    val currentPage: Long = 0L,
    val totalPages: Long = 1L,
    val progressPercent: Double = 0.0,
    val lastReadDate: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "bookId" to bookId.take(128),
        "bookTitle" to bookTitle.take(160).ifBlank { "Untitled Book" },
        "bookAuthor" to bookAuthor.take(100),
        "sourceType" to BookSourceType.fromRaw(sourceType).name,
        "currentPage" to currentPage.coerceAtLeast(0L),
        "totalPages" to totalPages.coerceAtLeast(1L),
        "progressPercent" to progressPercent.coerceIn(0.0, 100.0),
        "lastReadDate" to lastReadDate.take(30),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class BookmarkItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val pageIndex: Long = 0L,
    val note: String = "",
    val excerpt: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "bookId" to bookId.take(128),
        "bookTitle" to bookTitle.take(160).ifBlank { "Book" },
        "pageIndex" to pageIndex.coerceAtLeast(0L),
        "note" to note.take(300),
        "excerpt" to excerpt.take(300),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class HighlightItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val pageIndex: Long = 0L,
    val selectedText: String = "",
    val colorHex: String = "#FEF08A",
    val note: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "bookId" to bookId.take(128),
        "pageIndex" to pageIndex.coerceAtLeast(0L),
        "selectedText" to selectedText.take(500),
        "colorHex" to colorHex.take(20).ifBlank { "#FEF08A" },
        "note" to note.take(300),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class RecentLookup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val word: String = "",
    val urduMeaning: String = "",
    val pashtoMeaning: String = "",
    val partOfSpeech: String = "",
    val bookTitle: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "word" to word.take(80),
        "urduMeaning" to urduMeaning.take(300),
        "pashtoMeaning" to pashtoMeaning.take(300),
        "partOfSpeech" to partOfSpeech.take(40),
        "bookTitle" to bookTitle.take(160),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
