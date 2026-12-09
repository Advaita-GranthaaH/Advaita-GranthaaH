package com.advaitagranthaah.reader.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.advaitagranthaah.reader.data.DEFAULT_SEPIA_WARMTH
import com.advaitagranthaah.reader.data.LastReadPosition
import com.advaitagranthaah.reader.data.OrientationLock
import com.advaitagranthaah.reader.model.BookmarkItem
import com.advaitagranthaah.reader.model.CatalogItem
import com.advaitagranthaah.reader.model.GlobalSearchHit
import com.advaitagranthaah.reader.model.ReadingTheme
import kotlinx.coroutines.delay

/** The four collection tabs, first tab is the whole library. */
private data class CollectionTab(val id: String, val titleSa: String, val titleEn: String)

private val collectionTabs = listOf(
    CollectionTab("all", "सर्वम्", "All"),
    CollectionTab("prasthana", "प्रस्थानत्रयी", "Prasthanatrayi"),
    CollectionTab("prakarana", "प्रकरणग्रन्थाः", "Prakarana Granthas"),
    CollectionTab("stotra", "स्तोत्राणि", "Stotras"),
    CollectionTab("shishya", "शिष्यग्रन्थाः", "Disciple Works")
)

private const val RELEASES_URL = "https://github.com/GranthaSangraha/Advaita-GranthaaH/releases"
private const val WEBSITE_URL = "https://advaita-granthaah.github.io/"
private const val GITHUB_URL = "https://github.com/GranthaSangraha/Advaita-GranthaaH"

