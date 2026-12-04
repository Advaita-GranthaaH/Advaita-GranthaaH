package com.prasthanatrayi.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prasthanatrayi.reader.model.BookmarkItem
import com.prasthanatrayi.reader.model.ReadingTheme
import com.prasthanatrayi.reader.model.ScriptureBook
import com.prasthanatrayi.reader.model.TeekaOption
import com.prasthanatrayi.reader.model.VerseEntry
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    book: ScriptureBook,
    initialChapter: Int,
    fontSize: Float,
    readingTheme: ReadingTheme,
    bookmarks: List<BookmarkItem>,
    onBack: () -> Unit,
    onChapterChanged: (Int) -> Unit,
    onFontSizeChanged: (Float) -> Unit,
    onThemeChanged: (ReadingTheme) -> Unit,
    onToggleBookmark: (BookmarkItem) -> Unit
) {
    var currentChapterNum by remember(book.id, initialChapter) {
        mutableIntStateOf(initialChapter.coerceIn(1, maxOf(1, book.chapters.size)))
    }
    var showMoola by remember { mutableStateOf(true) }
    var showBhashya by remember { mutableStateOf(true) }

    val teekaOptions = remember(book.id) {
        book.teekaOptions.ifEmpty {
            listOf(TeekaOption("default", book.teekaNameSa.ifBlank { "आनन्दगिरिटीका" }))
        }
    }
    var enabledTeekas by remember(book.id) {
        val defaultTeeka = if (book.id == "brahmasutra" && teekaOptions.any { it.id == "RP" }) {
            "RP"
        } else {
            teekaOptions.first().id
        }
        mutableStateOf(setOf(defaultTeeka))
    }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showNavigatorSheet by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingScrollEntryId by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val chapter = book.chapters.find { it.number == currentChapterNum } ?: book.chapters.firstOrNull()

    LaunchedEffect(currentChapterNum) {
        onChapterChanged(currentChapterNum)
    }

    val (bgColor, cardColor, textColor, accentColor) = when (readingTheme) {
        ReadingTheme.SEPIA -> listOf(
            Color(0xFFF6EFE2),
            Color(0xFFFCF8F0),
            Color(0xFF2B2118),
            Color(0xFF8B4513)
        )
        ReadingTheme.LIGHT -> listOf(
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

    val filteredEntries = remember(chapter, searchQuery) {
        val list = chapter?.entries ?: emptyList()
        if (searchQuery.isBlank()) list
        else list.filter { entry ->
            entry.moola.contains(searchQuery, ignoreCase = true) ||
                entry.bhashya.contains(searchQuery, ignoreCase = true) ||
                entry.teeka.contains(searchQuery, ignoreCase = true) ||
                entry.teekas.values.any { it.contains(searchQuery, ignoreCase = true) } ||
                entry.heading.contains(searchQuery, ignoreCase = true) ||
                entry.adhikarana.contains(searchQuery, ignoreCase = true)
        }
    }

    // Distinct sub-sections (e.g. Pada / Valli / Anuvaka / Khanda / Brahmana) in the current chapter
    val subSections = remember(chapter) {
        val list = chapter?.entries ?: emptyList()
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<Pair<String, String>>() // (subSectionName, firstEntryId)
        for (e in list) {
            if (e.subSection.isNotBlank() && seen.add(e.subSection)) {
                result.add(e.subSection to e.id)
            }
        }
        result
    }

    // Track the currently visible sub-section so the active Pada / Valli / Khanda chip stays highlighted
    val activeSubSection by remember(filteredEntries) {
        derivedStateOf {
            if (filteredEntries.isEmpty()) ""
            else {
                val idx = listState.firstVisibleItemIndex.coerceIn(0, filteredEntries.lastIndex)
                filteredEntries[idx].subSection
            }
        }
    }

    // Jump directly to requested entry once chapter/list updates
    LaunchedEffect(currentChapterNum, pendingScrollEntryId, filteredEntries) {
        val targetId = pendingScrollEntryId ?: return@LaunchedEffect
        val targetIndex = filteredEntries.indexOfFirst { it.id == targetId }
        if (targetIndex >= 0) {
            listState.scrollToItem(targetIndex)
            pendingScrollEntryId = null
        }
    }

    val activeSubIdx = subSections.indexOfFirst { it.first == activeSubSection }
    val hasPrevTarget = currentChapterNum > 1 || (subSections.size > 1 && activeSubIdx > 0)
    val hasNextTarget = currentChapterNum < book.chapters.size || (subSections.size > 1 && activeSubIdx in 0 until subSections.lastIndex)

    fun jumpToSubSection(firstEntryId: String) {
        if (searchQuery.isNotEmpty()) {
            searchQuery = ""
            pendingScrollEntryId = firstEntryId
        } else {
            val idx = filteredEntries.indexOfFirst { it.id == firstEntryId }
            if (idx >= 0) {
                scope.launch { listState.scrollToItem(idx) }
            }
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
            searchQuery = ""
            pendingScrollEntryId = lastSubFirstId ?: prevChap?.entries?.firstOrNull()?.id
            currentChapterNum--
        }
    }

    fun navigateNext() {
        if (subSections.size > 1 && activeSubIdx in 0 until subSections.lastIndex) {
            jumpToSubSection(subSections[activeSubIdx + 1].second)
        } else if (currentChapterNum < book.chapters.size) {
            searchQuery = ""
            currentChapterNum++
            scope.launch { listState.scrollToItem(0) }
        }
    }

    Scaffold(
        containerColor = bgColor,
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
                    Column(modifier = Modifier.clickable { showNavigatorSheet = true }) {
                        Text(
                            book.titleSa,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            chapter?.titleSa ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showNavigatorSheet = true }) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Section & Verse Navigator", tint = textColor)
                    }
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(Icons.Default.Search, contentDescription = "Search in chapter", tint = textColor)
                    }
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(Icons.Default.TextFields, contentDescription = "Display settings", tint = textColor)
                    }
                }
            )
        },
        bottomBar = {
            if (book.chapters.size > 1 || subSections.size > 1) {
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
                            Text("पूर्वः")
                        }
                        val centerLabel = if (subSections.size > 1 && activeSubSection.isNotBlank()) {
                            "Ch $currentChapterNum • $activeSubSection"
                        } else {
                            "Chapter $currentChapterNum / ${book.chapters.size}"
                        }
                        Text(
                            centerLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable { showNavigatorSheet = true }
                        )
                        TextButton(
                            onClick = { navigateNext() },
                            enabled = hasNextTarget
                        ) {
                            Text("अग्रिमः")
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
                    placeholder = { Text("Search in this chapter...") },
                    singleLine = true
                )
            }

            // Layer toggles: Moola / Shankara Bhashya / Teekas (switchable & toggleable)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = showMoola,
                    onClick = { showMoola = !showMoola },
                    label = { Text("मूलम्") }
                )
                FilterChip(
                    selected = showBhashya,
                    onClick = { showBhashya = !showBhashya },
                    label = { Text("शाङ्करभाष्यम्") }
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
            }

            // Chapter chips (for multi-chapter texts)
            if (book.chapters.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    book.chapters.forEach { ch ->
                        AssistChip(
                            onClick = {
                                currentChapterNum = ch.number
                                scope.launch { listState.scrollToItem(0) }
                            },
                            label = {
                                Text(
                                    "${ch.number}. ${ch.titleSa}",
                                    maxLines = 1,
                                    fontWeight = if (ch.number == currentChapterNum) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (ch.number == currentChapterNum) accentColor.copy(alpha = 0.2f) else cardColor,
                                labelColor = if (ch.number == currentChapterNum) accentColor else textColor
                            )
                        )
                    }
                }
            }

            // Sub-section quick-jump chips (Pada / Valli / Anuvaka / Khanda / Brahmana)
            if (subSections.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subSections.forEach { (secName, firstId) ->
                        val isActive = secName == activeSubSection
                        AssistChip(
                            onClick = { jumpToSubSection(firstId) },
                            label = {
                                Text(
                                    secName,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (isActive) accentColor.copy(alpha = 0.2f) else cardColor,
                                labelColor = if (isActive) accentColor else textColor
                            )
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredEntries, key = { it.id }) { entry ->
                    val isBookmarked = bookmarks.any {
                        it.bookId == book.id && it.chapterNumber == currentChapterNum && it.entryId == entry.id
                    }
                    VerseCard(
                        entry = entry,
                        teekaOptions = teekaOptions,
                        enabledTeekas = enabledTeekas,
                        showMoola = showMoola,
                        showBhashya = showBhashya,
                        fontSize = fontSize,
                        cardColor = cardColor,
                        textColor = textColor,
                        accentColor = accentColor,
                        isBookmarked = isBookmarked,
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

    if (showNavigatorSheet) {
        NavigatorBottomSheet(
            book = book,
            currentChapterNum = currentChapterNum,
            accentColor = accentColor,
            onDismiss = { showNavigatorSheet = false },
            onSelectEntry = { chapNum, entryId ->
                showNavigatorSheet = false
                if (chapNum != currentChapterNum || searchQuery.isNotEmpty()) {
                    searchQuery = ""
                    pendingScrollEntryId = entryId
                    currentChapterNum = chapNum
                } else {
                    val idx = chapter?.entries?.indexOfFirst { it.id == entryId } ?: -1
                    if (idx >= 0) {
                        scope.launch { listState.scrollToItem(idx) }
                    }
                }
            }
        )
    }

    if (showSettingsSheet) {
        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text("पठन-विन्यासः (Reading Settings)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                Text("Font Size: ${fontSize.toInt()} sp", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = fontSize,
                    onValueChange = onFontSizeChanged,
                    valueRange = 14f..28f
                )
                Spacer(Modifier.height(12.dp))
                Text("Theme", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadingTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = readingTheme == theme,
                            onClick = { onThemeChanged(theme) },
                            label = { Text(theme.label) }
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NavigatorBottomSheet(
    book: ScriptureBook,
    currentChapterNum: Int,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSelectEntry: (chapterNum: Int, entryId: String) -> Unit
) {
    var navChapterNum by remember(currentChapterNum) { mutableIntStateOf(currentChapterNum) }
    var filterAdhikaranaOnly by remember { mutableStateOf(false) }

    val navChapter = book.chapters.find { it.number == navChapterNum } ?: book.chapters.firstOrNull()
    val hasAdhikaranas = remember(navChapter) {
        navChapter?.entries?.any { it.adhikarana.isNotBlank() } == true
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "विषयसूची (Navigator)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        book.titleSa,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
                if (hasAdhikaranas) {
                    FilterChip(
                        selected = filterAdhikaranaOnly,
                        onClick = { filterAdhikaranaOnly = !filterAdhikaranaOnly },
                        label = { Text("अधिकरणानि") }
                    )
                }
            }

            if (book.chapters.size > 1) {
                Spacer(Modifier.height(8.dp))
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
                    .heightIn(max = 440.dp),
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
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun VerseCard(
    entry: VerseEntry,
    teekaOptions: List<TeekaOption>,
    enabledTeekas: Set<String>,
    showMoola: Boolean,
    showBhashya: Boolean,
    fontSize: Float,
    cardColor: Color,
    textColor: Color,
    accentColor: Color,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit
) {
    ElevatedCard(
        colors = CardDefaults.elevatedCardColors(containerColor = cardColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (entry.adhikarana.isNotBlank()) {
                Surface(
                    color = accentColor.copy(alpha = 0.14f),
                    shape = MaterialTheme.shapes.extraSmall,
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Text(
                        text = entry.adhikarana,
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.heading,
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onToggleBookmark, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = accentColor
                    )
                }
            }

            if (showMoola && entry.moola.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = entry.moola,
                    fontSize = (fontSize + 1f).sp,
                    lineHeight = (fontSize * 1.55f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
            }

            if (showBhashya && entry.bhashya.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(accentColor.copy(alpha = 0.08f), shape = MaterialTheme.shapes.small)
                        .padding(10.dp)
                ) {
                    Column {
                        Text(
                            text = "॥ श्रीशाङ्करभाष्यम् ॥",
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = entry.bhashya,
                            fontSize = fontSize.sp,
                            lineHeight = (fontSize * 1.55f).sp,
                            color = textColor
                        )
                    }
                }
            }

            teekaOptions.forEach { opt ->
                if (opt.id in enabledTeekas) {
                    val teekaText = entry.teekas[opt.id]
                        ?: if (opt.id == teekaOptions.first().id) entry.teeka else ""
                    if (teekaText.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = "॥ ${opt.nameSa} ॥",
                                style = MaterialTheme.typography.labelMedium,
                                color = accentColor,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = teekaText,
                                fontSize = (fontSize - 1f).sp,
                                lineHeight = (fontSize * 1.5f).sp,
                                color = textColor.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
        }
    }
}
