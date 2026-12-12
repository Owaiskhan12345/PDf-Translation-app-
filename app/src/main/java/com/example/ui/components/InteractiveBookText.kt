package com.example.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.data.model.HighlightItem
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.SkyHighlight

data class ExtractedWordContext(
    val word: String,
    val sentence: String,
    val startIndex: Int,
    val endIndex: Int
)

@Composable
fun InteractiveBookText(
    pageText: String,
    selectedRange: IntRange?,
    highlights: List<HighlightItem>,
    textColor: Color,
    fontSizeSp: Float,
    fontFamily: FontFamily,
    onWordTap: (ExtractedWordContext) -> Unit,
    onSentenceLongPress: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var layoutResult by remember(pageText) { mutableStateOf<TextLayoutResult?>(null) }

    val annotatedText: AnnotatedString = remember(pageText, selectedRange, highlights, textColor) {
        buildAnnotatedString {
            append(pageText)
            for (hl in highlights) {
                if (hl.selectedText.isNotBlank()) {
                    var searchFrom = 0
                    while (true) {
                        val idx = pageText.indexOf(hl.selectedText, startIndex = searchFrom, ignoreCase = true)
                        if (idx < 0) break
                        val bg = parseHighlightColor(hl.colorHex)
                        addStyle(
                            style = SpanStyle(background = bg, color = NavyDeep),
                            start = idx,
                            end = (idx + hl.selectedText.length).coerceAtMost(pageText.length)
                        )
                        searchFrom = idx + hl.selectedText.length
                    }
                }
            }
            if (selectedRange != null &&
                selectedRange.first >= 0 &&
                selectedRange.last < pageText.length &&
                selectedRange.first <= selectedRange.last
            ) {
                addStyle(
                    style = SpanStyle(
                        background = SkyHighlight,
                        color = NavyDeep,
                        fontWeight = FontWeight.SemiBold
                    ),
                    start = selectedRange.first,
                    end = selectedRange.last + 1
                )
            }
        }
    }

    Text(
        text = annotatedText,
        style = TextStyle(
            color = textColor,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.62f).sp,
            fontFamily = fontFamily
        ),
        onTextLayout = { layoutResult = it },
        modifier = modifier.pointerInput(pageText) {
            detectTapGestures(
                onTap = { tapOffset ->
                    val layout = layoutResult ?: return@detectTapGestures
                    val charOffset = layout.getOffsetForPosition(tapOffset)
                    extractWordAtOffset(pageText, charOffset)?.let(onWordTap)
                },
                onLongPress = { pressOffset ->
                    val layout = layoutResult ?: return@detectTapGestures
                    val charOffset = layout.getOffsetForPosition(pressOffset)
                    val sentence = extractSentenceAtOffset(pageText, charOffset)
                    if (sentence.isNotBlank()) {
                        onSentenceLongPress(sentence)
                    }
                }
            )
        }
    )
}

fun extractWordAtOffset(text: String, rawOffset: Int): ExtractedWordContext? {
    if (text.isEmpty()) return null
    val index = rawOffset.coerceIn(0, text.lastIndex)

    fun isWordChar(c: Char): Boolean = c.isLetter() || c == '\'' || c == '-'

    var pivot = index
    if (!isWordChar(text[pivot])) {
        if (pivot > 0 && isWordChar(text[pivot - 1])) {
            pivot -= 1
        } else if (pivot < text.lastIndex && isWordChar(text[pivot + 1])) {
            pivot += 1
        } else {
            return null
        }
    }

    var start = pivot
    while (start > 0 && isWordChar(text[start - 1])) {
        start--
    }
    var end = pivot
    while (end < text.lastIndex && isWordChar(text[end + 1])) {
        end++
    }

    val rawToken = text.substring(start, end + 1).trim('\'', '-')
    if (rawToken.none { it.isLetter() }) return null

    val sentence = extractSentenceAtOffset(text, pivot)
    return ExtractedWordContext(
        word = rawToken,
        sentence = sentence,
        startIndex = start,
        endIndex = end
    )
}

fun extractSentenceAtOffset(text: String, rawOffset: Int): String {
    if (text.isEmpty()) return ""
    val pos = rawOffset.coerceIn(0, text.lastIndex)
    val delimiters = charArrayOf('.', '!', '?', '\n')

    var start = pos
    while (start > 0 && text[start - 1] !in delimiters) {
        start--
    }
    var end = pos
    while (end < text.lastIndex && text[end] !in delimiters) {
        end++
    }
    return text.substring(start, (end + 1).coerceAtMost(text.length)).trim()
}

private fun parseHighlightColor(hex: String): Color {
    return when (hex.uppercase()) {
        "#BAE6FD" -> Color(0xFFBAE6FD)
        "#BBF7D0" -> Color(0xFFBBF7D0)
        else -> Color(0xFFFEF08A)
    }
}
