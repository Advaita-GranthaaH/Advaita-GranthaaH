package com.advaitagranthaah.reader.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.advaitagranthaah.reader.data.DEFAULT_SEPIA_WARMTH
import com.advaitagranthaah.reader.data.OrientationLock
import com.advaitagranthaah.reader.model.BookmarkItem
import com.advaitagranthaah.reader.model.ReadingTheme
import com.advaitagranthaah.reader.model.ScriptureBook
import com.advaitagranthaah.reader.model.TeekaOption
import com.advaitagranthaah.reader.model.VerseEntry
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private data class BookSearchHit(
    val chapterNumber: Int,
    val chapterTitleSa: String,
    val entry: VerseEntry
)

private enum class CopyMode { VISIBLE, MANTRA, MANTRA_WITH_TEEKA, SECTION, DIVISION }

private const val MAX_CLIP_BYTES = 600_000

private data class OversizedCopy(
    val fullText: String,
    val scopeSa: String,
    val scopeEn: String,
    val sizeMb: String,
    val fallbackText: String?,
    val fallbackScopeSa: String,
    val fallbackScopeEn: String,
    val suggestedFileName: String
)

/** English label for a division using the grantha's own word (khanda, adhyaya, …). */
private fun divisionMenuUnitEn(saUnit: String): String = when (saUnit) {
    "अध्यायः" -> "adhyaya"
    "खण्डः" -> "khanda"
    "विभागः" -> "part"
    "प्रश्नः" -> "prashna"
    "मुण्डकम्" -> "mundaka"
    "वल्ली" -> "valli"
    "परिच्छेदः" -> "pariccheda"
    "प्रकरणम्" -> "prakarana"
    "स्तोत्रम्" -> "stotra"
    "सूत्रम्" -> "sutra"
    else -> "section"
}

private val BRAHMANA_BOOK_IDS = setOf("brihadaranyaka", "chandogya", "aitareya")

private fun innerSectionUnitSa(bookId: String, subSection: String): String = when {
    bookId == "brahmasutra" -> "पादः"
    bookId in BRAHMANA_BOOK_IDS -> "ब्राह्मणम्"
    bookId == "taittiriya" -> "अनुवाकः"
    subSection.contains("ब्राह्मण") -> "ब्राह्मणम्"
    subSection.contains("पाद") -> "पादः"
    subSection.contains("वल्ली") -> "वल्ली"
    subSection.contains("खण्ड") -> "खण्डः"
    subSection.contains("प्रश्न") -> "प्रश्नः"
    subSection.contains("विभाग") -> "विभागः"
    else -> "विभागः"
}

private fun innerSectionUnitEn(bookId: String, subSection: String): String = when {
    bookId == "brahmasutra" -> "pada"
    bookId in BRAHMANA_BOOK_IDS -> "brahmana"
    bookId == "taittiriya" -> "anuvaka"
    subSection.contains("ब्राह्मण") -> "brahmana"
    subSection.contains("पाद") -> "pada"
    subSection.contains("वल्ली") -> "valli"
    subSection.contains("खण्ड") -> "khanda"
    subSection.contains("प्रश्न") -> "question"
    subSection.contains("विभाग") -> "section"
    else -> "section"
}

