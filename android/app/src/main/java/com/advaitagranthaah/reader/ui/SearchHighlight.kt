package com.advaitagranthaah.reader.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.advaitagranthaah.reader.model.VerseEntry

fun highlightQueryText(
    text: String,
    query: String,
    highlightBg: Color = Color(0xFFFFD54F),
    highlightFg: Color = Color(0xFF1A120B)
): AnnotatedString {
    val q = query.trim()
    if (q.isEmpty() || text.isEmpty()) return AnnotatedString(text)

    return buildAnnotatedString {
        append(text)
        var startIndex = 0
        while (startIndex < text.length) {
            val matchIndex = text.indexOf(q, startIndex = startIndex, ignoreCase = true)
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
    val q = rawQuery.trim()
    val candidates = buildList {
        add(entry.moola)
        add(entry.bhashya)
        add(entry.teeka)
        addAll(entry.teekas.values)
    }
    if (q.isNotEmpty()) {
        for (field in candidates) {
            val idx = field.indexOf(q, ignoreCase = true)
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
