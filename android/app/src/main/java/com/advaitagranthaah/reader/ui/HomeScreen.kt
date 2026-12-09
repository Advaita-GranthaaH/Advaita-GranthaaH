package com.advaitagranthaah.reader.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkRemove
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.advaitagranthaah.reader.R
import com.advaitagranthaah.reader.data.LastReadPosition
import com.advaitagranthaah.reader.data.OrientationLock
import com.advaitagranthaah.reader.model.BookmarkItem
import com.advaitagranthaah.reader.model.CatalogItem
import com.advaitagranthaah.reader.model.GlobalSearchHit
import com.advaitagranthaah.reader.model.ReadingTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class CollectionDef(
    val id: String,
    val titleSa: String,
    val titleEn: String
)

private data class SubFilterDef(
    val id: String,
    val labelSa: String,
    val labelEn: String
)

// No INTERNET permission: updates are a plain browser link.
private const val RELEASES_URL =
    "https://github.com/GranthaSangraha/Advaita-GranthaaH/releases"
private const val WEBSITE_URL = "https://advaita-granthaah.github.io/"
private const val GITHUB_URL = "https://github.com/GranthaSangraha/Advaita-GranthaaH"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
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
    val collections = remember {
        listOf(
            CollectionDef("prasthana", "प्रस्थानत्रयी", "Prasthanatrayi"),
            CollectionDef("prakarana", "प्रकरणग्रन्थाः", "Prakarana Granthas"),
            CollectionDef("stotra", "स्तोत्राणि", "Stotras"),
            CollectionDef("shishya", "शिष्यग्रन्थाः", "Disciple Works")
        )
    }

    val subFiltersMap = remember {
        mapOf(
            "prasthana" to listOf(
                SubFilterDef("all", "सर्वम्", "All"),
                SubFilterDef("upanishad", "उपनिषदः", "Upanishads"),
                SubFilterDef("brahmasutra", "ब्रह्मसूत्राणि", "Brahma Sutras"),
                SubFilterDef("gita", "भगवद्गीता", "Bhagavad Gita")
            ),
            "prakarana" to listOf(
                SubFilterDef("all", "सर्वम्", "All"),
                SubFilterDef("shankara", "आचार्यशङ्करः", "Adi Shankara"),
                SubFilterDef("post", "इतरे आचार्याः", "Other authors")
            )
        )
    }

    var selectedCollection by remember { mutableStateOf("prasthana") }
    var selectedSubFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var showBookmarksView by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showOnboarding by rememberSaveable { mutableStateOf(initialShowOnboarding) }
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    val tourTargets = remember { mutableStateMapOf<TourTargetId, Rect>() }
    var globalHits by remember { mutableStateOf<List<GlobalSearchHit>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    var searchFocusTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(searchFocusTick) {
        if (searchFocusTick > 0) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = showOnboarding) {
        showOnboarding = false
    }
    BackHandler(enabled = showBookmarksView) {
        showBookmarksView = false
    }

    fun Modifier.tourTarget(id: TourTargetId): Modifier = this.onGloballyPositioned { coords ->
        val bounds = coords.boundsInRoot()
        if (!bounds.isEmpty) {
            tourTargets[id] = bounds.translate(-rootOffset.x, -rootOffset.y)
        }
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    val lastReadItem = remember(catalog, lastRead) {
        lastRead?.let { position -> catalog.find { it.id == position.bookId } }
    }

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
                text = t(lang, "अद्वैतग्रन्थाः", "Advaita GranthaaH"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
            Text(
                text = t(lang, "${catalog.size} ग्रन्थाः", "${catalog.size} texts"),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))

            val drawerItemColors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.onPrimary,
                selectedBadgeColor = MaterialTheme.colorScheme.onPrimary
            )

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
                        Text(
                            if (lang == UiLanguage.EN) col.titleEn else col.titleSa,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    badge = { Text(count.toString()) },
                    colors = drawerItemColors,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DrawerActionItem(
                    label = t(lang, "चिह्नितानि", "Bookmarks"),
                    modifier = Modifier.weight(1f),
                    icon = {
                        Icon(
                            Icons.Default.Bookmark,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        showBookmarksView = true
                        searchQuery = ""
                        onItemSelected()
                    }
                )
                DrawerActionItem(
                    label = t(lang, "प्रदर्शनम्", "Display"),
                    modifier = Modifier.weight(1f),
                    icon = {
                        Icon(
                            Icons.Default.Palette,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        onItemSelected()
                        showSettingsSheet = true
                    }
                )
                DrawerActionItem(
                    label = t(lang, "स्वागत-परिचयः", "Welcome"),
                    modifier = Modifier.weight(1f),
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_namaste),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        showBookmarksView = false
                        searchQuery = ""
                        onItemSelected()
                        showOnboarding = true
                    }
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DrawerActionItem(
                    label = t(lang, "अद्यतनानि", "Updates"),
                    modifier = Modifier.weight(1f),
                    icon = {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        onItemSelected()
                        showAboutDialog = true
                    }
                )
                DrawerActionItem(
                    label = t(lang, "जालस्थानम्", "Website"),
                    modifier = Modifier.weight(1f),
                    icon = {
                        Icon(
                            Icons.Default.Public,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        openUrl(WEBSITE_URL)
                        onItemSelected()
                    }
                )
                DrawerActionItem(
                    label = t(lang, "GitHub", "GitHub"),
                    modifier = Modifier.weight(1f),
                    icon = {
                        Icon(
                            painterResource(R.drawable.ic_github),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    onClick = {
                        openUrl(GITHUB_URL)
                        onItemSelected()
                    }
                )
            }
        }
    }

    @Composable
    fun HomeMainScaffold(showMenuButton: Boolean) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        if (showMenuButton) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.tourTarget(TourTargetId.MENU)
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = t(lang, "ग्रन्थालयसूची", "Open library menu"))
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = if (showBookmarksView && searchQuery.isBlank()) t(lang, "चिह्नितानि", "Bookmarks") else if (lang == UiLanguage.EN) activeCollection.titleEn else activeCollection.titleSa,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (showBookmarksView && searchQuery.isBlank()) t(lang, "${bookmarks.size} चिह्नितानि • अद्वैतग्रन्थाः", "${bookmarks.size} bookmarks • Advaita GranthaaH") else t(lang, "अद्वैतग्रन्थाः", "Advaita GranthaaH"),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        val continueTarget = lastRead
                        val continueItem = lastReadItem
                        if (continueTarget != null && continueItem != null) {
                            Column(
                                modifier = Modifier
                                    .clickable {
                                        onOpenBook(
                                            continueItem,
                                            continueTarget.chapterNumber,
                                            continueTarget.entryId,
                                            null
                                        )
                                    }
                                    .padding(start = 4.dp, end = 14.dp, top = 2.dp, bottom = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.PlayArrow,
                                        contentDescription = t(lang, "अनुवर्त्यताम्", "Continue"),
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = t(lang, "अनुवर्त्यताम्", "Continue"),
                                    fontSize = 9.sp,
                                    lineHeight = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = continueItem.titleSa,
                                    fontSize = 8.sp,
                                    lineHeight = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 78.dp)
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isTablet) {
                    val navItemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary
                    )
                    NavigationBar {
                        NavigationBarItem(
                            selected = !showBookmarksView && searchQuery.isBlank(),
                            onClick = {
                                showBookmarksView = false
                                searchQuery = ""
                            },
                            colors = navItemColors,
                            icon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                            label = { BottomBarLabel(t(lang, "ग्रन्थालयः", "Library")) }
                        )
                        NavigationBarItem(
                            selected = showBookmarksView && searchQuery.isBlank(),
                            onClick = {
                                showBookmarksView = true
                                searchQuery = ""
                            },
                            colors = navItemColors,
                            modifier = Modifier.tourTarget(TourTargetId.BOOKMARK),
                            icon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                            label = { BottomBarLabel(t(lang, "चिह्नितानि", "Bookmarks")) }
                        )
                        NavigationBarItem(
                            selected = searchQuery.isNotBlank(),
                            onClick = {
                                showBookmarksView = false
                                searchFocusTick++
                            },
                            colors = navItemColors,
                            icon = { Icon(Icons.Default.Search, contentDescription = null) },
                            label = { BottomBarLabel(t(lang, "अन्वेषणम्", "Search")) }
                        )
                        NavigationBarItem(
                            selected = false,
                            onClick = { showSettingsSheet = true },
                            colors = navItemColors,
                            modifier = Modifier.tourTarget(TourTargetId.THEME),
                            icon = { Icon(Icons.Default.Palette, contentDescription = null) },
                            label = { BottomBarLabel(t(lang, "प्रदर्शनम्", "Display")) }
                        )
                        NavigationBarItem(
                            selected = false,
                            onClick = { scope.launch { drawerState.open() } },
                            colors = navItemColors,
                            icon = { Icon(Icons.Default.Menu, contentDescription = null) },
                            label = { BottomBarLabel(t(lang, "अधिकम्", "More")) }
                        )
                    }
                }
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
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .focusRequester(searchFocusRequester)
                        .tourTarget(TourTargetId.SEARCH),
                    placeholder = { Text(t(lang, "ग्रन्थान्वेषणम्", "Search the library")) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = t(lang, "अन्वेषणं मार्जयतु", "Clear search"))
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
                            Text(t(lang, "ग्रन्थावलिः", "Library"))
                        }
                        Text(
                            text = t(lang, "${bookmarks.size} चिह्नितानि", "${bookmarks.size} bookmarks"),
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
                                t(lang, "अद्यापि किमपि न चिह्नितम्। पठनसमये चिह्नं स्पृशतु।", "No bookmarks yet. Tap the bookmark icon while reading."),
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
                                    lang = lang,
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
                                    lang = lang,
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
                    if (searchQuery.isBlank() && activeSubFilters.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .tourTarget(TourTargetId.FILTERS),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeSubFilters.forEach { sf ->
                                AppFilterChip(
                                    selected = selectedSubFilter == sf.id,
                                    onClick = { selectedSubFilter = sf.id },
                                    label = { Text(if (lang == UiLanguage.EN) sf.labelEn else sf.labelSa) }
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
                                            t(lang, "ग्रन्थाः (${filteredCatalog.size})", "Texts (${filteredCatalog.size})"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                items(filteredCatalog.size, key = { idx -> "book_${filteredCatalog[idx].id}" }) { idx ->
                                    val item = filteredCatalog[idx]
                                    HomeBookCard(
                                        item = item,
                                        searchQuery = searchQuery,
                                        lang = lang,
                                        modifier = if (idx == 0) Modifier.tourTarget(TourTargetId.FIRST_BOOK) else Modifier,
                                        onClick = { onOpenBook(item, 1, null, null) }
                                    )
                                }
                            }

                            if (searchQuery.trim().length >= 2) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Text(
                                        text = if (isSearching) t(lang, "अन्वेषणं प्रचलति...", "Searching…")
                                        else t(lang, "मन्त्र-भाष्य-फलानि (${globalHits.size})", "Verses and commentary (${globalHits.size})"),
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
                                        lang = lang,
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
                                            t(lang, "ग्रन्थाः (${filteredCatalog.size})", "Texts (${filteredCatalog.size})"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                items(filteredCatalog.size, key = { idx -> "book_${filteredCatalog[idx].id}" }) { idx ->
                                    val item = filteredCatalog[idx]
                                    HomeBookCard(
                                        item = item,
                                        searchQuery = searchQuery,
                                        lang = lang,
                                        modifier = if (idx == 0) Modifier.tourTarget(TourTargetId.FIRST_BOOK) else Modifier,
                                        onClick = { onOpenBook(item, 1, null, null) }
                                    )
                                }
                            }

                            if (searchQuery.trim().length >= 2) {
                                item {
                                    Text(
                                        text = if (isSearching) t(lang, "अन्वेषणं प्रचलति...", "Searching…")
                                        else t(lang, "मन्त्र-भाष्य-फलानि (${globalHits.size})", "Verses and commentary (${globalHits.size})"),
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
                                        lang = lang,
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOffset = it.positionInRoot() }
    ) {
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

        if (showOnboarding && !showBookmarksView && searchQuery.isBlank()) {
            OnboardingTourOverlay(
                targets = tourTargets,
                onFinish = {
                    showOnboarding = false
                    onOnboardingCompleted()
                }
            )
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
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showAboutDialog) {
        val versionName = remember {
            runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull() ?: "—"
        }
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            icon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
            title = {
                Text(
                    "अद्वैतग्रन्थाः",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        t(lang, "संस्करणम् : $versionName", "Version: $versionName"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        t(lang, "अद्यतनानि जालचालकेन उद्घाट्यन्ते। स्थापनाय अनुमतयः न आवश्यक्यः।",
                            "Updates open in your browser — this app requests no network permission."),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Text(
                            text = t(lang, "जालस्थानम्", "Website"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { openUrl(WEBSITE_URL) }
                        )
                        Text(
                            text = "GitHub",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { openUrl(GITHUB_URL) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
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
}

@Composable
private fun HomeBookmarkCard(
    bm: BookmarkItem,
    lang: UiLanguage,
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
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = bm.preview,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 21.sp)
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Default.BookmarkRemove,
                    contentDescription = t(lang, "चिह्नं निष्कासयतु", "Remove bookmark"),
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
    lang: UiLanguage,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = modifier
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
                            text = t(lang, "+${item.teekaNames.size} व्याख्या", "+${item.teekaNames.size} commentaries"),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (lang == UiLanguage.EN) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.titleEn,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.authorSa.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = highlightQueryText(item.authorSa, searchQuery),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            val meta = buildString {
                if (item.teekaNameSa.isNotBlank()) {
                    append(item.teekaNameSa)
                    append(" • ")
                }
                if (lang == UiLanguage.EN) {
                    append("${item.chapterCount} ${item.divisionForCountEn()}")
                } else {
                    append("${item.chapterCount} ${item.divisionForCount()}")
                }
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun HomeSearchHitCard(
    hit: GlobalSearchHit,
    searchQuery: String,
    lang: UiLanguage,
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
                text = "${hit.catalogItem.titleSa} • ${if (lang == UiLanguage.EN) hit.catalogItem.divisionSingularEn() else hit.catalogItem.divisionSingular()} ${hit.chapterNumber} • ${hit.entry.heading}",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            if (hit.entry.adhikarana.isNotBlank()) {
                Text(
                    text = highlightQueryText(hit.entry.adhikarana, searchQuery),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = highlightQueryText(snippet, searchQuery),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 21.sp),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BottomBarLabel(text: String) {
    Text(
        text = text,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp)
    )
}

@Composable
private fun DrawerActionItem(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
        ) {
            icon()
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
