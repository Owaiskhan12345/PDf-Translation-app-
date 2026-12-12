package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PreferredLanguage
import com.example.data.model.VocabList
import com.example.data.model.WordLookupResult
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.WordLookupUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordTranslationSheet(
    state: WordLookupUiState,
    preferredLanguage: PreferredLanguage,
    savedNormalizedWords: Set<String>,
    vocabLists: List<VocabList>,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onSpeak: (String) -> Unit,
    onSaveWord: (WordLookupResult, String) -> Unit,
    onTapRelatedWord: (String) -> Unit
) {
    if (state is WordLookupUiState.Hidden) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        when (state) {
            is WordLookupUiState.Hidden -> Unit

            is WordLookupUiState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Translating \"${state.word}\"…",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (state.sentence.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Analyzing sentence context",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            is WordLookupUiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = state.word,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = onDismiss) {
                            Text("Close")
                        }
                        Button(onClick = onRetry) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Try Again")
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            is WordLookupUiState.Success -> {
                val res = state.result
                val isAlreadySaved = savedNormalizedWords.contains(res.normalizedWord)
                val availableLists = remember(vocabLists) {
                    val names = vocabLists.map { it.name }.ifEmpty { listOf("General") }
                    if ("General" in names) names else listOf("General") + names
                }
                var selectedListName by remember(res.normalizedWord) {
                    mutableStateOf(availableLists.firstOrNull() ?: "General")
                }
                var showListMenu by remember { mutableStateOf(false) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp)
                ) {
                    // Header row: Word, phonetic, POS, Speak, Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = res.word,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                if (res.partOfSpeech.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = res.partOfSpeech,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (res.phonetic.isNotBlank()) {
                                    Text(
                                        text = "/${res.phonetic}/",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (res.fromCache) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.OfflineBolt,
                                            contentDescription = "Cached",
                                            modifier = Modifier.size(14.dp),
                                            tint = SkyAccent
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = "Cached",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SkyAccent
                                        )
                                    }
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalIconButton(
                                onClick = { onSpeak(res.word) },
                                modifier = Modifier.testTag("speak_word_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "Listen to pronunciation"
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close translation sheet"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Translations Section (Urdu / Pashto / Both)
                    if (preferredLanguage == PreferredLanguage.BOTH || preferredLanguage == PreferredLanguage.URDU) {
                        BilingualMeaningCard(
                            languageLabel = "Urdu • اردو",
                            meaning = res.urduMeaning,
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    if (preferredLanguage == PreferredLanguage.BOTH || preferredLanguage == PreferredLanguage.PASHTO) {
                        BilingualMeaningCard(
                            languageLabel = "Pashto • پښتو",
                            meaning = res.pashtoMeaning,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Simple English Definition
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "English Meaning",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = res.englishDefinition,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            if (res.contextualExplanation.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "In this context: ${res.contextualExplanation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontStyle = FontStyle.Italic
                                )
                            }
                        }
                    }

                    // Example Sentence with Urdu & Pashto
                    if (res.exampleSentence.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = CardDefaults.outlinedCardBorder(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Example Sentence",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    IconButton(
                                        onClick = { onSpeak(res.exampleSentence) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.VolumeUp,
                                            contentDescription = "Listen to example sentence",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Text(
                                    text = res.exampleSentence,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                if ((preferredLanguage == PreferredLanguage.BOTH || preferredLanguage == PreferredLanguage.URDU) &&
                                    res.exampleUrdu.isNotBlank()
                                ) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    RtlTranslationLine(label = "Urdu:", text = res.exampleUrdu)
                                }
                                if ((preferredLanguage == PreferredLanguage.BOTH || preferredLanguage == PreferredLanguage.PASHTO) &&
                                    res.examplePashto.isNotBlank()
                                ) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    RtlTranslationLine(label = "Pashto:", text = res.examplePashto)
                                }
                            }
                        }
                    }

                    // Other contextual meanings (e.g., bank = river side vs financial institution)
                    if (res.otherMeanings.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Other Meanings by Context",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        res.otherMeanings.forEach { alt ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${alt.sense} (${alt.partOfSpeech})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = alt.englishMeaning,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if ((preferredLanguage == PreferredLanguage.BOTH || preferredLanguage == PreferredLanguage.URDU) &&
                                        alt.urduMeaning.isNotBlank()
                                    ) {
                                        RtlTranslationLine(label = "Urdu:", text = alt.urduMeaning)
                                    }
                                    if ((preferredLanguage == PreferredLanguage.BOTH || preferredLanguage == PreferredLanguage.PASHTO) &&
                                        alt.pashtoMeaning.isNotBlank()
                                    ) {
                                        RtlTranslationLine(label = "Pashto:", text = alt.pashtoMeaning)
                                    }
                                }
                            }
                        }
                    }

                    // Synonyms & Antonyms
                    if (res.synonyms.isNotEmpty() || res.antonyms.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        if (res.synonyms.isNotEmpty()) {
                            Text(
                                text = "Synonyms",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                res.synonyms.forEach { syn ->
                                    AssistChip(
                                        onClick = { onTapRelatedWord(syn) },
                                        label = { Text(syn, style = MaterialTheme.typography.labelMedium) }
                                    )
                                }
                            }
                        }
                        if (res.antonyms.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Antonyms",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                res.antonyms.forEach { ant ->
                                    AssistChip(
                                        onClick = { onTapRelatedWord(ant) },
                                        label = { Text(ant, style = MaterialTheme.typography.labelMedium) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(14.dp))

                    // Save to Personal Vocabulary List bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box {
                            OutlinedButton(onClick = { showListMenu = true }) {
                                Text(selectedListName)
                            }
                            DropdownMenu(
                                expanded = showListMenu,
                                onDismissRequest = { showListMenu = false }
                            ) {
                                availableLists.forEach { listName ->
                                    DropdownMenuItem(
                                        text = { Text(listName) },
                                        onClick = {
                                            selectedListName = listName
                                            showListMenu = false
                                        },
                                        trailingIcon = {
                                            if (listName == selectedListName) {
                                                Icon(Icons.Rounded.Check, contentDescription = null)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { onSaveWord(res, selectedListName) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_word_to_vocab_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isAlreadySaved) SuccessGreen else MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = if (isAlreadySaved) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isAlreadySaved) "Update in $selectedListName" else "Save Word")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BilingualMeaningCard(
    languageLabel: String,
    meaning: String,
    containerColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = languageLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = meaning.ifBlank { "—" },
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 30.sp),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

@Composable
private fun RtlTranslationLine(label: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, end = 8.dp)
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Start
            )
        }
    }
}
