package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PronunciationSpeaker
import com.example.data.model.PracticeMode
import com.example.data.model.PracticeQuestion
import com.example.data.model.SavedWord
import com.example.data.repository.FirestoreSyncRepository
import com.example.data.repository.SmartDictionaryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface QuizSessionUiState {
    data object Idle : QuizSessionUiState
    data object Loading : QuizSessionUiState
    data class Active(
        val mode: PracticeMode,
        val questions: List<PracticeQuestion>,
        val currentIndex: Int,
        val selectedOptionIndex: Int?,
        val score: Int
    ) : QuizSessionUiState

    data class Completed(
        val mode: PracticeMode,
        val score: Int,
        val total: Int
    ) : QuizSessionUiState

    data class Error(val message: String) : QuizSessionUiState
}

class PracticeViewModel(
    private val currentUserId: String,
    private val dictionaryRepository: SmartDictionaryRepository,
    private val syncRepository: FirestoreSyncRepository,
    val speaker: PronunciationSpeaker
) : ViewModel() {

    private val _quizState = MutableStateFlow<QuizSessionUiState>(QuizSessionUiState.Idle)
    val quizState: StateFlow<QuizSessionUiState> = _quizState.asStateFlow()

    private val _flashcardIndex = MutableStateFlow(0)
    val flashcardIndex: StateFlow<Int> = _flashcardIndex.asStateFlow()

    private val _isFlashcardFlipped = MutableStateFlow(false)
    val isFlashcardFlipped: StateFlow<Boolean> = _isFlashcardFlipped.asStateFlow()

    fun startQuiz(mode: PracticeMode, savedWords: List<SavedWord>) {
        if (mode == PracticeMode.FLASHCARDS) {
            _flashcardIndex.value = 0
            _isFlashcardFlipped.value = false
            _quizState.value = QuizSessionUiState.Idle
            return
        }
        viewModelScope.launch {
            _quizState.value = QuizSessionUiState.Loading
            dictionaryRepository.generatePracticeQuestions(mode, savedWords, count = 5)
                .onSuccess { questions ->
                    _quizState.value = QuizSessionUiState.Active(
                        mode = mode,
                        questions = questions,
                        currentIndex = 0,
                        selectedOptionIndex = null,
                        score = 0
                    )
                }
                .onFailure { err ->
                    _quizState.value = QuizSessionUiState.Error(
                        err.localizedMessage ?: "Unable to start practice quiz."
                    )
                }
        }
    }

    fun selectAnswer(optionIndex: Int) {
        val current = _quizState.value as? QuizSessionUiState.Active ?: return
        if (current.selectedOptionIndex != null) return
        val question = current.questions[current.currentIndex]
        val isCorrect = optionIndex == question.correctIndex
        _quizState.value = current.copy(
            selectedOptionIndex = optionIndex,
            score = if (isCorrect) current.score + 1 else current.score
        )
    }

    fun nextQuestion() {
        val current = _quizState.value as? QuizSessionUiState.Active ?: return
        val nextIndex = current.currentIndex + 1
        if (nextIndex >= current.questions.size) {
            _quizState.value = QuizSessionUiState.Completed(
                mode = current.mode,
                score = current.score,
                total = current.questions.size
            )
            viewModelScope.launch {
                if (current.score > 0) {
                    syncRepository.incrementLearningStats(
                        userId = currentUserId,
                        wordsLearnedDelta = current.score.toLong()
                    )
                }
            }
        } else {
            _quizState.value = current.copy(
                currentIndex = nextIndex,
                selectedOptionIndex = null
            )
        }
    }

    fun resetQuiz() {
        _quizState.value = QuizSessionUiState.Idle
    }

    fun flipFlashcard() {
        _isFlashcardFlipped.value = !_isFlashcardFlipped.value
    }

    fun markFlashcardReviewed(word: SavedWord, knewIt: Boolean, totalCards: Int) {
        viewModelScope.launch {
            val nextMastery = if (knewIt) (word.masteryLevel + 1).coerceAtMost(5L) else (word.masteryLevel - 1).coerceAtLeast(0L)
            syncRepository.updateWordMastery(
                userId = currentUserId,
                wordId = word.id,
                newMastery = nextMastery,
                newReviewCount = word.reviewCount + 1L
            )
            if (knewIt) {
                syncRepository.incrementLearningStats(currentUserId, wordsLearnedDelta = 1L)
            }
        }
        _isFlashcardFlipped.value = false
        if (totalCards > 0) {
            _flashcardIndex.value = (_flashcardIndex.value + 1) % totalCards
        }
    }
}
