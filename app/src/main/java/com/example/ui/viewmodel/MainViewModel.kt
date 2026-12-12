package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.NetworkMonitor
import com.example.core.PronunciationSpeaker
import com.example.data.local.ReaderPreferences
import com.example.data.local.ReaderPreferencesDataStore
import com.example.data.model.BookmarkItem
import com.example.data.model.DailyWordEntry
import com.example.data.model.PreferredLanguage
import com.example.data.model.ReaderBook
import com.example.data.model.ReadingProgress
import com.example.data.model.RecentLookup
import com.example.data.model.SavedWord
import com.example.data.model.UserProfile
import com.example.data.model.VocabList
import com.example.data.repository.BookLibraryRepository
import com.example.data.repository.FirestoreSyncRepository
import com.example.data.repository.SmartDictionaryRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DailyWordUiState {
    data object Loading : DailyWordUiState
    data class Success(val entry: DailyWordEntry) : DailyWordUiState
    data class Error(val message: String) : DailyWordUiState
}

class MainViewModel(
    private val currentUserId: String,
    private val syncRepository: FirestoreSyncRepository,
    private val bookRepository: BookLibraryRepository,
    private val dictionaryRepository: SmartDictionaryRepository,
    private val prefsDataStore: ReaderPreferencesDataStore,
    private val networkMonitor: NetworkMonitor,
    val speaker: PronunciationSpeaker
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.observeOnlineStatus()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), networkMonitor.isOnline())

    val readerPreferences: StateFlow<ReaderPreferences> = prefsDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ReaderPreferences())

    val userProfile: StateFlow<UserProfile?> = syncRepository.observeUserProfile(currentUserId)
        .catch { error -> handleStreamError("profile", error); emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val books: StateFlow<List<ReaderBook>> = bookRepository.observeAllBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val readingProgressList: StateFlow<List<ReadingProgress>> = syncRepository.observeReadingProgress(currentUserId)
        .catch { error -> handleStreamError("progress", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedVocabulary: StateFlow<List<SavedWord>> = syncRepository.observeVocabulary(currentUserId)
        .catch { error -> handleStreamError("vocabulary", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val vocabLists: StateFlow<List<VocabList>> = syncRepository.observeVocabLists(currentUserId)
        .catch { error -> handleStreamError("vocabLists", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bookmarks: StateFlow<List<BookmarkItem>> = syncRepository.observeBookmarks(currentUserId)
        .catch { error -> handleStreamError("bookmarks", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val recentLookups: StateFlow<List<RecentLookup>> = syncRepository.observeRecentLookups(currentUserId)
        .catch { error -> handleStreamError("recentLookups", error); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingSyncCount: StateFlow<Int> = syncRepository.observePendingSyncCount(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    private val _dailyWordState = MutableStateFlow<DailyWordUiState>(DailyWordUiState.Loading)
    val dailyWordState: StateFlow<DailyWordUiState> = _dailyWordState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            syncRepository.ensureUserProfileExists(
                userId = currentUserId,
                displayName = user?.displayName ?: "Reader",
                email = user?.email.orEmpty()
            )
            syncRepository.flushPendingVocab(currentUserId)
        }
        viewModelScope.launch {
            networkMonitor.observeOnlineStatus().collect { online ->
                if (online) {
                    val flushed = syncRepository.flushPendingVocab(currentUserId)
                    if (flushed > 0) {
                        _statusBanner.value = "Synced $flushed offline vocabulary word(s) to cloud."
                    }
                }
            }
        }
        refreshDailyWord()
    }

    private fun handleStreamError(name: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error on $name: ${rootError.message}", rootError)
        _statusBanner.value = rootError.localizedMessage ?: "Unable to sync $name."
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun refreshDailyWord() {
        viewModelScope.launch {
            _dailyWordState.value = DailyWordUiState.Loading
            dictionaryRepository.getDailyWord()
                .onSuccess { entry -> _dailyWordState.value = DailyWordUiState.Success(entry) }
                .onFailure { err ->
                    _dailyWordState.value = DailyWordUiState.Error(
                        err.localizedMessage ?: "Failed to load daily word."
                    )
                }
        }
    }

    fun importDocument(uri: Uri, onImportedBook: (String) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            bookRepository.importDocument(uri)
                .onSuccess { book ->
                    _statusBanner.value = "Imported \"${book.title}\" (${book.pages.size} pages)."
                    onImportedBook(book.id)
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to import file."
                }
            _isImporting.value = false
        }
    }

    fun importPastedText(title: String, rawText: String, onImportedBook: (String) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            bookRepository.importPastedText(title, rawText)
                .onSuccess { book ->
                    _statusBanner.value = "Saved \"${book.title}\" to your library."
                    onImportedBook(book.id)
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to save text."
                }
            _isImporting.value = false
        }
    }

    fun importOnlineArticle(url: String, onImportedBook: (String) -> Unit) {
        viewModelScope.launch {
            _isImporting.value = true
            bookRepository.importOnlineArticle(url)
                .onSuccess { book ->
                    _statusBanner.value = "Loaded article \"${book.title}\"."
                    onImportedBook(book.id)
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to fetch article."
                }
            _isImporting.value = false
        }
    }

    fun deleteLocalBook(bookId: String) {
        viewModelScope.launch {
            bookRepository.deleteLocalBook(bookId)
            _statusBanner.value = "Removed book from local library."
        }
    }

    fun updateLanguagePreference(language: PreferredLanguage) {
        viewModelScope.launch {
            prefsDataStore.setPreferredLanguage(language)
            syncRepository.updateLanguagePreference(currentUserId, language)
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Saved locally; cloud sync pending."
                }
        }
    }

    fun updateDailyGoal(goal: Long) {
        viewModelScope.launch {
            syncRepository.updateDailyGoal(currentUserId, goal)
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to update daily goal."
                }
        }
    }

    fun updateFontSize(sizeSp: Float) {
        viewModelScope.launch { prefsDataStore.setFontSize(sizeSp) }
    }

    fun toggleDarkReader(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setDarkReaderMode(enabled) }
    }

    fun toggleSerifFont(enabled: Boolean) {
        viewModelScope.launch { prefsDataStore.setSerifFont(enabled) }
    }

    fun createVocabList(name: String, description: String) {
        viewModelScope.launch {
            syncRepository.createVocabList(currentUserId, name, description)
                .onSuccess { _statusBanner.value = "Created list \"$name\"." }
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Could not create list." }
        }
    }

    fun deleteVocabList(listId: String) {
        viewModelScope.launch {
            syncRepository.deleteVocabList(currentUserId, listId)
        }
    }

    fun moveWordToList(wordId: String, listName: String) {
        viewModelScope.launch {
            syncRepository.moveWordToList(currentUserId, wordId, listName)
        }
    }

    fun deleteSavedWord(wordId: String) {
        viewModelScope.launch {
            syncRepository.deleteSavedWord(currentUserId, wordId)
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val count = syncRepository.flushPendingVocab(currentUserId)
            _statusBanner.value = if (count > 0) {
                "Synced $count pending word(s) to cloud."
            } else {
                "All vocabulary and progress are up to date."
            }
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}
