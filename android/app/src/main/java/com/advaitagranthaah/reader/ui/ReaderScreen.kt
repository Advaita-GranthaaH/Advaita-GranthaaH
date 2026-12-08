package com.advaitagranthaah.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.advaitagranthaah.reader.model.BookmarkItem
import com.advaitagranthaah.reader.model.ReadingTheme
import com.advaitagranthaah.reader.model.ScriptureBook
import com.advaitagranthaah.reader.model.TeekaOption
import com.advaitagranthaah.reader.model.VerseEntry
import kotlinx.coroutines.launch

private data class BookSearchHit(
    val chapterNumber: Int,
    val chapterTitleSa: String,
    val entry: VerseEntry
)

@OptIn(ExperimentalMaterial3Api::class)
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
    onFontSizeChanged: (Float) -> Unit,
    onSepiaWarmthChanged: (Float) -> Unit,
    onLineSpacingChanged: (Float) -> Unit,
    onThemeChanged: (ReadingTheme) -> Unit,
    onToggleBookmark: (BookmarkItem) -> Unit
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
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeHighlightQuery by remember(book.id, initialHighlightQuery) {
        mutableStateOf(initialHighlightQuery.orEmpty())
    }
    var pendingScrollEntryId by remember(book.id, initialEntryId) { mutableStateOf(initialEntryId) }
    var collapsedEntries by remember(book.id, currentChapterNum) { mutableStateOf(emptySet<String>()) }

    val config = LocalConfiguration.current
    val isTablet = config.smallestScreenWidthDp >= 600
    val useTwoPane = isTablet && config.screenWidthDp >= 720
    var showTabletToc by remember { mutableStateOf(true) }
    var sideBySide by remember(book.id) { mutableStateOf(true) }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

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

    val activeSubIdx = subSections.indexOfFirst { it.first == activeSubSection }
    val hasPrevTarget = currentChapterNum > 1 || (subSections.size > 1 && activeSubIdx > 0)
    val hasNextTarget = currentChapterNum < book.chapters.size || (subSections.size > 1 && activeSubIdx in 0 until subSections.lastIndex)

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

    fun jumpToSubSection(firstEntryId: String) {
        val idx = entries.indexOfFirst { it.id == firstEntryId }
        if (idx >= 0) {
            scope.launch { listState.scrollToItem(idx) }
        }
    }

    fun navigatePrev() {
        if (subSections.size > 1 && activeSubIdx > 0) {
            jumpToSubSection(subSections[activeSubIdx - 1].second)
        } else if (currentChapterNum > 1) {
            val prevChap = book.chapters.find { it.number == currentChapterNum - 1 }
            val lastSub = prevChap?.entries?.lastOrNull { it.subSection.isNotBlank() }?.subSection
            val lastSubFirstId = if (lastSub != null) {
                prevChap.entries.firstOrNull { it.subSection == lastSub }?.id
            } else null
            pendingScrollEntryId = lastSubFirstId ?: prevChap?.entries?.firstOrNull()?.id
            currentChapterNum--
        }
    }

    fun navigateNext() {
        if (subSections.size > 1 && activeSubIdx in 0 until subSections.lastIndex) {
            jumpToSubSection(subSections[activeSubIdx + 1].second)
        } else if (currentChapterNum < book.chapters.size) {
            currentChapterNum++
            scope.launch { listState.scrollToItem(0) }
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
        Scaffold(
            modifier = modifier,
            containerColor = bgColor,
            snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = cardColor,
                    titleContentColor = textColor
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                title = {
                    Column(
                        modifier = Modifier.clickable {
                            if (useTwoPane) showTabletToc = !showTabletToc
                            else scope.launch { drawerState.open() }
                        }
                    ) {
                        Text(
                            book.titleSa,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            chapter?.titleSa ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (useTwoPane) showTabletToc = !showTabletToc
                            else scope.launch { drawerState.open() }
                        }
                    ) {
                        Icon(Icons.Default.Menu, contentDescription = "Section & Verse Navigator", tint = textColor)
                    }
                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) searchQuery = ""
                    }) {
                        Icon(Icons.Default.Search, contentDescription = "Search in book", tint = textColor)
                    }
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(Icons.Default.TextFields, contentDescription = "Display settings", tint = textColor)
                    }
                }
            )
        },
        bottomBar = {
            if (searchQuery.isBlank() && (book.chapters.size > 1 || subSections.size > 1)) {
                Surface(color = cardColor, tonalElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { navigatePrev() },
                            enabled = hasPrevTarget
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                            Text(t(lang, "पूर्वः", "Previous"))
                        }
                        val centerLabel = if (subSections.size > 1 && activeSubSection.isNotBlank()) {
                            "${if (lang == UiLanguage.EN) book.divisionSingularEn() else book.divisionSingular()} $currentChapterNum • $activeSubSection"
                        } else {
                            "${if (lang == UiLanguage.EN) book.divisionSingularEn() else book.divisionSingular()} $currentChapterNum / ${book.chapters.size}"
                        }
                        Text(
                            centerLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable {
                                    if (useTwoPane) showTabletToc = !showTabletToc
                                    else scope.launch { drawerState.open() }
                                }
                        )
                        TextButton(
                            onClick = { navigateNext() },
                            enabled = hasNextTarget
                        ) {
                            Text(t(lang, "अग्रिमः", "Next"))
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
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

            // Layer toggles: Moola / Shankara Bhashya / Teekas
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = showMoola,
                    onClick = { showMoola = !showMoola },
                    label = { Text(t(lang, "मूलम्", "Moola")) }
                )
                FilterChip(
                    selected = showBhashya,
                    onClick = { showBhashya = !showBhashya },
                    label = { Text(book.proseLabelSa.ifBlank { "श्रीशाङ्करभाष्यम्" }) }
                )
                teekaOptions.forEach { opt ->
                    val isSelected = opt.id in enabledTeekas
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            enabledTeekas = if (isSelected) {
                                enabledTeekas - opt.id
                            } else {
                                enabledTeekas + opt.id
                            }
                        },
                        label = { Text(opt.nameSa) }
                    )
                }
                if (useTwoPane && teekaOptions.isNotEmpty()) {
                    FilterChip(
                        selected = sideBySide,
                        onClick = { sideBySide = !sideBySide },
                        label = { Text(t(lang, "पार्श्वे", "Side by side")) }
                    )
                }
            }

            // Single Compact Breadcrumb Bar + Next Section (↓)
            if (searchQuery.isBlank() && (book.chapters.size > 1 || subSections.isNotEmpty())) {
                Surface(
                    color = cardColor.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val breadcrumbText = buildString {
                            if (book.chapters.size > 1) {
                                append("$currentChapterNum. ${chapter?.titleSa ?: ""}")
                            }
                            if (activeSubSection.isNotBlank()) {
                                if (isNotEmpty()) append(" › ")
                                append(activeSubSection)
                            } else if (isEmpty()) {
                                append(chapter?.titleSa ?: book.titleSa)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (useTwoPane) showTabletToc = !showTabletToc
                                    else scope.launch { drawerState.open() }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = breadcrumbText,
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Default.KeyboardArrowDown,
                                contentDescription = "Open Navigator",
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        if (hasPrevTarget && subSections.size > 1) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = accentColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable { navigatePrev() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.ArrowUpward,
                                        contentDescription = "Previous Section",
                                        tint = accentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = if (book.id == "brahmasutra") "पूर्वः पादः" else "पूर्वः विभागः",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (hasNextTarget && subSections.size > 1) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = accentColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable { navigateNext() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (book.id == "brahmasutra") "अग्रिमः पादः" else "अग्रिमः विभागः",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        Icons.Default.ArrowDownward,
                                        contentDescription = "Next Section",
                                        tint = accentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (searchQuery.isNotBlank()) {
                Text(
                    text = "${wholeBookHits.size} फलानि • ${book.titleSa}",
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
                                    text = "${book.divisionSingular()} ${hit.chapterNumber} (${hit.chapterTitleSa}) • ${hit.entry.heading}",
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
                Box(
                    modifier = Modifier.fillMaxSize(),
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
                                onCopy = {
                                    val copied = buildString {
                                        if (entry.moola.isNotBlank()) appendLine(entry.moola)
                                        if (showBhashya && entry.bhashya.isNotBlank()) {
                                            appendLine()
                                            appendLine("॥ ${book.proseLabelSa.ifBlank { "श्रीशाङ्करभाष्यम्" }} ॥")
                                            appendLine(entry.bhashya)
                                        }
                                        teekaOptions.forEach { opt ->
                                            if (opt.id in enabledTeekas) {
                                                val t = entry.teekas[opt.id]
                                                    ?: if (opt.id == teekaOptions.first().id) entry.teeka else ""
                                                if (t.isNotBlank()) {
                                                    appendLine()
                                                    appendLine("॥ ${opt.nameSa} ॥")
                                                    appendLine(t)
                                                }
                                            }
                                        }
                                        append("\n— ${book.titleSa} (${entry.heading})")
                                    }.trim()
                                    clipboard.setText(AnnotatedString(copied))
                                    scope.launch {
                                        snackbarHostState.showSnackbar("सन्दर्भसहितं प्रतिलिपितम्")
                                    }
                                },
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
        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(t(lang, "पठन-विन्यासः", "Reading settings"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))

                Text(t(lang, "भाषा", "Language"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UiLanguage.entries.forEach { choice ->
                        FilterChip(
                            selected = uiLanguage == choice,
                            onClick = { onUiLanguageChanged(choice) },
                            label = { Text(choice.label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                Text(t(lang, "अक्षर-परिमाणम् : ${fontSize.toInt()}", "Text size: ${fontSize.toInt()}"), style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = fontSize,
                    onValueChange = onFontSizeChanged,
                    valueRange = 14f..28f
                )

                Spacer(Modifier.height(8.dp))
                Text(t(lang, "पङ्क्ति-अन्तरालः : ${"%.2f".format(lineSpacing)}", "Line spacing: ${"%.2f".format(lineSpacing)}"), style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = lineSpacing,
                    onValueChange = onLineSpacingChanged,
                    valueRange = 1.3f..2.0f
                )

                if (readingTheme == ReadingTheme.SEPIA) {
                    Spacer(Modifier.height(8.dp))
                    Text(t(lang, "पत्र-च्छाया : ${(sepiaWarmth * 100).toInt()}%", "Sepia warmth: ${(sepiaWarmth * 100).toInt()}%"), style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = sepiaWarmth,
                        onValueChange = onSepiaWarmthChanged,
                        valueRange = 0f..1f
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text(t(lang, "वर्ण-विन्यासः", "Theme"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReadingTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = readingTheme == theme,
                            onClick = { onThemeChanged(theme) },
                            label = { Text(themeLabel(lang, theme)) }
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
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
                    FilterChip(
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
                        FilterChip(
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
    onJumpPrevAdhikarana: () -> Unit,
    onJumpNextAdhikarana: () -> Unit,
    onJumpPrevVerse: () -> Unit,
    onJumpNextVerse: () -> Unit,
    onToggleCollapse: () -> Unit,
    onCopy: () -> Unit,
    onToggleBookmark: () -> Unit
) {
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
                    IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy with citation",
                            tint = textColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(16.dp)
                        )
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
