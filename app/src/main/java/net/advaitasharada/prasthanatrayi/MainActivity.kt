package net.advaitasharada.prasthanatrayi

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.advaitasharada.prasthanatrayi.data.OfflineRepository
import net.advaitasharada.prasthanatrayi.model.ScriptureBook
import net.advaitasharada.prasthanatrayi.ui.HomeScreen
import net.advaitasharada.prasthanatrayi.ui.ReaderScreen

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
                var readingTheme by remember { mutableStateOf(repo.getTheme()) }

                var activeBook by remember { mutableStateOf<ScriptureBook?>(null) }
                var initialChapter by remember { mutableIntStateOf(1) }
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
                            onOpenBook = { item, chapterNum ->
                                if (!isLoadingBook) {
                                    isLoadingBook = true
                                    scope.launch {
                                        val loaded = withContext(Dispatchers.IO) {
                                            repo.loadBook(item.file)
                                        }
                                        if (loaded != null) {
                                            initialChapter = chapterNum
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
                            fontSize = fontSize,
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