/** "Whole <unit>" in Sanskrit, agreeing with the unit's gender. */
private fun wholeSa(unitSa: String): String = when {
    unitSa.endsWith("म्") -> "पूर्णं $unitSa"
    unitSa.endsWith("ी") -> "पूर्णा $unitSa"
    else -> "पूर्णः $unitSa"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ReaderScreen(
    book: ScriptureBook,
    initialChapter: Int,
    initialEntryId: String? = null,
    initialHighlightQuery: String? = null,
    fontSize: Float,
    sepiaWarmth: Float,
    lineSpacing: Float,
    readingTheme: ReadingTheme,
    uiLanguage: UiLanguage,
    onUiLanguageChanged: (UiLanguage) -> Unit,
    bookmarks: List<BookmarkItem>,
    onBack: () -> Unit,
    onChapterChanged: (Int) -> Unit,
    onPositionChanged: (chapter: Int, entryId: String) -> Unit,
    onFontSizeChanged: (Float) -> Unit,
    onSepiaWarmthChanged: (Float) -> Unit,
    onLineSpacingChanged: (Float) -> Unit,
    onThemeChanged: (ReadingTheme) -> Unit,
    onToggleBookmark: (BookmarkItem) -> Unit,
    tapZonesEnabled: Boolean = true,
    onTapZonesEnabledChanged: (Boolean) -> Unit = {},
    pageAnimationEnabled: Boolean = false,
    onPageAnimationEnabledChanged: (Boolean) -> Unit = {},
    volumeKeysEnabled: Boolean = false,
    onVolumeKeysEnabledChanged: (Boolean) -> Unit = {},
    keepScreenOn: Boolean = false,
    onKeepScreenOnChanged: (Boolean) -> Unit = {},
    hideTopBar: Boolean = false,
    onHideTopBarChanged: (Boolean) -> Unit = {},
    autoHideSeconds: Int = 0,
    onAutoHideSecondsChanged: (Int) -> Unit = {},
    orientationLock: OrientationLock = OrientationLock.AUTO,
    onOrientationLockChanged: (OrientationLock) -> Unit = {},
    brightness: Float = -1f,
    onBrightnessChanged: (Float) -> Unit = {},
    onPageTurnHandlerChanged: (((Boolean) -> Unit)?) -> Unit = {}
) {
    val lang = uiLanguage
    var currentChapterNum by remember(book.id, initialChapter) {
        mutableIntStateOf(initialChapter.coerceIn(1, maxOf(1, book.chapters.size)))
    }
    var showMoola by remember { mutableStateOf(true) }
    var showBhashya by remember { mutableStateOf(true) }

    val teekaOptions = remember(book.id) { book.teekaOptions }
    var enabledTeekas by remember(book.id) {
        val defaultTeeka = when {
            teekaOptions.isEmpty() -> emptySet()
            book.id == "brahmasutra" && teekaOptions.any { it.id == "RP" } -> setOf("RP")
            else -> setOf(teekaOptions.first().id)
        }
        mutableStateOf(defaultTeeka)
    }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeHighlightQuery by remember(book.id, initialHighlightQuery) {
        mutableStateOf(initialHighlightQuery.orEmpty())
    }
    var pendingScrollEntryId by remember(book.id, initialEntryId) { mutableStateOf(initialEntryId) }
    var collapsedEntries by remember(book.id, currentChapterNum) { mutableStateOf(emptySet<String>()) }

    // Reader chrome visibility. `barsVisible` drives the bottom bar (and the
    // top bar only when Hide top bar is enabled); with the setting off the top
    // bar is always on screen.
    var barsVisible by remember(hideTopBar) { mutableStateOf(!hideTopBar) }
    var chromeRevealTick by remember { mutableIntStateOf(0) }
    val topBarVisible = !hideTopBar || barsVisible

    val config = LocalConfiguration.current
    val isTablet = config.smallestScreenWidthDp >= 600
    val useTwoPane = isTablet && config.screenWidthDp >= 720
    var showTabletToc by remember { mutableStateOf(true) }
    var sideBySide by remember(book.id) { mutableStateOf(true) }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    var oversizedCopy by remember { mutableStateOf<OversizedCopy?>(null) }
    var showNextJumpMenu by remember { mutableStateOf(false) }
    var showPrevJumpMenu by remember { mutableStateOf(false) }
    var pendingSaveText by remember { mutableStateOf<String?>(null) }
    val saveTextLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val text = pendingSaveText
        pendingSaveText = null
        if (uri != null && text != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(text.toByteArray(Charsets.UTF_8))
                        }
                    }.isSuccess
                }
                snackbarHostState.showSnackbar(
                    t(lang, if (saved) "रक्षितम्" else "रक्षणं न जातम्", if (saved) "Saved" else "Could not save")
                )
            }
        }
    }

    val chapter = book.chapters.find { it.number == currentChapterNum } ?: book.chapters.firstOrNull()

    LaunchedEffect(currentChapterNum) {
        onChapterChanged(currentChapterNum)
    }

    val isSystemDark = isSystemInDarkTheme()
    val effectiveTheme = when (readingTheme) {
        ReadingTheme.SYSTEM -> if (isSystemDark) ReadingTheme.DARK else ReadingTheme.LIGHT
        else -> readingTheme
    }
    val (bgColor, cardColor, textColor, accentColor) = when (effectiveTheme) {
        ReadingTheme.SEPIA -> listOf(
            lerp(Color(0xFFF6EFE2), Color(0xFFD3BE97), sepiaWarmth),
            lerp(Color(0xFFFCF8F0), Color(0xFFDFCCA8), sepiaWarmth),
            Color(0xFF2B2118),
            Color(0xFF8B4513)
        )
        ReadingTheme.SYSTEM, ReadingTheme.LIGHT -> listOf(
            Color(0xFFF8F9FA),
            Color(0xFFFFFFFF),
            Color(0xFF1A1C1E),
            Color(0xFF7B3F00)
        )
        ReadingTheme.DARK -> listOf(
            Color(0xFF121212),
            Color(0xFF1E1E1E),
            Color(0xFFE6E1D6),
            Color(0xFFE0A96D)
        )
    }

    val entries = chapter?.entries ?: emptyList()
    val bookBookmarks = remember(bookmarks, book.id) { bookmarks.filter { it.bookId == book.id } }

    // Whole-book search across all chapters when searchQuery is non-blank
    val wholeBookHits = remember(book, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) emptyList()
        else buildList {
            for (ch in book.chapters) {
                for (entry in ch.entries) {
                    if (
                        entry.moola.contains(q, ignoreCase = true) ||
                        entry.bhashya.contains(q, ignoreCase = true) ||
                        entry.teeka.contains(q, ignoreCase = true) ||
                        entry.teekas.values.any { it.contains(q, ignoreCase = true) } ||
                        entry.heading.contains(q, ignoreCase = true) ||
                        entry.adhikarana.contains(q, ignoreCase = true)
                    ) {
                        add(BookSearchHit(ch.number, ch.titleSa, entry))
                    }
                }
            }
        }
    }

    val subSections = remember(chapter) {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<Pair<String, String>>()
        for (e in entries) {
            if (e.subSection.isNotBlank() && seen.add(e.subSection)) {
                result.add(e.subSection to e.id)
            }
        }
        result
    }

    val activeSubSection by remember(entries) {
        derivedStateOf {
            if (entries.isEmpty()) ""
            else {
                val idx = listState.firstVisibleItemIndex.coerceIn(0, entries.lastIndex)
                entries[idx].subSection
            }
        }
    }

    LaunchedEffect(currentChapterNum, pendingScrollEntryId, entries) {
        val targetId = pendingScrollEntryId ?: return@LaunchedEffect
        val targetIndex = entries.indexOfFirst { it.id == targetId }
        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex)
            pendingScrollEntryId = null
        }
    }

    // Persist the verse that is actually being read (debounced so scrolling does
    // not write on every frame).
    val latestOnPositionChanged by rememberUpdatedState(onPositionChanged)
    LaunchedEffect(currentChapterNum, entries) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collectLatest { index ->
                delay(400)
                entries.getOrNull(index)?.let { entry ->
                    latestOnPositionChanged(currentChapterNum, entry.id)
                }
            }
    }

    val activeSubIdx = subSections.indexOfFirst { it.first == activeSubSection }

    fun pageStepPx(): Float {
        val info = listState.layoutInfo
        val viewport = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
        return if (viewport > 0f) viewport * 0.9f else 0f
    }

    fun advancePage(forward: Boolean) {
        val delta = pageStepPx()
        if (forward) {
            if (listState.canScrollForward) {
                if (delta > 0f) {
                    scope.launch {
                        if (pageAnimationEnabled) listState.animateScrollBy(delta)
                        else listState.scrollBy(delta)
                    }
                }
            } else {
                val index = book.chapters.indexOfFirst { it.number == currentChapterNum }
                val next = book.chapters.getOrNull(index + 1)
                if (next != null) {
                    pendingScrollEntryId = next.entries.firstOrNull()?.id
                    currentChapterNum = next.number
                }
            }
        } else {
            if (listState.canScrollBackward) {
                if (delta > 0f) {
                    scope.launch {
                        if (pageAnimationEnabled) listState.animateScrollBy(-delta)
                        else listState.scrollBy(-delta)
                    }
                }
            } else {
                val index = book.chapters.indexOfFirst { it.number == currentChapterNum }
                val prev = book.chapters.getOrNull(index - 1)
                if (prev != null) {
                    pendingScrollEntryId = prev.entries.lastOrNull()?.id
                    currentChapterNum = prev.number
                }
            }
        }
    }

    fun jumpToChapter(forward: Boolean) {
        val index = book.chapters.indexOfFirst { it.number == currentChapterNum }
        if (forward) {
            val next = book.chapters.getOrNull(index + 1) ?: return
            pendingScrollEntryId = next.entries.firstOrNull()?.id
            currentChapterNum = next.number
        } else {
            val prev = book.chapters.getOrNull(index - 1) ?: return
            pendingScrollEntryId = prev.entries.lastOrNull()?.id
            currentChapterNum = prev.number
        }
    }

    fun jumpToSubSection(forward: Boolean) {
        val target = subSections.getOrNull(if (forward) activeSubIdx + 1 else activeSubIdx - 1)
        if (target != null) {
            val idx = entries.indexOfFirst { it.id == target.second }
            if (idx >= 0) scope.launch { listState.scrollToItem(idx) }
        } else {
            jumpToChapter(forward)
        }
    }

    val canPageBackward by remember {
        derivedStateOf { listState.canScrollBackward || currentChapterNum > 1 }
    }
    val canPageForward by remember {
        derivedStateOf { listState.canScrollForward || currentChapterNum < book.chapters.size }
    }

    // Finger-scroll backward: return to the previous chapter when the user
    // scrolls all the way back to the top after having moved into this chapter.
    // No top sentinel is rendered, so the initial position can never trigger it.
    var hasScrolledDown by remember(currentChapterNum) { mutableStateOf(false) }
    LaunchedEffect(currentChapterNum, entries) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                if (index > 0 || offset > 24) hasScrolledDown = true
                if (hasScrolledDown && index == 0 && offset == 0 && currentChapterNum > 1) {
                    delay(300)
                    if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
                        jumpToChapter(false)
                    }
                }
            }
    }

    fun teekaContentFor(source: VerseEntry, opt: TeekaOption): String =
        source.teekas[opt.id]
            ?: if (opt.id == teekaOptions.firstOrNull()?.id) source.teeka else ""

    fun buildEntryBlock(
        source: VerseEntry,
        includeMoola: Boolean,
        includeBhashya: Boolean,
        includeTeekas: Boolean
    ): String = buildString {
        if (includeMoola && source.moola.isNotBlank()) appendLine(source.moola)
        if (includeBhashya && source.bhashya.isNotBlank()) {
            if (isNotEmpty()) appendLine()
            appendLine("॥ ${book.proseLabelSa.ifBlank { "श्रीशाङ्करभाष्यम्" }} ॥")
            appendLine(source.bhashya)
        }
        if (includeTeekas) {
            teekaOptions.forEach { opt ->
                if (opt.id in enabledTeekas) {
                    val content = teekaContentFor(source, opt)
                    if (content.isNotBlank()) {
                        if (isNotEmpty()) appendLine()
                        appendLine("॥ ${opt.nameSa} ॥")
                        appendLine(content)
                    }
                }
            }
        }
    }.trim()

    fun formatEntriesForCopy(list: List<VerseEntry>): String =
        list.joinToString("\n\n") { sectionEntry ->
            val header = listOfNotNull(
                sectionEntry.adhikarana.takeIf { it.isNotBlank() },
                sectionEntry.heading.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            val block = buildEntryBlock(sectionEntry, true, true, true)
            if (header.isNotBlank()) "$header\n$block" else block
        }

    fun buildCopyText(
        mode: CopyMode,
        source: VerseEntry,
        chapterEntries: List<VerseEntry>,
        collapsed: Boolean
    ): String {
        val body = when (mode) {
            CopyMode.VISIBLE -> when {
                !showMoola && !showBhashya -> {
                    if (collapsed) {
                        source.heading
                    } else {
                        buildEntryBlock(source, false, false, true).ifBlank { source.heading }
                    }
                }
                collapsed -> buildEntryBlock(source, showMoola, false, false)
                else -> buildEntryBlock(source, showMoola, showBhashya, false)
            }
            CopyMode.MANTRA -> buildEntryBlock(source, true, true, false)
            CopyMode.MANTRA_WITH_TEEKA -> buildEntryBlock(source, true, true, true)
            CopyMode.SECTION -> formatEntriesForCopy(
                if (source.subSection.isNotBlank()) {
                    chapterEntries.filter { it.subSection == source.subSection }
                } else {
                    emptyList()
                }
            )
            CopyMode.DIVISION -> formatEntriesForCopy(chapterEntries)
        }
        if (body.isBlank()) return ""
        return "$body\n\n— ${book.titleSa} (${source.heading})"
    }

    fun isOverBudget(text: String): Boolean =
        text.isNotBlank() && maxOf(text.toByteArray(Charsets.UTF_8).size, text.length * 2) > MAX_CLIP_BYTES

    fun scopeLabels(mode: CopyMode, source: VerseEntry): Pair<String, String> = when (mode) {
        CopyMode.VISIBLE -> "दृश्यः पाठः" to "visible text"
        CopyMode.MANTRA -> "पूर्णः मन्त्रः" to "whole mantra"
        CopyMode.MANTRA_WITH_TEEKA -> "मन्त्रः + टीका" to "mantra + commentary"
        CopyMode.SECTION -> {
            val sa = innerSectionUnitSa(book.id, source.subSection)
            wholeSa(sa) to "whole " + innerSectionUnitEn(book.id, source.subSection)
        }
        CopyMode.DIVISION -> {
            val sa = book.divisionSingular()
            wholeSa(sa) to "whole " + divisionMenuUnitEn(sa)
        }
    }

    fun nextSmallerMode(mode: CopyMode, source: VerseEntry): CopyMode? = when (mode) {
        CopyMode.DIVISION -> if (source.subSection.isNotBlank()) CopyMode.SECTION else CopyMode.MANTRA_WITH_TEEKA
        CopyMode.SECTION -> CopyMode.MANTRA_WITH_TEEKA
        CopyMode.MANTRA_WITH_TEEKA -> CopyMode.MANTRA
        CopyMode.MANTRA -> CopyMode.VISIBLE
        CopyMode.VISIBLE -> null
    }

    fun textForMode(mode: CopyMode, source: VerseEntry, collapsed: Boolean): String =
        buildCopyText(mode, source, entries, collapsed)

    fun copyTextNow(text: String) {
        if (text.isBlank()) return
        val ok = runCatching { clipboard.setText(AnnotatedString(text)) }.isSuccess
        scope.launch {
            snackbarHostState.showSnackbar(
                t(lang, if (ok) "प्रतिलिपितम्" else "प्रतिलिपिः न जाता", if (ok) "Copied" else "Could not copy")
            )
        }
    }

    fun saveAsTxt(mode: CopyMode, source: VerseEntry, collapsed: Boolean) {
        val text = textForMode(mode, source, collapsed)
        if (text.isBlank()) return
        pendingSaveText = text
        val scopeEn = scopeLabels(mode, source).second
        saveTextLauncher.launch(
            (book.titleEn.ifBlank { book.id } + " - " + scopeEn + ".txt").replace('/', '-').replace(':', '-')
        )
    }

    fun requestCopy(mode: CopyMode, source: VerseEntry, collapsed: Boolean) {
        val text = textForMode(mode, source, collapsed)
        if (text.isBlank()) return
        if (!isOverBudget(text) && runCatching { clipboard.setText(AnnotatedString(text)) }.isSuccess) {
            scope.launch { snackbarHostState.showSnackbar(t(lang, "प्रतिलिपितम्", "Copied")) }
            return
        }
        var candidate = nextSmallerMode(mode, source)
        var fallbackText: String? = null
        var fallbackMode: CopyMode? = null
        while (candidate != null) {
            val t = textForMode(candidate, source, collapsed)
            if (t.isNotBlank() && !isOverBudget(t)) {
                fallbackText = t
                fallbackMode = candidate
                break
            }
            candidate = nextSmallerMode(candidate, source)
        }
        val (scopeSa, scopeEn) = scopeLabels(mode, source)
        val bytes = maxOf(text.toByteArray(Charsets.UTF_8).size, text.length * 2)
        val fb = fallbackMode?.let { scopeLabels(it, source) }
        oversizedCopy = OversizedCopy(
            fullText = text,
            scopeSa = scopeSa,
            scopeEn = scopeEn,
            sizeMb = "%.1f".format(bytes / 1_048_576.0),
            fallbackText = fallbackText,
            fallbackScopeSa = fb?.first ?: "",
            fallbackScopeEn = fb?.second ?: "",
            suggestedFileName = (book.titleEn.ifBlank { book.id } + " - " + scopeEn + ".txt")
                .replace('/', '-')
                .replace(':', '-')
        )
    }

    fun jumpToEntryInChapter(chapNum: Int, entryId: String, highlightQuery: String? = null) {
        if (!highlightQuery.isNullOrBlank()) {
            activeHighlightQuery = highlightQuery.trim()
        }
        collapsedEntries = collapsedEntries - entryId
        searchQuery = ""
        showSearch = false
        if (chapNum != currentChapterNum) {
            pendingScrollEntryId = entryId
            currentChapterNum = chapNum
        } else {
            val idx = entries.indexOfFirst { it.id == entryId }
            if (idx >= 0) {
                scope.launch { listState.scrollToItem(idx) }
            }
        }
    }


    LaunchedEffect(barsVisible, autoHideSeconds, chromeRevealTick, showSearch, searchQuery, showSettingsSheet) {
        if (barsVisible && autoHideSeconds > 0 && !showSearch && searchQuery.isBlank() && !showSettingsSheet) {
            delay(autoHideSeconds * 1000L)
            barsVisible = false
        }
    }

    // MainActivity forwards volume-key presses here while a book is open and the
    // preference is enabled. Refreshed every recomposition so it never goes stale.
    SideEffect {
        onPageTurnHandlerChanged { forward ->
            advancePage(forward)
        }
    }
    DisposableEffect(Unit) {
        onDispose { onPageTurnHandlerChanged(null) }
    }

    val scrollProgress by remember(entries) {
        derivedStateOf {
            if (entries.isEmpty()) {
                0f
            } else {
                val visible = listState.layoutInfo.visibleItemsInfo
                val itemFraction = if (visible.isNotEmpty()) {
                    val itemSize = visible.first().size.coerceAtLeast(1)
                    listState.firstVisibleItemScrollOffset.toFloat() / itemSize
                } else {
                    0f
                }
                ((listState.firstVisibleItemIndex + itemFraction) / entries.size).coerceIn(0f, 1f)
            }
        }
    }

    fun jumpToPrevAdhikaranam(fromIndex: Int) {
        val prevInChap = (fromIndex - 1 downTo 0).firstOrNull { entries[it].adhikarana.isNotBlank() }
        if (prevInChap != null) {
            scope.launch { listState.scrollToItem(prevInChap) }
        } else if (currentChapterNum > 1) {
            val prevChap = book.chapters.find { it.number == currentChapterNum - 1 }
            val prevChapAdh = prevChap?.entries?.lastOrNull { it.adhikarana.isNotBlank() }?.id
            pendingScrollEntryId = prevChapAdh ?: prevChap?.entries?.lastOrNull()?.id
            currentChapterNum--
        }
    }

    fun jumpToNextAdhikaranam(fromIndex: Int) {
        val nextInChap = (fromIndex + 1 until entries.size).firstOrNull { entries[it].adhikarana.isNotBlank() }
        if (nextInChap != null) {
            scope.launch { listState.scrollToItem(nextInChap) }
        } else if (currentChapterNum < book.chapters.size) {
            val nextChap = book.chapters.find { it.number == currentChapterNum + 1 }
            val nextChapAdh = nextChap?.entries?.firstOrNull { it.adhikarana.isNotBlank() }?.id
            pendingScrollEntryId = nextChapAdh ?: nextChap?.entries?.firstOrNull()?.id
            currentChapterNum++
        }
    }

    fun jumpToPrevVerse(fromIndex: Int) {
        if (fromIndex > 0) {
            scope.launch { listState.scrollToItem(fromIndex - 1) }
        } else if (currentChapterNum > 1) {
            val prevChap = book.chapters.find { it.number == currentChapterNum - 1 }
            pendingScrollEntryId = prevChap?.entries?.lastOrNull()?.id
            currentChapterNum--
        }
    }

    fun jumpToNextVerse(fromIndex: Int) {
        if (fromIndex + 1 < entries.size) {
            scope.launch { listState.scrollToItem(fromIndex + 1) }
        } else if (currentChapterNum < book.chapters.size) {
            currentChapterNum++
            scope.launch { listState.scrollToItem(0) }
        }
    }

    @Composable
    fun ReaderScaffoldContent(modifier: Modifier = Modifier) {
        val openNavigator: () -> Unit = {
            if (useTwoPane) {
                showTabletToc = !showTabletToc
            } else {
                scope.launch { drawerState.open() }
            }
        }
        val subtitle = listOfNotNull(
            chapter?.titleSa?.takeIf { it.isNotBlank() },
            activeSubSection.takeIf { it.isNotBlank() }
        ).joinToString(" · ").ifBlank { book.titleSa }
        val sectionCounter = if (subSections.size > 1 && activeSubIdx >= 0) {
            "${localizedDigits(lang, activeSubIdx + 1)}/${localizedDigits(lang, subSections.size)}"
        } else {
            "${localizedDigits(lang, currentChapterNum)}/${localizedDigits(lang, book.chapters.size)}"
        }
        val progressLabel = if (activeSubSection.isNotBlank()) {
            activeSubSection
        } else {
            chapter?.titleSa ?: book.titleSa
        }

        Scaffold(
            modifier = modifier,
            containerColor = bgColor,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                AnimatedVisibility(visible = topBarVisible) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = cardColor,
                            titleContentColor = textColor
                        ),
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = textColor
                                )
                            }
                        },
                        title = {
                            Column(modifier = Modifier.clickable { openNavigator() }) {
                                Text(
                                    book.titleSa,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { openNavigator() }) {
                                Icon(
                                    Icons.Default.Menu,
                                    contentDescription = "Section & Verse Navigator",
                                    tint = textColor
                                )
                            }
                            IconButton(onClick = {
                                showSearch = !showSearch
                                if (!showSearch) searchQuery = ""
                            }) {
                                Icon(Icons.Default.Search, contentDescription = "Search in book", tint = textColor)
                            }
                            BadgedBox(
                                badge = {
                                    if (bookBookmarks.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                                .padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = bookBookmarks.size.toString(),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontSize = 10.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            ) {
                                IconButton(onClick = { showBookmarksSheet = true }) {
                                    Icon(
                                        Icons.Default.BookmarkBorder,
                                        contentDescription = t(lang, "चिह्नितानि", "Bookmarks"),
                                        tint = textColor
                                    )
                                }
                            }
                            IconButton(onClick = { showSettingsSheet = true }) {
                                Icon(Icons.Default.TextFields, contentDescription = "Display settings", tint = textColor)
                            }
                        }
                    )
                }
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = barsVisible && searchQuery.isBlank() && entries.isNotEmpty()
                ) {
                    Surface(color = cardColor, tonalElevation = 4.dp) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            LinearProgressIndicator(
                                progress = { scrollProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp),
                                color = accentColor,
                                trackColor = accentColor.copy(alpha = 0.15f)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { openNavigator() }
                                    .padding(horizontal = 12.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    progressLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    sectionCounter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                enabled = canPageBackward,
                                                onClick = { advancePage(false) },
                                                onLongClick = { showPrevJumpMenu = true }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Text(t(lang, "पूर्वः", "Previous"), color = MaterialTheme.colorScheme.primary)
                                    }
                                    DropdownMenu(expanded = showPrevJumpMenu, onDismissRequest = { showPrevJumpMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text(t(lang, "पूर्वः पृष्ठम्", "Previous page")) },
                                            onClick = { showPrevJumpMenu = false; advancePage(false) }
                                        )
                                        if (subSections.size > 1) {
                                            val unitSa = innerSectionUnitSa(book.id, subSections.firstOrNull()?.first ?: "")
                                            val unitEn = innerSectionUnitEn(book.id, subSections.firstOrNull()?.first ?: "")
                                            DropdownMenuItem(
                                                text = { Text(t(lang, "पूर्वः $unitSa", "Previous $unitEn")) },
                                                onClick = { showPrevJumpMenu = false; jumpToSubSection(false) }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text(t(lang, "पूर्वः ${book.divisionSingular()}", "Previous ${divisionMenuUnitEn(book.divisionSingular())}")) },
                                            onClick = { showPrevJumpMenu = false; jumpToChapter(false) }
                                        )
                                    }
                                }
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                enabled = canPageForward,
                                                onClick = { advancePage(true) },
                                                onLongClick = { showNextJumpMenu = true }
                                            )
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(t(lang, "अग्रिमः", "Next"), color = MaterialTheme.colorScheme.primary)
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    DropdownMenu(expanded = showNextJumpMenu, onDismissRequest = { showNextJumpMenu = false }) {
                                        DropdownMenuItem(
                                            text = { Text(t(lang, "अग्रिमः पृष्ठम्", "Next page")) },
                                            onClick = { showNextJumpMenu = false; advancePage(true) }
                                        )
                                        if (subSections.size > 1) {
                                            val unitSa = innerSectionUnitSa(book.id, subSections.firstOrNull()?.first ?: "")
                                            val unitEn = innerSectionUnitEn(book.id, subSections.firstOrNull()?.first ?: "")
                                            DropdownMenuItem(
                                                text = { Text(t(lang, "अग्रिमः $unitSa", "Next $unitEn")) },
                                                onClick = { showNextJumpMenu = false; jumpToSubSection(true) }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text(t(lang, "अग्रिमः ${book.divisionSingular()}", "Next ${divisionMenuUnitEn(book.divisionSingular())}")) },
                                            onClick = { showNextJumpMenu = false; jumpToChapter(true) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    placeholder = { Text(t(lang, "ग्रन्थे अन्वेषणम्...", "Search in this text…")) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true
                )
            }

            if (activeHighlightQuery.isNotBlank() && searchQuery.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InputChip(
                        selected = true,
                        onClick = { activeHighlightQuery = "" },
                        label = { Text(t(lang, "दीपनम् : $activeHighlightQuery", "Highlight: $activeHighlightQuery"), maxLines = 1) },
                        trailingIcon = {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Clear highlight",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }

            if (searchQuery.isNotBlank()) {
                Text(
                    text = t(
                        lang,
                        "${wholeBookHits.size} फलानि • ${book.titleSa}",
                        "${wholeBookHits.size} results • ${book.titleSa}"
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(wholeBookHits, key = { "${it.chapterNumber}_${it.entry.id}" }) { hit ->
                        val snippet = remember(hit.entry.id, searchQuery) {
                            extractMatchSnippet(hit.entry, searchQuery)
                        }
                        ElevatedCard(
                            colors = CardDefaults.elevatedCardColors(containerColor = cardColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    jumpToEntryInChapter(
                                        chapNum = hit.chapterNumber,
                                        entryId = hit.entry.id,
                                        highlightQuery = searchQuery
                                    )
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${if (lang == UiLanguage.EN) book.divisionSingularEn() else book.divisionSingular()} ${hit.chapterNumber} (${hit.chapterTitleSa}) • ${hit.entry.heading}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                                if (hit.entry.adhikarana.isNotBlank()) {
                                    Text(
                                        text = highlightQueryText(hit.entry.adhikarana, searchQuery),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        color = textColor.copy(alpha = 0.75f)
                                    )
                                }
                                if (snippet.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = highlightQueryText(snippet, searchQuery),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textColor
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val maxCardWidth = when {
                    useTwoPane && sideBySide -> 1040.dp
                    isTablet -> 780.dp
                    else -> 2000.dp
                }
                // Tap zones. Kept in a rememberUpdatedState so the pointer loop
                // always sees the latest navigation/chrome state.
                val onTapZone by rememberUpdatedState<(Float, Float) -> Unit> { x, width ->
                    when {
                        tapZonesEnabled && x < width * 0.25f -> {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            advancePage(false)
                        }
                        tapZonesEnabled && x > width * 0.75f -> {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            advancePage(true)
                        }
                        x >= width * 0.25f && x <= width * 0.75f -> {
                            barsVisible = !barsVisible
                            chromeRevealTick++
                        }
                        else -> Unit
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true)
                                var change = down
                                var consumed = down.isConsumed
                                var moved = 0f
                                while (!consumed) {
                                    val event = awaitPointerEvent()
                                    val next = event.changes.firstOrNull { it.id == down.id } ?: break
                                    change = next
                                    moved += (next.position - next.previousPosition).getDistance()
                                    if (next.isConsumed || moved > viewConfiguration.touchSlop) {
                                        consumed = true
                                    }
                                    if (!next.pressed) break
                                }
                                if (!consumed && !change.pressed) {
                                    onTapZone(change.position.x, size.width.toFloat())
                                }
                            }
                        },
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .widthIn(max = maxCardWidth)
                            .fillMaxSize()
                    ) {
                        itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                            val isBookmarked = bookmarks.any {
                                it.bookId == book.id && it.chapterNumber == currentChapterNum && it.entryId == entry.id
                            }
                            val hasPrevAdh = entry.adhikarana.isNotBlank() && (
                                (0 until index).any { entries[it].adhikarana.isNotBlank() } ||
                                    currentChapterNum > 1
                                )
                            val hasNextAdh = entry.adhikarana.isNotBlank() && (
                                (index + 1 until entries.size).any { entries[it].adhikarana.isNotBlank() } ||
                                    currentChapterNum < book.chapters.size
                                )
                            val hasPrevVerse = index > 0 || currentChapterNum > 1
                            val hasNextVerse = index + 1 < entries.size || currentChapterNum < book.chapters.size
                            val isCollapsed = entry.id in collapsedEntries

                            VerseCard(
                                entry = entry,
                                proseLabelSa = book.proseLabelSa.ifBlank { "श्रीशाङ्करभाष्यम्" },
                                teekaOptions = teekaOptions,
                                enabledTeekas = enabledTeekas,
                                showMoola = showMoola,
                                showBhashya = showBhashya,
                                sideBySide = useTwoPane && sideBySide,
                                isCollapsed = isCollapsed,
                                highlightQuery = activeHighlightQuery,
                                fontSize = fontSize,
                                lineSpacing = lineSpacing,
                                cardColor = cardColor,
                                textColor = textColor,
                                accentColor = accentColor,
                                isBookmarked = isBookmarked,
                                hasPrevAdhikarana = hasPrevAdh,
                                hasNextAdhikarana = hasNextAdh,
                                hasPrevVerse = hasPrevVerse,
                                hasNextVerse = hasNextVerse,
                                sectionUnitSa = if (entry.subSection.isNotBlank()) {
                                    innerSectionUnitSa(book.id, entry.subSection)
                                } else {
                                    null
                                },
                                sectionUnitEn = if (entry.subSection.isNotBlank()) {
                                    innerSectionUnitEn(book.id, entry.subSection)
                                } else {
                                    null
                                },
                                divisionUnitSa = book.divisionSingular(),
                                divisionUnitEn = divisionMenuUnitEn(book.divisionSingular()),
                                onJumpPrevAdhikarana = { jumpToPrevAdhikaranam(index) },
                                onJumpNextAdhikarana = { jumpToNextAdhikaranam(index) },
                                onJumpPrevVerse = { jumpToPrevVerse(index) },
                                onJumpNextVerse = { jumpToNextVerse(index) },
                                onToggleCollapse = {
                                    collapsedEntries = if (isCollapsed) {
                                        collapsedEntries - entry.id
                                    } else {
                                        collapsedEntries + entry.id
                                    }
                                },
                                onCopy = { mode -> requestCopy(mode, entry, isCollapsed) },
                                onSave = { mode -> saveAsTxt(mode, entry, isCollapsed) },
                                onToggleBookmark = {
                                    onToggleBookmark(
                                        BookmarkItem(
                                            bookId = book.id,
                                            bookTitleSa = book.titleSa,
                                            chapterNumber = currentChapterNum,
                                            entryId = entry.id,
                                            heading = entry.heading,
                                            preview = entry.moola.ifBlank { entry.bhashya }.take(120)
                                        )
                                    )
                                }
                            )
                        }
                        // Deterministic end-of-chapter sentinel: when the user
                        // scrolls it into view it continues into the next
                        // chapter; it is also tappable.
                        item(key = "chapter_end_$currentChapterNum") {
                            if (canPageForward && currentChapterNum < book.chapters.size) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .clickable { jumpToChapter(true) }
                                        .padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = t(
                                            lang,
                                            "अग्रिमः ${book.divisionSingular()} →",
                                            "Next ${divisionMenuUnitEn(book.divisionSingular())} →"
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LaunchedEffect(Unit) {
                                    snapshotFlow {
                                        listState.layoutInfo.visibleItemsInfo.any { it.index == entries.size }
                                    }
                                        .distinctUntilChanged()
                                        .collect { visible ->
                                            if (visible && hasScrolledDown) {
                                                delay(350)
                                                if (listState.layoutInfo.visibleItemsInfo.any { it.index == entries.size }) {
                                                    jumpToChapter(true)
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
    }
    } // end ReaderScaffoldContent

    if (useTwoPane) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (showTabletToc) {
                Surface(
                    color = cardColor,
                    contentColor = textColor,
                    modifier = Modifier
                        .width(275.dp)
                        .fillMaxHeight()
                ) {
                    NavigatorContent(
                        book = book,
                        currentChapterNum = currentChapterNum,
                        accentColor = accentColor,
                        onSelectEntry = { chapNum, entryId ->
                            jumpToEntryInChapter(chapNum, entryId)
                        }
                    )
                }
                VerticalDivider()
            }
            ReaderScaffoldContent(modifier = Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                NavigatorDrawerSheet(
                    book = book,
                    currentChapterNum = currentChapterNum,
                    cardColor = cardColor,
                    textColor = textColor,
                    accentColor = accentColor,
                    onSelectEntry = { chapNum, entryId ->
                        scope.launch { drawerState.close() }
                        jumpToEntryInChapter(chapNum, entryId)
                    }
                )
            }
        ) {
            ReaderScaffoldContent(modifier = Modifier.fillMaxSize())
        }
    }

    if (showSettingsSheet) {
        ReadingSettingsSheet(
            lang = lang,
            uiLanguage = uiLanguage,
            onUiLanguageChanged = onUiLanguageChanged,
            readingTheme = readingTheme,
            onThemeChanged = onThemeChanged,
            sepiaWarmth = sepiaWarmth,
            onSepiaWarmthChanged = onSepiaWarmthChanged,
            fontSize = fontSize,
            onFontSizeChanged = onFontSizeChanged,
            lineSpacing = lineSpacing,
            onLineSpacingChanged = onLineSpacingChanged,
            tapZonesEnabled = tapZonesEnabled,
            onTapZonesEnabledChanged = onTapZonesEnabledChanged,
            pageAnimationEnabled = pageAnimationEnabled,
            onPageAnimationEnabledChanged = onPageAnimationEnabledChanged,
            volumeKeysEnabled = volumeKeysEnabled,
            onVolumeKeysEnabledChanged = onVolumeKeysEnabledChanged,
            keepScreenOn = keepScreenOn,
            onKeepScreenOnChanged = onKeepScreenOnChanged,
            hideTopBar = hideTopBar,
            onHideTopBarChanged = onHideTopBarChanged,
            autoHideSeconds = autoHideSeconds,
            onAutoHideSecondsChanged = onAutoHideSecondsChanged,
            orientationLock = orientationLock,
            onOrientationLockChanged = onOrientationLockChanged,
            brightness = brightness,
            onBrightnessChanged = onBrightnessChanged,
            layers = ReaderLayersState(
                showMoola = showMoola,
                showBhashya = showBhashya,
                enabledTeekas = enabledTeekas,
                teekaOptions = teekaOptions,
                sideBySide = sideBySide,
                useTwoPane = useTwoPane,
                proseLabelSa = book.proseLabelSa.ifBlank { "श्रीशाङ्करभाष्यम्" }
            ),
            onLayersChanged = { updated ->
                showMoola = updated.showMoola
                showBhashya = updated.showBhashya
                enabledTeekas = updated.enabledTeekas
                sideBySide = updated.sideBySide
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

    oversizedCopy?.let { oc ->
        AlertDialog(
            onDismissRequest = { oversizedCopy = null },
            title = { Text(t(lang, "प्रतिलिप्यै अतिविशालम्", "Too large to copy")) },
            text = {
                Text(
                    t(
                        lang,
                        "एतत् ${oc.scopeSa} ≈ ${oc.sizeMb} MB; Android-प्रतिलिपिः ≈ १ MB। लघुतरं भागं प्रतिलिपिं कुरुत वा फ़ाइल रूपेण रक्षतु।",
                        "This ${oc.scopeEn} is about ${oc.sizeMb} MB. Android's clipboard holds about 1 MB. Copy a smaller scope, or save it as a text file."
                    )
                )
            },
            confirmButton = {
                if (oc.fallbackText != null) {
                    TextButton(
                        onClick = {
                            val text = oc.fallbackText
                            oversizedCopy = null
                            if (text != null) copyTextNow(text)
                        }
                    ) {
                        Text(t(lang, "लघुतरं भागं प्रतिलिपि (${oc.fallbackScopeSa})", "Copy smaller scope (${oc.fallbackScopeEn})"))
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            pendingSaveText = oc.fullText
                            saveTextLauncher.launch(oc.suggestedFileName)
                            oversizedCopy = null
                        }
                    ) {
                        Text(t(lang, "फ़ाइल रूपेण रक्षतु…", "Save as .txt…"))
                    }
                    TextButton(onClick = { oversizedCopy = null }) {
                        Text(t(lang, "निरस्तम्", "Cancel"))
                    }
                }
            }
        )
    }

    if (showBookmarksSheet) {
        ReaderBookmarksSheet(
            lang = lang,
            bookmarks = bookBookmarks,
            cardColor = cardColor,
            textColor = textColor,
            accentColor = accentColor,
            onSelect = { bm ->
                showBookmarksSheet = false
                jumpToEntryInChapter(bm.chapterNumber, bm.entryId)
            },
            onDismiss = { showBookmarksSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReaderBookmarksSheet(
    lang: UiLanguage,
    bookmarks: List<BookmarkItem>,
    cardColor: Color,
    textColor: Color,
    accentColor: Color,
    onSelect: (BookmarkItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = cardColor,
        contentColor = textColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            Text(
                text = t(lang, "चिह्नितानि", "Bookmarks"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            if (bookmarks.isEmpty()) {
                Text(
                    text = t(
                        lang,
                        "अस्मिन् ग्रन्थे अद्यापि किमपि चिह्नितं नास्ति।",
                        "No bookmarks in this text yet."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor.copy(alpha = 0.75f)
                )
                Spacer(Modifier.height(24.dp))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(bookmarks, key = { "${it.chapterNumber}_${it.entryId}" }) { bm ->
                        OutlinedCard(
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = Color.Transparent,
                                contentColor = textColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(bm) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = listOf(bm.bookTitleSa, bm.heading)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • "),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                                if (bm.preview.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = bm.preview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textColor.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun NavigatorDrawerSheet(
    book: ScriptureBook,
    currentChapterNum: Int,
    cardColor: Color,
    textColor: Color,
    accentColor: Color,
    onSelectEntry: (chapterNum: Int, entryId: String) -> Unit
) {
    ModalDrawerSheet(
        drawerContainerColor = cardColor,
        drawerContentColor = textColor,
        modifier = Modifier.widthIn(max = 320.dp)
    ) {
        NavigatorContent(
            book = book,
            currentChapterNum = currentChapterNum,
            accentColor = accentColor,
            onSelectEntry = onSelectEntry
        )
    }
}

@Composable
private fun NavigatorContent(
    book: ScriptureBook,
    currentChapterNum: Int,
    accentColor: Color,
    onSelectEntry: (chapterNum: Int, entryId: String) -> Unit
) {
    val lang = LocalUiLanguage.current
    var navChapterNum by remember(currentChapterNum) { mutableIntStateOf(currentChapterNum) }
    var filterAdhikaranaOnly by remember { mutableStateOf(false) }

    val navChapter = book.chapters.find { it.number == navChapterNum } ?: book.chapters.firstOrNull()
    val hasAdhikaranas = remember(navChapter) {
        navChapter?.entries?.any { it.adhikarana.isNotBlank() } == true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        t(lang, "विषयसूची", "Contents"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        book.titleSa,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = accentColor
                    )
                }
                if (hasAdhikaranas) {
                    AppFilterChip(
                        selected = filterAdhikaranaOnly,
                        onClick = { filterAdhikaranaOnly = !filterAdhikaranaOnly },
                        label = { Text(t(lang, "अधिकरणानि", "Adhikaranas")) }
                    )
                }
            }

            if (book.chapters.size > 1) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    book.chapters.forEach { ch ->
                        AppFilterChip(
                            selected = ch.number == navChapterNum,
                            onClick = { navChapterNum = ch.number },
                            label = { Text("${ch.number}. ${ch.titleSa}", maxLines = 1) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            val entries = navChapter?.entries ?: emptyList()
            val displayEntries = if (filterAdhikaranaOnly) {
                entries.filter { it.adhikarana.isNotBlank() }
            } else {
                entries
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                var lastSubSection = ""
                items(displayEntries, key = { it.id }) { entry ->
                    if (entry.subSection.isNotBlank() && entry.subSection != lastSubSection) {
                        lastSubSection = entry.subSection
                        Text(
                            text = entry.subSection,
                            style = MaterialTheme.typography.labelLarge,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectEntry(navChapterNum, entry.id) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            if (entry.adhikarana.isNotBlank()) {
                                Text(
                                    text = entry.adhikarana,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = entry.heading,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            val snippet = entry.moola.ifBlank { entry.bhashya }
                            if (snippet.isNotBlank()) {
                                Text(
                                    text = snippet,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VerseCard(
    entry: VerseEntry,
    proseLabelSa: String,
    teekaOptions: List<TeekaOption>,
    enabledTeekas: Set<String>,
    showMoola: Boolean,
    showBhashya: Boolean,
    sideBySide: Boolean,
    isCollapsed: Boolean,
    highlightQuery: String,
    fontSize: Float,
    lineSpacing: Float,
    cardColor: Color,
    textColor: Color,
    accentColor: Color,
    isBookmarked: Boolean,
    hasPrevAdhikarana: Boolean,
    hasNextAdhikarana: Boolean,
    hasPrevVerse: Boolean,
    hasNextVerse: Boolean,
    sectionUnitSa: String?,
    sectionUnitEn: String?,
    divisionUnitSa: String,
    divisionUnitEn: String,
    onJumpPrevAdhikarana: () -> Unit,
    onJumpNextAdhikarana: () -> Unit,
    onJumpPrevVerse: () -> Unit,
    onJumpNextVerse: () -> Unit,
    onToggleCollapse: () -> Unit,
    onCopy: (CopyMode) -> Unit,
    onSave: (CopyMode) -> Unit,
    onToggleBookmark: () -> Unit
) {
    val lang = LocalUiLanguage.current
    var showCopyMenu by remember { mutableStateOf(false) }
    var showSaveMenu by remember { mutableStateOf(false) }
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = cardColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (entry.adhikarana.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Surface(
                        color = accentColor.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = highlightQueryText(entry.adhikarana, highlightQuery),
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (hasPrevAdhikarana) {
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = onJumpPrevAdhikarana,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Previous Adhikaranam",
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (hasNextAdhikarana) {
                        Spacer(Modifier.width(4.dp))
                        IconButton(
                            onClick = onJumpNextAdhikarana,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = "Next Adhikaranam",
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = highlightQueryText(entry.heading, highlightQuery),
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (hasPrevVerse) {
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = onJumpPrevVerse, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Previous Verse / Sutra",
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (hasNextVerse) {
                        Spacer(Modifier.width(2.dp))
                        IconButton(onClick = onJumpNextVerse, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = "Next Verse / Sutra",
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = { onCopy(CopyMode.VISIBLE) },
                                    onLongClick = { showCopyMenu = true }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = t(lang, "प्रतिलिपिः", "Copy"),
                                tint = textColor.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showCopyMenu,
                            onDismissRequest = { showCopyMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(t(lang, "पूर्णः मन्त्रः", "Whole mantra")) },
                                onClick = {
                                    showCopyMenu = false
                                    onCopy(CopyMode.MANTRA)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        t(
                                            lang,
                                            "मन्त्रः + टीका",
                                            "Mantra + selected commentary"
                                        )
                                    )
                                },
                                onClick = {
                                    showCopyMenu = false
                                    onCopy(CopyMode.MANTRA_WITH_TEEKA)
                                }
                            )
                            if (sectionUnitSa != null && sectionUnitEn != null) {
                                val sectionSa = sectionUnitSa
                                val sectionEn = sectionUnitEn
                                DropdownMenuItem(
                                    text = {
                                        Text(t(lang, wholeSa(sectionSa), "Whole $sectionEn"))
                                    },
                                    onClick = {
                                        showCopyMenu = false
                                        onCopy(CopyMode.SECTION)
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(t(lang, wholeSa(divisionUnitSa), "Whole $divisionUnitEn"))
                                },
                                onClick = {
                                    showCopyMenu = false
                                    onCopy(CopyMode.DIVISION)
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(t(lang, "फ़ाइल रूपेण रक्षतु…", "Save as .txt…")) },
                                onClick = {
                                    showCopyMenu = false
                                    showSaveMenu = true
                                }
                            )
                        }
                        DropdownMenu(
                            expanded = showSaveMenu,
                            onDismissRequest = { showSaveMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(t(lang, "दृश्यः पाठः", "Visible text")) },
                                onClick = { showSaveMenu = false; onSave(CopyMode.VISIBLE) }
                            )
                            DropdownMenuItem(
                                text = { Text(t(lang, "पूर्णः मन्त्रः", "Whole mantra")) },
                                onClick = { showSaveMenu = false; onSave(CopyMode.MANTRA) }
                            )
                            DropdownMenuItem(
                                text = { Text(t(lang, "मन्त्रः + टीका", "Mantra + selected commentary")) },
                                onClick = { showSaveMenu = false; onSave(CopyMode.MANTRA_WITH_TEEKA) }
                            )
                            if (sectionUnitSa != null && sectionUnitEn != null) {
                                val sectionSa = sectionUnitSa
                                val sectionEn = sectionUnitEn
                                DropdownMenuItem(
                                    text = { Text(t(lang, wholeSa(sectionSa), "Whole $sectionEn")) },
                                    onClick = { showSaveMenu = false; onSave(CopyMode.SECTION) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(t(lang, wholeSa(divisionUnitSa), "Whole $divisionUnitEn")) },
                                onClick = { showSaveMenu = false; onSave(CopyMode.DIVISION) }
                            )
                        }
                    }
                    IconButton(onClick = onToggleCollapse, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                            contentDescription = if (isCollapsed) "Expand commentary" else "Collapse commentary",
                            tint = textColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onToggleBookmark, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (showMoola && entry.moola.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = highlightQueryText(entry.moola, highlightQuery),
                    fontSize = (fontSize + 1f).sp,
                    lineHeight = (fontSize * lineSpacing).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor,
                    modifier = Modifier.clickable { onToggleCollapse() }
                )
            }

            if (!isCollapsed) {
                val activeTeekaItems = teekaOptions.mapNotNull { opt ->
                    if (opt.id in enabledTeekas) {
                        val teekaText = entry.teekas[opt.id]
                            ?: if (opt.id == teekaOptions.first().id) entry.teeka else ""
                        if (teekaText.isNotBlank()) opt to teekaText else null
                    } else null
                }
                val hasBhashyaBlock = showBhashya && entry.bhashya.isNotBlank()

                @Composable
                fun BhashyaBlock(modifier: Modifier = Modifier) {
                    Row(
                        modifier = modifier
                            .height(IntrinsicSize.Min)
                            .background(accentColor.copy(alpha = 0.06f), shape = MaterialTheme.shapes.small)
                            .padding(end = 10.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(accentColor)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "॥ $proseLabelSa ॥",
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = highlightQueryText(entry.bhashya, highlightQuery),
                                fontSize = fontSize.sp,
                                lineHeight = (fontSize * lineSpacing).sp,
                                color = textColor
                            )
                        }
                    }
                }

                @Composable
                fun TeekaBlocks(modifier: Modifier = Modifier) {
                    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        activeTeekaItems.forEach { (opt, teekaText) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .padding(start = 2.dp, end = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(accentColor.copy(alpha = 0.45f))
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "॥ ${opt.nameSa} ॥",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = highlightQueryText(teekaText, highlightQuery),
                                        fontSize = (fontSize - 1f).sp,
                                        lineHeight = (fontSize * (lineSpacing - 0.05f)).sp,
                                        color = textColor.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }

                if (sideBySide && hasBhashyaBlock && activeTeekaItems.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        BhashyaBlock(modifier = Modifier.weight(1f))
                        TeekaBlocks(modifier = Modifier.weight(1f))
                    }
                } else {
                    if (hasBhashyaBlock) {
                        Spacer(Modifier.height(12.dp))
                        BhashyaBlock(modifier = Modifier.fillMaxWidth())
                    }
                    if (activeTeekaItems.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        TeekaBlocks(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/** Layer selection shared between the reader and its settings sheet. */
data class ReaderLayersState(
    val showMoola: Boolean,
    val showBhashya: Boolean,
    val enabledTeekas: Set<String>,
    val teekaOptions: List<TeekaOption>,
    val sideBySide: Boolean,
    val useTwoPane: Boolean,
    val proseLabelSa: String = "श्रीशाङ्करभाष्यम्"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingSettingsSheet(
    lang: UiLanguage,
    uiLanguage: UiLanguage,
    onUiLanguageChanged: (UiLanguage) -> Unit,
    readingTheme: ReadingTheme,
    onThemeChanged: (ReadingTheme) -> Unit,
    sepiaWarmth: Float,
    onSepiaWarmthChanged: (Float) -> Unit,
    fontSize: Float,
    onFontSizeChanged: (Float) -> Unit,
    lineSpacing: Float,
    onLineSpacingChanged: (Float) -> Unit,
    tapZonesEnabled: Boolean,
    onTapZonesEnabledChanged: (Boolean) -> Unit,
    pageAnimationEnabled: Boolean = false,
    onPageAnimationEnabledChanged: (Boolean) -> Unit = {},
    volumeKeysEnabled: Boolean,
    onVolumeKeysEnabledChanged: (Boolean) -> Unit,
    keepScreenOn: Boolean,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    hideTopBar: Boolean,
    onHideTopBarChanged: (Boolean) -> Unit,
    autoHideSeconds: Int,
    onAutoHideSecondsChanged: (Int) -> Unit,
    orientationLock: OrientationLock,
    onOrientationLockChanged: (OrientationLock) -> Unit,
    brightness: Float,
    onBrightnessChanged: (Float) -> Unit,
    onDismiss: () -> Unit,
    layers: ReaderLayersState? = null,
    onLayersChanged: ((ReaderLayersState) -> Unit)? = null
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            Text(
                t(lang, "पठन-विन्यासः", "Reading settings"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (layers != null && onLayersChanged != null) {
                val layerState = layers
                val layerChanged = onLayersChanged
                SettingsSectionTitle(t(lang, "दृश्यम्", "Layers"))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppFilterChip(
                        selected = layerState.showMoola,
                        onClick = { layerChanged(layerState.copy(showMoola = !layerState.showMoola)) },
                        label = { Text(t(lang, "मूलम्", "Moola")) }
                    )
                    AppFilterChip(
                        selected = layerState.showBhashya,
                        onClick = { layerChanged(layerState.copy(showBhashya = !layerState.showBhashya)) },
                        label = { Text(t(lang, layerState.proseLabelSa, "Shankara Bhashya")) }
                    )
                    layerState.teekaOptions.forEach { opt ->
                        val isSelected = opt.id in layerState.enabledTeekas
                        AppFilterChip(
                            selected = isSelected,
                            onClick = {
                                val updated = if (isSelected) {
                                    layerState.enabledTeekas - opt.id
                                } else {
                                    layerState.enabledTeekas + opt.id
                                }
                                layerChanged(layerState.copy(enabledTeekas = updated))
                            },
                            label = { Text(opt.nameSa) }
                        )
                    }
                    if (layerState.useTwoPane && layerState.teekaOptions.isNotEmpty()) {
                        AppFilterChip(
                            selected = layerState.sideBySide,
                            onClick = { layerChanged(layerState.copy(sideBySide = !layerState.sideBySide)) },
                            label = { Text(t(lang, "पार्श्वे", "Side by side")) }
                        )
                    }
                }
            }

            SettingsSectionTitle(t(lang, "पठनम्", "Reading"))
            SettingsSwitchRow(
                label = t(lang, "स्पर्श-क्षेत्राणि", "Tap zones"),
                checked = tapZonesEnabled,
                onCheckedChange = onTapZonesEnabledChanged
            )
            SettingsSwitchRow(
                label = t(lang, "पृष्ठ-परिवर्तन-चलनम्", "Animate page turns"),
                checked = pageAnimationEnabled,
                onCheckedChange = onPageAnimationEnabledChanged
            )
            Text(
                t(lang, "न = तत्क्षणम्", "Off = instant"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            SettingsSwitchRow(
                label = t(lang, "शब्द-कुञ्जिकाः", "Volume keys"),
                checked = volumeKeysEnabled,
                onCheckedChange = onVolumeKeysEnabledChanged
            )
            SettingsSwitchRow(
                label = t(lang, "नेत्रं जागरयतु", "Keep screen on"),
                checked = keepScreenOn,
                onCheckedChange = onKeepScreenOnChanged
            )
            Text(
                t(lang, "स्वतः-लोपः", "Auto-hide bars"),
                style = MaterialTheme.typography.labelLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 3, 5).forEach { seconds ->
                    AppFilterChip(
                        selected = autoHideSeconds == seconds,
                        onClick = { onAutoHideSecondsChanged(seconds) },
                        label = { Text(autoHideLabel(lang, seconds)) }
                    )
                }
            }
            Text(
                t(lang, "दिशा", "Orientation"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 6.dp)
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrientationLock.entries.forEach { mode ->
                    AppFilterChip(
                        selected = orientationLock == mode,
                        onClick = { onOrientationLockChanged(mode) },
                        label = { Text(orientationLabel(lang, mode)) }
                    )
                }
            }

            SettingsSectionTitle(t(lang, "निमज्जनम्", "Immersive"))
            SettingsSwitchRow(
                label = t(lang, "शीर्ष-पट्टिकां लोपय", "Hide top bar"),
                checked = hideTopBar,
                onCheckedChange = onHideTopBarChanged
            )
            Text(
                t(
                    lang,
                    "मध्ये स्पृश्य पट्टिकाः पुनः दर्शयतु।",
                    "Tap the centre of the page to show the bars again."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SettingsSectionTitle(t(lang, "वर्ण-विन्यासः", "Display"))
            Text(t(lang, "वर्णः", "Theme"), style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReadingTheme.entries.forEach { theme ->
                    AppFilterChip(
                        selected = readingTheme == theme,
                        onClick = { onThemeChanged(theme) },
                        label = { Text(themeLabel(lang, theme)) }
                    )
                }
            }
            if (readingTheme == ReadingTheme.SEPIA) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        t(
                            lang,
                            "पत्र-च्छाया : ${(sepiaWarmth * 100).toInt()}%",
                            "Sepia warmth: ${(sepiaWarmth * 100).toInt()}%"
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(
                        onClick = { onSepiaWarmthChanged(DEFAULT_SEPIA_WARMTH) },
                        enabled = sepiaWarmth != DEFAULT_SEPIA_WARMTH,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = t(
                                lang,
                                "पत्र-च्छायां १५% इति पुनःस्थापय",
                                "Reset sepia warmth to 15%"
                            ),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
                Slider(
                    value = sepiaWarmth,
                    onValueChange = onSepiaWarmthChanged,
                    valueRange = 0f..1f
                )
            }
            Text(
                t(lang, "अक्षर-परिमाणम् : ${fontSize.toInt()}", "Text size: ${fontSize.toInt()}"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 6.dp)
            )
            Slider(
                value = fontSize,
                onValueChange = onFontSizeChanged,
                valueRange = 14f..28f
            )
            Text(
                t(
                    lang,
                    "पङ्क्ति-अन्तरालः : ${"%.2f".format(lineSpacing)}",
                    "Line spacing: ${"%.2f".format(lineSpacing)}"
                ),
                style = MaterialTheme.typography.labelLarge
            )
            Slider(
                value = lineSpacing,
                onValueChange = onLineSpacingChanged,
                valueRange = 1.3f..2.0f
            )
            SettingsSwitchRow(
                label = t(lang, "व्यवस्था-दीप्तिः", "System brightness"),
                checked = brightness < 0f,
                onCheckedChange = { useSystem ->
                    onBrightnessChanged(if (useSystem) -1f else 0.15f)
                }
            )
            if (brightness >= 0f) {
                Text(
                    t(
                        lang,
                        "दीप्तिः : ${(brightness * 100).toInt()}%",
                        "Brightness: ${(brightness * 100).toInt()}%"
                    ),
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = brightness.coerceIn(0.05f, 1f),
                    onValueChange = onBrightnessChanged,
                    valueRange = 0.05f..1f
                )
            }
            Text(
                t(lang, "भाषा", "Language"),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 6.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UiLanguage.entries.forEach { choice ->
                    AppFilterChip(
                        selected = uiLanguage == choice,
                        onClick = { onUiLanguageChanged(choice) },
                        label = { Text(choice.label) }
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** Chip with a solid filled selected state; no checkmark, no border, no inner band. */
@Composable
fun AppFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = if (selected) {
            null
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        }
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
            Box(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                label()
            }
        }
    }
}
