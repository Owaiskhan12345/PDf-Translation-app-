package com.example.data.model

data class ContextMeaning(
    val sense: String,
    val partOfSpeech: String,
    val englishMeaning: String,
    val urduMeaning: String,
    val pashtoMeaning: String
)

data class WordLookupResult(
    val word: String,
    val normalizedWord: String,
    val partOfSpeech: String,
    val phonetic: String,
    val englishDefinition: String,
    val urduMeaning: String,
    val pashtoMeaning: String,
    val contextSentence: String,
    val contextualExplanation: String,
    val otherMeanings: List<ContextMeaning>,
    val exampleSentence: String,
    val exampleUrdu: String,
    val examplePashto: String,
    val synonyms: List<String>,
    val antonyms: List<String>,
    val fromCache: Boolean = false
)

data class DailyWordEntry(
    val dateKey: String,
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

data class PracticeQuestion(
    val id: String,
    val mode: PracticeMode,
    val prompt: String,
    val subtitle: String,
    val targetWord: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)
