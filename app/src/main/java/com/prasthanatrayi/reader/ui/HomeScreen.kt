package com.prasthanatrayi.reader.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prasthanatrayi.reader.model.BookmarkItem
import com.prasthanatrayi.reader.model.CatalogItem
import com.prasthanatrayi.reader.model.GlobalSearchHit
import com.prasthanatrayi.reader.model.ReadingTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class CollectionDef(
    val id: String,
    val titleSa: String,
    val titleEn: String
)

private data class SubFilterDef(
    val id: String,
    val labelSa: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    catalog: List<CatalogItem>,
    bookmarks: List<BookmarkItem>,
    lastRead: Pair<String, Int>?,
    readingTheme: ReadingTheme,
    sepiaWarmth: Float,
    onThemeChanged: (ReadingTheme) -> Unit,
    onSepiaWarmthChanged: (Float) -> Unit,
    onRemoveBookmark: (BookmarkItem) -> Unit,
    onSearchAll: suspend (String) -> List<GlobalSearchHit>,
    onOpenBook: (CatalogItem, Int, String?, String?) -> Unit
) {
    val collections = remember {
        listOf(
            CollectionDef("prasthana", "प्रस्थानत्रयी", "Prasthana Trayi"),
            CollectionDef("prakarana", "प्रकरणग्रन्थाः", "Prakarana Granthas"),
            CollectionDef("stotra", "स्तोत्राणि", "Stotras"),
            CollectionDef("shishya", "शिष्यग्रन्थाः", "Disciple Works")
        )
    }

    val subFiltersMap = remember {
        mapOf(
            "prasthana" to listOf(
                SubFilterDef("all", "सर्वम्"),
                SubFilterDef("upanishad", "उपनिषदः"),
                SubFilterDef("brahmasutra", "ब्रह्मसूत्राणि"),
                SubFilterDef("gita", "भगवद्गीता")
            ),
            "prakarana" to listOf(
                SubFilterDef("all", "सर्वम्"),
                SubFilterDef("shankara", "आचार्यशङ्करः"),
                SubFilterDef("post", "इतरे आचार्याः")
            )
        )
    }

    var selectedCollection by remember { mutableStateOf("prasthana") }
    var selectedSubFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var showBookmarksView by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var globalHits by remember { mutableStateOf<List<GlobalSearchHit>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    BackHandler(enabled = showBookmarksView) {
        showBookmarksView = false
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val activeCollection = collections.find { it.id == selectedCollection } ?: collections.first()
    val activeSubFilters = subFiltersMap[selectedCollection].orEmpty()

    val filteredCatalog = remember(catalog, selectedCollection, selectedSubFilter, searchQuery) {
        if (searchQuery.isNotBlank()) {
            catalog.filter {
                it.titleSa.contains(searchQuery, ignoreCase = true) ||
                    it.titleEn.contains(searchQuery, ignoreCase = true) ||
                    it.authorSa.contains(searchQuery, ignoreCase = true) ||
                    it.teekaNameSa.contains(searchQuery, ignoreCase = true)
            }
        } else {
            catalog.filter { item ->
                item.collection == selectedCollection &&
                    (selectedSubFilter == "all" || item.category == selectedSubFilter)
            }
        }
    }

    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            globalHits = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(220)
        globalHits = onSearchAll(q)
        isSearching = false
    }

    @Composable
    fun DrawerSidebarContent(onItemSelected: () -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 18.dp)
        ) {
            Text(
                text = "अद्वैतग्रन्थावलिः",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
            Text(
                text = "Offline Library (${catalog.size} Texts)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))

            collections.forEach { col ->
                val count = catalog.count { it.collection == col.id }
                NavigationDrawerItem(
                    selected = !showBookmarksView && selectedCollection == col.id,
                    onClick = {
                        showBookmarksView = false
                        selectedCollection = col.id
                        selectedSubFilter = "all"
                        searchQuery = ""
                        onItemSelected()
                    },
                    label = {
                        Column {
                            Text(col.titleSa, fontWeight = FontWeight.Bold)
                            Text(
                                col.titleEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    badge = { Text(count.toString()) },
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))

            NavigationDrawerItem(
                selected = showBookmarksView,
                onClick = {
                    showBookmarksView = true
                    searchQuery = ""
                    onItemSelected()
                },
                icon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                label = { Text("चिह्नितानि (Bookmarks)") },
                badge = {
                    if (bookmarks.isNotEmpty()) Text(bookmarks.size.toString())
                }
            )
        }
    }

    @Composable
    fun HomeMainScaffold(showMenuButton: Boolean) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (showMenuButton) {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Open Library Menu")
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = if (showBookmarksView && searchQuery.isBlank()) "चिह्नितानि (Bookmarks)" else activeCollection.titleSa,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (showBookmarksView && searchQuery.isBlank()) "${bookmarks.size} Saved • अद्वैतग्रन्थावलिः" else "अद्वैतग्रन्थावलिः • Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showThemeDialog = true }) {
                            Icon(Icons.Default.Palette, contentDescription = "Theme")
                        }
                        BadgedBox(
                            badge = {
                                if (bookmarks.isNotEmpty()) {
                                    Badge { Text(bookmarks.size.toString()) }
                                }
                            }
                        ) {
                            IconButton(onClick = {
                                showBookmarksView = !showBookmarksView
                                if (showBookmarksView) searchQuery = ""
                            }) {
                                Icon(
                                    Icons.Default.Bookmark,
                                    contentDescription = "Bookmarks",
                                    tint = if (showBookmarksView) MaterialTheme.colorScheme.primary else LocalContentColor.current
                                )
                            }
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("ग्रन्थान्वेषणम्") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true
                )

                if (showBookmarksView && searchQuery.isBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { showBookmarksView = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("ग्रन्थावलिः (Library)")
                        }
                        Text(
                            text = "${bookmarks.size} Saved",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                    if (bookmarks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No bookmarks saved yet. Tap the bookmark icon while reading any mantra or shloka.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (isTablet) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 270.dp),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(bookmarks, key = { "bm_${it.bookId}_${it.chapterNumber}_${it.entryId}" }) { bm ->
                                HomeBookmarkCard(
                                    bm = bm,
                                    onClick = {
                                        val book = catalog.find { it.id == bm.bookId }
                                        if (book != null) {
                                            onOpenBook(book, bm.chapterNumber, bm.entryId, null)
                                        }
                                    },
                                    onRemove = { onRemoveBookmark(bm) }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(bookmarks, key = { "bm_${it.bookId}_${it.chapterNumber}_${it.entryId}" }) { bm ->
                                HomeBookmarkCard(
                                    bm = bm,
                                    onClick = {
                                        val book = catalog.find { it.id == bm.bookId }
                                        if (book != null) {
                                            onOpenBook(book, bm.chapterNumber, bm.entryId, null)
                                        }
                                    },
                                    onRemove = { onRemoveBookmark(bm) }
                                )
                            }
                        }
                    }
                } else {
                    if (lastRead != null && searchQuery.isBlank()) {
                        val lastItem = catalog.find { it.id == lastRead.first }
                        if (lastItem != null) {
                            ElevatedCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .clickable { onOpenBook(lastItem, lastRead.second, null, null) },
                                colors = CardDefaults.elevatedCardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.MenuBook,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Continue Reading",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            "${lastItem.titleSa} • Chapter ${lastRead.second}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (searchQuery.isBlank() && activeSubFilters.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeSubFilters.forEach { sf ->
                                FilterChip(
                                    selected = selectedSubFilter == sf.id,
                                    onClick = { selectedSubFilter = sf.id },
                                    label = { Text(sf.labelSa) }
                                )
                            }
                        }
                    } else if (isSearching) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }

                    if (isTablet) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 270.dp),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (filteredCatalog.isNotEmpty()) {
                                if (searchQuery.isNotBlank()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        Text(
                                            "Texts (${filteredCatalog.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                items(filteredCatalog, key = { "book_${it.id}" }) { item ->
                                    HomeBookCard(
                                        item = item,
                                        searchQuery = searchQuery,
                                        onClick = { onOpenBook(item, 1, null, null) }
                                    )
                                }
                            }

                            if (searchQuery.trim().length >= 2) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Text(
                                        text = if (isSearching) "Searching all texts..."
                                        else "Verse & Commentary Matches (${globalHits.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                items(
                                    globalHits,
                                    key = { "hit_${it.catalogItem.id}_${it.chapterNumber}_${it.entry.id}" }
                                ) { hit ->
                                    HomeSearchHitCard(
                                        hit = hit,
                                        searchQuery = searchQuery,
                                        onClick = {
                                            onOpenBook(
                                                hit.catalogItem,
                                                hit.chapterNumber,
                                                hit.entry.id,
                                                searchQuery.trim()
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (filteredCatalog.isNotEmpty()) {
                                if (searchQuery.isNotBlank()) {
                                    item {
                                        Text(
                                            "Texts (${filteredCatalog.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                items(filteredCatalog, key = { "book_${it.id}" }) { item ->
                                    HomeBookCard(
                                        item = item,
                                        searchQuery = searchQuery,
                                        onClick = { onOpenBook(item, 1, null, null) }
                                    )
                                }
                            }

                            if (searchQuery.trim().length >= 2) {
                                item {
                                    Text(
                                        text = if (isSearching) "Searching all texts..."
                                        else "Verse & Commentary Matches (${globalHits.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                items(
                                    globalHits,
                                    key = { "hit_${it.catalogItem.id}_${it.chapterNumber}_${it.entry.id}" }
                                ) { hit ->
                                    HomeSearchHitCard(
                                        hit = hit,
                                        searchQuery = searchQuery,
                                        onClick = {
                                            onOpenBook(
                                                hit.catalogItem,
                                                hit.chapterNumber,
                                                hit.entry.id,
                                                searchQuery.trim()
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isTablet) {
        Row(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .width(260.dp)
                    .fillMaxHeight()
            ) {
                DrawerSidebarContent(onItemSelected = {})
            }
            VerticalDivider()
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                HomeMainScaffold(showMenuButton = false)
            }
        }
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(modifier = Modifier.widthIn(max = 310.dp)) {
                    DrawerSidebarContent(onItemSelected = { scope.launch { drawerState.close() } })
                }
            }
        ) {
            HomeMainScaffold(showMenuButton = true)
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = {
                Text(
                    "वर्ण-विन्यासः (Theme)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReadingTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = readingTheme == theme,
                                onClick = { onThemeChanged(theme) },
                                label = { Text(theme.label) }
                            )
                        }
                    }
                    if (readingTheme == ReadingTheme.SEPIA) {
                        Text(
                            "Sepia Warmth / Dimming: ${(sepiaWarmth * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = sepiaWarmth,
                            onValueChange = onSepiaWarmthChanged,
                            valueRange = 0f..1f
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun HomeBookmarkCard(
    bm: BookmarkItem,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${bm.bookTitleSa} • ${bm.heading}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = bm.preview,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Default.BookmarkRemove,
                    contentDescription = "Remove bookmark",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HomeBookCard(
    item: CatalogItem,
    searchQuery: String,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = highlightQueryText(item.titleSa, searchQuery),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (item.teekaNames.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "+${item.teekaNames.size} व्याख्या",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = highlightQueryText(item.titleEn, searchQuery),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (item.authorSa.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = highlightQueryText(item.authorSa, searchQuery),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            val meta = buildString {
                if (item.teekaNameSa.isNotBlank()) {
                    append(item.teekaNameSa)
                    append(" • ")
                }
                append("${item.chapterCount} ${if (item.chapterCount == 1) "Chapter" else "Chapters"}")
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun HomeSearchHitCard(
    hit: GlobalSearchHit,
    searchQuery: String,
    onClick: () -> Unit
) {
    val snippet = remember(hit.entry.id, searchQuery) {
        extractMatchSnippet(hit.entry, searchQuery)
    }
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "${hit.catalogItem.titleSa} • Ch ${hit.chapterNumber} • ${hit.entry.heading}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            if (hit.entry.adhikarana.isNotBlank()) {
                Text(
                    text = highlightQueryText(hit.entry.adhikarana, searchQuery),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = highlightQueryText(snippet, searchQuery),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
