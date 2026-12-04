package net.advaitasharada.prasthanatrayi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.advaitasharada.prasthanatrayi.model.BookmarkItem
import net.advaitasharada.prasthanatrayi.model.ReadingTheme
import net.advaitasharada.prasthanatrayi.model.ScriptureBook
import net.advaitasharada.prasthanatrayi.model.VerseEntry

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
    var showTeeka by remember { mutableStateOf(true) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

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
        else list.filter {
            it.moola.contains(searchQuery, ignoreCase = true) ||
                it.bhashya.contains(searchQuery, ignoreCase = true) ||
                it.teeka.contains(searchQuery, ignoreCase = true) ||
                it.heading.contains(searchQuery, ignoreCase = true)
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
                    Column {
                        Text(book.titleSa, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            chapter?.titleSa ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                },
                actions = {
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
            if (book.chapters.size > 1) {
                Surface(color = cardColor, tonalElevation = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { if (currentChapterNum > 1) currentChapterNum-- },
                            enabled = currentChapterNum > 1
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                            Text("पूर्वः")
                        }
                        Text(
                            "Section $currentChapterNum / ${book.chapters.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = textColor
                        )
                        TextButton(
                            onClick = { if (currentChapterNum < book.chapters.size) currentChapterNum++ },
                            enabled = currentChapterNum < book.chapters.size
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
                    placeholder = { Text("Search in this section...") },
                    singleLine = true
                )
            }

            // Layer toggles: Moola / Shankara Bhashya / Anandagiri Teeka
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
                FilterChip(
                    selected = showTeeka,
                    onClick = { showTeeka = !showTeeka },
                    label = { Text(book.teekaNameSa.ifBlank { "आनन्दगिरिटीका" }) }
                )
            }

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
                            onClick = { currentChapterNum = ch.number },
                            label = {
                                Text(
                                    "${ch.number}",
                                    fontWeight = if (ch.number == currentChapterNum) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = if (ch.number == currentChapterNum) accentColor.copy(alpha = 0.2f) else cardColor
                            )
                        )
                    }
                }
            }

            LazyColumn(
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
                        teekaLabel = book.teekaNameSa.ifBlank { "आनन्दगिरिटीका" },
                        showMoola = showMoola,
                        showBhashya = showBhashya,
                        showTeeka = showTeeka,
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

@Composable
private fun VerseCard(
    entry: VerseEntry,
    teekaLabel: String,
    showMoola: Boolean,
    showBhashya: Boolean,
    showTeeka: Boolean,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.heading,
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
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

            if (showTeeka && entry.teeka.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = "॥ $teekaLabel ॥",
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = entry.teeka,
                        fontSize = (fontSize - 1f).sp,
                        lineHeight = (fontSize * 1.5f).sp,
                        color = textColor.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}
