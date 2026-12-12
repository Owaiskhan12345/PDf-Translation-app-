package com.example.data.repository

import android.util.Log
import com.example.core.NetworkMonitor
import com.example.data.local.CachedTranslationEntity
import com.example.data.local.DailyWordDao
import com.example.data.local.DailyWordEntity
import com.example.data.local.TranslationCacheDao
import com.example.data.model.ContextMeaning
import com.example.data.model.DailyWordEntry
import com.example.data.model.PracticeMode
import com.example.data.model.PracticeQuestion
import com.example.data.model.SavedWord
import com.example.data.model.WordLookupResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "SmartDictionaryRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class SmartDictionaryRepository(
    private val cacheDao: TranslationCacheDao,
    private val dailyWordDao: DailyWordDao,
    private val networkMonitor: NetworkMonitor
) {
    private val dictionarySchema = Schema.obj(
        properties = mapOf(
            "word" to Schema.string("Normalized English headword with proper capitalization"),
            "partOfSpeech" to Schema.string("Grammatical part of speech in this sentence (e.g., Noun, Verb, Adjective, Adverb)"),
            "phonetic" to Schema.string("Clear learner-friendly phonetic spelling e.g. BYOO-ti-ful"),
            "englishDefinition" to Schema.string("Simple, learner-friendly English definition matching the sentence context"),
            "urduMeaning" to Schema.string("Natural, accurate Urdu translation in Urdu script"),
            "pashtoMeaning" to Schema.string("Natural, accurate Pashto translation in Pashto script"),
            "contextualExplanation" to Schema.string("Short explanation of why this word has this specific meaning in the provided sentence"),
            "otherMeanings" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sense" to Schema.string("Short label for another context e.g. Financial Institution"),
                        "partOfSpeech" to Schema.string("Part of speech for this alternate sense"),
                        "englishMeaning" to Schema.string("Simple English definition for this sense"),
                        "urduMeaning" to Schema.string("Urdu translation for this sense"),
                        "pashtoMeaning" to Schema.string("Pashto translation for this sense")
                    )
                ),
                description = "Up to 3 alternative meanings if the word is polysemous (e.g., bank = river side vs financial institution)"
            ),
            "exampleSentence" to Schema.string("Clear English example sentence"),
            "exampleUrdu" to Schema.string("Natural Urdu translation of the example sentence"),
            "examplePashto" to Schema.string("Natural Pashto translation of the example sentence"),
            "synonyms" to Schema.array(items = Schema.string(), description = "Up to 5 simple English synonyms"),
            "antonyms" to Schema.array(items = Schema.string(), description = "Up to 4 simple English antonyms")
        )
    )

    private val dailyWordSchema = Schema.obj(
        properties = mapOf(
            "word" to Schema.string("Useful intermediate English vocabulary word"),
            "partOfSpeech" to Schema.string("Noun, Verb, Adjective, or Adverb"),
            "phonetic" to Schema.string("Learner-friendly phonetic spelling"),
            "englishDefinition" to Schema.string("Simple English meaning"),
            "urduMeaning" to Schema.string("Natural Urdu meaning"),
            "pashtoMeaning" to Schema.string("Natural Pashto meaning"),
            "exampleSentence" to Schema.string("Natural English sentence using the word"),
            "exampleUrdu" to Schema.string("Urdu translation of the example sentence"),
            "examplePashto" to Schema.string("Pashto translation of the example sentence"),
            "memoryTip" to Schema.string("Brief tip for remembering or using the word accurately")
        )
    )

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "prompt" to Schema.string("Question text or sentence with ____ blank"),
                        "subtitle" to Schema.string("Short instruction or context hint"),
                        "targetWord" to Schema.string("The English word being tested"),
                        "options" to Schema.array(items = Schema.string(), description = "Exactly 4 answer options"),
                        "correctIndex" to Schema.integer("Zero-based index 0..3 of the correct option"),
                        "explanation" to Schema.string("Brief explanation with Urdu/Pashto clarification")
                    )
                )
            )
        )
    )

    private fun dictConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dictionarySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun dailyConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dailyWordSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun quizConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = quizSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryDictModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = dictConfig(ThinkingLevel.LOW))
    }
    private val fallbackDictModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = dictConfig(ThinkingLevel.MINIMAL))
    }

    private val primaryDailyModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = dailyConfig(ThinkingLevel.LOW))
    }
    private val fallbackDailyModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = dailyConfig(ThinkingLevel.MINIMAL))
    }

    private val primaryQuizModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = quizConfig(ThinkingLevel.LOW))
    }
    private val fallbackQuizModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = quizConfig(ThinkingLevel.MINIMAL))
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun lookupWord(rawWord: String, contextSentence: String): Result<WordLookupResult> {
        val cleanedWord = normalizeWord(rawWord)
        if (cleanedWord.isBlank()) {
            return Result.failure(IllegalArgumentException("Please tap a valid English word."))
        }
        val cleanSentence = contextSentence.trim().take(500)
        val cacheKey = buildCacheKey(cleanedWord, cleanSentence)

        // 1. Check exact contextual cache first
        cacheDao.getByCacheKey(cacheKey)?.let { cached ->
            return Result.success(cached.toDomain(fromCache = true))
        }

        // 2. If offline, check word-level fallback cache before returning offline message
        if (!networkMonitor.isOnline()) {
            cacheDao.getLatestByWord(cleanedWord)?.let { cached ->
                return Result.success(cached.toDomain(fromCache = true))
            }
            return Result.failure(
                IllegalStateException("You are offline. Connect to the internet to look up \"$rawWord\", or tap previously cached words.")
            )
        }

        return try {
            val prompt = buildString {
                appendLine("You are an expert bilingual English-to-Urdu and English-to-Pashto dictionary for students.")
                appendLine("Analyze the target English word strictly according to how it is used in the given sentence.")
                appendLine("Target word: \"$cleanedWord\"")
                if (cleanSentence.isNotBlank()) {
                    appendLine("Sentence context: \"$cleanSentence\"")
                }
                appendLine("Requirements:")
                appendLine("1. Identify the exact grammatical part of speech and primary meaning in this sentence.")
                appendLine("2. Provide natural, clear Urdu (اردو) and Pashto (پښتو) translations.")
                appendLine("3. Provide simple learner-friendly English definition and syllable phonetic spelling (e.g., BYOO-ti-ful).")
                appendLine("4. If the word has other common meanings in different contexts (for example 'bank' = river side vs financial institution), list them in otherMeanings.")
                appendLine("5. Provide one clear English example sentence with natural Urdu and Pashto translations.")
            }

            val jsonString = runWithFallback(primaryDictModel, fallbackDictModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Dictionary returned an empty response. Please try again."))
            }

            val parsed = parseDictionaryJson(jsonString, cleanedWord, cleanSentence)
            cacheDao.upsert(parsed.toEntity(cacheKey))
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Dictionary lookup timed out", e)
            Result.failure(Exception("Translation timed out. Please check your connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Dictionary lookup failed for $cleanedWord", e)
            Result.failure(Exception(e.localizedMessage ?: "Unable to fetch translation right now."))
        }
    }

    suspend fun getDailyWord(): Result<DailyWordEntry> {
        val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        dailyWordDao.getByDate(dateKey)?.let { cached ->
            return Result.success(
                DailyWordEntry(
                    dateKey = cached.dateKey,
                    word = cached.word,
                    partOfSpeech = cached.partOfSpeech,
                    phonetic = cached.phonetic,
                    englishDefinition = cached.englishDefinition,
                    urduMeaning = cached.urduMeaning,
                    pashtoMeaning = cached.pashtoMeaning,
                    exampleSentence = cached.exampleSentence,
                    exampleUrdu = cached.exampleUrdu,
                    examplePashto = cached.examplePashto,
                    memoryTip = cached.memoryTip
                )
            )
        }

        if (!networkMonitor.isOnline()) {
            return Result.failure(IllegalStateException("Connect to the internet to load today's Daily Word."))
        }

        return try {
            val prompt = """
                Select one high-value intermediate English vocabulary word for an Urdu and Pashto speaking learner on $dateKey.
                Provide simple English definition, natural Urdu meaning, natural Pashto meaning, phonetic spelling,
                an example sentence with Urdu & Pashto translations, and a short memory tip.
            """.trimIndent()

            val jsonString = runWithFallback(primaryDailyModel, fallbackDailyModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Daily word service returned empty response."))
            }
            val json = JSONObject(jsonString)
            val entry = DailyWordEntry(
                dateKey = dateKey,
                word = json.optString("word", "Resilient").trim(),
                partOfSpeech = json.optString("partOfSpeech", "Adjective").trim(),
                phonetic = json.optString("phonetic", "ri-ZIL-yunt").trim(),
                englishDefinition = json.optString("englishDefinition", "").trim(),
                urduMeaning = json.optString("urduMeaning", "").trim(),
                pashtoMeaning = json.optString("pashtoMeaning", "").trim(),
                exampleSentence = json.optString("exampleSentence", "").trim(),
                exampleUrdu = json.optString("exampleUrdu", "").trim(),
                examplePashto = json.optString("examplePashto", "").trim(),
                memoryTip = json.optString("memoryTip", "").trim()
            )
            dailyWordDao.insertDailyWord(
                DailyWordEntity(
                    dateKey = entry.dateKey,
                    word = entry.word,
                    partOfSpeech = entry.partOfSpeech,
                    phonetic = entry.phonetic,
                    englishDefinition = entry.englishDefinition,
                    urduMeaning = entry.urduMeaning,
                    pashtoMeaning = entry.pashtoMeaning,
                    exampleSentence = entry.exampleSentence,
                    exampleUrdu = entry.exampleUrdu,
                    examplePashto = entry.examplePashto,
                    memoryTip = entry.memoryTip
                )
            )
            Result.success(entry)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Daily word timed out", e)
            Result.failure(Exception("Daily word request timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Daily word generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to load daily word."))
        }
    }

    suspend fun generatePracticeQuestions(
        mode: PracticeMode,
        savedWords: List<SavedWord>,
        count: Int = 5
    ): Result<List<PracticeQuestion>> {
        if (!networkMonitor.isOnline()) {
            val offline = buildOfflineQuestionsFromSavedWords(mode, savedWords)
            return if (offline.isNotEmpty()) {
                Result.success(offline)
            } else {
                Result.failure(IllegalStateException("Connect to the internet to generate new AI practice quizzes, or save words first for offline practice."))
            }
        }

        val wordHints = savedWords.shuffled().take(12).joinToString(", ") {
            "${it.word} (Urdu: ${it.urduMeaning}, Pashto: ${it.pashtoMeaning})"
        }

        val modeInstruction = when (mode) {
            PracticeMode.MCQ -> "Create $count English vocabulary multiple-choice questions testing real sentence context."
            PracticeMode.FILL_BLANK -> "Create $count fill-in-the-blank English sentences with ____ where the learner picks the right English word."
            PracticeMode.EN_TO_URDU -> "Create $count English-to-Urdu translation questions where prompt is an English word/short sentence and the 4 options are natural Urdu meanings."
            PracticeMode.EN_TO_PASHTO -> "Create $count English-to-Pashto translation questions where prompt is an English word/short sentence and the 4 options are natural Pashto meanings."
            PracticeMode.FLASHCARDS -> "Create $count vocabulary review questions."
        }

        val prompt = buildString {
            appendLine(modeInstruction)
            if (wordHints.isNotBlank()) {
                appendLine("Prioritize practicing these learner vocabulary words where suitable: $wordHints")
            } else {
                appendLine("Use useful intermediate English words helpful for Urdu and Pashto learners.")
            }
            appendLine("Ensure each question has exactly 4 distinct options and a valid correctIndex between 0 and 3.")
        }

        return try {
            val jsonString = runWithFallback(primaryQuizModel, fallbackQuizModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Quiz generator returned an empty response."))
            }
            val root = JSONObject(jsonString)
            val arr = root.optJSONArray("questions") ?: JSONArray()
            val list = mutableListOf<PracticeQuestion>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val optsArr = obj.optJSONArray("options") ?: JSONArray()
                val options = (0 until optsArr.length()).map { optsArr.getString(it) }
                if (options.size < 2) continue
                val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, options.lastIndex)
                list.add(
                    PracticeQuestion(
                        id = "${mode.name}_$i",
                        mode = mode,
                        prompt = obj.optString("prompt"),
                        subtitle = obj.optString("subtitle"),
                        targetWord = obj.optString("targetWord"),
                        options = options,
                        correctIndex = correctIdx,
                        explanation = obj.optString("explanation")
                    )
                )
            }
            if (list.isEmpty()) {
                Result.failure(IllegalStateException("No valid practice questions generated. Please try again."))
            } else {
                Result.success(list)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Quiz generation timed out", e)
            Result.failure(Exception("Quiz generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quiz generation failed", e)
            val fallback = buildOfflineQuestionsFromSavedWords(mode, savedWords)
            if (fallback.isNotEmpty()) Result.success(fallback)
            else Result.failure(Exception(e.localizedMessage ?: "Failed to generate practice quiz."))
        }
    }

    private fun buildOfflineQuestionsFromSavedWords(
        mode: PracticeMode,
        savedWords: List<SavedWord>
    ): List<PracticeQuestion> {
        if (savedWords.size < 4) return emptyList()
        return savedWords.shuffled().take(5).mapIndexed { index, target ->
            val distractors = savedWords.filter { it.normalizedWord != target.normalizedWord }
                .shuffled()
                .take(3)
            when (mode) {
                PracticeMode.EN_TO_URDU -> {
                    val options = (listOf(target.urduMeaning) + distractors.map { it.urduMeaning }).shuffled()
                    PracticeQuestion(
                        id = "offline_urdu_$index",
                        mode = mode,
                        prompt = target.word,
                        subtitle = "Choose the accurate Urdu meaning",
                        targetWord = target.word,
                        options = options,
                        correctIndex = options.indexOf(target.urduMeaning).coerceAtLeast(0),
                        explanation = "${target.word}: ${target.urduMeaning} (${target.englishDefinition})"
                    )
                }
                PracticeMode.EN_TO_PASHTO -> {
                    val options = (listOf(target.pashtoMeaning) + distractors.map { it.pashtoMeaning }).shuffled()
                    PracticeQuestion(
                        id = "offline_pashto_$index",
                        mode = mode,
                        prompt = target.word,
                        subtitle = "Choose the accurate Pashto meaning",
                        targetWord = target.word,
                        options = options,
                        correctIndex = options.indexOf(target.pashtoMeaning).coerceAtLeast(0),
                        explanation = "${target.word}: ${target.pashtoMeaning} (${target.englishDefinition})"
                    )
                }
                else -> {
                    val options = (listOf(target.englishDefinition) + distractors.map { it.englishDefinition }).shuffled()
                    PracticeQuestion(
                        id = "offline_mcq_$index",
                        mode = mode,
                        prompt = "What does \"${target.word}\" mean?",
                        subtitle = target.partOfSpeech.ifBlank { "Vocabulary Review" },
                        targetWord = target.word,
                        options = options,
                        correctIndex = options.indexOf(target.englishDefinition).coerceAtLeast(0),
                        explanation = "Urdu: ${target.urduMeaning} • Pashto: ${target.pashtoMeaning}"
                    )
                }
            }
        }
    }

    private fun parseDictionaryJson(
        jsonString: String,
        normalizedWord: String,
        contextSentence: String
    ): WordLookupResult {
        val json = JSONObject(jsonString)
        val otherMeaningsArray = json.optJSONArray("otherMeanings") ?: JSONArray()
        val otherMeanings = (0 until otherMeaningsArray.length()).mapNotNull { idx ->
            val obj = otherMeaningsArray.optJSONObject(idx) ?: return@mapNotNull null
            ContextMeaning(
                sense = obj.optString("sense").trim(),
                partOfSpeech = obj.optString("partOfSpeech").trim(),
                englishMeaning = obj.optString("englishMeaning").trim(),
                urduMeaning = obj.optString("urduMeaning").trim(),
                pashtoMeaning = obj.optString("pashtoMeaning").trim()
            )
        }
        val synonymsArray = json.optJSONArray("synonyms") ?: JSONArray()
        val synonyms = (0 until synonymsArray.length()).mapNotNull {
            synonymsArray.optString(it).trim().takeIf { s -> s.isNotEmpty() }
        }
        val antonymsArray = json.optJSONArray("antonyms") ?: JSONArray()
        val antonyms = (0 until antonymsArray.length()).mapNotNull {
            antonymsArray.optString(it).trim().takeIf { s -> s.isNotEmpty() }
        }

        return WordLookupResult(
            word = json.optString("word", normalizedWord.replaceFirstChar { it.uppercase() }).trim(),
            normalizedWord = normalizedWord,
            partOfSpeech = json.optString("partOfSpeech", "Word").trim(),
            phonetic = json.optString("phonetic", "").trim(),
            englishDefinition = json.optString("englishDefinition", "").trim(),
            urduMeaning = json.optString("urduMeaning", "").trim(),
            pashtoMeaning = json.optString("pashtoMeaning", "").trim(),
            contextSentence = contextSentence,
            contextualExplanation = json.optString("contextualExplanation", "").trim(),
            otherMeanings = otherMeanings,
            exampleSentence = json.optString("exampleSentence", "").trim(),
            exampleUrdu = json.optString("exampleUrdu", "").trim(),
            examplePashto = json.optString("examplePashto", "").trim(),
            synonyms = synonyms,
            antonyms = antonyms,
            fromCache = false
        )
    }

    private fun WordLookupResult.toEntity(cacheKey: String): CachedTranslationEntity {
        val meaningsArr = JSONArray()
        otherMeanings.forEach { m ->
            meaningsArr.put(
                JSONObject().apply {
                    put("sense", m.sense)
                    put("partOfSpeech", m.partOfSpeech)
                    put("englishMeaning", m.englishMeaning)
                    put("urduMeaning", m.urduMeaning)
                    put("pashtoMeaning", m.pashtoMeaning)
                }
            )
        }
        return CachedTranslationEntity(
            cacheKey = cacheKey,
            normalizedWord = normalizedWord,
            word = word,
            partOfSpeech = partOfSpeech,
            phonetic = phonetic,
            englishDefinition = englishDefinition,
            urduMeaning = urduMeaning,
            pashtoMeaning = pashtoMeaning,
            contextSentence = contextSentence,
            contextualExplanation = contextualExplanation,
            otherMeaningsJson = meaningsArr.toString(),
            exampleSentence = exampleSentence,
            exampleUrdu = exampleUrdu,
            examplePashto = examplePashto,
            synonymsCsv = synonyms.joinToString("|"),
            antonymsCsv = antonyms.joinToString("|")
        )
    }

    private fun CachedTranslationEntity.toDomain(fromCache: Boolean): WordLookupResult {
        val meanings = mutableListOf<ContextMeaning>()
        try {
            val arr = JSONArray(otherMeaningsJson)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                meanings.add(
                    ContextMeaning(
                        sense = o.optString("sense"),
                        partOfSpeech = o.optString("partOfSpeech"),
                        englishMeaning = o.optString("englishMeaning"),
                        urduMeaning = o.optString("urduMeaning"),
                        pashtoMeaning = o.optString("pashtoMeaning")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return WordLookupResult(
            word = word,
            normalizedWord = normalizedWord,
            partOfSpeech = partOfSpeech,
            phonetic = phonetic,
            englishDefinition = englishDefinition,
            urduMeaning = urduMeaning,
            pashtoMeaning = pashtoMeaning,
            contextSentence = contextSentence,
            contextualExplanation = contextualExplanation,
            otherMeanings = meanings,
            exampleSentence = exampleSentence,
            exampleUrdu = exampleUrdu,
            examplePashto = examplePashto,
            synonyms = synonymsCsv.split("|").filter { it.isNotBlank() },
            antonyms = antonymsCsv.split("|").filter { it.isNotBlank() },
            fromCache = fromCache
        )
    }

    companion object {
        fun normalizeWord(raw: String): String {
            return raw.trim()
                .trim { !it.isLetter() && it != '\'' && it != '-' }
                .lowercase(Locale.US)
        }

        fun buildCacheKey(normalizedWord: String, contextSentence: String): String {
            val sentenceHash = contextSentence.lowercase(Locale.US).trim().hashCode()
            return "${normalizedWord}__$sentenceHash"
        }
    }
}
