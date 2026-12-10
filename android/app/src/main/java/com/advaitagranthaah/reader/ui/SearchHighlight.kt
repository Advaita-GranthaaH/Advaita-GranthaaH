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

/**
 * Where a line may break inside a long compound.
 *
 * A Sanskrit compound can be wider than a whole line, and the line breaker then
 * moves it down whole, stranding the short word before it — `विद्या` ends the
 * line, `न` sits alone on the next one, and the rest of the line is empty. A
 * zero-width space between two clusters is invisible and costs the data
 * nothing: the breaker gains somewhere to put the rest of the compound, so the
 * line fills and the word is split where it had to be split anyway.
 *
 * Only words longer than the narrowest line get the marks, so ordinary words
 * are never cut.
 */
private const val BREAKABLE_FROM = 24

internal fun breakableLongWords(text: String): String {
    if (text.length < BREAKABLE_FROM) return text
    val out = StringBuilder(text.length + text.length / 12)
    var i = 0
    while (i < text.length) {
        if (text[i].isWhitespace()) {
            out.append(text[i])
            i++
            continue
        }
        var end = i
        while (end < text.length && !text[end].isWhitespace()) end++
        if (end - i < BREAKABLE_FROM) {
            out.append(text, i, end)
        } else {
            out.append(text[i])
            for (k in i + 1 until end) {
                if (canBreakBefore(text, k)) out.append('\u200B')
                out.append(text[k])
            }
        }
        i = end
    }
    return out.toString()
}

/** A consonant that does not hang off the one before it starts a new cluster. */
private fun canBreakBefore(text: String, index: Int): Boolean {
    val c = text[index]
    if (c < '\u0915' || c > '\u0939' || c == '\u093D') return false
    return when (text[index - 1]) {
        '\u094D', '\u200C', '\u200D' -> false
        else -> true
    }
}

fun highlightQueryText(
    text: String,
    query: String,
    // Bright yellow on dark ink: the one mark that reads in all four
    // modes and cannot be mistaken for the page's accent.
    highlightBg: Color = Color(0xFFFFEB3B),
    highlightFg: Color = Color(0xFF1A120B)
): AnnotatedString {
    val body = breakableLongWords(text)
    val q = searchable(query.trim())
    val hay = searchable(body)
    if (q.isEmpty() || hay.isEmpty()) return AnnotatedString(body)

    return buildAnnotatedString {
        append(body)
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
