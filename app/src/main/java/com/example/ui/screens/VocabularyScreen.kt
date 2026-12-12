package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.PreferredLanguage
import com.example.data.model.SavedWord
import com.example.data.model.VocabList
import com.example.ui.components.CreateVocabListDialog
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SuccessGreen

@Composable
fun VocabularyScreen(
    savedWords: List<SavedWord>,
    vocabLists: List<VocabList>,
    pendingSyncCount: Int,
    preferredLanguage: PreferredLanguage,
    onSpeakWord: (String) -> Unit,
    onCreateList: (name: String, description: String) -> Unit,
    onDeleteWord: (wordId: String) -> Unit,
    onMoveWordToList: (wordId: String, listName: String) -> Unit,
    onSyncNow: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedListFilter by remember { mutableStateOf<String?>(null) }
    var expandedWordId by remember { mutableStateOf<String?>(null) }
    var showCreateListDialog by remember { mutableStateOf(false) }

    val listNames = remember(vocabLists, savedWords) {
        val fromLists = vocabLists.map { it.name }
        val fromWords = savedWords.map { it.listName }
        (listOf("General") + fromLists + fromWords).distinct()
    }

    val filteredWords = remember(savedWords, searchQuery, selectedListFilter) {
        savedWords.filter { word ->
            val matchesList = selectedListFilter == null || word.listName.equals(selectedListFilter, ignoreCase = true)
            val matchesSearch = searchQuery.isBlank() ||
                word.word.contains(searchQuery, ignoreCase = true) ||
                word.urduMeaning.contains(searchQuery, ignoreCase = true) ||
                word.pashtoMeaning.contains(searchQuery, ignoreCase = true) ||
                word.englishDefinition.contains(searchQuery, ignoreCase = true)
            matchesList && matchesSearch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "My Vocabulary",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${savedWords.size} saved words across ${listNames.size} list(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = { showCreateListDialog = true },
                    modifier = Modifier.testTag("create_vocab_list_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New List")
                }
            }

            if (pendingSyncCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSyncNow() }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = SkyAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "$pendingSyncCount word(s) saved offline. Tap to sync to cloud.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search English, Urdu, or Pashto…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedListFilter == null,
                        onClick = { selectedListFilter = null },
                        label = { Text("All (${savedWords.size})") }
                    )
                }
                items(listNames) { name ->
                    val count = savedWords.count { it.listName.equals(name, ignoreCase = true) }
                    FilterChip(
                        selected = selectedListFilter.equals(name, ignoreCase = true),
                        onClick = {
                            selectedListFilter = if (selectedListFilter.equals(name, ignoreCase = true)) null else name
                        },
                        label = { Text("$name ($count)") }
                    )
                }
            }
        }

        if (filteredWords.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                            tint = SkyAccent
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (savedWords.isEmpty()) "No saved words yet" else "No matching words",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tap any word while reading a book or PDF and press Save Word to build your personal dictionary.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredWords, key = { it.id }) { word ->
                val isExpanded = expandedWordId == word.id
                var showMoveMenu by remember { mutableStateOf(false) }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            expandedWordId = if (isExpanded) null else word.id
                        }
                        .testTag("vocab_word_card_${word.normalizedWord}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = word.word,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (word.partOfSpeech.isNotBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = word.partOfSpeech,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = word.listName,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (word.phonetic.isNotBlank()) {
                                    Text(
                                        text = "/${word.phonetic}/",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            IconButton(onClick = { onSpeakWord(word.word) }) {
                                Icon(Icons.Rounded.VolumeUp, contentDescription = "Listen", tint = SkyAccent)
                            }
                            IconButton(onClick = { expandedWordId = if (isExpanded) null else word.id }) {
                                Icon(
                                    if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Expand word details"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (preferredLanguage != PreferredLanguage.PASHTO && word.urduMeaning.isNotBlank()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = "اردو: ${word.urduMeaning}",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        if (preferredLanguage != PreferredLanguage.URDU && word.pashtoMeaning.isNotBlank()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = "پښتو: ${word.pashtoMeaning}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Text(
                                    text = word.englishDefinition,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (word.exampleSentence.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Example: \"${word.exampleSentence}\"",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Mastery ${word.masteryLevel}/5 • Reviewed ${word.reviewCount}x",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }

                                    Row {
                                        Box {
                                            IconButton(onClick = { showMoveMenu = true }) {
                                                Icon(
                                                    Icons.Rounded.DriveFileMove,
                                                    contentDescription = "Move to list"
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showMoveMenu,
                                                onDismissRequest = { showMoveMenu = false }
                                            ) {
                                                listNames.forEach { targetList ->
                                                    DropdownMenuItem(
                                                        text = { Text("Move to $targetList") },
                                                        onClick = {
                                                            onMoveWordToList(word.id, targetList)
                                                            showMoveMenu = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(onClick = { onDeleteWord(word.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete word",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateListDialog) {
        CreateVocabListDialog(
            onDismiss = { showCreateListDialog = false },
            onConfirm = { name, desc ->
                onCreateList(name, desc)
                showCreateListDialog = false
            }
        )
    }
}
