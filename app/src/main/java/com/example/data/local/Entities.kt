package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_translations",
    indices = [Index(value = ["normalizedWord"])]
)
data class CachedTranslationEntity(
    @PrimaryKey val cacheKey: String,
    val normalizedWord: String,
    val word: String,
    val partOfSpeech: String,
    val phonetic: String,
    val englishDefinition: String,
    val urduMeaning: String,
    val pashtoMeaning: String,
    val contextSentence: String,
    val contextualExplanation: String,
    val otherMeaningsJson: String,
    val exampleSentence: String,
    val exampleUrdu: String,
    val examplePashto: String,
    val synonymsCsv: String,
    val antonymsCsv: String,
    val cachedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_books")
data class LocalBookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val category: String,
    val sourceType: String,
    val pagesJson: String,
    val sourceLocation: String,
    val addedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_vocab_sync")
data class PendingVocabEntity(
    @PrimaryKey val docId: String,
    val userId: String,
    val word: String,
    val normalizedWord: String,
    val partOfSpeech: String,
    val phonetic: String,
    val englishDefinition: String,
    val urduMeaning: String,
    val pashtoMeaning: String,
    val contextSentence: String,
    val contextualExplanation: String,
    val exampleSentence: String,
    val exampleUrdu: String,
    val examplePashto: String,
    val synonymsCsv: String,
    val antonymsCsv: String,
    val listName: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_word_cache")
data class DailyWordEntity(
    @PrimaryKey val dateKey: String,
    val word: String,
    val partOfSpeech: String,
    val phonetic: String,
    val englishDefinition: String,
    val urduMeaning: String,
    val pashtoMeaning: String,
    val exampleSentence: String,
    val exampleUrdu: String,
    val examplePashto: String,
    val memoryTip: String
)
