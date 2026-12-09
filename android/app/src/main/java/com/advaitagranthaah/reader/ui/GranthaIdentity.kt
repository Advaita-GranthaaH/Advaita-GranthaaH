package com.advaitagranthaah.reader.ui

import androidx.compose.ui.graphics.Color

/**
 * A visual mark per collection, so the forty granthas in a list are told apart
 * before their titles are read. The glyph is a Devanagari syllable, not an
 * icon, because the rest of the interface is Sanskrit-first.
 */
data class GranthaIdentity(
    val accent: Color,
    val glyph: String,
    val labelSa: String,
    val labelEn: String
)

// One distinct syllable per collection: Prasthana and Prakarana both begin
// with प्र, so the glyphs are the syllable that tells them apart at a glance.
private val Prasthana = GranthaIdentity(Color(0xFF8B4513), "प्र", "प्रस्थानत्रयी", "Prasthanatrayi")
private val Prakarana = GranthaIdentity(Color(0xFF6D4C41), "क", "प्रकरणग्रन्थाः", "Prakarana Granthas")
private val Stotra = GranthaIdentity(Color(0xFF9C6B1E), "स्त", "स्तोत्राणि", "Stotras")
private val Shishya = GranthaIdentity(Color(0xFF5D4037), "शि", "शिष्यग्रन्थाः", "Disciple Works")
private val Unknown = GranthaIdentity(Color(0xFF7B3F00), "ग्र", "ग्रन्थाः", "Texts")

fun identityFor(collection: String): GranthaIdentity = when (collection) {
    "prasthana" -> Prasthana
    "prakarana" -> Prakarana
    "stotra" -> Stotra
    "shishya" -> Shishya
    else -> Unknown
}

/** Section label for a catalogue category, used as a list heading. */
fun categoryLabelSa(category: String): String = when (category) {
    "upanishad" -> "उपनिषदः"
    "brahmasutra" -> "ब्रह्मसूत्राणि"
    "gita" -> "भगवद्गीता"
    "shankara" -> "आचार्यशङ्करः"
    "post" -> "इतरे आचार्याः"
    "stotra" -> "स्तोत्राणि"
    "shishya" -> "शिष्यग्रन्थाः"
    else -> "अन्ये"
}

fun categoryLabelEn(category: String): String = when (category) {
    "upanishad" -> "Upanishads"
    "brahmasutra" -> "Brahma Sutras"
    "gita" -> "Bhagavad Gita"
    "shankara" -> "Adi Shankara"
    "post" -> "Other authors"
    "stotra" -> "Stotras"
    "shishya" -> "Disciple works"
    else -> "Other"
}