/** Bottom-bar destinations. Display and overflow are menus, not tabs. */
private enum class LibraryTab { LIBRARY, BOOKMARKS, SEARCH }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    catalog: List<CatalogItem>,
    bookmarks: List<BookmarkItem>,
    lastRead: LastReadPosition?,
    readingTheme: ReadingTheme,
    sepiaWarmth: Float,
    fontSize: Float,
    lineSpacing: Float,
    uiLanguage: UiLanguage,
    onUiLanguageChanged: (UiLanguage) -> Unit,
    initialShowOnboarding: Boolean = false,
    onOnboardingCompleted: () -> Unit = {},
    onThemeChanged: (ReadingTheme) -> Unit,
    onSepiaWarmthChanged: (Float) -> Unit,
    onRemoveBookmark: (BookmarkItem) -> Unit,
    onSearchAll: suspend (String) -> List<GlobalSearchHit>,
    onOpenBook: (CatalogItem, Int, String?, String?) -> Unit,
    onFontSizeChanged: (Float) -> Unit = {},
    onLineSpacingChanged: (Float) -> Unit = {},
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
    onBrightnessChanged: (Float) -> Unit = {}
) {
    val lang = uiLanguage
    val context = LocalContext.current
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600

    var tab by remember { mutableStateOf(LibraryTab.LIBRARY) }
    var collection by rememberSaveable { mutableStateOf("all") }
    var categoryFilter by rememberSaveable { mutableStateOf("all") }
    var query by remember { mutableStateOf("") }
    var globalHits by remember { mutableStateOf<List<GlobalSearchHit>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showDisplay by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showOnboarding by rememberSaveable { mutableStateOf(initialShowOnboarding) }
    val searchFocus = remember { FocusRequester() }
    var searchFocusTick by remember { mutableIntStateOf(0) }

    // Tour anchors, measured in root coordinates like the overlay expects.
    val tourTargets = remember { mutableStateMapOf<TourTargetId, Rect>() }
    fun Modifier.tourTarget(id: TourTargetId): Modifier = this.onGloballyPositioned { coords ->
        val bounds = coords.boundsInRoot()
        if (!bounds.isEmpty) tourTargets[id] = bounds
    }

    LaunchedEffect(searchFocusTick) {
        if (searchFocusTick > 0) runCatching { searchFocus.requestFocus() }
    }
    BackHandler(enabled = showOnboarding) { showOnboarding = false }
    BackHandler(enabled = tab != LibraryTab.LIBRARY) { tab = LibraryTab.LIBRARY }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    // Debounced whole-library search, shared by the search tab.
    LaunchedEffect(query) {
        val q = query.trim()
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

    val lastReadItem = remember(catalog, lastRead) {
        lastRead?.let { position -> catalog.find { it.id == position.bookId } }
    }

    val visibleCatalog = remember(catalog, collection, categoryFilter) {
        catalog.filter { item ->
            (collection == "all" || item.collection == collection) &&
                (categoryFilter == "all" || item.category == categoryFilter)
        }
    }

    // Sticky group headers only when the view spans more than one category.
    val groups = remember(visibleCatalog) {
        visibleCatalog.groupBy { it.category }.toList()
    }

    val isBookmarksTab = tab == LibraryTab.BOOKMARKS
    val isSearchTab = tab == LibraryTab.SEARCH

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when {
                                isBookmarksTab -> t(lang, "चिह्नितानि", "Bookmarks")
                                isSearchTab -> t(lang, "अन्वेषणम्", "Search")
                                else -> t(lang, "अद्वैतग्रन्थाः", "Advaita GranthaaH")
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBookmarksTab) {
                                t(lang, "${bookmarks.size} चिह्नितानि", "${bookmarks.size} bookmarks")
                            } else {
                                t(lang, "${catalog.size} ग्रन्थाः", "${catalog.size} texts")
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (!isBookmarksTab && !isSearchTab) {
                        IconButton(
                            onClick = { showDisplay = true },
                            modifier = Modifier.tourTarget(TourTargetId.THEME)
                        ) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = t(lang, "प्रदर्शनम्", "Display")
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflow = true }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = t(lang, "अधिकम्", "More")
                            )
                        }
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                            DropdownMenuItem(
                                text = { Text(t(lang, "विन्यासः", "Settings")) },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = { showOverflow = false; showDisplay = true }
                            )
                            DropdownMenuItem(
                                text = { Text(t(lang, "स्वागत-परिचयः", "Welcome")) },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = { showOverflow = false; showOnboarding = true }
                            )
                            DropdownMenuItem(
                                text = { Text(t(lang, "अद्यतनानि", "Updates")) },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = { showOverflow = false; showAbout = true }
                            )
                            DropdownMenuItem(
                                text = { Text(t(lang, "जालस्थानम्", "Website")) },
                                leadingIcon = { Icon(Icons.Default.Public, contentDescription = null) },
                                onClick = { showOverflow = false; openUrl(WEBSITE_URL) }
                            )
                            DropdownMenuItem(
                                text = { Text("GitHub") },
                                leadingIcon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                                onClick = { showOverflow = false; openUrl(GITHUB_URL) }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == LibraryTab.LIBRARY,
                    onClick = { tab = LibraryTab.LIBRARY },
                    icon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                    label = { NavLabel(t(lang, "ग्रन्थालयः", "Library")) }
                )
                NavigationBarItem(
                    selected = tab == LibraryTab.BOOKMARKS,
                    onClick = { tab = LibraryTab.BOOKMARKS },
                    modifier = Modifier.tourTarget(TourTargetId.BOOKMARK),
                    icon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                    label = { NavLabel(t(lang, "चिह्नितानि", "Bookmarks")) }
                )
                NavigationBarItem(
                    selected = tab == LibraryTab.SEARCH,
                    modifier = Modifier.tourTarget(TourTargetId.SEARCH),
                    onClick = {
                        tab = LibraryTab.SEARCH
                        searchFocusTick++
                    },
                    icon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { NavLabel(t(lang, "अन्वेषणम्", "Search")) }
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                LibraryTab.LIBRARY -> {
                    CollectionTabRow(
                        lang = lang,
                        modifier = Modifier.tourTarget(TourTargetId.FILTERS),
                        selected = collection,
                        onSelect = {
                            collection = it
                            categoryFilter = "all"
                        }
                    )
                    CategoryChips(
                        lang = lang,
                        collection = collection,
                        selected = categoryFilter,
                        onSelect = { categoryFilter = it }
                    )
                    LibraryList(
                        lang = lang,
                        isTablet = isTablet,
                        groups = groups,
                        continueItem = lastReadItem,
                        continueTarget = lastRead,
                        onContinue = { item, chapter, entryId ->
                            onOpenBook(item, chapter, entryId, null)
                        },
                        onOpen = { item -> onOpenBook(item, 1, null, null) },
                        firstRowTarget = Modifier.tourTarget(TourTargetId.FIRST_BOOK)
                    )
                }

                LibraryTab.BOOKMARKS -> BookmarksList(
                    lang = lang,
                    bookmarks = bookmarks,
                    isTablet = isTablet,
                    catalog = catalog,
                    onOpen = { bm ->
                        catalog.find { it.id == bm.bookId }?.let { book ->
                            onOpenBook(book, bm.chapterNumber, bm.entryId, null)
                        }
                    },
                    onRemove = onRemoveBookmark
                )

                LibraryTab.SEARCH -> SearchPane(
                    lang = lang,
                    query = query,
                    onQueryChange = { query = it },
                    focusRequester = searchFocus,
                    isSearching = isSearching,
                    hits = globalHits,
                    catalogSize = catalog.size,
                    isTablet = isTablet,
                    onOpenHit = { hit ->
                        onOpenBook(hit.catalogItem, hit.chapterNumber, hit.entry.id, query.trim())
                    }
                )
            }
        }
    }

    if (showDisplay) {
        DisplaySheet(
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
            onDismiss = { showDisplay = false }
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("अद्वैतग्रन्थाः", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    t(
                        lang,
                        "अद्यतनानि जालचालकेन उद्घाट्यन्ते। स्थापनाय अनुमतयः न आवश्यक्यः।",
                        "Updates open in your browser. This app requests no network permission."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text(t(lang, "पिधानम्", "Close"))
                }
            },
            dismissButton = {
                TextButton(onClick = { openUrl(RELEASES_URL) }) {
                    Text(t(lang, "अद्यतनं पश्य", "Releases"))
                }
            }
        )
    }

    if (showOnboarding && tab == LibraryTab.LIBRARY) {
        OnboardingTourOverlay(
            targets = tourTargets,
            onFinish = {
                showOnboarding = false
                onOnboardingCompleted()
            }
        )
    }
}

