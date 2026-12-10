package com.advaitagranthaah.reader.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.advaitagranthaah.reader.model.VerseEntry

/**
 * The text as a search sees it. The corpus keeps the traditional space before
 * a daṇḍa as a non-breaking space so a line cannot begin with one; for matching
 * and highlighting that is just a space, and both sides are normalised so the
 * offsets stay where they were (one character for one).
 */
internal fun searchable(text: String): String = text.replace('\u00A0', ' ')

fun highlightQueryText(
    text: String,
    query: String,
    // Bright yellow on dark ink: the one mark that reads in all four
    // modes and cannot be mistaken for the page's accent.
    highlightBg: Color = Color(0xFFFFEB3B),
    highlightFg: Color = Color(0xFF1A120B)
): AnnotatedString {
    val q = searchable(query.trim())
    val hay = searchable(text)
    if (q.isEmpty() || hay.isEmpty()) return AnnotatedString(text)

    return buildAnnotatedString {
        append(text)
        var startIndex = 0
        while (startIndex < hay.length) {
            val matchIndex = hay.indexOf(q, startIndex = startIndex, ignoreCase = true)
            if (matchIndex < 0) break
            addStyle(
                style = SpanStyle(
                    background = highlightBg,
                    color = highlightFg,
                    fontWeight = FontWeight.Bold
                ),
                start = matchIndex,
                end = matchIndex + q.length
            )
            startIndex = matchIndex + q.length
        }
    }
}

fun extractMatchSnippet(entry: VerseEntry, rawQuery: String, radius: Int = 70): String {
    val q = searchable(rawQuery.trim())
    val candidates = buildList {
        add(entry.moola)
        add(entry.bhashya)
        add(entry.teeka)
        addAll(entry.teekas.values)
    }
    if (q.isNotEmpty()) {
        for (field in candidates) {
            val idx = searchable(field).indexOf(q, ignoreCase = true)
            if (idx >= 0) {
                val start = maxOf(0, idx - radius)
                val end = minOf(field.length, idx + q.length + radius)
                val prefix = if (start > 0) "…" else ""
                val suffix = if (end < field.length) "…" else ""
                return prefix + field.substring(start, end).replace('\n', ' ') + suffix
            }
        }
    }
    return entry.moola.ifBlank { entry.bhashya }.take(140).replace('\n', ' ')
}

/**
 * Which layer of a verse a query matched, as the pair the caller shows: a hit
 * that matched a teeka reads differently from one that matched the moola, and
 * the reader should know before opening the book.
 */
fun matchLayer(entry: VerseEntry, rawQuery: String): Pair<String, String>? {
    val q = searchable(rawQuery.trim())
    if (q.isEmpty()) return null
    fun has(text: String) = searchable(text).contains(q, ignoreCase = true)
    return when {
        has(entry.moola) -> "मूलम्" to "moola"
        has(entry.bhashya) -> "भाष्यम्" to "bhashya"
        entry.teekas.values.any { has(it) } || has(entry.teeka) -> "टीका" to "teeka"
        has(entry.heading) -> "शीर्षकम्" to "heading"
        has(entry.adhikarana) -> "अधिकरणम्" to "adhikarana"
        else -> null
    }
}
