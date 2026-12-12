package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.InteractiveBookText
import com.example.ui.components.WordTranslationSheet
import com.example.ui.theme.LoraSerifFamily
import com.example.ui.theme.PaperDarkBg
import com.example.ui.theme.PaperDarkInk
import com.example.ui.theme.PaperDarkSurface
import com.example.ui.theme.PaperLightBg
import com.example.ui.theme.PaperLightInk
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.SkyAccent
import com.example.ui.viewmodel.ReaderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val currentPage by viewModel.currentPage.collectAsStateWithLifecycle()
    val prefs by viewModel.readerPreferences.collectAsStateWithLifecycle()
    val lookupState by viewModel.lookupState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarksForBook.collectAsStateWithLifecycle()
    val highlights by viewModel.highlightsForBook.collectAsStateWithLifecycle()
    val savedWords by viewModel.savedWords.collectAsStateWithLifecycle()
    val vocabLists by viewModel.vocabLists.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedRange by remember(currentPage) { mutableStateOf<IntRange?>(null) }
    var showDisplaySheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var sentenceToHighlight by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    val loadedBook = book
    if (loadedBook == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading book…", style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    val totalPages = loadedBook.pages.size.coerceAtLeast(1)
    val safePageIndex = currentPage.coerceIn(0, totalPages - 1)
    val pageText = loadedBook.pages[safePageIndex]
    val pageHighlights = remember(highlights, safePageIndex) {
        highlights.filter { it.pageIndex.toInt() == safePageIndex }
    }
    val isCurrentBookmarked = remember(bookmarks, safePageIndex) {
        bookmarks.any { it.pageIndex.toInt() == safePageIndex }
    }
    val savedWordSet = remember(savedWords) {
        savedWords.map { it.normalizedWord }.toSet()
    }

    val readerBg = if (prefs.darkReaderMode) PaperDarkBg else PaperLightBg
    val readerBarBg = if (prefs.darkReaderMode) PaperDarkSurface else MaterialTheme.colorScheme.surface
    val readerInk = if (prefs.darkReaderMode) PaperDarkInk else PaperLightInk
    val readerSubtle = if (prefs.darkReaderMode) PaperDarkInk.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
    val activeFontFamily: FontFamily = if (prefs.serifFont) LoraSerifFamily else PlusJakartaSansFamily

    Scaffold(
        containerColor = readerBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                color = readerBarBg,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("reader_back_button")) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = readerInk
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = loadedBook.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = readerInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tap any word to translate • Hold sentence to highlight",
                            style = MaterialTheme.typography.labelSmall,
                            color = readerSubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { viewModel.speaker.speak(pageText) }
                    ) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Read page aloud", tint = SkyAccent)
                    }
                    IconButton(
                        onClick = { viewModel.toggleCurrentPageBookmark() },
                        modifier = Modifier.testTag("reader_bookmark_toggle")
                    ) {
                        Icon(
                            imageVector = if (isCurrentBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Toggle page bookmark",
                            tint = if (isCurrentBookmarked) SkyAccent else readerInk
                        )
                    }
                    IconButton(
                        onClick = { showBookmarksSheet = true },
                        modifier = Modifier.testTag("reader_bookmarks_list_button")
                    ) {
                        Icon(Icons.Rounded.Bookmarks, contentDescription = "Bookmarks & Highlights", tint = readerInk)
                    }
                    IconButton(
                        onClick = { showDisplaySheet = true },
                        modifier = Modifier.testTag("reader_typography_button")
                    ) {
                        Icon(Icons.Rounded.FormatSize, contentDescription = "Reading settings", tint = readerInk)
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = readerBarBg,
                tonalElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = {
                                selectedRange = null
                                viewModel.previousPage()
                            },
                            enabled = safePageIndex > 0,
                            modifier = Modifier.testTag("reader_prev_page")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = null)
                            Text("Prev")
                        }

                        Text(
                            text = "Page ${safePageIndex + 1} / $totalPages",
                            style = MaterialTheme.typography.labelLarge,
                            color = readerInk,
                            fontWeight = FontWeight.SemiBold
                        )

                        Button(
                            onClick = {
                                selectedRange = null
                                viewModel.nextPage()
                            },
                            enabled = safePageIndex < totalPages - 1,
                            modifier = Modifier.testTag("reader_next_page")
                        ) {
                            Text("Next")
                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 20.dp)
            ) {
                InteractiveBookText(
                    pageText = pageText,
                    selectedRange = selectedRange,
                    highlights = pageHighlights,
                    textColor = readerInk,
                    fontSizeSp = prefs.fontSizeSp,
                    fontFamily = activeFontFamily,
                    onWordTap = { extracted ->
                        selectedRange = extracted.startIndex..extracted.endIndex
                        viewModel.onWordTapped(extracted.word, extracted.sentence)
                    },
                    onSentenceLongPress = { sentence ->
                        sentenceToHighlight = sentence
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(36.dp))
            }
        }
    }

    // Word Translation Bottom Sheet
    WordTranslationSheet(
        state = lookupState,
        preferredLanguage = prefs.preferredLanguage,
        savedNormalizedWords = savedWordSet,
        vocabLists = vocabLists,
        onDismiss = {
            selectedRange = null
            viewModel.dismissLookup()
        },
        onRetry = { viewModel.retryLookup() },
        onSpeak = { text -> viewModel.speaker.speak(text) },
        onSaveWord = { result, listName -> viewModel.saveWordToList(result, listName) },
        onTapRelatedWord = { related -> viewModel.onWordTapped(related, "") }
    )

    // Display Settings Sheet (Font Size, Dark/Light Mode, Serif/Sans)
    if (showDisplaySheet) {
        ModalBottomSheet(onDismissRequest = { showDisplaySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Reading Appearance",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Column {
                    Text(
                        text = "Font Size: ${prefs.fontSizeSp.toInt()} sp",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = prefs.fontSizeSp,
                        onValueChange = { viewModel.setFontSize(it) },
                        valueRange = 14f..28f,
                        steps = 6
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (prefs.darkReaderMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Dark Reading Mode", style = MaterialTheme.typography.bodyLarge)
                    }
                    Switch(
                        checked = prefs.darkReaderMode,
                        onCheckedChange = { viewModel.toggleDarkReader(it) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Classic Book Serif Font (Lora)", style = MaterialTheme.typography.bodyLarge)
                    Switch(
                        checked = prefs.serifFont,
                        onCheckedChange = { viewModel.toggleSerifFont(it) }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Bookmarks & Highlights Sheet
    if (showBookmarksSheet) {
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Bookmarks & Highlights",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (bookmarks.isEmpty() && highlights.isEmpty()) {
                        item {
                            Text(
                                text = "Tap the bookmark icon to save a page, or press & hold any sentence to highlight it.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (bookmarks.isNotEmpty()) {
                        item {
                            Text(
                                text = "Bookmarks (${bookmarks.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = SkyAccent
                            )
                        }
                        items(bookmarks, key = { it.id }) { bm ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.goToPage(bm.pageIndex.toInt())
                                        showBookmarksSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = SkyAccent)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Page ${bm.pageIndex + 1}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (bm.excerpt.isNotBlank()) {
                                            Text(
                                                text = bm.excerpt,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (highlights.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Highlights (${highlights.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = SkyAccent
                            )
                        }
                        items(highlights, key = { it.id }) { hl ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.goToPage(hl.pageIndex.toInt())
                                        showBookmarksSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.BorderColor, contentDescription = null, tint = SkyAccent)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Page ${hl.pageIndex + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = hl.selectedText,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { viewModel.removeHighlight(hl.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove highlight")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Highlight Sentence Dialog (triggered on long-press)
    sentenceToHighlight?.let { sentence ->
        var note by remember { mutableStateOf("") }
        var chosenColor by remember { mutableStateOf("#FEF08A") }
        AlertDialog(
            onDismissRequest = { sentenceToHighlight = null },
            title = { Text("Highlight Sentence") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "\"$sentence\"",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        HighlightColorDot("#FEF08A", Color(0xFFFEF08A), chosenColor == "#FEF08A") {
                            chosenColor = "#FEF08A"
                        }
                        HighlightColorDot("#BAE6FD", Color(0xFFBAE6FD), chosenColor == "#BAE6FD") {
                            chosenColor = "#BAE6FD"
                        }
                        HighlightColorDot("#BBF7D0", Color(0xFFBBF7D0), chosenColor == "#BBF7D0") {
                            chosenColor = "#BBF7D0"
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addHighlight(sentence, chosenColor, note)
                        sentenceToHighlight = null
                    }
                ) {
                    Text("Save Highlight")
                }
            },
            dismissButton = {
                TextButton(onClick = { sentenceToHighlight = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HighlightColorDot(
    hex: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (selected) SkyAccent else Color.Transparent)
            .padding(3.dp)
            .clip(CircleShape)
            .background(color)
            .clickable(onClick = onClick)
    )
}