@Composable
private fun NavLabel(text: String) {
    Text(
        text = text,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelSmall
    )
}

@Composable
private fun CollectionTabRow(
    lang: UiLanguage,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val index = collectionTabs.indexOfFirst { it.id == selected }.coerceAtLeast(0)
    ScrollableTabRow(
        selectedTabIndex = index,
        modifier = modifier,
        edgePadding = 12.dp,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        collectionTabs.forEachIndexed { i, tab ->
            Tab(
                selected = i == index,
                onClick = { onSelect(tab.id) },
                text = {
                    Text(
                        t(lang, tab.titleSa, tab.titleEn),
                        fontWeight = if (i == index) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            )
        }
    }
}

/** Category filter as a compact row beneath the tabs; "all" shows every group. */
@Composable
private fun CategoryChips(
    lang: UiLanguage,
    collection: String,
    selected: String,
    onSelect: (String) -> Unit
) {
    val categories = remember(collection) {
        when (collection) {
            "prasthana" -> listOf("upanishad", "brahmasutra", "gita")
            "prakarana" -> listOf("shankara", "post")
            else -> emptyList()
        }
    }
    if (categories.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (listOf("all") + categories).forEach { cat ->
            FilterChip(
                selected = selected == cat,
                onClick = { onSelect(cat) },
                label = {
                    Text(
                        if (cat == "all") t(lang, "सर्वम्", "All")
                        else t(lang, categoryLabelSa(cat), categoryLabelEn(cat)),
                        maxLines = 1
                    )
                }
            )
        }
    }
}

@Composable
private fun LibraryList(
    lang: UiLanguage,
    isTablet: Boolean,
    groups: List<Pair<String, List<CatalogItem>>>,
    continueItem: CatalogItem?,
    continueTarget: LastReadPosition?,
    onContinue: (CatalogItem, Int, String?) -> Unit,
    onOpen: (CatalogItem) -> Unit,
    firstRowTarget: Modifier
) {
    val columns = if (isTablet) GridCells.Adaptive(minSize = 320.dp) else GridCells.Fixed(1)
    LazyVerticalGrid(
        columns = columns,
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (continueItem != null && continueTarget != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ContinueCard(
                    lang = lang,
                    item = continueItem,
                    chapter = continueTarget.chapterNumber,
                    onClick = { onContinue(continueItem, continueTarget.chapterNumber, continueTarget.entryId) }
                )
            }
        }
        groups.forEachIndexed { groupIndex, (category, rows) ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = t(lang, categoryLabelSa(category), categoryLabelEn(category)),
                    style = MaterialTheme.typography.labelLarge,
                    color = identityFor(rows.first().collection).accent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(top = 10.dp, bottom = 4.dp, start = 4.dp)
                )
            }
            itemsIndexed(rows, key = { _, row -> "book_${row.id}" }) { index, row ->
                GranthaRow(
                    lang = lang,
                    item = row,
                    onClick = { onOpen(row) },
                    modifier = if (groupIndex == 0 && index == 0) firstRowTarget else Modifier
                )
            }
        }
    }
}

