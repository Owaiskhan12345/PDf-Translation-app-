package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PracticeMode
import com.example.data.model.PreferredLanguage
import com.example.data.model.SavedWord
import com.example.data.model.UserProfile
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SuccessContainerLight
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.PracticeViewModel
import com.example.ui.viewmodel.QuizSessionUiState

@Composable
fun PracticeScreen(
    viewModel: PracticeViewModel,
    userProfile: UserProfile?,
    savedWords: List<SavedWord>,
    preferredLanguage: PreferredLanguage
) {
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()
    val flashcardIndex by viewModel.flashcardIndex.collectAsStateWithLifecycle()
    val isFlashcardFlipped by viewModel.isFlashcardFlipped.collectAsStateWithLifecycle()
    var showFlashcards by remember { mutableStateOf(false) }

    if (showFlashcards) {
        FlashcardRevisionView(
            savedWords = savedWords,
            currentIndex = flashcardIndex,
            isFlipped = isFlashcardFlipped,
            preferredLanguage = preferredLanguage,
            onFlip = { viewModel.flipFlashcard() },
            onSpeak = { viewModel.speaker.speak(it) },
            onMark = { word, knewIt ->
                viewModel.markFlashcardReviewed(word, knewIt, savedWords.size)
            },
            onExit = { showFlashcards = false }
        )
        return
    }

    when (val state = quizState) {
        is QuizSessionUiState.Idle -> {
            PracticeHubView(
                userProfile = userProfile,
                savedWords = savedWords,
                onStartFlashcards = {
                    viewModel.startQuiz(PracticeMode.FLASHCARDS, savedWords)
                    showFlashcards = true
                },
                onStartQuiz = { mode ->
                    viewModel.startQuiz(mode, savedWords)
                }
            )
        }

        is QuizSessionUiState.Loading -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = SkyAccent)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Creating personalized English practice questions…",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
        }

        is QuizSessionUiState.Error -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { viewModel.resetQuiz() }) {
                    Text("Back to Practice Hub")
                }
            }
        }

        is QuizSessionUiState.Active -> {
            val question = state.questions[state.currentIndex]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.mode.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Question ${state.currentIndex + 1}/${state.questions.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SkyAccent
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (state.currentIndex + 1).toFloat() / state.questions.size.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(6.dp)),
                    color = SkyAccent
                )
                Spacer(modifier = Modifier.height(20.dp))

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        if (question.subtitle.isNotBlank()) {
                            Text(
                                text = question.subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = SkyAccent
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = question.prompt,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (question.targetWord.isNotBlank()) {
                                FilledTonalIconButton(onClick = { viewModel.speaker.speak(question.targetWord) }) {
                                    Icon(Icons.Rounded.VolumeUp, contentDescription = "Listen")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                question.options.forEachIndexed { idx, optionText ->
                    val selected = state.selectedOptionIndex
                    val isSelected = selected == idx
                    val isCorrect = idx == question.correctIndex
                    val containerColor = when {
                        selected == null -> MaterialTheme.colorScheme.surface
                        isCorrect -> SuccessContainerLight
                        isSelected && !isCorrect -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val borderColor = when {
                        selected == null -> MaterialTheme.colorScheme.outline
                        isCorrect -> SuccessGreen
                        isSelected && !isCorrect -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.outline
                    }

                    Surface(
                        color = containerColor,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .clickable(enabled = selected == null) {
                                viewModel.selectAnswer(idx)
                            }
                            .testTag("quiz_option_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = optionText,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected != null && isCorrect) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SuccessGreen)
                            } else if (selected != null && isSelected && !isCorrect) {
                                Icon(Icons.Rounded.Close, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (state.selectedOptionIndex != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    if (question.explanation.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = question.explanation,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = { viewModel.nextQuestion() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("quiz_next_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            if (state.currentIndex + 1 >= state.questions.size) "Finish Quiz" else "Next Question"
                        )
                    }
                }
            }
        }

        is QuizSessionUiState.Completed -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Rounded.School,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = SkyAccent
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Practice Complete!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "You scored ${state.score} out of ${state.total} in ${state.mode.title}.",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { viewModel.resetQuiz() }) {
                        Text("Practice Hub")
                    }
                    Button(onClick = { viewModel.startQuiz(state.mode, savedWords) }) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play Again")
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeHubView(
    userProfile: UserProfile?,
    savedWords: List<SavedWord>,
    onStartFlashcards: () -> Unit,
    onStartQuiz: (PracticeMode) -> Unit
) {
    val dailyGoal = (userProfile?.dailyWordGoal ?: 10L).coerceAtLeast(1L)
    val learnedToday = userProfile?.wordsLearnedToday ?: 0L
    val goalProgress = (learnedToday.toFloat() / dailyGoal.toFloat()).coerceIn(0f, 1f)
    val masteredCount = savedWords.count { it.masteryLevel >= 4L }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Learning & Practice",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Master your English, Urdu, and Pashto vocabulary with daily goals and interactive exercises.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Daily Goal & Progress Report Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = NavyDeep),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "DAILY LEARNING REPORT",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$learnedToday of $dailyGoal words practiced today",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { goalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = SkyAccent
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Saved: ${savedWords.size} • Mastered: $masteredCount • Streak: ${userProfile?.streakDays ?: 1} day(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        item {
            PracticeModeCard(
                icon = Icons.Rounded.Flip,
                title = PracticeMode.FLASHCARDS.title,
                subtitle = "${PracticeMode.FLASHCARDS.subtitle} (${savedWords.size} words)",
                onClick = onStartFlashcards,
                testTag = "practice_flashcards_card"
            )
        }
        item {
            PracticeModeCard(
                icon = Icons.Rounded.Quiz,
                title = PracticeMode.MCQ.title,
                subtitle = PracticeMode.MCQ.subtitle,
                onClick = { onStartQuiz(PracticeMode.MCQ) },
                testTag = "practice_mcq_card"
            )
        }
        item {
            PracticeModeCard(
                icon = Icons.Rounded.EditNote,
                title = PracticeMode.FILL_BLANK.title,
                subtitle = PracticeMode.FILL_BLANK.subtitle,
                onClick = { onStartQuiz(PracticeMode.FILL_BLANK) },
                testTag = "practice_fill_blank_card"
            )
        }
        item {
            PracticeModeCard(
                icon = Icons.Rounded.Translate,
                title = PracticeMode.EN_TO_URDU.title,
                subtitle = PracticeMode.EN_TO_URDU.subtitle,
                onClick = { onStartQuiz(PracticeMode.EN_TO_URDU) },
                testTag = "practice_urdu_card"
            )
        }
        item {
            PracticeModeCard(
                icon = Icons.Rounded.AutoAwesome,
                title = PracticeMode.EN_TO_PASHTO.title,
                subtitle = PracticeMode.EN_TO_PASHTO.subtitle,
                onClick = { onStartQuiz(PracticeMode.EN_TO_PASHTO) },
                testTag = "practice_pashto_card"
            )
        }
    }
}

@Composable
private fun PracticeModeCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SkyAccent,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = onClick) {
                Text("Start")
            }
        }
    }
}

@Composable
private fun FlashcardRevisionView(
    savedWords: List<SavedWord>,
    currentIndex: Int,
    isFlipped: Boolean,
    preferredLanguage: PreferredLanguage,
    onFlip: () -> Unit,
    onSpeak: (String) -> Unit,
    onMark: (SavedWord, Boolean) -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Flashcard Revision",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = onExit) {
                Text("Done")
            }
        }

        if (savedWords.isEmpty()) {
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "Save words while reading books to practice them here as flashcards!",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.weight(1f))
            return
        }

        val word = savedWords[currentIndex % savedWords.size]
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Card ${(currentIndex % savedWords.size) + 1} of ${savedWords.size}",
            style = MaterialTheme.typography.labelLarge,
            color = SkyAccent
        )
        Spacer(modifier = Modifier.height(20.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable { onFlip() },
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = word.word,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                if (word.phonetic.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "/${word.phonetic}/ • ${word.partOfSpeech}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                FilledTonalIconButton(onClick = { onSpeak(word.word) }) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "Listen")
                }

                Spacer(modifier = Modifier.height(24.dp))
                if (!isFlipped) {
                    Text(
                        text = "Tap card to reveal Urdu & Pashto meanings",
                        style = MaterialTheme.typography.labelLarge,
                        color = SkyAccent
                    )
                } else {
                    if (preferredLanguage != PreferredLanguage.PASHTO && word.urduMeaning.isNotBlank()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = "اردو: ${word.urduMeaning}",
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    if (preferredLanguage != PreferredLanguage.URDU && word.pashtoMeaning.isNotBlank()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = "پښتو: ${word.pashtoMeaning}",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    Text(
                        text = word.englishDefinition,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { onMark(word, false) },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Review Again")
            }
            Button(
                onClick = { onMark(word, true) },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
            ) {
                Text("I Know This")
            }
        }
    }
}
