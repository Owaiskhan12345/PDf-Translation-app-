package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PronunciationSpeaker
import com.example.data.local.ReaderPreferences
import com.example.data.local.ReaderPreferencesDataStore
import com.example.data.model.BookmarkItem
import com.example.data.model.HighlightItem
import com.example.data.model.ReaderBook
import com.example.data.model.SavedWord
import com.example.data.model.VocabList
import com.example.data.model.WordLookupResult
import com.example.data.repository.BookLibraryRepository
import com.example.data.repository.FirestoreSyncRepository
import com.example.data.repository.SmartDictionaryRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WordLookupUiState {
    data object Hidden : WordLookupUiState
    data class Loading(val word: String, val sentence: String) : WordLookupUiState
    data class Success(val result: WordLookupResult) : WordLookupUiState
    data class Error(val word: String, val sentence: String, val message: String) : WordLookupUiState
}

class ReaderViewModel(
    private val currentUserId: String,
    private val bookId: String,
    private val bookRepository: BookLibraryRepository,
    private val dictionaryRepository: SmartDictionaryRepository,
    private val syncRepository: FirestoreSyncRepository,
    private val prefsDataStore: ReaderPreferencesDataStore,
    val speaker: PronunciationSpeaker
) : ViewModel() {

    private val _book = MutableStateFlow<ReaderBook?>(null)
    val book: StateFlow<ReaderBook?> = _book.asStateFlow()

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage.asStateFlow()

    private val _selectedWordToken = MutableStateFlow<String?>(null)
    val selectedWordToken: StateFlow<String?> = _selectedWordToken.asStateFlow()

    private val _lookupState = MutableStateFlow<WordLookupUiState>(WordLookupUiState.Hidden)
    val lookupState: StateFlow<WordLookupUiState> = _lookupState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val readerPreferences: StateFlow<ReaderPreferences> = prefsDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ReaderPreferences())

    val bookmarksForBook: StateFlow<List<BookmarkItem>> = syncRepository.observeBookmarks(currentUserId)
        .map { list -> list.filter { it.bookId == bookId } }
        .catch { err -> logStreamError(err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val highlightsForBook: StateFlow<List<HighlightItem>> = syncRepository.observeHighlights(currentUserId)
        .map { list -> list.filter { it.bookId == bookId } }
        .catch { err -> logStreamError(err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedWords: StateFlow<List<SavedWord>> = syncRepository.observeVocabulary(currentUserId)
        .catch { err -> logStreamError(err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vocabLists: StateFlow<List<VocabList>> = syncRepository.observeVocabLists(currentUserId)
        .catch { err -> logStreamError(err); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private var hasInitializedStartPage = false

    init {
        viewModelScope.launch {
            val loaded = bookRepository.getBookById(bookId)
            _book.value = loaded
            if (loaded != null && !hasInitializedStartPage) {
                syncRepository.observeReadingProgress(currentUserId)
                    .catch { err -> logStreamError(err); emit(emptyList()) }
                    .collect { progressList ->
                        if (!hasInitializedStartPage) {
                            val match = progressList.firstOrNull { it.bookId == bookId }
                            if (match != null) {
                                _currentPage.value = match.currentPage.toInt().coerceIn(0, (loaded.pages.size - 1).coerceAtLeast(0))
                            }
                            hasInitializedStartPage = true
                        }
                    }
            }
        }
    }

    private fun logStreamError(error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Reader stream error", firestoreError ?: error)
    }

    fun goToPage(pageIndex: Int) {
        val loaded = _book.value ?: return
        val safePage = pageIndex.coerceIn(0, (loaded.pages.size - 1).coerceAtLeast(0))
        if (safePage != _currentPage.value) {
            _currentPage.value = safePage
            persistProgress(loaded, safePage)
        }
    }

    fun nextPage() = goToPage(_currentPage.value + 1)

    fun previousPage() = goToPage(_currentPage.value - 1)

    private fun persistProgress(book: ReaderBook, page: Int) {
        viewModelScope.launch {
            syncRepository.saveReadingProgress(
                userId = currentUserId,
                bookId = book.id,
                bookTitle = book.title,
                bookAuthor = book.author,
                sourceType = book.sourceType.name,
                currentPage = page,
                totalPages = book.pages.size
            )
            val wordCount = book.pages.getOrNull(page)?.split(Regex("\\s+"))?.size?.toLong() ?: 0L
            if (wordCount > 0) {
                syncRepository.incrementLearningStats(currentUserId, wordsReadDelta = wordCount)
            }
        }
    }

    fun onWordTapped(rawWord: String, contextSentence: String) {
        val normalized = SmartDictionaryRepository.normalizeWord(rawWord)
        if (normalized.isBlank()) return
        _selectedWordToken.value = normalized
        _lookupState.value = WordLookupUiState.Loading(
            word = rawWord.trim { !it.isLetter() && it != '\'' && it != '-' },
            sentence = contextSentence
        )
        viewModelScope.launch {
            dictionaryRepository.lookupWord(rawWord, contextSentence)
                .onSuccess { result ->
                    _lookupState.value = WordLookupUiState.Success(result)
                    val title = _book.value?.title.orEmpty()
                    syncRepository.recordRecentLookup(currentUserId, result, title)
                }
                .onFailure { err ->
                    _lookupState.value = WordLookupUiState.Error(
                        word = rawWord,
                        sentence = contextSentence,
                        message = err.localizedMessage ?: "Failed to translate word."
                    )
                }
        }
    }

    fun retryLookup() {
        val current = _lookupState.value
        if (current is WordLookupUiState.Error) {
            onWordTapped(current.word, current.sentence)
        }
    }

    fun dismissLookup() {
        _lookupState.value = WordLookupUiState.Hidden
        _selectedWordToken.value = null
    }

    fun saveWordToList(result: WordLookupResult, listName: String) {
        viewModelScope.launch {
            syncRepository.saveWordToVocabulary(currentUserId, result, listName)
                .onSuccess {
                    _actionMessage.value = "Saved \"${result.word}\" to $listName."
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Could not save word."
                }
        }
    }

    fun toggleCurrentPageBookmark(note: String = "") {
        val loaded = _book.value ?: return
        val page = _currentPage.value
        val existing = bookmarksForBook.value.firstOrNull { it.pageIndex.toInt() == page }
        viewModelScope.launch {
            if (existing != null) {
                syncRepository.deleteBookmark(currentUserId, existing.id)
                _actionMessage.value = "Bookmark removed from page ${page + 1}."
            } else {
                val excerpt = loaded.pages.getOrNull(page)?.take(120).orEmpty()
                syncRepository.addBookmark(
                    userId = currentUserId,
                    bookId = loaded.id,
                    bookTitle = loaded.title,
                    pageIndex = page,
                    note = note,
                    excerpt = excerpt
                ).onSuccess {
                    _actionMessage.value = "Bookmarked page ${page + 1}."
                }
            }
        }
    }

    fun addHighlight(selectedText: String, colorHex: String, note: String = "") {
        val loaded = _book.value ?: return
        val clean = selectedText.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            syncRepository.addHighlight(
                userId = currentUserId,
                bookId = loaded.id,
                pageIndex = _currentPage.value,
                selectedText = clean,
                colorHex = colorHex,
                note = note
            ).onSuccess {
                _actionMessage.value = "Highlighted text saved."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save highlight."
            }
        }
    }

    fun removeHighlight(highlightId: String) {
        viewModelScope.launch {
            syncRepository.deleteHighlight(currentUserId, highlightId)
        }
    }

    fun setFontSize(sizeSp: Float) {
        viewModelScope.launch { prefsDataStore.setFontSize(sizeSp) }
    }

    fun toggleDarkReader(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setDarkReaderMode(enabled) }
    }

    fun toggleSerifFont(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setSerifFont(enabled) }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "ReaderViewModel"
    }
}
