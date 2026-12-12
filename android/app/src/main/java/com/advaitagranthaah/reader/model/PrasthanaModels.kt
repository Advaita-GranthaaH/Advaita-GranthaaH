package com.advaitagranthaah.reader.model

data class CatalogItem(
    val id: String,
    val collection: String = "prasthana", // "prasthana", "prakarana", "stotra", "shishya"
    val category: String, // "upanishad", "brahmasutra", "gita", "shankara", "post", "stotra", "shishya"
    val titleSa: String,
    val titleEn: String,
    val authorSa: String = "",
    val teekaNameSa: String,
    val teekaNames: List<String> = emptyList(),
    val chapterCount: Int,
    val file: String,
    val chapterUnitSa: String = "",
    val chapterUnitPluralSa: String = ""
) {
    fun divisionSingular(): String =
        chapterUnitSa.ifBlank { defaultDivisionPair(id, collection).first }

    fun divisionForCount(count: Int = chapterCount): String {
        val (s, p) = if (chapterUnitSa.isNotBlank() && chapterUnitPluralSa.isNotBlank()) {
            chapterUnitSa to chapterUnitPluralSa
        } else {
            defaultDivisionPair(id, collection)
        }
        return if (count == 1) s else p
    }

    fun divisionForCountEn(count: Int = chapterCount): String {
        val (s, p) = englishDivisionTerms(divisionSingular())
        return if (count == 1) s else p
    }

    fun divisionSingularEn(): String = englishDivisionTerms(divisionSingular()).first
}

data class TeekaOption(
    val id: String,
    val nameSa: String
)

data class ScriptureBook(
    val id: String,
    val collection: String = "prasthana",
    val category: String,
    val titleSa: String,
    val titleEn: String,
    val authorSa: String = "",
    val proseLabelSa: String = "श्रीशाङ्करभाष्यम्",
    val teekaNameSa: String,
    val teekaOptions: List<TeekaOption> = emptyList(),
    val chapters: List<Chapter>,
    val chapterUnitSa: String = "",
    val chapterUnitPluralSa: String = ""
) {
    fun divisionSingular(): String =
        chapterUnitSa.ifBlank { defaultDivisionPair(id, collection).first }

    fun divisionSingularEn(): String = englishDivisionTerms(divisionSingular()).first

    fun divisionForCountEn(count: Int = chapters.size): String {
        val (s, p) = englishDivisionTerms(divisionSingular())
        return if (count == 1) s else p
    }
}

fun englishDivisionTerms(saSingular: String): Pair<String, String> = when (saSingular) {
    "अध्यायः" -> "chapter" to "chapters"
    "विभागः" -> "part" to "parts"
    "खण्डः" -> "section" to "sections"
    "प्रश्नः" -> "question" to "questions"
    "मुण्डकम्" -> "mundaka" to "mundakas"
    "प्रकरणम्" -> "section" to "sections"
    "वल्ली" -> "valli" to "vallis"
    "परिच्छेदः" -> "chapter" to "chapters"
    "सूत्रम्" -> "sutra" to "sutras"
    "स्तोत्रम्" -> "hymn" to "hymns"
    else -> "section" to "sections"
}

fun defaultDivisionPair(bookId: String, collection: String): Pair<String, String> = when {
    bookId == "vishnu_sahasranama" -> "विभागः" to "विभागाः"
    collection == "stotra" -> "स्तोत्रम्" to "स्तोत्राणि"
    bookId == "isha" -> "विभागः" to "विभागाः"
    bookId == "kena_pada" || bookId == "kena_vakya" -> "खण्डः" to "खण्डाः"
    bookId == "prashna" -> "प्रश्नः" to "प्रश्नाः"
    bookId == "mundaka" -> "मुण्डकम्" to "मुण्डकानि"
    bookId == "mandukya" -> "प्रकरणम्" to "प्रकरणानि"
    bookId == "taittiriya" -> "वल्ली" to "वल्ल्यः"
    bookId == "vivekachudamani" || bookId == "sarvavedanta_siddhanta" -> "विभागः" to "विभागाः"
    bookId == "aparokshanubhuti" || bookId == "shatashloki" ||
        bookId == "hastamalakiya_bhashya" || bookId == "vedantasara" ||
        bookId == "hastamalakiyam" || bookId == "shrutisarasamuddharanam" -> "प्रकरणम्" to "प्रकरणानि"
    bookId == "vedantaparibhasha" || bookId == "advaitasiddhi" || bookId == "siddhantalesha" -> "परिच्छेदः" to "परिच्छेदाः"
    bookId == "vivaranaprameya" -> "सूत्रम्" to "सूत्राणि"
    else -> "अध्यायः" to "अध्यायाः"
}

data class Chapter(
    val number: Int,
    val titleSa: String,
    val titleEn: String,
    val entries: List<VerseEntry>
)

data class VerseEntry(
    val id: String,
    val heading: String,
    val subSection: String = "",
    val adhikarana: String = "",
    val moola: String,
    val bhashya: String,
    val teeka: String,
    val teekas: Map<String, String> = emptyMap()
)

enum class ReadingTheme(val label: String) {
    SYSTEM("स्वतः"),
    SEPIA("पत्रम्"),
    LIGHT("शुक्लम्"),
    DARK("रात्रिः")
}

data class BookmarkItem(
    val bookId: String,
    val bookTitleSa: String,
    val chapterNumber: Int,
    val entryId: String,
    val heading: String,
    val preview: String
)

data class GlobalSearchHit(
    val catalogItem: CatalogItem,
    val chapterNumber: Int,
    val chapterTitleSa: String,
    val entry: VerseEntry,
    /** The layer the words were found in: the name the reader shows, its kind,
     *  and the ṭīkā id, so opening the row can switch that ṭīkā on. */
    val layerSa: String = "",
    val layerEn: String = "",
    val layerId: String = "",
    /** Which place of the verse this row is, in reading order. */
    val matchIndex: Int = 0,
    /** The words around the match, so the row reads as the page does. */
    val snippet: String = ""
)
