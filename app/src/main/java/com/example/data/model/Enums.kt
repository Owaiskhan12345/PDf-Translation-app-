package com.example.data.model

enum class PreferredLanguage(val label: String, val shortLabel: String) {
    BOTH("Urdu & Pashto", "Both"),
    URDU("Urdu Only", "Urdu"),
    PASHTO("Pashto Only", "Pashto");

    companion object {
        fun fromRaw(raw: String?): PreferredLanguage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BOTH
    }
}

enum class BookSourceType(val label: String) {
    BUILTIN("Built-in"),
    PDF("PDF"),
    EPUB("EPUB"),
    TXT("TXT"),
    PASTE("Pasted"),
    ARTICLE("Article");

    companion object {
        fun fromRaw(raw: String?): BookSourceType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BUILTIN
    }
}

enum class PracticeMode(val title: String, val subtitle: String) {
    FLASHCARDS("Daily Flashcards", "Review saved words with audio & meaning"),
    MCQ("Multiple Choice", "Identify correct meanings in context"),
    FILL_BLANK("Fill in the Blanks", "Complete English sentences accurately"),
    EN_TO_URDU("English → Urdu", "Match English words to natural Urdu"),
    EN_TO_PASHTO("English → Pashto", "Match English words to natural Pashto")
}
