package com.advaitagranthaah.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.advaitagranthaah.reader.data.LastReadPosition
import com.advaitagranthaah.reader.data.OfflineRepository
import com.advaitagranthaah.reader.data.OrientationLock
import com.advaitagranthaah.reader.model.ReadingTheme
import com.advaitagranthaah.reader.model.ScriptureBook
import com.advaitagranthaah.reader.ui.HomeScreen
import com.advaitagranthaah.reader.ui.LocalUiLanguage
import com.advaitagranthaah.reader.ui.ReaderScreen
import com.advaitagranthaah.reader.ui.UiLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    // Volume-key paging bridge. Updated from Compose; read from onKeyDown.
    private var readerPageTurn: ((Boolean) -> Unit)? = null
    private var readerPageTurnEnabled = false
    private var isReading = false

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (readerPageTurnEnabled && isReading) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (event.repeatCount == 0) readerPageTurn?.invoke(true)
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (event.repeatCount == 0) readerPageTurn?.invoke(false)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = OfflineRepository(applicationContext)

        setContent {
            val scope = rememberCoroutineScope()
            val catalog = remember { repo.loadCatalog() }
            var bookmarks by remember { mutableStateOf(repo.getBookmarks()) }
            var lastRead by remember { mutableStateOf(repo.getLastRead()) }
            var fontSize by remember { mutableFloatStateOf(repo.getFontSize()) }
            var sepiaWarmth by remember { mutableFloatStateOf(repo.getSepiaWarmth()) }
            var lineSpacing by remember { mutableFloatStateOf(repo.getLineSpacing()) }
            var readingTheme by remember { mutableStateOf(repo.getTheme()) }
            var uiLanguage by remember {
                mutableStateOf(if (repo.getUiLanguage() == "en") UiLanguage.EN else UiLanguage.SA)
            }
            var tapZonesEnabled by remember { mutableStateOf(repo.getTapZonesEnabled()) }
            var pageAnimationEnabled by remember { mutableStateOf(repo.getPageAnimation()) }
            var volumeKeysEnabled by remember { mutableStateOf(repo.getVolumeKeysEnabled()) }
            var keepScreenOn by remember { mutableStateOf(repo.getKeepScreenOn()) }
            var hideTopBar by remember { mutableStateOf(repo.getHideTopBar()) }
            var autoHideSeconds by remember { mutableIntStateOf(repo.getAutoHideSeconds()) }
            var orientationLock by remember { mutableStateOf(repo.getOrientationLock()) }
            var brightness by remember { mutableFloatStateOf(repo.getBrightness()) }
            val isSystemDark = isSystemInDarkTheme()
            val effectiveTheme = when (readingTheme) {
                ReadingTheme.SYSTEM -> if (isSystemDark) ReadingTheme.DARK else ReadingTheme.LIGHT
                else -> readingTheme
            }

            val colorScheme = when (effectiveTheme) {
                ReadingTheme.SYSTEM, ReadingTheme.LIGHT -> {
                    lightColorScheme(
                        primary = Color(0xFF7B3F00),
                        onPrimary = Color.White,
                        primaryContainer = Color(0xFFF5E6D3),
                        onPrimaryContainer = Color(0xFF3E1F05),
                        secondaryContainer = Color(0xFFEDE4D8),
                        onSecondaryContainer = Color(0xFF1A1C1E),
                        background = Color(0xFFF8F9FA),
                        onBackground = Color(0xFF1A1C1E),
                        surface = Color(0xFFFFFFFF),
                        onSurface = Color(0xFF1A1C1E),
                        surfaceVariant = Color(0xFFECEEF1),
                        onSurfaceVariant = Color(0xFF49454F),
                        surfaceContainerLow = Color(0xFFFFFFFF),
                        surfaceContainer = Color(0xFFF3F4F6),
                        surfaceContainerHigh = Color(0xFFECEEF1)
                    )
                }
                ReadingTheme.SEPIA -> {
                    val bg = lerp(Color(0xFFF6EFE2), Color(0xFFD3BE97), sepiaWarmth)
                    val surf = lerp(Color(0xFFFCF8F0), Color(0xFFDFCCA8), sepiaWarmth)
                    val surfHigh = lerp(Color(0xFFEDE4D3), Color(0xFFCBB68E), sepiaWarmth)
                    lightColorScheme(
                        primary = Color(0xFF8B4513),
                        onPrimary = Color.White,
                        primaryContainer = lerp(Color(0xFFF3E2C7), Color(0xFFD8BE92), sepiaWarmth),
                        onPrimaryContainer = Color(0xFF3E1F05),
                        secondaryContainer = lerp(Color(0xFFEBD9BD), Color(0xFFCDB489), sepiaWarmth),
                        onSecondaryContainer = Color(0xFF2B2118),
                        background = bg,
                        onBackground = Color(0xFF2B2118),
                        surface = surf,
                        onSurface = Color(0xFF2B2118),
                        surfaceVariant = surfHigh,
                        onSurfaceVariant = Color(0xFF5D4B3B),
                        surfaceContainerLow = surf,
                        surfaceContainer = surf,
                        surfaceContainerHigh = surfHigh,
                        outline = Color(0xFF9C8671)
                    )
                }
                ReadingTheme.DARK -> {
                    darkColorScheme(
                        primary = Color(0xFFE0A96D),
                        onPrimary = Color(0xFF2B1700),
                        primaryContainer = Color(0xFF4A2E14),
                        onPrimaryContainer = Color(0xFFF5DEC3),
                        secondaryContainer = Color(0xFF35281C),
                        onSecondaryContainer = Color(0xFFE6E1D6),
                        background = Color(0xFF121212),
                        onBackground = Color(0xFFE6E1D6),
                        surface = Color(0xFF1E1E1E),
                        onSurface = Color(0xFFE6E1D6),
                        surfaceVariant = Color(0xFF2A2A2A),
                        onSurfaceVariant = Color(0xFFB8B0A2),
                        surfaceContainerLow = Color(0xFF1A1A1A),
                        surfaceContainer = Color(0xFF1E1E1E),
                        surfaceContainerHigh = Color(0xFF282828),
                        outline = Color(0xFF5A534A)
                    )
                }
            }

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = view.context.findActivity()?.window ?: return@SideEffect
                    @Suppress("DEPRECATION")
                    window.statusBarColor = colorScheme.surface.toArgb()
                    @Suppress("DEPRECATION")
                    window.navigationBarColor = colorScheme.surface.toArgb()
                    val isLight = effectiveTheme != ReadingTheme.DARK
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = isLight
                        isAppearanceLightNavigationBars = isLight
                    }
                }
            }

            CompositionLocalProvider(LocalUiLanguage provides uiLanguage) {
                MaterialTheme(
                    colorScheme = colorScheme,
                    typography = DevanagariTypography
                ) {
                var activeBook by remember { mutableStateOf<ScriptureBook?>(null) }
                var activeBookFile by rememberSaveable { mutableStateOf<String?>(null) }
                var initialChapter by rememberSaveable { mutableStateOf(1) }
                var initialEntryId by rememberSaveable { mutableStateOf<String?>(null) }
                var initialHighlightQuery by rememberSaveable { mutableStateOf<String?>(null) }
                var isLoadingBook by remember { mutableStateOf(false) }

                // Restore the open book after a configuration change (for example
                // when the orientation lock is switched while reading).
                LaunchedEffect(Unit) {
                    val file = activeBookFile ?: return@LaunchedEffect
                    if (activeBook != null) return@LaunchedEffect
                    isLoadingBook = true
                    val loaded = withContext(Dispatchers.IO) { repo.loadBook(file) }
                    if (loaded != null) activeBook = loaded
                    isLoadingBook = false
                }

                BackHandler(enabled = activeBook != null) {
                    activeBook = null
                    activeBookFile = null
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    val currentBook = activeBook

                    // Window state: brightness applies everywhere (so the home
                    // Display sheet works); the rest is reader-only.
                    SideEffect {
                        isReading = currentBook != null
                        readerPageTurnEnabled = volumeKeysEnabled
                        val window = view.context.findActivity()?.window ?: return@SideEffect
                        val attrs = window.attributes
                        val targetBrightness = if (brightness in 0f..1f) {
                            brightness
                        } else {
                            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        }
                        if (attrs.screenBrightness != targetBrightness) {
                            attrs.screenBrightness = targetBrightness
                            window.attributes = attrs
                        }
                        if (currentBook != null) {
                            if (keepScreenOn) {
                                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            } else {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            }
                            requestedOrientation = when (orientationLock) {
                                OrientationLock.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                OrientationLock.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                OrientationLock.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                            }
                            val controller = WindowCompat.getInsetsController(window, view)
                            controller.systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            controller.hide(WindowInsetsCompat.Type.systemBars())
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            WindowCompat.getInsetsController(window, view)
                                .show(WindowInsetsCompat.Type.systemBars())
                        }
                    }

                    if (currentBook == null) {
                        HomeScreen(
                            catalog = catalog,
                            bookmarks = bookmarks,
                            lastRead = lastRead,
                            readingTheme = readingTheme,
                            sepiaWarmth = sepiaWarmth,
                            fontSize = fontSize,
                            lineSpacing = lineSpacing,
                            uiLanguage = uiLanguage,
                            onUiLanguageChanged = { lang ->
                                uiLanguage = lang
                                repo.saveUiLanguage(lang.code)
                            },
                            tapZonesEnabled = tapZonesEnabled,
                            onTapZonesEnabledChanged = { enabled ->
                                tapZonesEnabled = enabled
                                repo.saveTapZonesEnabled(enabled)
                            },
                            pageAnimationEnabled = pageAnimationEnabled,
                            onPageAnimationEnabledChanged = { enabled ->
                                pageAnimationEnabled = enabled
                                repo.savePageAnimation(enabled)
                            },
                            volumeKeysEnabled = volumeKeysEnabled,
                            onVolumeKeysEnabledChanged = { enabled ->
                                volumeKeysEnabled = enabled
                                repo.saveVolumeKeysEnabled(enabled)
                            },
                            keepScreenOn = keepScreenOn,
                            onKeepScreenOnChanged = { enabled ->
                                keepScreenOn = enabled
                                repo.saveKeepScreenOn(enabled)
                            },
                            hideTopBar = hideTopBar,
                            onHideTopBarChanged = { hide ->
                                hideTopBar = hide
                                repo.saveHideTopBar(hide)
                            },
                            autoHideSeconds = autoHideSeconds,
                            onAutoHideSecondsChanged = { seconds ->
                                autoHideSeconds = seconds
                                repo.saveAutoHideSeconds(seconds)
                            },
                            orientationLock = orientationLock,
                            onOrientationLockChanged = { mode ->
                                orientationLock = mode
                                repo.saveOrientationLock(mode)
                            },
                            brightness = brightness,
                            onBrightnessChanged = { value ->
                                brightness = value
                                repo.saveBrightness(value)
                            },
                            initialShowOnboarding = !repo.hasCompletedOnboarding(),
                            onOnboardingCompleted = { repo.markOnboardingCompleted() },
                            onThemeChanged = { theme ->
                                readingTheme = theme
                                repo.saveTheme(theme)
                            },
                            onSepiaWarmthChanged = { warmth ->
                                sepiaWarmth = warmth
                                repo.saveSepiaWarmth(warmth)
                            },
                            onFontSizeChanged = { size ->
                                fontSize = size
                                repo.saveFontSize(size)
                            },
                            onLineSpacingChanged = { spacing ->
                                lineSpacing = spacing
                                repo.saveLineSpacing(spacing)
                            },
                            onRemoveBookmark = { bm ->
                                bookmarks = repo.toggleBookmark(bm)
                            },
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
                                            activeBookFile = item.file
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
                            uiLanguage = uiLanguage,
                            onUiLanguageChanged = { lang ->
                                uiLanguage = lang
                                repo.saveUiLanguage(lang.code)
                            },
                            bookmarks = bookmarks,
                            onBack = {
                                activeBook = null
                                activeBookFile = null
                            },
                            onChapterChanged = { ch ->
                                initialChapter = ch
                            },
                            onPositionChanged = { ch, entryId ->
                                repo.saveLastRead(currentBook.id, ch, entryId)
                                lastRead = LastReadPosition(currentBook.id, ch, entryId)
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
                            },
                            tapZonesEnabled = tapZonesEnabled,
                            onTapZonesEnabledChanged = { enabled ->
                                tapZonesEnabled = enabled
                                repo.saveTapZonesEnabled(enabled)
                            },
                            pageAnimationEnabled = pageAnimationEnabled,
                            onPageAnimationEnabledChanged = { enabled ->
                                pageAnimationEnabled = enabled
                                repo.savePageAnimation(enabled)
                            },
                            volumeKeysEnabled = volumeKeysEnabled,
                            onVolumeKeysEnabledChanged = { enabled ->
                                volumeKeysEnabled = enabled
                                repo.saveVolumeKeysEnabled(enabled)
                            },
                            keepScreenOn = keepScreenOn,
                            onKeepScreenOnChanged = { enabled ->
                                keepScreenOn = enabled
                                repo.saveKeepScreenOn(enabled)
                            },
                            hideTopBar = hideTopBar,
                            onHideTopBarChanged = { hide ->
                                hideTopBar = hide
                                repo.saveHideTopBar(hide)
                            },
                            autoHideSeconds = autoHideSeconds,
                            onAutoHideSecondsChanged = { seconds ->
                                autoHideSeconds = seconds
                                repo.saveAutoHideSeconds(seconds)
                            },
                            orientationLock = orientationLock,
                            onOrientationLockChanged = { mode ->
                                orientationLock = mode
                                repo.saveOrientationLock(mode)
                            },
                            brightness = brightness,
                            onBrightnessChanged = { value ->
                                brightness = value
                                repo.saveBrightness(value)
                            },
                            onPageTurnHandlerChanged = { handler ->
                                readerPageTurn = handler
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
}

private fun Context.findActivity(): Activity? {
    var context: Context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

private val DevanagariPlatformStyle = PlatformTextStyle(includeFontPadding = true)
private val DevanagariLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

private fun TextStyle.withDevanagariMetrics(): TextStyle = copy(
    platformStyle = DevanagariPlatformStyle,
    lineHeightStyle = DevanagariLineHeightStyle
)

private val BaseTypography = Typography()
private val DevanagariTypography = Typography(
    displayLarge = BaseTypography.displayLarge.withDevanagariMetrics(),
    displayMedium = BaseTypography.displayMedium.withDevanagariMetrics(),
    displaySmall = BaseTypography.displaySmall.withDevanagariMetrics(),
    headlineLarge = BaseTypography.headlineLarge.withDevanagariMetrics(),
    headlineMedium = BaseTypography.headlineMedium.withDevanagariMetrics(),
    headlineSmall = BaseTypography.headlineSmall.withDevanagariMetrics(),
    titleLarge = BaseTypography.titleLarge.withDevanagariMetrics(),
    titleMedium = BaseTypography.titleMedium.withDevanagariMetrics(),
    titleSmall = BaseTypography.titleSmall.withDevanagariMetrics(),
    bodyLarge = BaseTypography.bodyLarge.withDevanagariMetrics(),
    bodyMedium = BaseTypography.bodyMedium.withDevanagariMetrics(),
    bodySmall = BaseTypography.bodySmall.withDevanagariMetrics(),
    labelLarge = BaseTypography.labelLarge.withDevanagariMetrics(),
    labelMedium = BaseTypography.labelMedium.withDevanagariMetrics(),
    labelSmall = BaseTypography.labelSmall.withDevanagariMetrics(),
)