@Composable
private fun ContinueCard(lang: UiLanguage, item: CatalogItem, chapter: Int, onClick: () -> Unit) {
    val identity = identityFor(item.collection)
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GranthaGlyph(identity)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = t(lang, "अनुवर्त्यताम्", "Continue reading"),
                    style = MaterialTheme.typography.labelMedium,
                    color = identity.accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.titleSa,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.divisionSingular()} ${localizedDigits(lang, chapter)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(identity.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = t(lang, "अनुवर्त्यताम्", "Continue"),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun GranthaRow(
    lang: UiLanguage,
    item: CatalogItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val identity = identityFor(item.collection)
    ElevatedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GranthaGlyph(identity)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.titleSa,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (lang == UiLanguage.EN) {
                    Text(
                        text = item.titleEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.authorSa.isNotBlank()) {
                    Text(
                        text = item.authorSa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (item.teekaNames.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "+${item.teekaNames.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = identity.accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GranthaGlyph(identity: GranthaIdentity) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(identity.accent.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = identity.glyph,
            style = MaterialTheme.typography.titleMedium,
            color = identity.accent,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun BookmarksList(
    lang: UiLanguage,
    bookmarks: List<BookmarkItem>,
    isTablet: Boolean,
    catalog: List<CatalogItem>,
    onOpen: (BookmarkItem) -> Unit,
    onRemove: (BookmarkItem) -> Unit
) {
    if (bookmarks.isEmpty()) {
        EmptyState(
            text = t(
                lang,
                "अद्यापि किमपि न चिह्नितम्। पठनसमये दीर्घं स्पृशतु।",
                "No bookmarks yet. Tap the bookmark icon on a verse while reading."
            )
        )
        return
    }
    val columns = if (isTablet) GridCells.Adaptive(minSize = 300.dp) else GridCells.Fixed(1)
    LazyVerticalGrid(
        columns = columns,
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(bookmarks, key = { "bm_${it.bookId}_${it.chapterNumber}_${it.entryId}" }) { bm ->
            val identity = identityFor(catalog.find { it.id == bm.bookId }?.collection.orEmpty())
            ElevatedCard(
                onClick = { onOpen(bm) },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${bm.bookTitleSa} · ${bm.heading}",
                            style = MaterialTheme.typography.labelLarge,
                            color = identity.accent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (bm.preview.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = bm.preview,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = { onRemove(bm) }) {
                        Icon(
                            Icons.Default.Bookmark,
                            contentDescription = t(lang, "चिह्नं निष्कासयतु", "Remove bookmark"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPane(
    lang: UiLanguage,
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    isSearching: Boolean,
    hits: List<GlobalSearchHit>,
    catalogSize: Int,
    isTablet: Boolean,
    onOpenHit: (GlobalSearchHit) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .focusRequester(focusRequester),
            placeholder = { Text(t(lang, "ग्रन्थान्वेषणम्", "Search all texts")) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = t(lang, "अन्वेषणं मार्जयतु", "Clear search")
                        )
                    }
                }
            },
            singleLine = true
        )
        when {
            query.trim().length < 2 -> EmptyState(
                text = t(
                    lang,
                    "$catalogSize ग्रन्थेषु अन्वेषणाय कमपि द्वे अक्षरे लिखतु।",
                    "Type at least two characters to search $catalogSize texts."
                )
            )
            isSearching -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            hits.isEmpty() -> EmptyState(
                text = t(lang, "कोऽपि फलं न प्राप्तम्।", "No verses or commentary match \"${query.trim()}\".")
            )
            else -> {
                val columns = if (isTablet) GridCells.Adaptive(minSize = 320.dp) else GridCells.Fixed(1)
                LazyVerticalGrid(
                    columns = columns,
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            text = t(lang, "${hits.size} फलानि", "${hits.size} results"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(
                        hits,
                        key = { "hit_${it.catalogItem.id}_${it.chapterNumber}_${it.entry.id}" }
                    ) { hit ->
                        ElevatedCard(
                            onClick = { onOpenHit(hit) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${hit.catalogItem.titleSa} · ${hit.entry.heading}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = extractMatchSnippet(hit.entry, query.trim()),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Display controls: the four reading modes (Auto, Sepia, Light, Dark), sepia
 * warmth when Sepia is chosen, and text size and spacing. Mirrors the reader's
 * settings so a choice made in the library carries into a book.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DisplaySheet(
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
    pageAnimationEnabled: Boolean,
    onPageAnimationEnabledChanged: (Boolean) -> Unit,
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
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            Text(
                t(lang, "वर्ण-विन्यासः", "Appearance"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))
            Text(t(lang, "वर्णः", "Mode"), style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Auto follows the system, then the three fixed modes.
                listOf(ReadingTheme.SYSTEM, ReadingTheme.SEPIA, ReadingTheme.LIGHT, ReadingTheme.DARK)
                    .forEach { theme ->
                        FilterChip(
                            selected = readingTheme == theme,
                            onClick = { onThemeChanged(theme) },
                            label = { Text(themeLabel(lang, theme)) }
                        )
                    }
            }

            if (readingTheme == ReadingTheme.SEPIA) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        t(
                            lang,
                            "पत्र-च्छाया : ${(sepiaWarmth * 100).toInt()}%",
                            "Sepia warmth: ${(sepiaWarmth * 100).toInt()}%"
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { onSepiaWarmthChanged(DEFAULT_SEPIA_WARMTH) },
                        enabled = sepiaWarmth != DEFAULT_SEPIA_WARMTH
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = t(
                                lang,
                                "पत्र-च्छायां १५% इति पुनःस्थापय",
                                "Reset sepia warmth to 15%"
                            )
                        )
                    }
                }
                Slider(
                    value = sepiaWarmth,
                    onValueChange = onSepiaWarmthChanged,
                    valueRange = 0f..1f
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                t(lang, "अक्षर-परिमाणम् : ${fontSize.toInt()}", "Text size: ${fontSize.toInt()}"),
                style = MaterialTheme.typography.labelLarge
            )
            Slider(value = fontSize, onValueChange = onFontSizeChanged, valueRange = 14f..28f)

            Text(
                t(lang, "पङ्क्ति-अन्तरालः : ${"%.2f".format(lineSpacing)}", "Line spacing: ${"%.2f".format(lineSpacing)}"),
                style = MaterialTheme.typography.labelLarge
            )
            Slider(value = lineSpacing, onValueChange = onLineSpacingChanged, valueRange = 1.3f..2.0f)

            Spacer(Modifier.height(8.dp))
            Text(t(lang, "पठनम्", "Reading"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            SwitchRow(t(lang, "स्पर्श-क्षेत्राणि", "Tap zones"), tapZonesEnabled, onTapZonesEnabledChanged)
            SwitchRow(t(lang, "पृष्ठ-परिवर्तन-चलनम्", "Animate page turns"), pageAnimationEnabled, onPageAnimationEnabledChanged)
            SwitchRow(t(lang, "शब्द-कुञ्जिकाः", "Volume keys"), volumeKeysEnabled, onVolumeKeysEnabledChanged)
            SwitchRow(t(lang, "नेत्रं जागरयतु", "Keep screen on"), keepScreenOn, onKeepScreenOnChanged)
            SwitchRow(t(lang, "शीर्ष-पट्टिकां लोपय", "Hide top bar"), hideTopBar, onHideTopBarChanged)

            Spacer(Modifier.height(8.dp))
            Text(t(lang, "स्वतः-लोपः", "Auto-hide bars"), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 3, 5).forEach { seconds ->
                    FilterChip(
                        selected = autoHideSeconds == seconds,
                        onClick = { onAutoHideSecondsChanged(seconds) },
                        label = { Text(autoHideLabel(lang, seconds)) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(t(lang, "दिशा", "Orientation"), style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OrientationLock.entries.forEach { mode ->
                    FilterChip(
                        selected = orientationLock == mode,
                        onClick = { onOrientationLockChanged(mode) },
                        label = { Text(orientationLabel(lang, mode)) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            SwitchRow(
                t(lang, "व्यवस्था-दीप्तिः", "System brightness"),
                brightness < 0f
            ) { useSystem -> onBrightnessChanged(if (useSystem) -1f else 0.15f) }
            if (brightness >= 0f) {
                Slider(
                    value = brightness.coerceIn(0.05f, 1f),
                    onValueChange = onBrightnessChanged,
                    valueRange = 0.05f..1f
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(t(lang, "भाषा", "Language"), style = MaterialTheme.typography.labelLarge)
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
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .heightIn(min = 48.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
