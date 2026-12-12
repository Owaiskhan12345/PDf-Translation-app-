package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.NetworkMonitor
import com.example.core.PronunciationSpeaker
import com.example.data.books.DocumentImporter
import com.example.data.local.AppDatabase
import com.example.data.local.ReaderPreferencesDataStore
import com.example.data.repository.BookLibraryRepository
import com.example.data.repository.FirestoreSyncRepository
import com.example.data.repository.SmartDictionaryRepository
import com.example.ui.components.OnlineArticleDialog
import com.example.ui.components.PasteTextDialog
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PracticeScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.VocabularyScreen
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.PracticeViewModel
import com.example.ui.viewmodel.ReaderViewModel
import com.google.firebase.firestore.FirebaseFirestore

private data class TopTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_TABS = listOf(
    TopTab("home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    TopTab("library", R.string.nav_library, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    TopTab("vocabulary", R.string.nav_vocabulary, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder),
    TopTab("practice", R.string.nav_practice, Icons.Rounded.School, Icons.Outlined.School),
    TopTab("profile", R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person)
)

@Composable
fun SmartReaderApp(
    currentUserId: String,
    speaker: PronunciationSpeaker,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val deps = remember(currentUserId, appContext) {
        val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
        val roomDb = AppDatabase.getInstance(appContext)
        val networkMonitor = NetworkMonitor(appContext)
        val prefsStore = ReaderPreferencesDataStore(appContext)
        val syncRepo = FirestoreSyncRepository(db, roomDb.pendingVocabDao(), networkMonitor)
        val bookRepo = BookLibraryRepository(roomDb.localBookDao(), DocumentImporter(appContext))
        val dictRepo = SmartDictionaryRepository(
            roomDb.translationCacheDao(),
            roomDb.dailyWordDao(),
            networkMonitor
        )
        AppGraph(syncRepo, bookRepo, dictRepo, prefsStore, networkMonitor)
    }

    val mainViewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                MainViewModel(
                    currentUserId = currentUserId,
                    syncRepository = deps.syncRepo,
                    bookRepository = deps.bookRepo,
                    dictionaryRepository = deps.dictRepo,
                    prefsDataStore = deps.prefsStore,
                    networkMonitor = deps.networkMonitor,
                    speaker = speaker
                )
            }
        }
    )

    val practiceViewModel: PracticeViewModel = viewModel(
        key = "${currentUserId}_practice",
        factory = viewModelFactory {
            initializer {
                PracticeViewModel(
                    currentUserId = currentUserId,
                    dictionaryRepository = deps.dictRepo,
                    syncRepository = deps.syncRepo,
                    speaker = speaker
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val isReaderScreen = currentRoute.startsWith("reader/")

    val userProfile by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val books by mainViewModel.books.collectAsStateWithLifecycle()
    val progressList by mainViewModel.readingProgressList.collectAsStateWithLifecycle()
    val savedWords by mainViewModel.savedVocabulary.collectAsStateWithLifecycle()
    val vocabLists by mainViewModel.vocabLists.collectAsStateWithLifecycle()
    val recentLookups by mainViewModel.recentLookups.collectAsStateWithLifecycle()
    val dailyWordState by mainViewModel.dailyWordState.collectAsStateWithLifecycle()
    val readerPrefs by mainViewModel.readerPreferences.collectAsStateWithLifecycle()
    val isOnline by mainViewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by mainViewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isImporting by mainViewModel.isImporting.collectAsStateWithLifecycle()
    val statusBanner by mainViewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showPasteDialog by remember { mutableStateOf(false) }
    var showArticleDialog by remember { mutableStateOf(false) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            mainViewModel.importDocument(uri) { importedBookId ->
                navController.navigate("reader/$importedBookId")
            }
        }
    }

    val launchDocumentPicker = {
        openDocumentLauncher.launch(
            arrayOf(
                "application/pdf",
                "application/epub+zip",
                "text/plain",
                "application/octet-stream"
            )
        )
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearStatusBanner()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp && !isReaderScreen

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail && !isReaderScreen) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = "home",
                    modifier = Modifier.weight(1f)
                ) {
                    composable("home") {
                        HomeDashboardScreen(
                            userProfile = userProfile,
                            books = books,
                            readingProgressList = progressList,
                            recentLookups = recentLookups,
                            savedWordsCount = savedWords.size,
                            dailyWordState = dailyWordState,
                            preferredLanguage = readerPrefs.preferredLanguage,
                            onOpenBook = { bookId -> navController.navigate("reader/$bookId") },
                            onNavigateLibrary = { navController.navigate("library") },
                            onNavigateVocab = { navController.navigate("vocabulary") },
                            onNavigatePractice = { navController.navigate("practice") },
                            onUploadPdfClick = launchDocumentPicker,
                            onPasteTextClick = { showPasteDialog = true },
                            onOnlineArticleClick = { showArticleDialog = true },
                            onSpeakWord = { speaker.speak(it) },
                            onRefreshDailyWord = { mainViewModel.refreshDailyWord() }
                        )
                    }

                    composable("library") {
                        LibraryScreen(
                            books = books,
                            readingProgressList = progressList,
                            isImporting = isImporting,
                            onOpenBook = { bookId -> navController.navigate("reader/$bookId") },
                            onUploadDocumentClick = launchDocumentPicker,
                            onPasteTextClick = { showPasteDialog = true },
                            onOnlineArticleClick = { showArticleDialog = true },
                            onDeleteLocalBook = { mainViewModel.deleteLocalBook(it) }
                        )
                    }

                    composable("vocabulary") {
                        VocabularyScreen(
                            savedWords = savedWords,
                            vocabLists = vocabLists,
                            pendingSyncCount = pendingSyncCount,
                            preferredLanguage = readerPrefs.preferredLanguage,
                            onSpeakWord = { speaker.speak(it) },
                            onCreateList = { name, desc -> mainViewModel.createVocabList(name, desc) },
                            onDeleteWord = { mainViewModel.deleteSavedWord(it) },
                            onMoveWordToList = { wordId, listName ->
                                mainViewModel.moveWordToList(wordId, listName)
                            },
                            onSyncNow = { mainViewModel.syncNow() }
                        )
                    }

                    composable("practice") {
                        PracticeScreen(
                            viewModel = practiceViewModel,
                            userProfile = userProfile,
                            savedWords = savedWords,
                            preferredLanguage = readerPrefs.preferredLanguage
                        )
                    }

                    composable("profile") {
                        ProfileSettingsScreen(
                            userProfile = userProfile,
                            readerPreferences = readerPrefs,
                            isOnline = isOnline,
                            pendingSyncCount = pendingSyncCount,
                            onSelectLanguage = { mainViewModel.updateLanguagePreference(it) },
                            onUpdateDailyGoal = { mainViewModel.updateDailyGoal(it) },
                            onFontSizeChange = { mainViewModel.updateFontSize(it) },
                            onToggleDarkReader = { mainViewModel.toggleDarkReader(it) },
                            onToggleSerifFont = { mainViewModel.toggleSerifFont(it) },
                            onSyncNow = { mainViewModel.syncNow() },
                            onSignedOut = onSignedOut
                        )
                    }

                    composable(
                        route = "reader/{bookId}",
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType })
                    ) { entry ->
                        val bookId = entry.arguments?.getString("bookId").orEmpty()
                        val readerViewModel: ReaderViewModel = viewModel(
                            key = "${currentUserId}_$bookId",
                            factory = viewModelFactory {
                                initializer {
                                    ReaderViewModel(
                                        currentUserId = currentUserId,
                                        bookId = bookId,
                                        bookRepository = deps.bookRepo,
                                        dictionaryRepository = deps.dictRepo,
                                        syncRepository = deps.syncRepo,
                                        prefsDataStore = deps.prefsStore,
                                        speaker = speaker
                                    )
                                }
                            }
                        )
                        ReaderScreen(
                            viewModel = readerViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    if (showPasteDialog) {
        PasteTextDialog(
            onDismiss = { showPasteDialog = false },
            onConfirm = { title, content ->
                showPasteDialog = false
                mainViewModel.importPastedText(title, content) { bookId ->
                    navController.navigate("reader/$bookId")
                }
            }
        )
    }

    if (showArticleDialog) {
        OnlineArticleDialog(
            onDismiss = { showArticleDialog = false },
            onConfirm = { url ->
                showArticleDialog = false
                mainViewModel.importOnlineArticle(url) { bookId ->
                    navController.navigate("reader/$bookId")
                }
            }
        )
    }
}

private data class AppGraph(
    val syncRepo: FirestoreSyncRepository,
    val bookRepo: BookLibraryRepository,
    val dictRepo: SmartDictionaryRepository,
    val prefsStore: ReaderPreferencesDataStore,
    val networkMonitor: NetworkMonitor
)
