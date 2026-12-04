package com.prasthanatrayi.reader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.prasthanatrayi.reader.data.OfflineRepository
import com.prasthanatrayi.reader.model.ScriptureBook
import com.prasthanatrayi.reader.ui.HomeScreen
import com.prasthanatrayi.reader.ui.ReaderScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = OfflineRepository(applicationContext)

        setContent {
            val colorScheme = lightColorScheme(
                primary = Color(0xFF8B4513),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF3E2C7),
                onPrimaryContainer = Color(0xFF3E1F05),
                background = Color(0xFFFAF6EE),
                surface = Color(0xFFFCF8F0)
            )

            MaterialTheme(colorScheme = colorScheme) {
                val scope = rememberCoroutineScope()
                val catalog = remember { repo.loadCatalog() }
                var bookmarks by remember { mutableStateOf(repo.getBookmarks()) }
                var lastRead by remember { mutableStateOf(repo.getLastRead()) }
                var fontSize by remember { mutableFloatStateOf(repo.getFontSize()) }
                var sepiaWarmth by remember { mutableFloatStateOf(repo.getSepiaWarmth()) }
                var lineSpacing by remember { mutableFloatStateOf(repo.getLineSpacing()) }
                var readingTheme by remember { mutableStateOf(repo.getTheme()) }

                var activeBook by remember { mutableStateOf<ScriptureBook?>(null) }
                var initialChapter by remember { mutableIntStateOf(1) }
                var initialEntryId by remember { mutableStateOf<String?>(null) }
                var initialHighlightQuery by remember { mutableStateOf<String?>(null) }
                var isLoadingBook by remember { mutableStateOf(false) }

                BackHandler(enabled = activeBook != null) {
                    activeBook = null
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    val currentBook = activeBook
                    if (currentBook == null) {
                        HomeScreen(
                            catalog = catalog,
                            bookmarks = bookmarks,
                            lastRead = lastRead,
                            onSearchAll = { query ->
                                withContext(Dispatchers.IO) {
                                    repo.searchAllBooks(catalog, query)
                                }
                            },
                            onOpenBook = { item, chapterNum, entryId, highlightQuery ->
                                if (!isLoadingBook) {
                                    isLoadingBook = true
                                    scope.launch {
                                        val loaded = withContext(Dispatchers.IO) {
                                            repo.loadBook(item.file)
                                        }
                                        if (loaded != null) {
                                            initialChapter = chapterNum
                                            initialEntryId = entryId
                                            initialHighlightQuery = highlightQuery
                                            activeBook = loaded
                                        }
                                        isLoadingBook = false
                                    }
                                }
                            }
                        )
                    } else {
                        ReaderScreen(
                            book = currentBook,
                            initialChapter = initialChapter,
                            initialEntryId = initialEntryId,
                            initialHighlightQuery = initialHighlightQuery,
                            fontSize = fontSize,
                            sepiaWarmth = sepiaWarmth,
                            lineSpacing = lineSpacing,
                            readingTheme = readingTheme,
                            bookmarks = bookmarks,
                            onBack = { activeBook = null },
                            onChapterChanged = { ch ->
                                repo.saveLastRead(currentBook.id, ch)
                                lastRead = currentBook.id to ch
                            },
                            onFontSizeChanged = { size ->
                                fontSize = size
                                repo.saveFontSize(size)
                            },
                            onSepiaWarmthChanged = { warmth ->
                                sepiaWarmth = warmth
                                repo.saveSepiaWarmth(warmth)
                            },
                            onLineSpacingChanged = { spacing ->
                                lineSpacing = spacing
                                repo.saveLineSpacing(spacing)
                            },
                            onThemeChanged = { theme ->
                                readingTheme = theme
                                repo.saveTheme(theme)
                            },
                            onToggleBookmark = { bm ->
                                bookmarks = repo.toggleBookmark(bm)
                            }
                        )
                    }

                    if (isLoadingBook) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.25f))
                                .clickable(enabled = false) {},
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}
